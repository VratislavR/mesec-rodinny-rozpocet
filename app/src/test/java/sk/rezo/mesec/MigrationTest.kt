package sk.rezo.mesec

import android.app.Application
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import sk.rezo.mesec.data.Account
import sk.rezo.mesec.data.Goal
import sk.rezo.mesec.data.MIGRATION_1_2
import sk.rezo.mesec.data.MIGRATION_2_3
import sk.rezo.mesec.data.MesecDatabase

/** Databáza z verzie 1.1.0 (schéma 2) sa musí otvoriť vo verzii 3 bez straty údajov; Room pri otvorení overí schému. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class MigrationTest {
    @Test fun v2DatabaseMigratesToV3() {
        val context = RuntimeEnvironment.getApplication()
        val file = context.getDatabasePath("migration-test.db").apply { parentFile?.mkdirs(); delete() }
        // Presne DDL, ktoré Room vygeneroval pre schému 2
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `txn` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `amountCents` INTEGER NOT NULL, " +
                    "`category` TEXT NOT NULL, `day` INTEGER NOT NULL, `note` TEXT NOT NULL, `recurringId` INTEGER)",
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_txn_day` ON `txn` (`day`)")
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `recurring` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `amountCents` INTEGER NOT NULL, " +
                    "`category` TEXT NOT NULL, `dayOfMonth` INTEGER NOT NULL, `note` TEXT NOT NULL, `nextMonth` INTEGER NOT NULL)",
            )
            db.execSQL("INSERT INTO txn (amountCents, category, day, note, recurringId) VALUES (1500, 'FOOD', 20000, 'chlieb', NULL)")
            db.execSQL("INSERT INTO recurring (amountCents, category, dayOfMonth, note, nextMonth) VALUES (4500, 'LIFE_INSURANCE', 5, 'poistka', 24300)")
            db.version = 2
        }
        val room = Room.databaseBuilder(context, MesecDatabase::class.java, file.absolutePath)
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
            .allowMainThreadQueries()
            .build()
        try {
            runBlocking {
                val dao = room.dao()
                val txn = dao.observeAll().first().single()
                assertEquals(1500L, txn.amountCents)
                assertEquals(Account.CARD, txn.account)
                dao.upsertGoal(Goal(name = "Dovolenka", targetCents = 100000))
                assertEquals("Dovolenka", dao.allGoals().single().name)
            }
        } finally {
            room.close()
        }
    }
}
