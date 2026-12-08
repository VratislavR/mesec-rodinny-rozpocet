package sk.rezo.mesec.data

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.time.LocalDate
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
