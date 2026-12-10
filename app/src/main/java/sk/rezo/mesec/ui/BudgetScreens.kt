@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package sk.rezo.mesec.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.filled.Search
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.material.icons.filled.Lock
import androidx.compose.ui.draw.clip
import sk.rezo.mesec.data.Account
import sk.rezo.mesec.data.Fund
import sk.rezo.mesec.data.Goal
import sk.rezo.mesec.data.Recurring
import sk.rezo.mesec.data.LimitStatus
import sk.rezo.mesec.data.centsToInput
import sk.rezo.mesec.data.healthInputs
import sk.rezo.mesec.data.healthLevel
import sk.rezo.mesec.data.limitStatus
import sk.rezo.mesec.data.monthlyTotals
import sk.rezo.mesec.data.searchKey
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import sk.rezo.mesec.R
import sk.rezo.mesec.data.Category
import sk.rezo.mesec.data.CategoryTotal
import sk.rezo.mesec.data.Group
import sk.rezo.mesec.data.MonthSummary
import sk.rezo.mesec.data.PlanState
import sk.rezo.mesec.data.RESERVE_MONTHS
import sk.rezo.mesec.data.SK
import sk.rezo.mesec.data.Section
import sk.rezo.mesec.data.Txn
import sk.rezo.mesec.data.categoryTotals
import sk.rezo.mesec.data.formatEur
import sk.rezo.mesec.data.summarize
import sk.rezo.mesec.data.target
import sk.rezo.mesec.ui.theme.MesecTheme
import sk.rezo.mesec.ui.theme.Spacing
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

// ---------- Prehľad ----------

/** Kam vedú karty Prehľadu. */
class HomeActions(
    val onAdd: () -> Unit,
    val onOpen: (Long) -> Unit,
    val onPlan: () -> Unit,
    val onAll: () -> Unit,
    val onHealth: () -> Unit = {},
    val onTrends: () -> Unit = {},
    val onGoals: () -> Unit = {},
    val onFunds: () -> Unit = {},
)

@Composable
fun HomeScreen(vm: MainViewModel, actions: HomeActions) {
    val month by vm.month.collectAsStateWithLifecycle()
    val txns by vm.txns.collectAsStateWithLifecycle()
    val all by vm.all.collectAsStateWithLifecycle()
    val plan by vm.plan.collectAsStateWithLifecycle()
    val goals by vm.goals.collectAsStateWithLifecycle()
    val funds by vm.funds.collectAsStateWithLifecycle()
    val recurring by vm.recurring.collectAsStateWithLifecycle()
    HomeContent(month, txns, all, plan, goals, vm::selectMonth, actions, funds, recurring)
}

@Composable
fun HomeContent(
    month: YearMonth, txns: List<Txn>, all: List<Txn>, plan: PlanState, goals: List<Goal>,
    onMonth: (YearMonth) -> Unit, actions: HomeActions,
    funds: List<Fund> = emptyList(), recurring: List<Recurring> = emptyList(),
) {
    val onAdd = actions.onAdd
    val onOpen = actions.onOpen
    val onPlan = actions.onPlan
    val onAll = actions.onAll
    val summary = remember(txns) { summarize(txns) }
    val totals = remember(txns) { categoryTotals(txns) }
    val limits = remember(txns, plan.limits) { limitStatus(txns, plan.limits) }
    val trend = remember(all, month) { monthlyTotals(all, month, 6) }
    val side = Modifier.padding(horizontal = Spacing.l)
    Scaffold(contentWindowInsets = WindowInsets(0), floatingActionButton = { AddFab(onAdd) }) { pad ->
        LazyColumn(
            Modifier.fillMaxSize().padding(pad),
            contentPadding = PaddingValues(bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(Spacing.l),
        ) {
            item {
                BrandHeader(underStatusBar = true) {
                    Text(stringResource(R.string.home_tagline), style = MaterialTheme.typography.headlineSmall)
                    MonthChips(month, onMonth)
                    BalanceGlass(summary)
                }
            }
            item { PrivacyNote(side) }
            item { HealthCard(txns, plan, month, actions.onHealth, side, funds) }
            item { CategoriesCard(totals, summary.expenses, side) }
            if (limits.isNotEmpty()) item { LimitsCard(limits, side) }
            item { PlanCard(summary, plan, onPlan, side) }
            item {
                InfoCard(stringResource(R.string.trends_title), side, action = { TextButton(onClick = actions.onTrends) { Text(stringResource(R.string.trends_open)) } }) {
                    if (trend.all { it.second.income == 0L && it.second.expenses == 0L }) {
                        Text(stringResource(R.string.trends_empty), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        MonthBars(trend)
                    }
                }
            }
            item {
                InfoCard(stringResource(R.string.goals_title), side, action = { TextButton(onClick = actions.onGoals) { Text(stringResource(R.string.goals_open)) } }) {
                    if (goals.isEmpty()) {
                        Text(stringResource(R.string.goals_empty), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        goals.take(3).forEach { g ->
                            Text(g.name, style = MaterialTheme.typography.titleMedium)
                            GoalProgress(g, LocalDate.now())
                        }
                    }
                }
            }
            item {
                InfoCard(stringResource(R.string.funds_title), side, action = { TextButton(onClick = actions.onFunds) { Text(stringResource(R.string.funds_open)) } }) {
                    if (funds.isEmpty()) {
                        Text(stringResource(R.string.funds_empty), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        FundsSummary(funds, recurring)
                    }
                }
            }
            item { ReserveCard(summary, plan, side) }
            item {
                InfoCard(stringResource(R.string.recent_title), side, action = { TextButton(onClick = onAll) { Text(stringResource(R.string.show_all)) } }) {
                    if (txns.isEmpty()) {
                        Text(stringResource(R.string.txn_empty_body), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        txns.take(5).forEach { TxnRow(it, onOpen) }
                    }
                }
            }
            item { ConsultCard(side) }
            item { FeedbackCard(side) }
        }
    }
}

/** Upokojenie hneď na úvod: údaje neopúšťajú telefón. */
@Composable
private fun PrivacyNote(modifier: Modifier) {
    Row(
        modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(MaterialTheme.colorScheme.primaryContainer).padding(Spacing.m),
        horizontalArrangement = Arrangement.spacedBy(Spacing.m),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
        Text(stringResource(R.string.home_privacy), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
    }
}

/** Veľký „Rozdiel“ s výdavkami a príjmami vedľa seba, ako Spending report v Tatra banke. */
@Composable
private fun BalanceGlass(s: MonthSummary) {
    val brand = MesecTheme.brand
    GlassCard {
        Text(stringResource(R.string.balance), Modifier.fillMaxWidth(), color = brand.onHeaderMuted, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
        Text(signedEur(s.balance), Modifier.fillMaxWidth(), style = MaterialTheme.typography.displaySmall, textAlign = TextAlign.Center)
        Row(Modifier.fillMaxWidth().padding(top = Spacing.s), verticalAlignment = Alignment.CenterVertically) {
            AmountColumn(stringResource(R.string.expenses), formatEur(-s.expenses), brand.onHeaderNegative, Modifier.weight(1f))
            Box(Modifier.width(1.dp).height(40.dp).background(brand.glassStroke))
            AmountColumn(stringResource(R.string.income), formatEur(s.income), brand.onHeaderPositive, Modifier.weight(1f))
        }
    }
}

@Composable
private fun AmountColumn(label: String, value: String, color: Color, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = MesecTheme.brand.onHeaderMuted)
        Text(value, style = MaterialTheme.typography.titleLarge, color = color)
    }
}

@Composable
private fun CategoriesCard(totals: List<CategoryTotal>, expenses: Long, modifier: Modifier) {
    InfoCard(stringResource(R.string.expense_categories), modifier) {
        if (totals.isEmpty()) {
            Text(stringResource(R.string.categories_empty), color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.l)) {
                Donut(totals.map { it.cents.toDouble() }, colors = totals.map { categoryColor(it.category) })
                Column(Modifier.weight(1f)) {
                    totals.take(5).forEach { t ->
                        LegendRow(categoryColor(t.category), stringResource(t.category.label), percent(t.cents * 100.0 / expenses))
                    }
                }
            }
        }
    }
}

/** Stav finančného zdravia z pohybov mesiaca a plánu, rovnaké úrovne ako kalkulačka. */
@Composable
private fun HealthCard(txns: List<Txn>, plan: PlanState, month: YearMonth, onDetails: () -> Unit, modifier: Modifier, funds: List<Fund>) {
    val inputs = remember(txns, plan, funds) { healthInputs(txns, plan, funds) }
    val filled = txns.isNotEmpty() && inputs.values.any { it > 0 }
    InfoCard(stringResource(R.string.calc_health), modifier, action = { TextButton(onClick = onDetails) { Text(stringResource(R.string.health_details)) } }) {
        if (!filled) {
            Text(stringResource(R.string.health_card_empty), color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            val level = healthLevel(inputs)
            Text(stringResource(R.string.health_level, level), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(stringArrayResource(R.array.health_level_titles)[level - 1], style = MaterialTheme.typography.titleMedium)
            LinearProgressIndicator(
                progress = { level / 7f },
                modifier = Modifier.fillMaxWidth(),
                color = if (level <= 2) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
            )
            Text(stringArrayResource(R.array.health_level_texts)[level - 1], style = MaterialTheme.typography.bodyMedium)
            Text(stringResource(R.string.health_card_based, monthLabel(month)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun LimitsCard(limits: List<LimitStatus>, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    InfoCard(stringResource(R.string.limits_title), modifier) {
        limits.forEach { l ->
            Column(Modifier.padding(vertical = Spacing.xs)) {
                Text(stringResource(l.category.label), style = MaterialTheme.typography.bodyMedium)
                LinearProgressIndicator(
                    progress = { (l.spent.toFloat() / l.limit).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.xs),
                    color = if (l.over) colors.error else if (l.near) colors.secondary else colors.primary,
                    trackColor = colors.surfaceVariant,
                )
                Row {
                    Text(stringResource(R.string.of_target, formatEur(l.spent), formatEur(l.limit)), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                    Text(
                        if (l.over) stringResource(R.string.limit_over, formatEur(l.spent - l.limit)) else stringResource(R.string.left, formatEur(l.limit - l.spent)),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (l.over) colors.error else colors.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun PlanCard(s: MonthSummary, plan: PlanState, onPlan: () -> Unit, modifier: Modifier) {
    val base = if (s.income > 0) s.income else plan.incomeCents
    InfoCard(stringResource(R.string.plan_title), modifier) {
        if (base == 0L) {
            Text(stringResource(R.string.plan_empty), style = MaterialTheme.typography.bodyMedium)
            Button(onClick = onPlan) { Text(stringResource(R.string.plan_set)) }
        } else {
            Text(
                stringResource(if (s.income > 0) R.string.plan_base_actual else R.string.plan_base_planned, formatEur(base)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Group.entries.forEach { g -> GroupProgress(g, s.byGroup.getValue(g), g.target(base)) }
        }
    }
}

@Composable
private fun GroupProgress(g: Group, spent: Long, target: Long) {
    val colors = MaterialTheme.colorScheme
    val over = g.isLimit && spent > target
    val status = when {
        over -> stringResource(R.string.over_by, formatEur(spent - target))
        g.isLimit -> stringResource(R.string.left, formatEur(target - spent))
        spent >= target -> stringResource(R.string.goal_met)
        else -> stringResource(R.string.missing, formatEur(target - spent))
    }
    Column(Modifier.padding(vertical = Spacing.xs)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(g.label), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            Text(stringResource(R.string.share_of_income, g.share), style = MaterialTheme.typography.labelLarge, color = colors.onSurfaceVariant)
        }
        LinearProgressIndicator(
            progress = { if (target > 0) (spent.toFloat() / target).coerceIn(0f, 1f) else 0f },
            modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.xs),
            color = if (over) colors.error else colors.primary,
            trackColor = colors.surfaceVariant,
        )
        Row {
            Text(stringResource(R.string.of_target, formatEur(spent), formatEur(target)), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
            Text(status, style = MaterialTheme.typography.bodySmall, color = if (over) colors.error else colors.onSurfaceVariant)
        }
    }
}

@Composable
private fun ReserveCard(s: MonthSummary, plan: PlanState, modifier: Modifier) {
    InfoCard(stringResource(R.string.reserve_title), modifier) {
        if (s.expenses == 0L) {
            Text(stringResource(R.string.reserve_no_expenses), color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            val needed = s.expenses * RESERVE_MONTHS
            Text(stringResource(R.string.reserve_status, formatEur(plan.reserveCents), formatEur(needed)), style = MaterialTheme.typography.bodyMedium)
            LinearProgressIndicator(
                progress = { (plan.reserveCents.toFloat() / needed).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth(),
                color = MesecTheme.brand.accent,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
            )
            Text(
                stringResource(R.string.reserve_months, String.format(SK, "%.1f", plan.reserveCents.toDouble() / s.expenses)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

// ---------- Pohyby ----------

@Composable
fun TransactionsScreen(vm: MainViewModel, onAdd: () -> Unit, onOpen: (Long) -> Unit) {
    val month by vm.month.collectAsStateWithLifecycle()
    val txns by vm.txns.collectAsStateWithLifecycle()
    val all by vm.all.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val exportPdf = rememberExport(vm, ExportKind.PDF, snackbar)
    TransactionsContent(month, txns, vm::selectMonth, onAdd, onOpen, exportPdf, snackbar, all)
}

@Composable
fun TransactionsContent(
    month: YearMonth, monthTxns: List<Txn>, onMonth: (YearMonth) -> Unit, onAdd: () -> Unit, onOpen: (Long) -> Unit,
    onPdf: () -> Unit, snackbar: SnackbarHostState = remember { SnackbarHostState() }, all: List<Txn> = monthTxns,
) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var filter by rememberSaveable { mutableStateOf<Category?>(null) }
    var query by rememberSaveable { mutableStateOf<String?>(null) }
    val txns = monthTxns
    val summary = remember(txns) { summarize(txns) }
    Scaffold(
        topBar = {
            MesecTopBar(stringResource(R.string.tab_transactions), actions = {
                IconButton(onClick = { query = if (query == null) "" else null }) {
                    Icon(if (query == null) Icons.Filled.Search else Icons.Filled.Close, contentDescription = stringResource(if (query == null) R.string.search else R.string.search_close))
                }
                IconButton(onClick = onPdf) { Icon(Icons.Filled.Share, contentDescription = stringResource(R.string.export_pdf_month)) }
            })
        },
        floatingActionButton = { AddFab(onAdd) },
        snackbarHost = { SnackbarHost(snackbar) },
        contentWindowInsets = WindowInsets(0),
    ) { pad ->
        query?.let { q ->
            SearchResults(q, { query = it }, all, onOpen, Modifier.padding(pad))
            return@Scaffold
        }
        Column(Modifier.padding(pad).fillMaxSize()) {
            BrandHeader {
                MonthChips(month, onMonth)
                Row {
                    HeaderStat(stringResource(R.string.expenses), formatEur(-summary.expenses), Modifier.weight(1f))
                    HeaderStat(stringResource(R.string.income), formatEur(summary.income), Modifier.weight(1f))
                    HeaderStat(stringResource(R.string.balance), signedEur(summary.balance), Modifier.weight(1f))
                }
            }
            PrimaryTabRow(selectedTabIndex = tab) {
                Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text(stringResource(R.string.categories)) })
                Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text(stringResource(R.string.transactions)) })
            }
            if (txns.isEmpty()) {
                EmptyState(stringResource(R.string.txn_empty_title), stringResource(R.string.txn_empty_body))
            } else if (tab == 0) {
                CategoryList(txns, summary) { filter = it; tab = 1 }
            } else {
                TxnList(txns, filter, onClearFilter = { filter = null }, onOpen = onOpen)
            }
        }
    }
}

@Composable
private fun CategoryList(txns: List<Txn>, summary: MonthSummary, onSelect: (Category) -> Unit) {
    val expenses = remember(txns) { categoryTotals(txns) }
    val incomes = remember(txns) { categoryTotals(txns, income = true) }
    LazyColumn(contentPadding = PaddingValues(bottom = 96.dp)) {
        if (expenses.isNotEmpty()) item { SectionTitle(stringResource(R.string.expense_categories), Modifier.padding(horizontal = Spacing.l)) }
        items(expenses, key = { "e" + it.category.name }) { CategoryRow(it, summary.expenses, onSelect) }
        if (incomes.isNotEmpty()) item { SectionTitle(stringResource(R.string.income_categories), Modifier.padding(horizontal = Spacing.l)) }
        items(incomes, key = { "i" + it.category.name }) { CategoryRow(it, summary.income, onSelect) }
    }
}

@Composable
private fun CategoryRow(t: CategoryTotal, total: Long, onSelect: (Category) -> Unit) {
    val name = stringResource(t.category.label)
    ListItem(
        headlineContent = { Text(name) },
        supportingContent = { Text(percent(if (total > 0) t.cents * 100.0 / total else 0.0)) },
        leadingContent = { CategoryAvatar(t.category) },
        trailingContent = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                Text(formatEur(t.cents), style = MaterialTheme.typography.titleMedium)
                Text("(${t.count})", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
        },
        modifier = Modifier.clickable(onClickLabel = stringResource(R.string.show_category_txns, name), role = Role.Button) { onSelect(t.category) },
    )
}

@Composable
private fun TxnList(txns: List<Txn>, filter: Category?, onClearFilter: () -> Unit, onOpen: (Long) -> Unit) {
    val shown = remember(txns, filter) { if (filter == null) txns else txns.filter { it.category == filter } }
    LazyColumn(contentPadding = PaddingValues(bottom = 96.dp)) {
        if (filter != null) {
            item {
                InputChip(
                    selected = true,
                    onClick = onClearFilter,
                    label = { Text(stringResource(filter.label)) },
                    trailingIcon = { Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.clear_filter)) },
                    modifier = Modifier.padding(horizontal = Spacing.l, vertical = Spacing.s),
                )
            }
        }
        shown.groupBy { it.day }.forEach { (day, list) ->
            item(key = "d$day") {
                Text(
                    dayLabel(day),
                    Modifier.padding(start = Spacing.l, end = Spacing.l, top = Spacing.m),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            items(list, key = { it.id }) { TxnRow(it, onOpen) }
        }
    }
}

/** Hľadanie vo všetkých mesiacoch: poznámka, kategória alebo suma, bez ohľadu na diakritiku. */
@Composable
private fun SearchResults(query: String, onQuery: (String) -> Unit, all: List<Txn>, onOpen: (Long) -> Unit, modifier: Modifier) {
    val res = LocalContext.current.resources
    val key = searchKey(query.trim())
    val found = remember(all, key) {
        if (key.isEmpty()) {
            emptyList()
        } else {
            all.filter { t ->
                searchKey(t.note).contains(key) || searchKey(res.getString(t.category.label)).contains(key) ||
                    centsToInput(t.amountCents).contains(key.replace('.', ','))
            }
        }
    }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    Column(modifier.fillMaxSize()) {
        OutlinedTextField(
            value = query,
            onValueChange = onQuery,
            label = { Text(stringResource(R.string.search)) },
            placeholder = { Text(stringResource(R.string.search_hint)) },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(Spacing.l).focusRequester(focus),
        )
        if (key.isNotEmpty()) {
            Text(
                if (found.isEmpty()) stringResource(R.string.search_empty) else pluralStringResource(R.plurals.search_results, found.size, found.size),
                Modifier.padding(horizontal = Spacing.l),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        LazyColumn(contentPadding = PaddingValues(bottom = 96.dp)) {
            items(found, key = { it.id }) { TxnRow(it, onOpen, withYear = true) }
        }
    }
}

@Composable
fun TxnRow(txn: Txn, onOpen: (Long) -> Unit, withYear: Boolean = false) {
    val details = listOfNotNull(
        if (withYear) fullDay(txn.day) else shortDay(txn.day),
        txn.note.ifBlank { null },
        if (txn.account != Account.CARD) stringResource(txn.account.label) else null,
        if (txn.recurringId != null) stringResource(R.string.recurring_badge) else null,
    ).joinToString(", ")
    ListItem(
        headlineContent = { Text(stringResource(txn.category.label)) },
        supportingContent = { Text(details) },
        leadingContent = { CategoryAvatar(txn.category) },
        trailingContent = {
            Text(
                formatEur(if (txn.category.isIncome) txn.amountCents else -txn.amountCents),
                style = MaterialTheme.typography.titleMedium,
                color = if (txn.category.isIncome) MesecTheme.brand.income else MaterialTheme.colorScheme.onSurface,
            )
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.clickable(onClickLabel = stringResource(R.string.edit_txn), role = Role.Button) { onOpen(txn.id) },
    )
}

// ---------- Nový / upraviť pohyb ----------

@Composable
fun EditScreen(onDone: () -> Unit, vm: EditViewModel = viewModel(factory = EditViewModel.Factory)) {
    var confirmDelete by remember { mutableStateOf(false) }
    var picker by remember { mutableStateOf(false) }
    Scaffold(
        topBar = {
            MesecTopBar(stringResource(if (vm.id == 0L) R.string.txn_new else R.string.txn_edit), onBack = onDone, actions = {
                if (vm.id != 0L) {
                    IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.txn_delete)) }
                }
            })
        },
    ) { pad ->
        Column(
            Modifier.padding(pad).consumeWindowInsets(pad).imePadding().fillMaxSize().verticalScroll(rememberScrollState()).padding(Spacing.l),
            verticalArrangement = Arrangement.spacedBy(Spacing.m),
        ) {
            Segmented(
                listOf(false to stringResource(R.string.type_expense), true to stringResource(R.string.type_income)),
                selected = vm.income,
                onSelect = vm::changeType,
            )
            NumberField(
                value = vm.amount,
                onValueChange = { vm.amount = it },
                label = stringResource(R.string.amount),
                isError = vm.showErrors && !vm.amountValid,
                supportingText = if (vm.showErrors && !vm.amountValid) stringResource(R.string.amount_error) else null,
            )
            OutlinedTextField(
                value = vm.note,
                onValueChange = { vm.note = it },
                label = { Text(stringResource(if (vm.income) R.string.note_income else R.string.note_expense)) },
                modifier = Modifier.fillMaxWidth(),
            )
            SectionTitle(stringResource(R.string.category))
            val recent = vm.recent.filter { it.isIncome == vm.income }.take(5)
            if (recent.size > 1) {
                Text(stringResource(R.string.recent_categories), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                CategoryChips(recent, vm.category) { vm.category = it }
            }
            if (vm.income) {
                CategoryChips(Category.entries.filter { it.isIncome }, vm.category) { vm.category = it }
            } else {
                Section.entries.filter { it != Section.INCOME }.forEach { s ->
                    Text(stringResource(s.label), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    CategoryChips(Category.entries.filter { it.section == s }, vm.category) { vm.category = it }
                }
            }
            SectionTitle(stringResource(R.string.date))
            OutlinedButton(onClick = { picker = true }) {
                Icon(Icons.Filled.DateRange, contentDescription = null)
                Text(fullDay(vm.day), Modifier.padding(start = Spacing.s))
            }
            SectionTitle(stringResource(R.string.account))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                Account.entries.forEach { a ->
                    FilterChip(selected = vm.account == a, onClick = { vm.account = a }, label = { Text(stringResource(a.label)) })
                }
            }
            if (vm.id == 0L) {
                Row(
                    Modifier.fillMaxWidth().clickable(role = Role.Switch) { vm.repeat = !vm.repeat }.padding(vertical = Spacing.s),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.repeat_monthly), style = MaterialTheme.typography.bodyLarge)
                        Text(stringResource(R.string.repeat_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = vm.repeat, onCheckedChange = null)
                }
            }
            Button(onClick = { vm.save(onDone) }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.save)) }
        }
    }
    if (picker) {
        val state = rememberDatePickerState(initialSelectedDateMillis = vm.day * DAY_MS)
        DatePickerDialog(
            onDismissRequest = { picker = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { vm.day = Math.floorDiv(it, DAY_MS) }
                    picker = false
                }) { Text(stringResource(R.string.ok)) }
            },
            dismissButton = { TextButton(onClick = { picker = false }) { Text(stringResource(R.string.cancel)) } },
        ) { DatePicker(state) }
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.txn_delete_title)) },
            text = { Text(stringResource(R.string.txn_delete_body)) },
            confirmButton = { TextButton(onClick = { confirmDelete = false; vm.delete(onDone) }) { Text(stringResource(R.string.delete)) } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.keep)) } },
        )
    }
}

@Composable
private fun CategoryChips(categories: List<Category>, selected: Category, onSelect: (Category) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
        categories.forEach { c ->
            FilterChip(selected = c == selected, onClick = { onSelect(c) }, label = { Text(stringResource(c.label)) })
        }
    }
}

// ---------- Zdieľané ----------

@Composable
fun AddFab(onAdd: () -> Unit) {
    val brand = MesecTheme.brand
    ExtendedFloatingActionButton(
        onClick = onAdd,
        icon = { Icon(Icons.Filled.Add, contentDescription = null) },
        text = { Text(stringResource(R.string.add_txn)) },
        containerColor = brand.accent,
        contentColor = brand.headerTop,
    )
}

@Composable
fun InfoCard(title: String, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    Card(modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest)) {
        Column(Modifier.padding(Spacing.l), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                action?.invoke()
            }
            content()
        }
    }
}

@Composable
fun EmptyState(title: String, body: String, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(Spacing.xl), verticalArrangement = Arrangement.spacedBy(Spacing.s)) {
        Text(title, style = MaterialTheme.typography.titleLarge)
        Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private const val DAY_MS = 86_400_000L
private val dayFormat = DateTimeFormatter.ofPattern("EEEE d. MMMM", SK)
private val fullDayFormat = DateTimeFormatter.ofPattern("d. MMMM yyyy", SK)
private val shortDayFormat = DateTimeFormatter.ofPattern("d. M.", SK)

fun signedEur(cents: Long) = (if (cents > 0) "+" else "") + formatEur(cents)
private fun dayLabel(day: Long) = LocalDate.ofEpochDay(day).format(dayFormat).replaceFirstChar { it.titlecase(SK) }
private fun fullDay(day: Long) = LocalDate.ofEpochDay(day).format(fullDayFormat)
private fun shortDay(day: Long) = LocalDate.ofEpochDay(day).format(shortDayFormat)
