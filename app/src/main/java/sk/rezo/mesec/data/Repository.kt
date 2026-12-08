package sk.rezo.mesec.data

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.YearMonth

/** Plán domácnosti: očakávaný čistý príjem a aktuálna finančná rezerva (centy). */
data class PlanState(val incomeCents: Long = 0, val reserveCents: Long = 0, val onboarded: Boolean = false)

class Plan(context: Context) {
    private val prefs = context.getSharedPreferences("plan", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(
        PlanState(prefs.getLong("income", 0), prefs.getLong("reserve", 0), prefs.getBoolean("onboarded", false)),
    )
    val state: StateFlow<PlanState> = _state.asStateFlow()

    fun save(plan: PlanState) {
        prefs.edit {
            putLong("income", plan.incomeCents)
            putLong("reserve", plan.reserveCents)
            putBoolean("onboarded", plan.onboarded)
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
}
