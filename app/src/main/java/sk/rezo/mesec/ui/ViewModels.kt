package sk.rezo.mesec.ui

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.json.JSONException
import sk.rezo.mesec.Notifications
import sk.rezo.mesec.R
import sk.rezo.mesec.app
import sk.rezo.mesec.data.Account
import sk.rezo.mesec.data.Backup
import sk.rezo.mesec.data.Category
import sk.rezo.mesec.data.CsvLabels
import sk.rezo.mesec.data.Fund
import sk.rezo.mesec.data.Goal
import sk.rezo.mesec.data.PlanState
import sk.rezo.mesec.data.Recurring
import sk.rezo.mesec.data.ReportLabels
import sk.rezo.mesec.data.Repository
import sk.rezo.mesec.data.Txn
import sk.rezo.mesec.data.centsToInput
import sk.rezo.mesec.data.formatEur
import sk.rezo.mesec.data.parseBackup
import sk.rezo.mesec.data.parseCents
import sk.rezo.mesec.data.readFrom
import sk.rezo.mesec.data.toCsv
import sk.rezo.mesec.data.toJson
import sk.rezo.mesec.data.writePdfReport
import sk.rezo.mesec.data.writeTo
import java.time.DateTimeException
import java.time.LocalDate
import java.time.YearMonth

enum class ExportKind(val mime: String) { CSV("text/csv"), JSON("application/json"), PDF("application/pdf") }

/** Spoločný stav záložiek a obrazoviek Ciele a Vývoj: vybraný mesiac, pohyby, plán a ciele. */
class MainViewModel(private val repo: Repository) : ViewModel() {
    private val _month = MutableStateFlow(YearMonth.now())
    val month: StateFlow<YearMonth> = _month.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val txns: StateFlow<List<Txn>> = _month.flatMapLatest { repo.observeMonth(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Všetky pohyby pre vyhľadávanie a vývoj v čase. */
    val all: StateFlow<List<Txn>> = repo.allTxns.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val plan: StateFlow<PlanState> = repo.plan.state

    val recurring: StateFlow<List<Recurring>> = repo.recurring
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val goals: StateFlow<List<Goal>> = repo.goals.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun selectMonth(month: YearMonth) {
        _month.value = month
    }

    fun stopRecurring(r: Recurring) {
        viewModelScope.launch { repo.stopRecurring(r) }
    }

    fun savePlan(plan: PlanState) = repo.plan.save(plan)

    /** cents = null zruší limit kategórie. */
    fun setLimit(category: Category, cents: Long?) {
        val p = plan.value
        savePlan(p.copy(limits = if (cents == null || cents <= 0) p.limits - category else p.limits + (category to cents)))
    }

    fun saveGoal(goal: Goal) {
        viewModelScope.launch { repo.saveGoal(goal) }
    }

    fun deleteGoal(goal: Goal) {
        viewModelScope.launch { repo.deleteGoal(goal) }
    }

    val funds: StateFlow<List<Fund>> = repo.funds.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun saveFund(fund: Fund, linkedRecurring: List<Long>) {
        viewModelScope.launch { repo.saveFund(fund, linkedRecurring) }
    }

    fun deleteFund(fund: Fund) {
        viewModelScope.launch { repo.deleteFund(fund) }
    }

    fun deposit(goal: Goal, cents: Long) {
        viewModelScope.launch { repo.deposit(goal, cents) }
    }

    fun fileName(kind: ExportKind) = when (kind) {
        ExportKind.CSV -> "moj-rozpocet-pohyby-${LocalDate.now()}.csv"
        ExportKind.JSON -> "moj-rozpocet-zaloha-${LocalDate.now()}.json"
        ExportKind.PDF -> "moj-rozpocet-report-${month.value}.pdf"
    }

    fun export(kind: ExportKind, context: Context, uri: Uri, onResult: (Boolean) -> Unit) {
        val resolver: ContentResolver = context.contentResolver
        val csvLabels = csvLabels(context)
        val reportLabels = reportLabels(context, month.value)
        viewModelScope.launch {
            val ok = when (kind) {
                ExportKind.CSV -> toCsv(repo.all(), csvLabels).let { csv -> writeTo(resolver, uri) { it.write(csv.toByteArray()) } }
                ExportKind.JSON -> toJson(repo.all(), plan.value, repo.allRecurring(), repo.allGoals(), repo.allFunds()).let { json -> writeTo(resolver, uri) { it.write(json.toByteArray()) } }
                ExportKind.PDF -> repo.month(month.value).let { txns -> writeTo(resolver, uri) { writePdfReport(it, txns, plan.value, reportLabels) } }
            }
            onResult(ok)
        }
    }

    /** Prečíta a overí zálohu; nič nemení. null = súbor nejde prečítať alebo nie je záloha Mešca. */
    fun loadBackup(context: Context, uri: Uri, onResult: (Backup?) -> Unit) {
        val resolver = context.contentResolver
        viewModelScope.launch {
            val backup = readFrom(resolver, uri)?.let { text ->
                try {
                    parseBackup(text)
                } catch (_: JSONException) {
                    null
                } catch (_: IllegalArgumentException) {
                    null
                } catch (_: DateTimeException) {
                    null
                }
            }
            onResult(backup)
        }
    }

    fun restore(backup: Backup, onDone: () -> Unit) {
        viewModelScope.launch {
            repo.restore(backup)
            onDone()
        }
    }

    companion object {
        val Factory = viewModelFactory { initializer { MainViewModel(this.app.repository) } }
    }
}

private fun csvLabels(c: Context) = CsvLabels(
    category = { c.getString(it.label) },
    section = { c.getString(it.label) },
    income = c.getString(R.string.type_income),
    expense = c.getString(R.string.type_expense),
)

private fun reportLabels(c: Context, month: YearMonth) = ReportLabels(
    title = c.getString(R.string.report_title),
    month = monthLabel(month),
    income = c.getString(R.string.income),
    expenses = c.getString(R.string.expenses),
    balance = c.getString(R.string.balance),
    planTitle = c.getString(R.string.plan_title),
    categoriesTitle = c.getString(R.string.expense_categories),
    transactionsTitle = c.getString(R.string.tab_transactions),
    noData = c.getString(R.string.report_no_data),
    footer = c.getString(R.string.report_footer),
    group = { c.getString(it.label) },
    category = { c.getString(it.label) },
)

/** Formulár pohybu; stav prežije otočenie, id prichádza z navigácie (0 = nový). */
class EditViewModel(private val repo: Repository, handle: SavedStateHandle, private val context: Context) : ViewModel() {
    val id: Long = handle.get<Long>("id") ?: 0L
    var income by mutableStateOf(false)
        private set
    var amount by mutableStateOf("")
    var category by mutableStateOf(Category.FOOD)
    var day by mutableLongStateOf(LocalDate.now().toEpochDay())
    var note by mutableStateOf("")
    var account by mutableStateOf(Account.CARD)
    /** Len pri novom pohybe: uloží ho ako mesačne opakovanú platbu. */
    var repeat by mutableStateOf(false)
    var showErrors by mutableStateOf(false)
        private set
    /** Naposledy použité kategórie na rýchly výber, najnovšia prvá. */
    var recent by mutableStateOf<List<Category>>(emptyList())
        private set
    private var original: Txn? = null

    val amountValid get() = (parseCents(amount) ?: 0L) > 0

    init {
        viewModelScope.launch {
            recent = repo.recentCategories()
            if (id == 0L) recent.firstOrNull { !it.isIncome }?.let { category = it }
        }
        if (id != 0L) viewModelScope.launch {
            repo.get(id)?.let {
                original = it
                income = it.category.isIncome
                amount = centsToInput(it.amountCents)
                category = it.category
                day = it.day
                note = it.note
                account = it.account
            }
        }
    }

    fun changeType(isIncome: Boolean) {
        income = isIncome
        if (category.isIncome != isIncome) {
            category = recent.firstOrNull { it.isIncome == isIncome } ?: if (isIncome) Category.SALARY else Category.FOOD
        }
    }

    fun save(onDone: () -> Unit) {
        val cents = parseCents(amount)
        if (cents == null || cents <= 0) {
            showErrors = true
            return
        }
        viewModelScope.launch {
            val txn = Txn(id = id, amountCents = cents, category = category, day = day, note = note.trim(), recurringId = original?.recurringId, account = account)
            val month = YearMonth.from(LocalDate.ofEpochDay(day))
            val before = spent(month, txn.category)
            if (id == 0L && repeat) repo.addRecurring(txn) else repo.save(txn)
            warnLimit(txn.category, before, spent(month, txn.category))
            onDone()
        }
    }

    private suspend fun spent(month: YearMonth, c: Category) = repo.month(month).filter { it.category == c }.sumOf { it.amountCents }

    /** Upozorní pri prekročení 80 % alebo celého limitu; každú hranicu len vtedy, keď ju tento pohyb prekročí. */
    private fun warnLimit(c: Category, before: Long, after: Long) {
        val limit = repo.plan.state.value.limits[c] ?: return
        val name = context.getString(c.label)
        val text = context.getString(R.string.limit_notif_text, formatEur(after), formatEur(limit))
        when {
            before <= limit && after > limit -> Notifications.limit(context, c, context.getString(R.string.limit_notif_over, name), text)
            before * 10 < limit * 8 && after * 10 >= limit * 8 -> Notifications.limit(context, c, context.getString(R.string.limit_notif_near, name), text)
        }
    }

    fun delete(onDone: () -> Unit) {
        val txn = original ?: return
        viewModelScope.launch {
            repo.delete(txn)
            onDone()
        }
    }

    companion object {
        val Factory = viewModelFactory { initializer { EditViewModel(this.app.repository, createSavedStateHandle(), this.app) } }
    }
}
