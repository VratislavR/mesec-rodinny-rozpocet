@file:OptIn(ExperimentalMaterial3Api::class)

package sk.rezo.mesec.ui

import android.content.ActivityNotFoundException
import android.content.pm.PackageManager
import androidx.compose.material.icons.filled.Email
import androidx.compose.material3.OutlinedButton
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.runtime.remember
import androidx.compose.ui.semantics.contentDescription
import sk.rezo.mesec.data.Category
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import sk.rezo.mesec.R
import sk.rezo.mesec.data.SK
import sk.rezo.mesec.ui.theme.MesecTheme
import sk.rezo.mesec.ui.theme.Spacing
import java.time.YearMonth
import java.time.format.DateTimeFormatter

const val CONSULT_URL = "https://www.anitaklimkova.sk/kontakt/"

/** Zásady ochrany súkromia na GitHub Pages (docs/privacy/index.html), rovnaký odkaz je v Google Play. */
const val PRIVACY_URL = "https://vratislavr.github.io/mesec-rodinny-rozpocet/privacy/"

/** Zelená horná lišta ako hlavička webu; stavový riadok je preto vždy nad zelenou. */
@Composable
fun MesecTopBar(title: String, onBack: (() -> Unit)? = null, actions: @Composable RowScope.() -> Unit = {}) {
    val brand = MesecTheme.brand
    TopAppBar(
        title = { Text(title) },
        navigationIcon = {
            if (onBack != null) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                }
            }
        },
        actions = actions,
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = brand.headerTop,
            titleContentColor = brand.onHeader,
            navigationIconContentColor = brand.onHeader,
            actionIconContentColor = brand.onHeader,
        ),
    )
}

/** Zelený prechod pod lištou alebo pod stavovým riadkom; obsah v bielej. */
@Composable
fun BrandHeader(modifier: Modifier = Modifier, underStatusBar: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    val brand = MesecTheme.brand
    Column(
        modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(brand.headerTop, brand.headerBottom)))
            .then(if (underStatusBar) Modifier.statusBarsPadding() else Modifier)
            .padding(horizontal = Spacing.l, vertical = Spacing.l),
        verticalArrangement = Arrangement.spacedBy(Spacing.m),
    ) {
        CompositionLocalProvider(LocalContentColor provides brand.onHeader) { content() }
    }
}

/** „Tekuté sklo“ nad zelenou hlavičkou: priesvitná výplň s jemným leskom a svetlým okrajom. */
@Composable
fun GlassCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val brand = MesecTheme.brand
    val shape = MaterialTheme.shapes.large
    Column(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Brush.linearGradient(listOf(brand.glassSheen, brand.glassFill, brand.glassFill)))
            .border(1.dp, brand.glassStroke, shape)
            .padding(Spacing.l),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        content = content,
    )
}

/** Malý údaj v hlavičke: popis nad hodnotou. */
@Composable
fun HeaderStat(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = MesecTheme.brand.onHeaderMuted)
        Text(value, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
fun NumberField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    suffix: String = "€",
    isError: Boolean = false,
    supportingText: String? = null,
    imeAction: ImeAction = ImeAction.Next,
    allowNegative: Boolean = false,
) {
    OutlinedTextField(
        value = value,
        onValueChange = { text ->
            onValueChange(text.filterIndexed { i, c -> c.isDigit() || c == ',' || c == '.' || c == ' ' || (allowNegative && c == '-' && i == 0) })
        },
        modifier = modifier.fillMaxWidth(),
        label = { Text(label) },
        suffix = { Text(suffix) },
        singleLine = true,
        isError = isError,
        supportingText = supportingText?.let { { Text(it) } },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = imeAction),
    )
}

@Composable
fun <T> Segmented(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit, modifier: Modifier = Modifier) {
    SingleChoiceSegmentedButtonRow(modifier.fillMaxWidth()) {
        options.forEachIndexed { i, (value, label) ->
            SegmentedButton(
                selected = value == selected,
                onClick = { onSelect(value) },
                shape = SegmentedButtonDefaults.itemShape(i, options.size),
            ) { Text(label) }
        }
    }
}

/** Posuvník s popisom a aktuálnou hodnotou; TalkBack číta hodnotu ako text. */
@Composable
fun LabeledSlider(label: String, valueText: String, value: Float, onValueChange: (Float) -> Unit, range: ClosedFloatingPointRange<Float>, steps: Int) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            Text(valueText, style = MaterialTheme.typography.titleMedium)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            steps = steps,
            // Kroky áno, ale bez bodiek na dráhe (pri desiatkach krokov rušia).
            colors = SliderDefaults.colors(activeTickColor = Color.Transparent, inactiveTickColor = Color.Transparent),
            modifier = Modifier.semantics { stateDescription = valueText },
        )
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier.padding(top = Spacing.s), style = MaterialTheme.typography.titleMedium)
}

/** Medzikruhový graf; čísla nesie legenda, preto je graf pre TalkBack skrytý. */
@Composable
fun Donut(values: List<Double>, modifier: Modifier = Modifier, colors: List<Color> = MesecTheme.brand.chart) {
    val track = MaterialTheme.colorScheme.surfaceVariant
    Canvas(modifier.size(132.dp).clearAndSetSemantics {}) {
        val stroke = size.minDimension * 0.2f
        val topLeft = Offset(stroke / 2, stroke / 2)
        val arc = Size(size.width - stroke, size.height - stroke)
        val total = values.sum()
        if (total <= 0) {
            drawArc(track, 0f, 360f, false, topLeft, arc, style = Stroke(stroke))
        } else {
            var start = -90f
            values.forEachIndexed { i, v ->
                val sweep = (v / total * 360).toFloat()
                if (sweep > 0f) drawArc(colors[i % colors.size], start, (sweep - 1.5f).coerceAtLeast(0.5f), false, topLeft, arc, style = Stroke(stroke))
                start += sweep
            }
        }
    }
}

@Composable
fun LegendRow(color: Color, label: String, value: String, share: String? = null) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.s),
    ) {
        Box(Modifier.size(12.dp).clip(CircleShape).background(color))
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        if (share != null) Text(share, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
    }
}

/** Rozpad nákladov: graf a legenda s podielmi. */
@Composable
fun BreakdownCard(title: String, parts: List<Pair<String, Double>>, modifier: Modifier = Modifier, footer: @Composable ColumnScope.() -> Unit = {}) {
    val total = parts.sumOf { it.second }
    Card(modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest)) {
        Column(Modifier.padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Donut(parts.map { it.second }, Modifier.align(Alignment.CenterHorizontally).padding(vertical = Spacing.s))
            parts.forEachIndexed { i, (label, value) ->
                LegendRow(MesecTheme.brand.chart[i % MesecTheme.brand.chart.size], label, eur(value), percent(if (total > 0) value / total * 100 else 0.0))
            }
            footer()
        }
    }
}

@Composable
fun ConsultCard(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    Card(
        modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        ),
    ) {
        Column(Modifier.padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            Text(stringResource(R.string.consult_title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.consult_body), style = MaterialTheme.typography.bodyMedium)
            Button(onClick = { context.openUrl(CONSULT_URL) }) { Text(stringResource(R.string.consult_action)) }
        }
    }
}

/** Kontakt z webu anitaklimkova.sk (mailto odkaz na stránke). */
const val FEEDBACK_EMAIL = "info@anitaklimkova.sk"

/** „Napíšte nám“: otvorí poštovú appku s adresou a predmetom vrátane verzie appky. */
@Composable
fun FeedbackCard(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    InfoCard(stringResource(R.string.feedback_title), modifier) {
        Text(stringResource(R.string.feedback_body), style = MaterialTheme.typography.bodyMedium)
        OutlinedButton(onClick = { context.writeToUs() }) {
            Icon(Icons.Filled.Email, contentDescription = null)
            Text(stringResource(R.string.feedback_action), Modifier.padding(start = Spacing.s))
        }
    }
}

private fun Context.writeToUs() {
    val version = try {
        packageManager.getPackageInfo(packageName, 0).versionName.orEmpty()
    } catch (_: PackageManager.NameNotFoundException) {
        ""
    }
    val intent = Intent(Intent.ACTION_SENDTO, "mailto:".toUri())
        .putExtra(Intent.EXTRA_EMAIL, arrayOf(FEEDBACK_EMAIL))
        .putExtra(Intent.EXTRA_SUBJECT, getString(R.string.feedback_subject, version))
    try {
        startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        // bez poštovej appky aspoň web s kontaktom
        openUrl(CONSULT_URL)
    }
}

/** Mesiace ako pilulky (vzor Tatra banky): posledný rok, vybraný mesiac zlatou. */
@Composable
fun MonthChips(month: YearMonth, onSelect: (YearMonth) -> Unit, modifier: Modifier = Modifier) {
    val brand = MesecTheme.brand
    val now = YearMonth.now()
    val months = remember(now, month) {
        generateSequence(minOf(now.minusMonths(11), month)) { it.plusMonths(1) }.takeWhile { it <= now }.toList()
    }
    val state = rememberLazyListState(initialFirstVisibleItemIndex = (months.indexOf(month) - 2).coerceAtLeast(0))
    LazyRow(modifier.fillMaxWidth(), state = state, horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
        items(months, key = { it.toString() }) { m ->
            val selected = m == month
            FilterChip(
                selected = selected,
                onClick = { onSelect(m) },
                label = { Text(shortMonth(m)) },
                shape = CircleShape,
                colors = FilterChipDefaults.filterChipColors(
                    labelColor = brand.onHeader,
                    selectedContainerColor = brand.accent,
                    selectedLabelColor = brand.headerTop,
                ),
                border = FilterChipDefaults.filterChipBorder(enabled = true, selected = selected, borderColor = brand.glassStroke),
                modifier = Modifier.semantics { contentDescription = monthLabel(m) },
            )
        }
    }
}

/** Farebný krúžok s iniciálou kategórie; je dekoratívny, názov nesie text vedľa. */
@Composable
fun CategoryAvatar(category: Category) = LetterAvatar(stringResource(category.label).take(1), categoryColor(category))

@Composable
fun LetterAvatar(letter: String, color: Color) {
    Box(
        Modifier.size(40.dp).clip(CircleShape).background(color.copy(alpha = 0.18f)).clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        Text(letter, color = color, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
fun categoryColor(category: Category): Color = MesecTheme.brand.chart.let { it[category.ordinal % it.size] }

private val monthFormat = DateTimeFormatter.ofPattern("LLLL yyyy", SK)
private val shortMonthFormat = DateTimeFormatter.ofPattern("LLL yyyy", SK)

fun monthLabel(month: YearMonth): String = month.format(monthFormat).replaceFirstChar { it.titlecase(SK) }

fun shortMonth(month: YearMonth): String = month.format(shortMonthFormat).replaceFirstChar { it.titlecase(SK) }

fun eur(value: Double): String = sk.rezo.mesec.data.formatEur(value)

fun percent(value: Double): String = String.format(SK, "%.0f %%", value)

fun Context.openUrl(url: String) {
    try {
        startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(this, R.string.error_no_browser, Toast.LENGTH_LONG).show()
    }
}
