package sk.rezo.mesec

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.room.Room
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import sk.rezo.mesec.data.MIGRATION_1_2
import sk.rezo.mesec.data.MIGRATION_2_3
import sk.rezo.mesec.data.MIGRATION_3_4
import sk.rezo.mesec.data.MesecDatabase
import sk.rezo.mesec.data.Plan
import sk.rezo.mesec.data.Repository

/** Ručný DI kontajner – pre jeden modul stačí, Hilt by bol navyše. */
class MesecApp : Application() {
    val plan by lazy { Plan(this) }
    private val database by lazy {
        Room.databaseBuilder(this, MesecDatabase::class.java, "mesec.db").addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4).build()
    }
    val repository by lazy { Repository(database.dao(), plan) }

    /** Zámok platí pre celý proces: otočenie obrazovky neodomyká, smrť procesu zamyká. */
    val unlocked = MutableStateFlow(false)
    private var stoppedAt = 0L

    /** Volá sa pri odchode z appky; po 30 s v pozadí sa znovu zamkne. */
    fun onAppStopped() {
        stoppedAt = SystemClock.elapsedRealtime()
    }

    fun onAppStarted() {
        if (stoppedAt != 0L && SystemClock.elapsedRealtime() - stoppedAt > 30_000) unlocked.value = false
    }

    override fun onCreate() {
        super.onCreate()
        val scope = MainScope()
        // Pri štarte procesu obnov uložený alarm; pri zmene spôsobu používania naplánuj nový termín.
        scope.launch {
            var first = true
            plan.state.map { it.mode }.distinctUntilChanged().collect {
                Reminders.sync(this@MesecApp, plan, reset = !first)
                first = false
            }
        }
        // Widget sleduje zmeny pohybov; prvú hodnotu preskočí, tú vykreslí systém sám.
        scope.launch { repository.allTxns.drop(1).collect { BudgetWidget.refresh(this@MesecApp) } }
    }
}

val CreationExtras.app get() = this[APPLICATION_KEY] as MesecApp
