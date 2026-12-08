package sk.rezo.mesec

import android.app.Application
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.room.Room
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import sk.rezo.mesec.data.MIGRATION_1_2
import sk.rezo.mesec.data.MesecDatabase
import sk.rezo.mesec.data.Plan
import sk.rezo.mesec.data.Repository

/** Ručný DI kontajner – pre jeden modul stačí, Hilt by bol navyše. */
class MesecApp : Application() {
    val plan by lazy { Plan(this) }
    private val database by lazy { Room.databaseBuilder(this, MesecDatabase::class.java, "mesec.db").addMigrations(MIGRATION_1_2).build() }
    val repository by lazy { Repository(database.dao(), plan) }

    override fun onCreate() {
        super.onCreate()
        // Pri štarte procesu obnov uložený alarm; pri zmene spôsobu používania naplánuj nový termín.
        MainScope().launch {
            var first = true
            plan.state.map { it.mode }.distinctUntilChanged().collect {
                Reminders.sync(this@MesecApp, plan, reset = !first)
                first = false
            }
        }
    }
}

val CreationExtras.app get() = this[APPLICATION_KEY] as MesecApp
