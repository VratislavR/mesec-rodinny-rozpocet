package sk.rezo.mesec

import android.app.Application
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.room.Room
import sk.rezo.mesec.data.MesecDatabase
import sk.rezo.mesec.data.Plan
import sk.rezo.mesec.data.Repository

/** Ručný DI kontajner – pre jeden modul stačí, Hilt by bol navyše. */
class MesecApp : Application() {
    private val database by lazy { Room.databaseBuilder(this, MesecDatabase::class.java, "mesec.db").build() }
    val repository by lazy { Repository(database.dao(), Plan(this)) }
}

val CreationExtras.app get() = this[APPLICATION_KEY] as MesecApp
