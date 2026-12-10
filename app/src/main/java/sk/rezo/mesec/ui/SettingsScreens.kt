package sk.rezo.mesec.ui

import android.Manifest
import android.content.ActivityNotFoundException
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import androidx.biometric.BiometricManager
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Switch
import sk.rezo.mesec.MainActivity
import sk.rezo.mesec.MesecApp
import sk.rezo.mesec.R
import sk.rezo.mesec.data.Backup
import sk.rezo.mesec.data.Category
import sk.rezo.mesec.data.Group
import sk.rezo.mesec.data.PlanState
import sk.rezo.mesec.data.Recurring
import sk.rezo.mesec.data.UsageMode
import sk.rezo.mesec.data.centsToInput
import sk.rezo.mesec.data.formatEur
import sk.rezo.mesec.data.parseCents
import sk.rezo.mesec.data.target
import sk.rezo.mesec.ui.theme.MesecTheme
import sk.rezo.mesec.ui.theme.Spacing

/** Systémové „Uložiť ako“ a zápis exportu; výsledok ohlási snackbar. */
@Composable
fun rememberExport(vm: MainViewModel, kind: ExportKind, snackbar: SnackbarHostState): () -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val done = stringResource(R.string.export_done)
    val failed = stringResource(R.string.export_failed)
    val report = { ok: Boolean -> scope.launch { snackbar.showSnackbar(if (ok) done else failed) }; Unit }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(kind.mime)) { uri ->
        if (uri != null) vm.export(kind, context, uri, report)
    }
    return {
        try {
            launcher.launch(vm.fileName(kind))
        } catch (_: ActivityNotFoundException) {
            report(false)
        }
    }
}

// ---------- Nastavenia ----------

@Composable
fun SettingsScreen(vm: MainViewModel, onGuide: () -> Unit) {
    val plan by vm.plan.collectAsStateWithLifecycle()
    val month by vm.month.collectAsStateWithLifecycle()
    val recurring by vm.recurring.collectAsStateWithLifecycle()
    val funds by vm.funds.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val exportCsv = rememberExport(vm, ExportKind.CSV, snackbar)
    val exportJson = rememberExport(vm, ExportKind.JSON, snackbar)
    val exportPdf = rememberExport(vm, ExportKind.PDF, snackbar)
    var income by rememberSaveable(plan.incomeCents) { mutableStateOf(centsToInput(plan.incomeCents)) }
    var reserve by rememberSaveable(plan.reserveCents) { mutableStateOf(centsToInput(plan.reserveCents)) }
    var stopping by remember { mutableStateOf<Recurring?>(null) }
    val saved = stringResource(R.string.plan_saved)
    val askNotifications = rememberAskNotifications()
    val context = LocalContext.current
    var addingLimit by rememberSaveable { mutableStateOf(false) }
    // Záloha sa načíta a overí ešte pred potvrdením; nič sa nemení, kým používateľ nepotvrdí
    var restoring by remember { mutableStateOf<Backup?>(null) }
    val restoreDone = stringResource(R.string.restore_done)
    val restoreFailed = stringResource(R.string.restore_failed)
    val openBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            vm.loadBackup(context, uri) { b ->
                if (b == null) scope.launch { snackbar.showSnackbar(restoreFailed) } else restoring = b
            }
        }
    }

    Scaffold(
        topBar = { MesecTopBar(stringResource(R.string.tab_settings)) },
        snackbarHost = { SnackbarHost(snackbar) },
        contentWindowInsets = WindowInsets(0),
    ) { pad ->
        Column(
            Modifier.padding(pad).imePadding().fillMaxSize().verticalScroll(rememberScrollState()).padding(Spacing.l),
            verticalArrangement = Arrangement.spacedBy(Spacing.l),
        ) {
            InfoCard(stringResource(R.string.plan_household)) {
                IncomeField(income) { income = it }
                NumberField(reserve, { reserve = it }, stringResource(R.string.f_reserve))
                Button(onClick = {
                    vm.savePlan(plan.copy(incomeCents = parseCents(income) ?: 0, reserveCents = parseCents(reserve) ?: 0))
                    scope.launch { snackbar.showSnackbar(saved) }
                }) { Text(stringResource(R.string.plan_save)) }
            }
            InfoCard(stringResource(R.string.limits_title)) {
                Text(stringResource(R.string.limits_body), style = MaterialTheme.typography.bodyMedium)
                if (plan.limits.isEmpty()) Text(stringResource(R.string.limits_empty), color = MaterialTheme.colorScheme.onSurfaceVariant)
                plan.limits.entries.sortedBy { it.key.ordinal }.forEach { (c, cents) ->
                    val name = stringResource(c.label)
                    ListItem(
                        headlineContent = { Text(name) },
                        leadingContent = { CategoryAvatar(c) },
                        trailingContent = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(formatEur(cents), style = MaterialTheme.typography.titleMedium)
                                IconButton(onClick = { vm.setLimit(c, null) }) {
                                    Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.limit_remove_cd, name))
                                }
                            }
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    )
                }
                OutlinedButton(onClick = { addingLimit = true }) { Text(stringResource(R.string.limit_add)) }
            }
            InfoCard(stringResource(R.string.reminders_title)) {
                Text(stringResource(R.string.reminders_body), style = MaterialTheme.typography.bodyMedium)
                ModeChooser(plan.mode) {
                    vm.savePlan(plan.copy(mode = it))
                    askNotifications()
                }
            }
            InfoCard(stringResource(R.string.recurring_title)) {
                if (recurring.isEmpty()) {
                    Text(stringResource(R.string.recurring_empty), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                recurring.forEach { r ->
                    val name = stringResource(r.category.label)
                    ListItem(
                        headlineContent = { Text(r.note.ifBlank { name }) },
                        supportingContent = {
                            val fund = funds.firstOrNull { it.id == r.fundId }
                            Text(listOfNotNull(stringResource(R.string.recurring_day, r.dayOfMonth), fund?.let { stringResource(R.string.recurring_to_fund, it.name) }).joinToString(", "))
                        },
                        leadingContent = { CategoryAvatar(r.category) },
                        trailingContent = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(formatEur(r.amountCents), style = MaterialTheme.typography.titleMedium)
                                IconButton(onClick = { stopping = r }) {
                                    Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.recurring_stop_cd, r.note.ifBlank { name }))
                                }
                            }
                        },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    )
                }
            }
            InfoCard(stringResource(R.string.export_title)) {
                Text(stringResource(R.string.export_body), style = MaterialTheme.typography.bodyMedium)
                OutlinedButton(onClick = exportPdf, Modifier.fillMaxWidth()) { Text(stringResource(R.string.export_pdf, monthLabel(month))) }
                OutlinedButton(onClick = exportCsv, Modifier.fillMaxWidth()) { Text(stringResource(R.string.export_csv)) }
                OutlinedButton(onClick = exportJson, Modifier.fillMaxWidth()) { Text(stringResource(R.string.export_json)) }
                OutlinedButton(onClick = {
                    try {
                        openBackup.launch(arrayOf("application/json", "application/octet-stream", "text/plain"))
                    } catch (_: ActivityNotFoundException) {
                        scope.launch { snackbar.showSnackbar(restoreFailed) }
                    }
                }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.restore)) }
            }
            InfoCard(stringResource(R.string.lock_title)) {
                val canLock = remember { BiometricManager.from(context).canAuthenticate(MainActivity.LOCK_AUTHENTICATORS) == BiometricManager.BIOMETRIC_SUCCESS }
                Row(
                    Modifier.fillMaxWidth().toggleable(
                        value = plan.lock,
                        enabled = canLock || plan.lock,
                        role = Role.Switch,
                        onValueChange = {
                            // Zapnutie nezamkne hneď: používateľ práve appku drží v ruke
                            if (it) (context.applicationContext as? MesecApp)?.unlocked?.value = true
                            vm.savePlan(plan.copy(lock = it))
                        },
                    ).padding(vertical = Spacing.s),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.lock_switch), style = MaterialTheme.typography.titleMedium)
                        Text(
                            stringResource(if (canLock) R.string.lock_body else R.string.lock_unavailable),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(checked = plan.lock, onCheckedChange = null, enabled = canLock || plan.lock)
                }
            }
            InfoCard(stringResource(R.string.guide_title)) {
                Text(stringResource(R.string.guide_body), style = MaterialTheme.typography.bodyMedium)
                OutlinedButton(onClick = onGuide) { Text(stringResource(R.string.guide_open)) }
            }
            FeedbackCard()
            ConsultCard()
            Text(stringResource(R.string.privacy_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            TextButton(onClick = { context.openUrl(PRIVACY_URL) }) { Text(stringResource(R.string.privacy_policy)) }
        }
    }

    if (addingLimit) {
        var category by rememberSaveable { mutableStateOf(Category.FOOD) }
        var menu by remember { mutableStateOf(false) }
        AmountDialog(
            title = stringResource(R.string.limit_add),
            hint = null,
            label = stringResource(R.string.limit_amount),
            onDismiss = { addingLimit = false },
            onConfirm = {
                vm.setLimit(category, it)
                addingLimit = false
                askNotifications()
            },
        ) {
            Box {
                OutlinedButton(onClick = { menu = true }, Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.category) + ": " + stringResource(category.label))
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    Category.entries.filter { !it.isIncome }.forEach { c ->
                        DropdownMenuItem(text = { Text(stringResource(c.label)) }, onClick = { category = c; menu = false })
                    }
                }
            }
        }
    }

    restoring?.let { b ->
        AlertDialog(
            onDismissRequest = { restoring = null },
            title = { Text(stringResource(R.string.restore_title)) },
            text = { Text(stringResource(R.string.restore_body, b.txns.size, b.recurring.size, b.goals.size)) },
            confirmButton = {
                TextButton(onClick = {
                    restoring = null
                    vm.restore(b) { scope.launch { snackbar.showSnackbar(restoreDone) } }
                }) { Text(stringResource(R.string.restore_confirm)) }
            },
            dismissButton = { TextButton(onClick = { restoring = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }

    stopping?.let { r ->
        AlertDialog(
            onDismissRequest = { stopping = null },
            title = { Text(stringResource(R.string.recurring_stop_title)) },
            text = { Text(stringResource(R.string.recurring_stop_body)) },
            confirmButton = { TextButton(onClick = { vm.stopRecurring(r); stopping = null }) { Text(stringResource(R.string.recurring_stop)) } },
            dismissButton = { TextButton(onClick = { stopping = null }) { Text(stringResource(R.string.keep)) } },
        )
    }
}

/** Príjem jednotlivca alebo celej rodiny: netreba zakladať viac profilov. */
@Composable
private fun IncomeField(value: String, onValueChange: (String) -> Unit) =
    NumberField(value, onValueChange, stringResource(R.string.f_household_income), supportingText = stringResource(R.string.f_household_income_hint))

/** Spôsob používania: appka vyzerá rovnako, mení sa len frekvencia pripomienok. */
@Composable
private fun ModeChooser(selected: UsageMode?, onSelect: (UsageMode) -> Unit) {
    Column(Modifier.selectableGroup()) {
        UsageMode.entries.forEach { m ->
            Row(
                Modifier.fillMaxWidth()
                    .selectable(selected = m == selected, onClick = { onSelect(m) }, role = Role.RadioButton)
                    .padding(vertical = Spacing.s),
                horizontalArrangement = Arrangement.spacedBy(Spacing.m),
            ) {
                RadioButton(selected = m == selected, onClick = null)
                Column {
                    Text(stringResource(m.title), style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(m.body), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

/** Android 13+ pýta povolenie notifikácií až pri výbere pripomienok; ak je už udelené, nič sa nezobrazí. */
@Composable
private fun rememberAskNotifications(): () -> Unit {
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    return { if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) launcher.launch(Manifest.permission.POST_NOTIFICATIONS) }
}

// ---------- Sprievodca (4 kroky) ----------

private const val STEPS = 4

@Composable
fun OnboardingScreen(initial: PlanState, initialStep: Int = 0, onFinish: (PlanState) -> Unit) {
    var step by rememberSaveable { mutableIntStateOf(initialStep) }
    var mode by rememberSaveable { mutableStateOf(initial.mode) }
    var income by rememberSaveable { mutableStateOf(if (initial.incomeCents > 0) centsToInput(initial.incomeCents) else "") }
    var reserve by rememberSaveable { mutableStateOf(if (initial.reserveCents > 0) centsToInput(initial.reserveCents) else "") }
    fun plan() = initial.copy(incomeCents = parseCents(income) ?: 0, reserveCents = parseCents(reserve) ?: 0, mode = mode)
    val brand = MesecTheme.brand
    val askNotifications = rememberAskNotifications()
    val titles = listOf(R.string.ob_title_1, R.string.ob_title_mode, R.string.ob_title_2, R.string.ob_title_3)

    Scaffold(contentWindowInsets = WindowInsets(0)) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().imePadding()) {
            BrandHeader(underStatusBar = true) {
                Text(stringResource(R.string.ob_step, step + 1, STEPS), style = MaterialTheme.typography.labelLarge, color = brand.onHeaderMuted)
                LinearProgressIndicator(
                    progress = { (step + 1f) / STEPS },
                    modifier = Modifier.fillMaxWidth(),
                    color = brand.accent,
                    trackColor = brand.glassStroke,
                )
                Text(stringResource(titles[step]), style = MaterialTheme.typography.headlineMedium)
            }
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(Spacing.l),
                verticalArrangement = Arrangement.spacedBy(Spacing.m),
            ) {
                when (step) {
                    0 -> {
                        Text(stringResource(R.string.ob_intro), style = MaterialTheme.typography.bodyLarge)
                        listOf(R.string.ob_point_1, R.string.ob_point_2, R.string.ob_point_3, R.string.ob_point_4).forEach {
                            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.s)) {
                                Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text(stringResource(it), style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                    }
                    1 -> {
                        Text(stringResource(R.string.ob_mode_body), style = MaterialTheme.typography.bodyLarge)
                        ModeChooser(mode) { mode = it }
                    }
                    2 -> {
                        Text(stringResource(R.string.ob_income_body), style = MaterialTheme.typography.bodyLarge)
                        IncomeField(income) { income = it }
                    }
                    else -> {
                        val base = plan().incomeCents
                        if (base > 0) {
                            InfoCard(stringResource(R.string.plan_title)) {
                                Group.entries.forEach { g ->
                                    LegendRow(brand.chart[g.ordinal], stringResource(g.label), formatEur(g.target(base)), stringResource(R.string.share_of_income, g.share))
                                }
                            }
                        }
                        Text(stringResource(R.string.ob_reserve_body), style = MaterialTheme.typography.bodyLarge)
                        NumberField(reserve, { reserve = it }, stringResource(R.string.f_reserve))
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth().navigationBarsPadding().padding(Spacing.l),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (step == 0) {
                    TextButton(onClick = { onFinish(plan()) }) { Text(stringResource(R.string.ob_skip)) }
                } else {
                    TextButton(onClick = { step-- }) { Text(stringResource(R.string.back)) }
                }
                Spacer(Modifier.weight(1f))
                Button(
                    onClick = {
                        if (step == 1) askNotifications()
                        if (step < STEPS - 1) step++ else onFinish(plan())
                    },
                    enabled = step != 1 || mode != null,
                ) {
                    Text(stringResource(if (step < STEPS - 1) R.string.next else R.string.ob_start))
                }
            }
        }
    }
}
