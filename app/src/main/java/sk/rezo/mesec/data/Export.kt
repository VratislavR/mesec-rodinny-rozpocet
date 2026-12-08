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

/** Úplná záloha všetkých údajov v čitateľnom JSON. */
fun toJson(txns: List<Txn>, plan: PlanState, recurring: List<Recurring>): String = JSONObject()
    .put("format", "mesec-export")
    .put("version", 1)
    .put("plan", JSONObject().put("incomeCents", plan.incomeCents).put("reserveCents", plan.reserveCents))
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
                        .put("note", r.note),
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
                        .put("recurringId", t.recurringId ?: JSONObject.NULL),
                )
            }
        },
    )
    .toString(2)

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
