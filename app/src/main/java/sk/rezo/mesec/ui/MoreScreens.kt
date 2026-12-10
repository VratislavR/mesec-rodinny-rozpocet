@file:OptIn(ExperimentalMaterial3Api::class)

package sk.rezo.mesec.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import sk.rezo.mesec.R
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.ui.semantics.Role
import sk.rezo.mesec.data.Fund
import sk.rezo.mesec.data.FundKind
import sk.rezo.mesec.data.Goal
import sk.rezo.mesec.data.Recurring
import sk.rezo.mesec.data.numberToInput
import sk.rezo.mesec.data.parseNumber
import sk.rezo.mesec.data.valueInYear
import sk.rezo.mesec.data.PeriodTotal
import sk.rezo.mesec.data.SK
import sk.rezo.mesec.data.Txn
import sk.rezo.mesec.data.centsToInput
import sk.rezo.mesec.data.formatEur
import sk.rezo.mesec.data.monthlyNeeded
import sk.rezo.mesec.data.monthlyTotals
import sk.rezo.mesec.data.parseCents
import sk.rezo.mesec.data.yearlyTotals
import sk.rezo.mesec.ui.theme.MesecTheme
import sk.rezo.mesec.ui.theme.Spacing
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

private const val DAY_MS = 86_400_000L
private val dateFormat = DateTimeFormatter.ofPattern("d. M. yyyy", SK)
private fun dateLabel(day: Long) = LocalDate.ofEpochDay(day).format(dateFormat)

// ---------- Ciele sporenia ----------

@Composable
fun GoalsScreen(vm: MainViewModel, onBack: () -> Unit) {
    val goals by vm.goals.collectAsStateWithLifecycle()
    GoalsContent(goals, onBack, vm::saveGoal, vm::deleteGoal, vm::deposit)
}

@Composable
fun GoalsContent(
    goals: List<Goal>, onBack: () -> Unit, onSave: (Goal) -> Unit, onDelete: (Goal) -> Unit, onDeposit: (Goal, Long) -> Unit,
    today: LocalDate = LocalDate.now(),
) {
    var editing by remember { mutableStateOf<Goal?>(null) }
    var depositing by remember { mutableStateOf<Goal?>(null) }
    Scaffold(
        topBar = { MesecTopBar(stringResource(R.string.goals_title), onBack = onBack) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { editing = Goal(name = "", targetCents = 0) },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.goal_add)) },
                containerColor = MesecTheme.brand.accent,
                contentColor = MesecTheme.brand.headerTop,
            )
        },
    ) { pad ->
        LazyColumn(
            Modifier.padding(pad).fillMaxSize(),
            contentPadding = PaddingValues(start = Spacing.l, end = Spacing.l, top = Spacing.l, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            if (goals.isEmpty()) item { EmptyState(stringResource(R.string.goals_title), stringResource(R.string.goals_empty)) }
            items(goals, key = { it.id }) { g ->
                InfoCard(g.name) {
                    GoalProgress(g, today)
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                        Button(onClick = { depositing = g }) { Text(stringResource(R.string.goal_deposit)) }
                        OutlinedButton(onClick = { editing = g }) { Text(stringResource(R.string.goal_edit)) }
                    }
                }
            }
        }
    }
    editing?.let { g -> GoalDialog(g, onDismiss = { editing = null }, onSave = { onSave(it); editing = null }, onDelete = { onDelete(g); editing = null }) }
    depositing?.let { g ->
        AmountDialog(
            title = stringResource(R.string.goal_deposit_title, g.name),
            hint = stringResource(R.string.goal_deposit_hint),
            onDismiss = { depositing = null },
            onConfirm = { onDeposit(g, it); depositing = null },
        )
    }
}

/** Pruh nasporenej sumy s textom „X z Y“ a potrebným mesačným vkladom. */
@Composable
fun GoalProgress(g: Goal, today: LocalDate) {
    val colors = MaterialTheme.colorScheme
    val done = g.savedCents >= g.targetCents && g.targetCents > 0
    LinearProgressIndicator(
        progress = { if (g.targetCents > 0) (g.savedCents.toFloat() / g.targetCents).coerceIn(0f, 1f) else 0f },
        modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.xs),
        color = MesecTheme.brand.accent,
        trackColor = colors.surfaceVariant,
    )
    val details = buildList {
        add(stringResource(R.string.of_target, formatEur(g.savedCents), formatEur(g.targetCents)))
        g.deadline?.let { add(stringResource(R.string.goal_deadline_value, dateLabel(it))) }
        if (!done) g.monthlyNeeded(today)?.let { add(stringResource(R.string.goal_monthly, formatEur(it))) }
    }.joinToString(", ")
    Text(if (done) stringResource(R.string.goal_done) else details, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
}

@Composable
private fun GoalDialog(goal: Goal, onDismiss: () -> Unit, onSave: (Goal) -> Unit, onDelete: () -> Unit) {
    var name by rememberSaveable { mutableStateOf(goal.name) }
    var target by rememberSaveable { mutableStateOf(if (goal.targetCents > 0) centsToInput(goal.targetCents) else "") }
    var saved by rememberSaveable { mutableStateOf(if (goal.savedCents > 0) centsToInput(goal.savedCents) else "") }
    var deadline by rememberSaveable { mutableStateOf(goal.deadline) }
    var errors by remember { mutableStateOf(false) }
    var picker by remember { mutableStateOf(false) }
    val targetCents = parseCents(target) ?: 0
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (goal.id == 0L) R.string.goal_new else R.string.goal_edit)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.goal_name)) },
                    singleLine = true,
                    isError = errors && name.isBlank(),
                    supportingText = if (errors && name.isBlank()) ({ Text(stringResource(R.string.goal_name_error)) }) else null,
                    modifier = Modifier.fillMaxWidth(),
                )
                NumberField(
                    target, { target = it }, stringResource(R.string.goal_target),
                    isError = errors && targetCents <= 0,
                    supportingText = if (errors && targetCents <= 0) stringResource(R.string.amount_error) else null,
                )
                NumberField(saved, { saved = it }, stringResource(R.string.goal_saved))
                Text(stringResource(R.string.goal_deadline), style = MaterialTheme.typography.labelLarge)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(onClick = { picker = true }) {
                        Icon(Icons.Filled.DateRange, contentDescription = null)
                        Text(deadline?.let(::dateLabel) ?: stringResource(R.string.goal_no_deadline), Modifier.padding(start = Spacing.s))
                    }
                    if (deadline != null) TextButton(onClick = { deadline = null }) { Text(stringResource(R.string.goal_no_deadline)) }
                }
                if (goal.id != 0L) {
                    TextButton(onClick = onDelete) {
                        Icon(Icons.Filled.Delete, contentDescription = null)
                        Text(stringResource(R.string.goal_delete), Modifier.padding(start = Spacing.s))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (name.isBlank() || targetCents <= 0) {
                    errors = true
                } else {
                    onSave(goal.copy(name = name.trim(), targetCents = targetCents, savedCents = parseCents(saved) ?: 0, deadline = deadline))
                }
            }) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
    if (picker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = (deadline ?: LocalDate.now().plusYears(1).toEpochDay()) * DAY_MS)
        DatePickerDialog(
            onDismissRequest = { picker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { deadline = Math.floorDiv(it, DAY_MS) }
                    picker = false
                }) { Text(stringResource(R.string.ok)) }
            },
            dismissButton = { TextButton(onClick = { picker = false }) { Text(stringResource(R.string.cancel)) } },
        ) { DatePicker(state) }
    }
}

/** Dialóg s jednou sumou (vklad na cieľ, limit). */
@Composable
fun AmountDialog(title: String, hint: String?, onDismiss: () -> Unit, onConfirm: (Long) -> Unit, label: String = stringResource(R.string.amount), extra: @Composable () -> Unit = {}) {
    var amount by rememberSaveable { mutableStateOf("") }
    var errors by remember { mutableStateOf(false) }
    val cents = parseCents(amount) ?: 0
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                extra()
                NumberField(
                    amount, { amount = it }, label,
                    isError = errors && cents <= 0,
                    supportingText = if (errors && cents <= 0) stringResource(R.string.amount_error) else hint,
                )
            }
        },
        confirmButton = { TextButton(onClick = { if (cents > 0) onConfirm(cents) else errors = true }) { Text(stringResource(R.string.save)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

// ---------- Sporenie a investície ----------

private fun pct(value: Double) = String.format(SK, "%.1f %%", value)

/** Mesačne do účtu: prepojené opakované platby a príspevok mimo nich (zo mzdy alebo od zamestnávateľa). */
fun monthlyInto(fund: Fund, recurring: List<Recurring>) = recurring.filter { it.fundId == fund.id }.sumOf { it.amountCents } + fund.extraMonthlyCents

@Composable
fun FundsScreen(vm: MainViewModel, onBack: () -> Unit) {
    val funds by vm.funds.collectAsStateWithLifecycle()
    val recurring by vm.recurring.collectAsStateWithLifecycle()
    FundsContent(funds, recurring, onBack, vm::saveFund, vm::deleteFund)
}

@Composable
fun FundsContent(
    funds: List<Fund>, recurring: List<Recurring>, onBack: () -> Unit,
    onSave: (Fund, List<Long>) -> Unit, onDelete: (Fund) -> Unit,
    today: LocalDate = LocalDate.now(),
) {
    var editing by remember { mutableStateOf<Fund?>(null) }
    Scaffold(
        topBar = { MesecTopBar(stringResource(R.string.funds_title), onBack = onBack) },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { editing = Fund(name = "", kind = FundKind.SAVINGS, valueCents = 0, updated = today.toEpochDay()) },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.fund_add)) },
                containerColor = MesecTheme.brand.accent,
                contentColor = MesecTheme.brand.headerTop,
            )
        },
    ) { pad ->
        LazyColumn(
            Modifier.padding(pad).fillMaxSize(),
            contentPadding = PaddingValues(start = Spacing.l, end = Spacing.l, top = Spacing.l, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            if (funds.isEmpty()) {
                item { EmptyState(stringResource(R.string.funds_title), stringResource(R.string.funds_empty)) }
            } else {
                item { InfoCard(stringResource(R.string.funds_title)) { FundsSummary(funds, recurring) } }
            }
            items(funds, key = { it.id }) { f ->
                InfoCard(f.name, action = { TextButton(onClick = { editing = f }) { Text(stringResource(R.string.fund_edit)) } }) {
                    FundDetails(f, recurring)
                }
            }
        }
    }
    editing?.let { f ->
        FundDialog(
            f, recurring, today,
            onDismiss = { editing = null },
            onSave = { fund, linked -> onSave(fund, linked); editing = null },
            onDelete = { onDelete(f); editing = null },
        )
    }
}

/** Súčet všetkých účtov a odhad o rok; na Prehľade aj na obrazovke účtov. */
@Composable
fun FundsSummary(funds: List<Fund>, recurring: List<Recurring>) {
    val total = funds.sumOf { it.valueCents }
    val inYear = funds.sumOf { it.valueInYear(monthlyInto(it, recurring)) }
    Text(stringResource(R.string.funds_total, formatEur(total)), style = MaterialTheme.typography.headlineSmall)
    Text(stringResource(R.string.fund_in_year, formatEur(inYear)), style = MaterialTheme.typography.bodyLarge)
    Text(stringResource(R.string.fund_estimate_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
fun FundDetails(f: Fund, recurring: List<Recurring>) {
    val monthly = monthlyInto(f, recurring)
    Text(stringResource(f.kind.label), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text(formatEur(f.valueCents), style = MaterialTheme.typography.titleLarge)
    val details = buildList {
        add(stringResource(R.string.fund_return_value, pct(f.returnPct)))
        if (monthly > 0) add(stringResource(R.string.fund_monthly, formatEur(monthly)))
        add(stringResource(R.string.fund_updated, dateLabel(f.updated)))
    }.joinToString(", ")
    Text(details, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text(stringResource(R.string.fund_in_year, formatEur(f.valueInYear(monthly))), style = MaterialTheme.typography.bodyMedium)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FundDialog(
    fund: Fund, recurring: List<Recurring>, today: LocalDate,
    onDismiss: () -> Unit, onSave: (Fund, List<Long>) -> Unit, onDelete: () -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(fund.name) }
    var kind by rememberSaveable { mutableStateOf(fund.kind) }
    var value by rememberSaveable { mutableStateOf(if (fund.valueCents > 0) centsToInput(fund.valueCents) else "") }
    var ret by rememberSaveable { mutableStateOf(if (fund.returnPct != 0.0) numberToInput(fund.returnPct) else "") }
    var extra by rememberSaveable { mutableStateOf(if (fund.extraMonthlyCents > 0) centsToInput(fund.extraMonthlyCents) else "") }
    var linked by remember { mutableStateOf(recurring.filter { it.fundId == fund.id && fund.id != 0L }.map { it.id }.toSet()) }
    var errors by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (fund.id == 0L) R.string.fund_new else R.string.fund_edit)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.fund_name)) },
                    singleLine = true,
                    isError = errors && name.isBlank(),
                    supportingText = if (errors && name.isBlank()) ({ Text(stringResource(R.string.fund_name_error)) }) else null,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(stringResource(R.string.fund_kind), style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                    FundKind.entries.forEach { k ->
                        FilterChip(selected = kind == k, onClick = { kind = k }, label = { Text(stringResource(k.label)) })
                    }
                }
                NumberField(value, { value = it }, stringResource(R.string.fund_value))
                NumberField(ret, { ret = it }, stringResource(R.string.fund_return), suffix = "%", allowNegative = true)
                kind.extraLabel?.let { NumberField(extra, { extra = it }, stringResource(it)) }
                Text(stringResource(R.string.fund_linked_title), style = MaterialTheme.typography.labelLarge)
                val payments = recurring.filter { !it.category.isIncome }
                if (payments.isEmpty()) Text(stringResource(R.string.fund_linked_empty), style = MaterialTheme.typography.bodySmall)
                payments.forEach { r ->
                    val checked = r.id in linked
                    Row(
                        Modifier.fillMaxWidth()
                            .toggleable(value = checked, role = Role.Checkbox, onValueChange = { linked = if (it) linked + r.id else linked - r.id })
                            .padding(vertical = Spacing.xs),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = checked, onCheckedChange = null)
                        Text(r.note.ifBlank { stringResource(r.category.label) }, Modifier.weight(1f).padding(horizontal = Spacing.s))
                        Text(formatEur(r.amountCents))
                    }
                }
                if (fund.id != 0L) {
                    TextButton(onClick = { confirmDelete = true }) {
                        Icon(Icons.Filled.Delete, contentDescription = null)
                        Text(stringResource(R.string.fund_delete), Modifier.padding(start = Spacing.s))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (name.isBlank()) {
                    errors = true
                } else {
                    val cents = parseCents(value) ?: 0
                    val saved = fund.copy(
                        name = name.trim(),
                        kind = kind,
                        valueCents = cents,
                        returnPct = parseNumber(ret),
                        extraMonthlyCents = if (kind.extraLabel != null) parseCents(extra) ?: 0 else 0,
                        // dátum hodnoty sa posunie len pri novej hodnote
                        updated = if (fund.id == 0L || cents != fund.valueCents) today.toEpochDay() else fund.updated,
                    )
                    onSave(saved, linked.toList())
                }
            }) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.fund_delete_title)) },
            text = { Text(stringResource(R.string.fund_delete_body)) },
            confirmButton = { TextButton(onClick = onDelete) { Text(stringResource(R.string.fund_delete)) } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

// ---------- Vývoj v čase ----------

@Composable
fun TrendsScreen(vm: MainViewModel, onBack: () -> Unit) {
    val all by vm.all.collectAsStateWithLifecycle()
    TrendsContent(all, YearMonth.now(), onBack)
}

@Composable
fun TrendsContent(all: List<Txn>, now: YearMonth, onBack: () -> Unit) {
    val months = remember(all, now) { monthlyTotals(all, now, 12) }
    val years = remember(all) { yearlyTotals(all) }
    val active = months.filter { it.second.income > 0 || it.second.expenses > 0 }
    Scaffold(topBar = { MesecTopBar(stringResource(R.string.trends_title), onBack = onBack) }) { pad ->
        LazyColumn(
            Modifier.padding(pad).fillMaxSize(),
            contentPadding = PaddingValues(Spacing.l),
            verticalArrangement = Arrangement.spacedBy(Spacing.l),
        ) {
            item {
                InfoCard(stringResource(R.string.trends_months)) {
                    if (active.isEmpty()) {
                        Text(stringResource(R.string.trends_empty), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        MonthBars(months)
                        Text(
                            stringResource(
                                R.string.trends_average,
                                formatEur(active.sumOf { it.second.expenses } / active.size),
                                formatEur(active.sumOf { it.second.income } / active.size),
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
            if (active.isNotEmpty()) {
                item {
                    InfoCard(stringResource(R.string.trends_years)) { years.forEach { PeriodRow(it.label, it) } }
                }
                item {
                    InfoCard(stringResource(R.string.trends_months)) {
                        months.reversed().filter { it.second.income > 0 || it.second.expenses > 0 }.forEach { (m, t) -> PeriodRow(monthLabel(m), t) }
                    }
                }
            }
        }
    }
}

@Composable
private fun PeriodRow(label: String, t: PeriodTotal) {
    ListItem(
        headlineContent = { Text(label) },
        supportingContent = { Text("${stringResource(R.string.income)} ${formatEur(t.income)}, ${stringResource(R.string.expenses).lowercase(SK)} ${formatEur(t.expenses)}") },
        trailingContent = {
            Text(signedEur(t.balance), style = MaterialTheme.typography.titleMedium, color = if (t.balance >= 0) MesecTheme.brand.income else MaterialTheme.colorScheme.error)
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    )
}

/** Stĺpce príjmov a výdavkov po mesiacoch; čísla nesie zoznam pod grafom, preto je graf pre TalkBack skrytý. */
@Composable
fun MonthBars(months: List<Pair<YearMonth, PeriodTotal>>) {
    val incomeColor = MesecTheme.brand.income
    val expenseColor = MesecTheme.brand.accent
    val max = months.maxOfOrNull { maxOf(it.second.income, it.second.expenses) }?.coerceAtLeast(1) ?: 1
    Column(Modifier.clearAndSetSemantics {}) {
        Canvas(Modifier.fillMaxWidth().height(140.dp)) {
            val slot = size.width / months.size
            val bar = slot * 0.3f
            val r = CornerRadius(bar / 3)
            months.forEachIndexed { i, (_, t) ->
                val x = i * slot + slot * 0.15f
                val hi = size.height * t.income / max
                val he = size.height * t.expenses / max
                drawRoundRect(incomeColor, Offset(x, size.height - hi), Size(bar, hi), r)
                drawRoundRect(expenseColor, Offset(x + bar + slot * 0.1f, size.height - he), Size(bar, he), r)
            }
        }
        Row(Modifier.fillMaxWidth()) {
            months.forEach { (m, _) ->
                Text(
                    shortMonth(m).take(3),
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.labelSmall,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
    LegendRow(incomeColor, stringResource(R.string.income), "")
    LegendRow(expenseColor, stringResource(R.string.expenses), "")
}

// ---------- Zámok ----------

/** Prekryv nad appkou, kým sa používateľ neoverí. */
@Composable
fun LockScreen(onUnlock: () -> Unit) {
    val brand = MesecTheme.brand
    Box(
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(brand.headerTop, brand.headerBottom))),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.padding(Spacing.xl),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            Icon(Icons.Filled.Lock, contentDescription = null, tint = brand.accent, modifier = Modifier.size(48.dp))
            Text(stringResource(R.string.lock_screen_title), style = MaterialTheme.typography.headlineSmall, color = brand.onHeader)
            Text(stringResource(R.string.lock_screen_body), style = MaterialTheme.typography.bodyLarge, color = brand.onHeaderMuted, textAlign = TextAlign.Center)
            Button(onClick = onUnlock) { Text(stringResource(R.string.lock_unlock)) }
        }
    }
}
