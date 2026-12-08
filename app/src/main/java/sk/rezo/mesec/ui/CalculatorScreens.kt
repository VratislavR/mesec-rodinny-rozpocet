package sk.rezo.mesec.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import sk.rezo.mesec.R
import sk.rezo.mesec.data.Calc
import sk.rezo.mesec.data.SK
import sk.rezo.mesec.data.formatEur
import sk.rezo.mesec.data.numberToInput
import sk.rezo.mesec.data.parseNumber
import sk.rezo.mesec.ui.theme.MesecTheme
import sk.rezo.mesec.ui.theme.Spacing
import kotlin.math.roundToInt

private enum class Kind(val route: String, @param:StringRes val title: Int, @param:StringRes val body: Int) {
    HOUSING("housing", R.string.calc_housing, R.string.calc_housing_body),
    CAR("car", R.string.calc_car, R.string.calc_car_body),
    HEALTH("health", R.string.calc_health, R.string.calc_health_body),
    FIRE("fire", R.string.calc_fire, R.string.calc_fire_body),
}

@Composable
fun CalculatorsScreen(onOpen: (String) -> Unit) {
    Scaffold(topBar = { MesecTopBar(stringResource(R.string.tab_calculators)) }, contentWindowInsets = WindowInsets(0)) { pad ->
        LazyColumn(
            Modifier.padding(pad).fillMaxSize(),
            contentPadding = PaddingValues(Spacing.l),
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            item { Text(stringResource(R.string.calc_intro), style = MaterialTheme.typography.bodyLarge) }
            items(Kind.entries, key = { it.route }) { k ->
                val title = stringResource(k.title)
                Card(
                    onClick = { onOpen(k.route) },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                ) {
                    ListItem(
                        headlineContent = { Text(title, style = MaterialTheme.typography.titleMedium) },
                        supportingContent = { Text(stringResource(k.body)) },
                        leadingContent = { LetterAvatar(title.take(1), MesecTheme.brand.chart[k.ordinal]) },
                        trailingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    )
                }
            }
            item { ConsultCard() }
        }
    }
}

@Composable
fun CalculatorScreen(kind: String, onBack: () -> Unit) {
    when (Kind.entries.firstOrNull { it.route == kind }) {
        Kind.HOUSING -> HousingCalculator(onBack)
        Kind.CAR -> CarCalculator(onBack)
        Kind.HEALTH -> HealthCalculator(onBack)
        Kind.FIRE -> FireCalculator(onBack)
        null -> LaunchedEffect(Unit) { onBack() }
    }
}

/** Spoločná kostra: zelená hlavička so skleneným výsledkom, polia, poznámka a konzultácia. */
@Composable
private fun CalcScaffold(
    @StringRes title: Int,
    onBack: () -> Unit,
    onReset: () -> Unit,
    summary: @Composable ColumnScope.() -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Scaffold(
        topBar = {
            MesecTopBar(stringResource(title), onBack = onBack, actions = {
                IconButton(onClick = onReset) { Icon(Icons.Filled.Refresh, contentDescription = stringResource(R.string.calc_reset)) }
            })
        },
    ) { pad ->
        Column(Modifier.padding(pad).consumeWindowInsets(pad).imePadding().fillMaxSize().verticalScroll(rememberScrollState())) {
            BrandHeader { GlassCard(content = summary) }
            Column(Modifier.padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.m)) {
                content()
                Text(stringResource(R.string.calc_disclaimer), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                ConsultCard()
            }
        }
    }
}

@Composable
private fun BigResult(label: String, value: String, secondary: String? = null) {
    Text(label, style = MaterialTheme.typography.labelLarge, color = MesecTheme.brand.onHeaderMuted)
    Text(value, style = MaterialTheme.typography.displaySmall)
    if (secondary != null) Text(secondary, style = MaterialTheme.typography.bodyMedium, color = MesecTheme.brand.onHeaderMuted)
}

private typealias Values = Map<String, String>

private fun defaults(vararg pairs: Pair<String, Double>): Values = pairs.associate { (k, v) -> k to numberToInput(v) }

private fun Values.num(key: String) = parseNumber(this[key].orEmpty())

@Composable
private fun Field(values: Values, onChange: (Values) -> Unit, key: String, @StringRes label: Int) =
    NumberField(values[key].orEmpty(), { onChange(values + (key to it)) }, stringResource(label))

// ---------- Bývanie ----------

private val housingDefaults = defaults(
    "rent" to 0.0, "installment" to 0.0, "tax" to 0.0, "fund" to 0.0, "association" to 0.0,
    "electricity" to 60.0, "gas" to 40.0, "heating" to 0.0, "water" to 15.0, "sewage" to 10.0,
    "insurance" to 120.0, "internet" to 25.0, "waste" to 60.0, "maintenance" to 0.0, "other" to 0.0,
)

@Composable
fun HousingCalculator(onBack: () -> Unit) {
    var values by rememberSaveable { mutableStateOf(housingDefaults) }
    var flat by rememberSaveable { mutableStateOf(true) }
    var owner by rememberSaveable { mutableStateOf(true) }
    var loan by rememberSaveable { mutableStateOf(false) }
    val parts = Calc.housing(flat, owner, loan) { values.num(it) }
    val total = parts.sum()
    val set = { v: Values -> values = v }
    CalcScaffold(
        R.string.calc_housing, onBack,
        onReset = { values = housingDefaults; flat = true; owner = true; loan = false },
        summary = { BigResult(stringResource(R.string.monthly_total), eur(total), stringResource(R.string.yearly_total, eur(total * 12))) },
    ) {
        SectionTitle(stringResource(R.string.housing_type))
        Segmented(listOf(true to stringResource(R.string.flat), false to stringResource(R.string.house)), flat, { flat = it })
        Segmented(listOf(true to stringResource(R.string.owner), false to stringResource(R.string.tenant)), owner, { owner = it })
        if (owner) Segmented(listOf(false to stringResource(R.string.no_loan), true to stringResource(R.string.with_loan)), loan, { loan = it })
        SectionTitle(stringResource(R.string.housing_payments))
        if (!owner) Field(values, set, "rent", R.string.f_rent)
        if (owner && loan) Field(values, set, "installment", R.string.f_installment)
        if (owner) Field(values, set, "tax", R.string.f_property_tax)
        if (owner && flat) Field(values, set, "fund", R.string.f_repair_fund)
        if (flat) Field(values, set, "association", R.string.f_association)
        SectionTitle(stringResource(R.string.energy))
        Field(values, set, "electricity", R.string.f_electricity)
        Field(values, set, "gas", R.string.f_gas)
        Field(values, set, "heating", R.string.f_heating)
        Field(values, set, "water", R.string.f_water)
        Field(values, set, "sewage", R.string.f_sewage)
        SectionTitle(stringResource(R.string.other_costs))
        Field(values, set, "insurance", R.string.f_home_insurance)
        Field(values, set, "internet", R.string.f_internet)
        Field(values, set, "waste", R.string.f_waste)
        Field(values, set, "maintenance", R.string.f_maintenance)
        Field(values, set, "other", R.string.f_other_monthly)
        BreakdownCard(stringResource(R.string.breakdown), stringArrayResource(R.array.housing_parts).zip(parts))
    }
}

// ---------- Auto ----------

private val carDefaults = defaults(
    "pzp" to 180.0, "casco" to 0.0, "tyreChange" to 60.0, "tyres" to 0.0, "fuel" to 120.0,
    "vignette" to 50.0, "service" to 200.0, "maintenance" to 80.0, "cleaning" to 10.0, "parking" to 0.0,
    "stk" to 50.0, "fluids" to 20.0, "other" to 0.0, "price" to 15000.0, "residual" to 2000.0, "installment" to 0.0,
)

@Composable
fun CarCalculator(onBack: () -> Unit) {
    var values by rememberSaveable { mutableStateOf(carDefaults) }
    var cash by rememberSaveable { mutableStateOf(true) }
    var years by rememberSaveable { mutableFloatStateOf(10f) }
    var km by rememberSaveable { mutableFloatStateOf(15000f) }
    val parts = Calc.car(cash, years.roundToInt()) { values.num(it) }
    val total = parts.sum()
    val perKm = Calc.costPerKm(total, km.roundToInt())
    val set = { v: Values -> values = v }
    CalcScaffold(
        R.string.calc_car, onBack,
        onReset = { values = carDefaults; cash = true; years = 10f; km = 15000f },
        summary = {
            BigResult(stringResource(R.string.monthly_total), eur(total), stringResource(R.string.yearly_total, eur(total * 12)))
            Text(stringResource(R.string.cost_per_km, String.format(SK, "%.3f", perKm)), style = MaterialTheme.typography.titleMedium)
        },
    ) {
        SectionTitle(stringResource(R.string.insurance))
        Field(values, set, "pzp", R.string.f_pzp)
        Field(values, set, "casco", R.string.f_casco)
        SectionTitle(stringResource(R.string.tyres))
        Field(values, set, "tyreChange", R.string.f_tyre_change)
        Field(values, set, "tyres", R.string.f_tyres)
        SectionTitle(stringResource(R.string.running_costs))
        Field(values, set, "fuel", R.string.f_fuel)
        Field(values, set, "vignette", R.string.f_vignette)
        Field(values, set, "service", R.string.f_service)
        Field(values, set, "maintenance", R.string.f_car_maintenance)
        Field(values, set, "cleaning", R.string.f_cleaning)
        Field(values, set, "parking", R.string.f_parking)
        Field(values, set, "stk", R.string.f_stk)
        Field(values, set, "fluids", R.string.f_fluids)
        Field(values, set, "other", R.string.f_other_monthly)
        SectionTitle(stringResource(R.string.car_purchase))
        Segmented(listOf(true to stringResource(R.string.cash), false to stringResource(R.string.loan)), cash, { cash = it })
        if (cash) {
            Field(values, set, "price", R.string.f_car_price)
            Field(values, set, "residual", R.string.f_residual)
            LabeledSlider(stringResource(R.string.f_ownership), pluralStringResource(R.plurals.years_value, years.roundToInt(), years.roundToInt()), years, { years = it }, 1f..20f, steps = 18)
        } else {
            Field(values, set, "installment", R.string.f_car_installment)
        }
        LabeledSlider(stringResource(R.string.f_km), stringResource(R.string.km_value, String.format(SK, "%,d", km.roundToInt())), km, { km = it }, 1000f..60000f, steps = 58)
        BreakdownCard(stringResource(R.string.breakdown), stringArrayResource(R.array.car_parts).zip(parts))
    }
}

// ---------- Finančné zdravie ----------

private val healthKeys = listOf("active", "passive", "benefits", "savings", "property", "investments", "housing", "food", "transport", "hobby", "loans", "clothes", "insurance", "kids")
private val healthDefaults: Values = healthKeys.associateWith { "" }
private val expenseKeys = listOf("housing", "food", "transport", "hobby", "loans", "clothes", "insurance", "kids")

@Composable
fun HealthCalculator(onBack: () -> Unit) {
    var values by rememberSaveable { mutableStateOf(healthDefaults) }
    val set = { v: Values -> values = v }
    val income = values.num("active") + values.num("passive") + values.num("benefits")
    val expenses = expenseKeys.sumOf { values.num(it) }
    val filled = income > 0 || expenses > 0
    val level = Calc.healthLevel(income, expenses, values.num("savings"), values.num("investments"), values.num("passive"))
    val titles = stringArrayResource(R.array.health_level_titles)
    CalcScaffold(
        R.string.calc_health, onBack,
        onReset = { values = healthDefaults },
        summary = {
            if (!filled) {
                Text(stringResource(R.string.health_empty), style = MaterialTheme.typography.titleMedium)
            } else {
                Text(stringResource(R.string.health_level, level), style = MaterialTheme.typography.labelLarge, color = MesecTheme.brand.onHeaderMuted)
                Text(titles[level - 1], style = MaterialTheme.typography.headlineSmall)
                LinearProgressIndicator(
                    progress = { level / 7f },
                    modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.s),
                    color = MesecTheme.brand.accent,
                    trackColor = MesecTheme.brand.glassStroke,
                )
                Text(stringResource(R.string.cashflow_value, signedEur(Math.round((income - expenses) * 100))), style = MaterialTheme.typography.bodyMedium)
            }
        },
    ) {
        SectionTitle(stringResource(R.string.health_income))
        Field(values, set, "active", R.string.f_active)
        Field(values, set, "passive", R.string.f_passive)
        Field(values, set, "benefits", R.string.f_benefits)
        SectionTitle(stringResource(R.string.health_assets))
        Field(values, set, "savings", R.string.f_savings)
        Field(values, set, "property", R.string.f_property)
        Field(values, set, "investments", R.string.f_investments)
        SectionTitle(stringResource(R.string.health_expenses))
        Field(values, set, "housing", R.string.f_h_housing)
        Field(values, set, "food", R.string.f_h_food)
        Field(values, set, "transport", R.string.f_h_transport)
        Field(values, set, "hobby", R.string.f_h_hobby)
        Field(values, set, "loans", R.string.f_h_loans)
        Field(values, set, "clothes", R.string.f_h_clothes)
        Field(values, set, "insurance", R.string.f_h_insurance)
        Field(values, set, "kids", R.string.f_h_kids)
        if (filled) {
            LevelCard(level)
            RatiosCard(
                Calc.healthRatios(
                    income, expenses, values.num("savings"), values.num("property"),
                    values.num("investments"), values.num("passive"), values.num("housing"), values.num("loans"),
                ),
            )
        }
    }
}

private val levelTips = listOf(
    R.array.health_tips_1, R.array.health_tips_2, R.array.health_tips_3, R.array.health_tips_4,
    R.array.health_tips_5, R.array.health_tips_6, R.array.health_tips_7,
)

@Composable
private fun LevelCard(level: Int) {
    val colors = MaterialTheme.colorScheme
    val (container, onContainer) = when {
        level <= 2 -> colors.errorContainer to colors.onErrorContainer
        level == 3 -> colors.secondaryContainer to colors.onSecondaryContainer
        else -> colors.primaryContainer to colors.onPrimaryContainer
    }
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = container, contentColor = onContainer)) {
        Column(Modifier.padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            Text(stringArrayResource(R.array.health_level_titles)[level - 1], style = MaterialTheme.typography.titleLarge)
            Text(stringArrayResource(R.array.health_level_texts)[level - 1], style = MaterialTheme.typography.bodyMedium)
            Text(stringResource(R.string.next_steps), style = MaterialTheme.typography.titleSmall)
            stringArrayResource(levelTips[level - 1]).forEach { tip ->
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                    Icon(Icons.Filled.Check, contentDescription = null, Modifier.padding(top = 2.dp))
                    Text(tip, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

@Composable
private fun RatiosCard(ratios: List<Calc.Ratio>) {
    val labels = stringArrayResource(R.array.health_ratio_labels)
    val goals = stringArrayResource(R.array.health_ratio_goals)
    InfoCard(stringResource(R.string.health_ratios)) {
        ratios.forEach { r ->
            val value = when (r.kind) {
                Calc.RatioKind.RESERVE -> stringResource(R.string.months_value, String.format(SK, "%.1f", r.value))
                Calc.RatioKind.WEALTH -> eur(r.value)
                else -> percent(r.value)
            }
            val (icon, tint, status) = when (r.status) {
                Calc.Status.OK -> Triple(Icons.Filled.Check, MaterialTheme.colorScheme.primary, stringResource(R.string.status_ok))
                Calc.Status.WARN -> Triple(Icons.Filled.Warning, MaterialTheme.colorScheme.secondary, stringResource(R.string.status_warn))
                Calc.Status.BAD -> Triple(Icons.Filled.Close, MaterialTheme.colorScheme.error, stringResource(R.string.status_bad))
            }
            ListItem(
                headlineContent = { Text(labels[r.kind.ordinal]) },
                supportingContent = { Text(stringResource(R.string.ratio_status, status, goals[r.kind.ordinal])) },
                leadingContent = { Icon(icon, contentDescription = null, tint = tint) },
                trailingContent = { Text(value, style = MaterialTheme.typography.titleMedium) },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
            )
        }
    }
}

// ---------- FIRE / dôchodková renta ----------

@Composable
fun FireCalculator(onBack: () -> Unit) {
    var rent by rememberSaveable { mutableFloatStateOf(800f) }
    var payout by rememberSaveable { mutableFloatStateOf(25f) }
    var ret by rememberSaveable { mutableFloatStateOf(8f) }
    var years by rememberSaveable { mutableFloatStateOf(15f) }
    val result = Calc.rent(rent.toDouble(), payout.roundToInt(), ret.toDouble(), years.roundToInt())
    val fire = Calc.fireNumber(rent.toDouble())
    val fireMonthly = Calc.monthlySaving(fire, ret.toDouble(), years.roundToInt())
    CalcScaffold(
        R.string.calc_fire, onBack,
        onReset = { rent = 800f; payout = 25f; ret = 8f; years = 15f },
        summary = {
            BigResult(stringResource(R.string.fire_monthly), formatEur(result.monthly, decimals = 2), stringResource(R.string.fire_needed, eur(result.needed)))
        },
    ) {
        LabeledSlider(stringResource(R.string.f_rent_monthly), eur(rent.toDouble()), rent, { rent = (it / 50).roundToInt() * 50f }, 100f..5000f, steps = 97)
        LabeledSlider(stringResource(R.string.f_payout_years), pluralStringResource(R.plurals.years_value, payout.roundToInt(), payout.roundToInt()), payout, { payout = it }, 5f..40f, steps = 34)
        LabeledSlider(stringResource(R.string.f_return), String.format(SK, "%.1f %%", ret), ret, { ret = (it * 2).roundToInt() / 2f }, 0f..15f, steps = 29)
        LabeledSlider(stringResource(R.string.f_years_to_save), pluralStringResource(R.plurals.years_value, years.roundToInt(), years.roundToInt()), years, { years = it }, 1f..45f, steps = 43)
        InfoCard(stringResource(R.string.fire_rule_title)) {
            Text(stringResource(R.string.fire_rule_body), style = MaterialTheme.typography.bodyMedium)
            LegendRow(MesecTheme.brand.accent, stringResource(R.string.fire_rule_capital), eur(fire))
            LegendRow(MesecTheme.brand.chart[0], stringResource(R.string.fire_rule_monthly), formatEur(fireMonthly, decimals = 2))
        }
    }
}
