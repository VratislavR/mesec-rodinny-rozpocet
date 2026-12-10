package sk.rezo.mesec.data

import android.content.Context
import androidx.annotation.StringRes
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import sk.rezo.mesec.R
import java.time.LocalDate
import java.time.YearMonth

/** Ako často chce používateľ pripomenúť rozpočet. Appka vyzerá rovnako, mení sa len frekvencia upozornení. */
enum class UsageMode(@param:StringRes val title: Int, @param:StringRes val body: Int) {
    DAILY(R.string.mode_daily_title, R.string.mode_daily_body),
    HALF_YEAR(R.string.mode_half_title, R.string.mode_half_body),
    YEARLY(R.string.mode_yearly_title, R.string.mode_yearly_body),
}

/** Plán domácnosti: očakávaný čistý príjem, aktuálna finančná rezerva (centy) a spôsob používania (null = bez pripomienok). */
data class PlanState(
    val incomeCents: Long = 0,
    val reserveCents: Long = 0,
    val onboarded: Boolean = false,
    val mode: UsageMode? = null,
    /** Mesačné limity výdavkov po kategóriách (centy). */
    val limits: Map<Category, Long> = emptyMap(),
    /** Zámok appky odtlačkom prsta alebo zámkom telefónu. */
    val lock: Boolean = false,
)

/** „FOOD:30000;EATING_OUT:8000“ ↔ mapa; neznáme kategórie (zo starších verzií) sa vynechajú. */
fun encodeLimits(limits: Map<Category, Long>) = limits.entries.joinToString(";") { "${it.key.name}:${it.value}" }

fun decodeLimits(text: String?): Map<Category, Long> = text.orEmpty().split(';').mapNotNull { part ->
    val (name, cents) = part.split(':').takeIf { it.size == 2 } ?: return@mapNotNull null
    val c = Category.entries.firstOrNull { it.name == name } ?: return@mapNotNull null
    cents.toLongOrNull()?.takeIf { it > 0 }?.let { c to it }
}.toMap()

class Plan(context: Context) {
    private val prefs = context.getSharedPreferences("plan", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(
        PlanState(
            prefs.getLong("income", 0),
            prefs.getLong("reserve", 0),
            prefs.getBoolean("onboarded", false),
            prefs.getString("mode", null)?.let { name -> UsageMode.entries.firstOrNull { it.name == name } },
            decodeLimits(prefs.getString("limits", null)),
            prefs.getBoolean("lock", false),
        ),
    )
    val state: StateFlow<PlanState> = _state.asStateFlow()

    /** Čas najbližšej pripomienky (epoch ms), 0 = treba vypočítať. */
    var nextReminder: Long
        get() = prefs.getLong("nextReminder", 0)
        set(value) = prefs.edit { putLong("nextReminder", value) }

    fun save(plan: PlanState) {
        prefs.edit {
            putLong("income", plan.incomeCents)
            putLong("reserve", plan.reserveCents)
            putBoolean("onboarded", plan.onboarded)
            putString("mode", plan.mode?.name)
            putString("limits", encodeLimits(plan.limits))
            putBoolean("lock", plan.lock)
        }
        _state.value = plan
    }
}

class Repository(private val dao: TxnDao, val plan: Plan) {
    fun observeMonth(month: YearMonth) =
        dao.observe(month.atDay(1).toEpochDay(), month.atEndOfMonth().toEpochDay())

    suspend fun get(id: Long) = dao.get(id)
    suspend fun save(txn: Txn) = dao.upsert(txn)
    suspend fun delete(txn: Txn) = dao.delete(txn)
    suspend fun all() = dao.all()
    suspend fun month(month: YearMonth) = observeMonth(month).first()

    val recurring = dao.observeRecurring()
    suspend fun allRecurring() = dao.allRecurring()

    /** Uloží pohyb ako mesačne opakovanú platbu od jeho dátumu a hneď zapíše splatné výskyty. */
    suspend fun addRecurring(txn: Txn) {
        val date = LocalDate.ofEpochDay(txn.day)
        dao.insertRecurring(
            Recurring(amountCents = txn.amountCents, category = txn.category, dayOfMonth = date.dayOfMonth, note = txn.note, nextMonth = YearMonth.from(date).index()),
        )
        materialize()
    }

    /** Zastaví opakovanie; doterajšie pohyby ostávajú v histórii. */
    suspend fun stopRecurring(r: Recurring) = dao.deleteRecurring(r)

    suspend fun materialize(today: LocalDate = LocalDate.now()) = dao.materialize(today)

    val allTxns = dao.observeAll()
    suspend fun recentCategories() = dao.recentCategories()

    val goals = dao.observeGoals()
    suspend fun allGoals() = dao.allGoals()
    suspend fun saveGoal(goal: Goal) = dao.upsertGoal(goal)
    suspend fun deleteGoal(goal: Goal) = dao.deleteGoal(goal)

    /** Vklad na cieľ dnes: výdavok „Sporenie“ s názvom cieľa. */
    suspend fun deposit(goal: Goal, cents: Long, today: LocalDate = LocalDate.now()) =
        dao.deposit(goal, Txn(amountCents = cents, category = Category.SAVING, day = today.toEpochDay(), note = goal.name))

    /** Mesačné platby z kalkulačky, prvá platba 1. deň budúceho mesiaca (tento mesiac už môže mať skutočné platby). */
    suspend fun addMonthly(lines: List<Pair<Category, Long>>, notes: List<String>, today: LocalDate = LocalDate.now()) {
        val start = YearMonth.from(today).plusMonths(1)
        lines.zip(notes).forEach { (line, note) ->
            dao.insertRecurring(Recurring(amountCents = line.second, category = line.first, dayOfMonth = 1, note = note, nextMonth = start.index()))
        }
    }

    val funds = dao.observeFunds()
    suspend fun allFunds() = dao.allFunds()
    suspend fun saveFund(fund: Fund, linkedRecurring: List<Long>) = dao.saveFund(fund, linkedRecurring)
    suspend fun deleteFund(fund: Fund) = dao.deleteFund(fund)

    /** Nahradí všetky údaje zálohou. Plán (príjem, rezerva, limity) sa prepíše, nastavenia zariadenia ostanú. */
    suspend fun restore(backup: Backup) {
        dao.replaceAll(backup.txns, backup.recurring, backup.goals, backup.funds)
        val p = plan.state.value
        plan.save(p.copy(incomeCents = backup.plan.incomeCents, reserveCents = backup.plan.reserveCents, limits = backup.plan.limits, onboarded = true))
        materialize()
    }
}
