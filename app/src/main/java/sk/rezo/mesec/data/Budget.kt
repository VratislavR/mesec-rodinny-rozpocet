package sk.rezo.mesec.data

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.text.Normalizer
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Currency
import java.util.Locale

/** Aplikácia je len po slovensky a v eurách, preto pevný lokál namiesto systémového. */
val SK: Locale = Locale.forLanguageTag("sk-SK")

/** Odporúčaná finančná rezerva zo šablóny rozpočtu: 6 mesačných výdavkov. */
const val RESERVE_MONTHS = 6

data class MonthSummary(val income: Long, val expenses: Long, val byGroup: Map<Group, Long>) {
    val balance get() = income - expenses
}

fun summarize(txns: List<Txn>): MonthSummary {
    val byGroup = Group.entries.associateWith { g -> txns.filter { it.category.group == g }.sumOf { it.amountCents } }
    val (income, expenses) = txns.partition { it.category.isIncome }
    return MonthSummary(income.sumOf { it.amountCents }, expenses.sumOf { it.amountCents }, byGroup)
}

data class CategoryTotal(val category: Category, val cents: Long, val count: Int)

/** Súčty po kategóriách od najväčšej (prehľad „Kategórie výdavkov“ ako v Tatra banke). */
fun categoryTotals(txns: List<Txn>, income: Boolean = false): List<CategoryTotal> =
    txns.filter { it.category.isIncome == income }.groupBy { it.category }
        .map { (c, list) -> CategoryTotal(c, list.sumOf { it.amountCents }, list.size) }
        .sortedByDescending { it.cents }

data class PeriodTotal(val label: String, val income: Long, val expenses: Long) {
    val balance get() = income - expenses
}

/** Posledných count mesiacov končiac mesiacom last, od najstaršieho; prázdne mesiace s nulou. */
fun monthlyTotals(txns: List<Txn>, last: YearMonth, count: Int): List<Pair<YearMonth, PeriodTotal>> {
    val byMonth = txns.groupBy { YearMonth.from(LocalDate.ofEpochDay(it.day)) }
    return (count - 1 downTo 0).map { back ->
        val m = last.minusMonths(back.toLong())
        val s = summarize(byMonth[m].orEmpty())
        m to PeriodTotal(m.toString(), s.income, s.expenses)
    }
}

/** Súčty po rokoch, najnovší prvý. */
fun yearlyTotals(txns: List<Txn>): List<PeriodTotal> =
    txns.groupBy { LocalDate.ofEpochDay(it.day).year }.toSortedMap(reverseOrder())
        .map { (year, list) -> summarize(list).let { PeriodTotal(year.toString(), it.income, it.expenses) } }

data class LimitStatus(val category: Category, val spent: Long, val limit: Long) {
    val over get() = spent > limit
    val near get() = !over && spent * 10 >= limit * 8
}

/** Čerpanie limitov v pohyboch jedného mesiaca, najviac prečerpané prvé. */
fun limitStatus(txns: List<Txn>, limits: Map<Category, Long>): List<LimitStatus> =
    limits.map { (c, limit) -> LimitStatus(c, txns.filter { it.category == c }.sumOf { it.amountCents }, limit) }
        .sortedByDescending { it.spent.toDouble() / it.limit }

/**
 * Polia kalkulačky Finančné zdravie (eurá) z pohybov mesiaca a plánu. Príjem bez pohybov
 * berie z plánu, úspory z rezervy, investície z investičných účtov a dôchodkových pilierov.
 */
fun healthInputs(txns: List<Txn>, plan: PlanState, funds: List<Fund> = emptyList()): Map<String, Double> {
    fun sum(pred: (Category) -> Boolean) = txns.filter { pred(it.category) }.sumOf { it.amountCents } / 100.0
    val passive = setOf(Category.INVEST_INCOME, Category.RENT_INCOME)
    val benefits = setOf(Category.CHILD_BENEFIT, Category.BENEFITS, Category.PENSION, Category.PARENTAL)
    var active = sum { it.isIncome && it !in passive && it !in benefits }
    if (txns.none { it.category.isIncome }) active = plan.incomeCents / 100.0
    return mapOf(
        "active" to active,
        "passive" to sum { it in passive },
        "benefits" to sum { it in benefits },
        "savings" to plan.reserveCents / 100.0,
        "property" to 0.0,
        "investments" to funds.filter { it.kind != FundKind.SAVINGS }.sumOf { it.valueCents } / 100.0,
        "housing" to sum { it == Category.HOUSING || it == Category.HOME_INSURANCE },
        "food" to sum { it == Category.FOOD },
        "transport" to sum { it == Category.TRANSPORT || it == Category.CAR_INSURANCE },
        "hobby" to sum { it.section == Section.LIFESTYLE },
        // nájom a energie sú od 1.3 v sekcii Bývanie spolu s úvermi, do úverov nepatria
        "loans" to sum { it.section == Section.LOANS && it != Category.HOUSING },
        "clothes" to sum { it == Category.CLOTHES || it == Category.DRUGSTORE },
        "insurance" to sum { it == Category.LIFE_INSURANCE || it == Category.INSURANCE },
        "kids" to sum { it == Category.KIDS },
    )
}

/** Výdavky pre kalkulačku zdravia: všetko okrem sporenia, investícií a podnikania (tie nie sú spotreba). */
val healthExpenseKeys = listOf("housing", "food", "transport", "hobby", "loans", "clothes", "insurance", "kids")

/** Úroveň finančného zdravia z polí healthInputs. */
fun healthLevel(v: Map<String, Double>): Int {
    val income = (v["active"] ?: 0.0) + (v["passive"] ?: 0.0) + (v["benefits"] ?: 0.0)
    val expenses = healthExpenseKeys.sumOf { v[it] ?: 0.0 }
    return Calc.healthLevel(income, expenses, v["savings"] ?: 0.0, v["investments"] ?: 0.0, v["passive"] ?: 0.0)
}

/** Text na vyhľadávanie bez diakritiky a veľkých písmen („Kávičky“ nájde „kavicky“). */
fun searchKey(text: String): String =
    Normalizer.normalize(text, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").lowercase(SK)

/** Cieľ skupiny podľa pravidla 10/20/30/40 z mesačného príjmu. */
fun Group.target(incomeCents: Long) = incomeCents * share / 100

fun formatEur(cents: Long): String = formatEur(cents / 100.0, decimals = 2)

fun formatEur(value: Double, decimals: Int = 0): String =
    NumberFormat.getCurrencyInstance(SK).apply {
        currency = Currency.getInstance("EUR")
        minimumFractionDigits = decimals
        maximumFractionDigits = decimals
    }.format(value)

/** „1 234,56“, „12.5“ → centy; null pri prázdnom, zápornom alebo neplatnom vstupe. */
fun parseCents(text: String): Long? = try {
    text.filterNot { it.isWhitespace() }.replace(',', '.').toBigDecimalOrNull()
        ?.takeIf { it.signum() >= 0 }
        ?.movePointRight(2)?.setScale(0, RoundingMode.HALF_UP)?.longValueExact()
} catch (_: ArithmeticException) {
    null
}

/** Hodnota z poľa kalkulačky; prázdne alebo neplatné = 0. */
fun parseNumber(text: String): Double = text.filterNot { it.isWhitespace() }.replace(',', '.').toDoubleOrNull() ?: 0.0

/** Text do poľa: 1250 → „12,5“, 1200 → „12“. */
fun centsToInput(cents: Long): String =
    BigDecimal(cents).movePointLeft(2).stripTrailingZeros().toPlainString().replace('.', ',')

fun numberToInput(value: Double): String = centsToInput(Math.round(value * 100))

class CsvLabels(val category: (Category) -> String, val section: (Section) -> String, val income: String, val expense: String)

private val csvDate = DateTimeFormatter.ofPattern("d.M.yyyy")

/** CSV pre slovenský Excel: bodkočiarka, desatinná čiarka, UTF-8 s BOM; výdavky záporné. */
fun toCsv(txns: List<Txn>, labels: CsvLabels): String = buildString {
    append(0xFEFF.toChar()).append("Dátum;Typ;Skupina;Kategória;Suma EUR;Poznámka\r\n")
    for (t in txns) {
        val signed = if (t.category.isIncome) t.amountCents else -t.amountCents
        listOf(
            LocalDate.ofEpochDay(t.day).format(csvDate),
            if (t.category.isIncome) labels.income else labels.expense,
            labels.section(t.category.section),
            labels.category(t.category),
            BigDecimal(signed).movePointLeft(2).toPlainString().replace('.', ','),
            t.note,
        ).joinTo(this, ";") { field ->
            if (field.any { it == ';' || it == '"' || it == '\n' || it == '\r' }) "\"" + field.replace("\"", "\"\"") + "\"" else field
        }
        append("\r\n")
    }
}
