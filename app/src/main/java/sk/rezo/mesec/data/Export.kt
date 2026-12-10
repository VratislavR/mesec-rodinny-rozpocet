package sk.rezo.mesec.data

import android.content.ContentResolver
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.io.OutputStream
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

/** Zapíše súbor vybraný cez systémové „Uložiť ako“; false pri chybe, aby UI mohlo ohlásiť zlyhanie. */
suspend fun writeTo(resolver: ContentResolver, uri: Uri, block: (OutputStream) -> Unit): Boolean =
    withContext(Dispatchers.IO) {
        try {
            resolver.openOutputStream(uri)?.use(block) != null
        } catch (_: IOException) {
            false
        }
    }

/** Prečíta súbor vybraný cez systémové „Otvoriť“; null pri chybe alebo podozrivo veľkom súbore. */
suspend fun readFrom(resolver: ContentResolver, uri: Uri, maxBytes: Int = 20_000_000): String? =
    withContext(Dispatchers.IO) {
        try {
            resolver.openInputStream(uri)?.use { input ->
                val out = java.io.ByteArrayOutputStream()
                val buffer = ByteArray(64 * 1024)
                while (out.size() <= maxBytes) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    out.write(buffer, 0, n)
                }
                if (out.size() > maxBytes) null else out.toString(Charsets.UTF_8.name())
            }
        } catch (_: IOException) {
            null
        } catch (_: SecurityException) {
            null
        }
    }

/** Úplná záloha všetkých údajov v čitateľnom JSON; parseBackup ju vie obnoviť. */
fun toJson(txns: List<Txn>, plan: PlanState, recurring: List<Recurring>, goals: List<Goal> = emptyList(), funds: List<Fund> = emptyList()): String = JSONObject()
    .put("format", "mesec-export")
    .put("version", 3)
    .put(
        "funds",
        JSONArray().apply {
            funds.forEach { f ->
                put(
                    JSONObject().put("id", f.id).put("name", f.name).put("kind", f.kind.name).put("valueCents", f.valueCents)
                        .put("returnPct", f.returnPct).put("extraMonthlyCents", f.extraMonthlyCents)
                        .put("updated", LocalDate.ofEpochDay(f.updated).toString()),
                )
            }
        },
    )
    .put(
        "plan",
        JSONObject().put("incomeCents", plan.incomeCents).put("reserveCents", plan.reserveCents)
            .put("limits", JSONObject().apply { plan.limits.forEach { (c, cents) -> put(c.name, cents) } }),
    )
    .put(
        "goals",
        JSONArray().apply {
            goals.forEach { g ->
                put(
                    JSONObject().put("id", g.id).put("name", g.name).put("targetCents", g.targetCents).put("savedCents", g.savedCents)
                        .put("deadline", g.deadline?.let { LocalDate.ofEpochDay(it).toString() } ?: JSONObject.NULL),
                )
            }
        },
    )
    .put(
        "recurring",
        JSONArray().apply {
            recurring.forEach { r ->
                put(
                    JSONObject()
                        .put("id", r.id)
                        .put("category", r.category.name)
                        .put("amountCents", r.amountCents)
                        .put("dayOfMonth", r.dayOfMonth)
                        .put("nextMonth", monthOf(r.nextMonth).toString())
                        .put("note", r.note)
                        .put("account", r.account.name)
                        .put("fundId", r.fundId ?: JSONObject.NULL),
                )
            }
        },
    )
    .put(
        "transactions",
        JSONArray().apply {
            txns.forEach { t ->
                put(
                    JSONObject()
                        .put("id", t.id)
                        .put("date", LocalDate.ofEpochDay(t.day).toString())
                        .put("type", if (t.category.isIncome) "income" else "expense")
                        .put("category", t.category.name)
                        .put("section", t.category.section.name)
                        .put("group", t.category.group?.name ?: JSONObject.NULL)
                        .put("amountCents", t.amountCents)
                        .put("note", t.note)
                        .put("recurringId", t.recurringId ?: JSONObject.NULL)
                        .put("account", t.account.name),
                )
            }
        },
    )
    .toString(2)

/** Obsah zálohy pripravený na obnovu. */
class Backup(val txns: List<Txn>, val recurring: List<Recurring>, val goals: List<Goal>, val plan: PlanState, val funds: List<Fund> = emptyList())

/** Kategórie zrušené vo v1.1 (rovnako ako MIGRATION_1_2). */
private val renamed = mapOf("GOALS" to "SAVING", "RESERVE" to "SAVING")

// IllegalArgumentException pri neznámej kategórii → celá obnova zlyhá a nič sa nezmení
private fun category(name: String) = Category.valueOf(renamed[name] ?: name)

// Hotovosť sa zrušila v 1.3 (rovnako ako MIGRATION_3_4)
private fun account(o: JSONObject) = Account.valueOf(o.optString("account", Account.CARD.name).let { if (it == "CASH") "CARD" else it })

private fun JSONObject.cents(key: String) = getLong(key).also { require(it >= 0) { "záporná suma" } }

private fun JSONArray?.objects() = this?.let { a -> (0 until a.length()).map { a.getJSONObject(it) } }.orEmpty()

/**
 * Prečíta zálohu z toJson (verzia 1 aj 2). Súbor prichádza zvonka, preto sa overuje všetko
 * a pri akejkoľvek chybe vyhodí výnimku skôr, než sa čokoľvek zmení.
 */
fun parseBackup(text: String): Backup {
    val root = JSONObject(text)
    require(root.optString("format") == "mesec-export") { "nie je to záloha Mešca" }
    require(root.optInt("version") in 1..3) { "neznáma verzia zálohy" }
    val funds = root.optJSONArray("funds").objects().map { o ->
        Fund(
            id = o.getLong("id"),
            name = o.getString("name"),
            kind = FundKind.valueOf(o.getString("kind")),
            valueCents = o.cents("valueCents"),
            returnPct = o.getDouble("returnPct").also { require(it.isFinite()) { "neplatné zhodnotenie" } },
            extraMonthlyCents = o.cents("extraMonthlyCents"),
            updated = LocalDate.parse(o.getString("updated")).toEpochDay(),
        )
    }
    val fundIds = funds.map { it.id }.toSet()
    val plan = root.getJSONObject("plan")
    val limits = plan.optJSONObject("limits")?.let { l -> l.keys().asSequence().associate { category(it) to l.cents(it) } }.orEmpty()
    val txns = root.optJSONArray("transactions").objects().map { o ->
        Txn(
            id = o.getLong("id"),
            amountCents = o.cents("amountCents"),
            category = category(o.getString("category")),
            day = LocalDate.parse(o.getString("date")).toEpochDay(),
            note = o.optString("note"),
            recurringId = if (o.isNull("recurringId")) null else o.getLong("recurringId"),
            account = account(o),
        )
    }
    val recurring = root.optJSONArray("recurring").objects().map { o ->
        Recurring(
            id = o.getLong("id"),
            amountCents = o.cents("amountCents"),
            category = category(o.getString("category")),
            dayOfMonth = o.getInt("dayOfMonth").also { require(it in 1..31) { "deň mimo mesiaca" } },
            note = o.optString("note"),
            nextMonth = YearMonth.parse(o.getString("nextMonth")).index(),
            account = account(o),
            // odkaz na neexistujúci účet sa zahodí, platba zostane
            fundId = if (o.isNull("fundId")) null else o.getLong("fundId").takeIf { it in fundIds },
        )
    }
    val goals = root.optJSONArray("goals").objects().map { o ->
        Goal(
            id = o.getLong("id"),
            name = o.getString("name"),
            targetCents = o.cents("targetCents"),
            savedCents = o.cents("savedCents"),
            deadline = if (o.isNull("deadline")) null else LocalDate.parse(o.getString("deadline")).toEpochDay(),
        )
    }
    return Backup(txns, recurring, goals, PlanState(incomeCents = plan.cents("incomeCents"), reserveCents = plan.cents("reserveCents"), limits = limits), funds)
}

class ReportLabels(
    val title: String,
    val month: String,
    val income: String,
    val expenses: String,
    val balance: String,
    val planTitle: String,
    val categoriesTitle: String,
    val transactionsTitle: String,
    val noData: String,
    val footer: String,
    val group: (Group) -> String,
    val category: (Category) -> String,
)

// Farby značky pre PDF (zrkadlo ui/theme/Color.kt; PDF sa kreslí mimo Compose)
private const val FOREST = 0xFF013220.toInt()
private const val GOLD = 0xFFC99D49.toInt()
private const val INK = 0xFF111827.toInt()
private const val MUTED = 0xFF5B6660.toInt()
private const val TRACK = 0xFFE4EBE7.toInt()
private const val INCOME = 0xFF026440.toInt()
private const val EXPENSE = 0xFFB3261E.toInt()
private const val WHITE = 0xFFFFFFFF.toInt()

/** Mesačný PDF report (A4): súhrn, plán 10/20/30/40, kategórie a zoznam pohybov. */
fun writePdfReport(out: OutputStream, txns: List<Txn>, plan: PlanState, l: ReportLabels) {
    val pageW = 595
    val pageH = 842
    val m = 48f
    val right = pageW - m
    fun paint(size: Float, color: Int, bold: Boolean = false, serif: Boolean = false, align: Paint.Align = Paint.Align.LEFT) =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size
            this.color = color
            textAlign = align
            typeface = Typeface.create(if (serif) Typeface.SERIF else Typeface.SANS_SERIF, if (bold) Typeface.BOLD else Typeface.NORMAL)
        }
    val h1 = paint(24f, WHITE, bold = true, serif = true)
    val sub = paint(12f, WHITE)
    val h2 = paint(14f, FOREST, bold = true, serif = true)
    val text = paint(10.5f, INK)
    val textR = paint(10.5f, INK, align = Paint.Align.RIGHT)
    val muted = paint(9f, MUTED)
    val mutedR = paint(9f, MUTED, align = Paint.Align.RIGHT)
    val fill = Paint(Paint.ANTI_ALIAS_FLAG)

    val doc = PdfDocument()
    var pageNo = 0
    var page: PdfDocument.Page? = null
    var y = 0f
    fun canvas() = page!!.canvas
    fun newPage() {
        page?.let(doc::finishPage)
        pageNo++
        page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNo).create())
        canvas().drawText("${l.footer}  $pageNo", m, pageH - 24f, muted)
        y = m
    }
    fun ensure(space: Float) {
        if (y + space > pageH - m) newPage()
    }
    fun fit(s: String, p: Paint, width: Float) = s.take(p.breakText(s, true, width, null))

    newPage()
    fill.color = FOREST
    canvas().drawRect(0f, 0f, pageW.toFloat(), 104f, fill)
    fill.color = GOLD
    canvas().drawRect(0f, 104f, pageW.toFloat(), 108f, fill)
    canvas().drawText(l.title, m, 52f, h1)
    canvas().drawText(l.month, m, 78f, sub)
    y = 148f

    val s = summarize(txns)
    val col = (right - m) / 3
    listOf(Triple(l.income, s.income, INCOME), Triple(l.expenses, -s.expenses, EXPENSE), Triple(l.balance, s.balance, if (s.balance >= 0) INCOME else EXPENSE))
        .forEachIndexed { i, (label, cents, color) ->
            val x = m + i * col
            canvas().drawText(label, x, y, muted)
            canvas().drawText(formatEur(cents), x, y + 22f, paint(17f, color, bold = true))
        }
    y += 56f

    val base = if (s.income > 0) s.income else plan.incomeCents
    canvas().drawText(l.planTitle, m, y, h2)
    y += 20f
    for (g in Group.entries) {
        val spent = s.byGroup.getValue(g)
        val target = g.target(base)
        canvas().drawText(fit(l.group(g), text, 260f), m, y, text)
        canvas().drawText("${formatEur(spent)} / ${formatEur(target)}", right, y, textR)
        y += 6f
        fill.color = TRACK
        canvas().drawRoundRect(m, y, right, y + 6f, 3f, 3f, fill)
        val ratio = if (target > 0) (spent.toFloat() / target).coerceIn(0f, 1f) else 0f
        fill.color = if (g.isLimit && spent > target && target > 0) EXPENSE else INCOME
        canvas().drawRoundRect(m, y, m + (right - m) * ratio, y + 6f, 3f, 3f, fill)
        y += 22f
    }
    y += 10f

    val byCategory = categoryTotals(txns)
    ensure(60f)
    canvas().drawText(l.categoriesTitle, m, y, h2)
    y += 20f
    if (byCategory.isEmpty()) {
        canvas().drawText(l.noData, m, y, muted)
        y += 18f
    }
    for ((c, cents, count) in byCategory) {
        ensure(18f)
        canvas().drawText(fit(l.category(c), text, 300f), m, y, text)
        canvas().drawText("($count)", right - 110f, y, mutedR)
        canvas().drawText(formatEur(cents), right, y, textR)
        y += 18f
    }
    y += 10f

    val date = DateTimeFormatter.ofPattern("d. M.", SK)
    ensure(60f)
    canvas().drawText(l.transactionsTitle, m, y, h2)
    y += 20f
    if (txns.isEmpty()) canvas().drawText(l.noData, m, y, muted)
    for (t in txns.sortedWith(compareBy({ it.day }, { it.id }))) {
        ensure(18f)
        canvas().drawText(LocalDate.ofEpochDay(t.day).format(date), m, y, muted)
        val label = l.category(t.category) + if (t.note.isBlank()) "" else " – ${t.note}"
        canvas().drawText(fit(label, text, 330f), m + 48f, y, text)
        val signed = if (t.category.isIncome) t.amountCents else -t.amountCents
        canvas().drawText(formatEur(signed), right, y, paint(10.5f, if (signed >= 0) INCOME else EXPENSE, align = Paint.Align.RIGHT))
        y += 18f
    }

    page?.let(doc::finishPage)
    doc.writeTo(out)
    doc.close()
}
