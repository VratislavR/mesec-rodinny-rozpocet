package sk.rezo.mesec.data

import androidx.annotation.StringRes
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow
import sk.rezo.mesec.R
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

/** Rozdelenie príjmu podľa pravidla 10/20/30/40, ktoré odporúča Anita Klimková. */
enum class Group(@param:StringRes val label: Int, val share: Int, val isLimit: Boolean) {
    INVEST(R.string.group_invest, 10, isLimit = false),
    SECURITY(R.string.group_security, 20, isLimit = false),
    LOANS(R.string.group_loans, 30, isLimit = true),
    SPENDING(R.string.group_spending, 40, isLimit = true),
}

/**
 * Sekcie, v ktorých používateľ vyberá kategóriu. group je skupina pravidla 10/20/30/40; podnikanie je mimo plánu.
 * Podľa Anity: 10 % len sporenie, investovanie patrí k zabezpečeniu príjmu, 30 % je bývanie (nájom aj hypotéka).
 */
enum class Section(@param:StringRes val label: Int, val group: Group?) {
    INCOME(R.string.income, null),
    SAVING(R.string.section_saving, Group.INVEST),
    INSURANCE(R.string.section_insurance, Group.SECURITY),
    LOANS(R.string.section_loans, Group.LOANS),
    ESSENTIALS(R.string.section_essentials, Group.SPENDING),
    LIFESTYLE(R.string.section_lifestyle, Group.SPENDING),
    BUSINESS(R.string.section_business, null),
}

/** Kategórie v poradí, v akom ich používateľ vidí. Názov enumu je uložený v databáze: premenovanie vyžaduje migráciu. */
enum class Category(@param:StringRes val label: Int, val section: Section) {
    SALARY(R.string.cat_salary, Section.INCOME),
    BUSINESS(R.string.cat_business, Section.INCOME),
    CHILD_BENEFIT(R.string.cat_child_benefit, Section.INCOME),
    BENEFITS(R.string.cat_benefits, Section.INCOME),
    PENSION(R.string.cat_pension, Section.INCOME),
    INVEST_INCOME(R.string.cat_invest_income, Section.INCOME),
    RENT_INCOME(R.string.cat_rent_income, Section.INCOME),
    PARENTAL(R.string.cat_parental, Section.INCOME),
    OTHER_INCOME(R.string.cat_other_income, Section.INCOME),

    SAVING(R.string.cat_saving, Section.SAVING),

    INVESTING(R.string.cat_investing, Section.INSURANCE),
    PILLAR3(R.string.cat_pillar3, Section.INSURANCE),
    LIFE_INSURANCE(R.string.cat_life_insurance, Section.INSURANCE),
    CAR_INSURANCE(R.string.cat_car_insurance, Section.INSURANCE),
    HOME_INSURANCE(R.string.cat_home_insurance, Section.INSURANCE),
    INSURANCE(R.string.cat_insurance, Section.INSURANCE),

    HOUSING(R.string.cat_housing, Section.LOANS),
    MORTGAGE(R.string.cat_mortgage, Section.LOANS),
    CONSUMER_LOAN(R.string.cat_consumer_loan, Section.LOANS),
    CAR_LOAN(R.string.cat_car_loan, Section.LOANS),
    LEASING(R.string.cat_leasing, Section.LOANS),
    CREDIT_CARD(R.string.cat_credit_card, Section.LOANS),
    OTHER_LOAN(R.string.cat_other_loan, Section.LOANS),

    FOOD(R.string.cat_food, Section.ESSENTIALS),
    DRUGSTORE(R.string.cat_drugstore, Section.ESSENTIALS),
    TRANSPORT(R.string.cat_transport, Section.ESSENTIALS),
    KIDS(R.string.cat_kids, Section.ESSENTIALS),
    HEALTH(R.string.cat_health, Section.ESSENTIALS),
    PHONE(R.string.cat_phone, Section.ESSENTIALS),
    CLOTHES(R.string.cat_clothes, Section.ESSENTIALS),
    PETS(R.string.cat_pets, Section.ESSENTIALS),
    OTHER(R.string.cat_other, Section.ESSENTIALS),

    EATING_OUT(R.string.cat_eating_out, Section.LIFESTYLE),
    SUBSCRIPTIONS(R.string.cat_subscriptions, Section.LIFESTYLE),
    HOBBIES(R.string.cat_hobbies, Section.LIFESTYLE),
    GIFTS(R.string.cat_gifts, Section.LIFESTYLE),
    TRAVEL(R.string.cat_travel, Section.LIFESTYLE),
    SELF_CARE(R.string.cat_self_care, Section.LIFESTYLE),
    OTHER_LIFESTYLE(R.string.cat_other_lifestyle, Section.LIFESTYLE),

    HEALTH_LEVY(R.string.cat_health_levy, Section.BUSINESS),
    SOCIAL_LEVY(R.string.cat_social_levy, Section.BUSINESS),
    TAXES(R.string.cat_taxes, Section.BUSINESS),
    BUSINESS_COSTS(R.string.cat_business_costs, Section.BUSINESS);

    val isIncome get() = section == Section.INCOME
    val group get() = section.group
}

/** Jeden pohyb. Suma v centoch, vždy kladná; smer určuje kategória. day = LocalDate.toEpochDay(). */
@Entity(tableName = "txn", indices = [Index("day")])
data class Txn(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val amountCents: Long,
    val category: Category,
    val day: Long,
    val note: String = "",
    /** Pohyb vytvorený z opakovanej platby (poistka, hypotéka, investícia…). */
    val recurringId: Long? = null,
    @ColumnInfo(defaultValue = "CARD") val account: Account = Account.CARD,
)

/** Odkiaľ boli náklady hradené. Názov enumu je uložený v databáze; hotovosť zrušila MIGRATION_3_4. */
enum class Account(@param:StringRes val label: Int) {
    CARD(R.string.account_card),
    SAVINGS(R.string.account_savings),
}

/**
 * Mesačne opakovaná platba; nextMonth = index mesiaca (rok × 12 + mesiac − 1) najbližšieho nezapísaného výskytu.
 * fundId: sporiaci alebo investičný účet, do ktorého platba posiela peniaze.
 */
@Entity(tableName = "recurring")
data class Recurring(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val amountCents: Long,
    val category: Category,
    val dayOfMonth: Int,
    val note: String = "",
    val nextMonth: Int,
    @ColumnInfo(defaultValue = "CARD") val account: Account = Account.CARD,
    val fundId: Long? = null,
)

/** Druh sporiaceho alebo investičného účtu; pri II. a III. pilieri sa dá zadať príspevok mimo vlastných platieb. */
enum class FundKind(@param:StringRes val label: Int, @param:StringRes val extraLabel: Int?) {
    SAVINGS(R.string.fund_savings, null),
    INVESTMENT(R.string.fund_investment, null),
    PILLAR2(R.string.fund_pillar2, R.string.fund_extra_pillar2),
    PILLAR3(R.string.fund_pillar3, R.string.fund_extra_pillar3),
}

/**
 * Sporiaci alebo investičný účet s hodnotou, ktorú používateľ prepisuje z výpisu.
 * returnPct = aktuálne ročné zhodnotenie v %; extraMonthlyCents = príspevok zo mzdy (II. pilier) alebo od zamestnávateľa (III. pilier).
 */
@Entity(tableName = "fund")
data class Fund(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val kind: FundKind,
    val valueCents: Long,
    val returnPct: Double = 0.0,
    val extraMonthlyCents: Long = 0,
    /** Deň poslednej aktualizácie hodnoty (LocalDate.toEpochDay()). */
    val updated: Long,
)

/**
 * Odhad hodnoty o rok: terajšia hodnota zhodnotená ročnou sadzbou a mesačné vklady (vlastné aj príspevky)
 * s mesačným úročením. Ilustrácia, nie záruka výnosu.
 */
fun Fund.valueInYear(monthlyCents: Long): Long {
    val r = returnPct / 100 / 12
    val growth = Math.pow(1 + r, 12.0)
    val deposits = if (r == 0.0) monthlyCents * 12.0 else monthlyCents * (growth - 1) / r
    return Math.round(valueCents * growth + deposits)
}

/** Cieľ sporenia (dovolenka, auto, rezerva…). deadline = LocalDate.toEpochDay() alebo null. */
@Entity(tableName = "goal")
data class Goal(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val targetCents: Long,
    // shortcut: vklady zvyšujú sumu priamo, zmazanie vkladu v Pohyboch ju neodráta; ak to bude vadiť, prepojiť cez goalId v txn
    val savedCents: Long = 0,
    val deadline: Long? = null,
)

/** Koľko treba mesačne odkladať, aby cieľ stihol termín; null bez termínu alebo po termíne. */
fun Goal.monthlyNeeded(today: LocalDate): Long? {
    val end = deadline?.let(LocalDate::ofEpochDay) ?: return null
    val months = ChronoUnit.MONTHS.between(YearMonth.from(today), YearMonth.from(end))
    if (months < 0) return null
    val left = (targetCents - savedCents).coerceAtLeast(0)
    return (left + months) / (months + 1) // vrátane aktuálneho mesiaca, zaokrúhlené nahor
}

fun YearMonth.index() = year * 12 + monthValue - 1
fun monthOf(index: Int): YearMonth = YearMonth.of(index / 12, index % 12 + 1)

/** Dátum výskytu v mesiaci; 31. sa v kratšom mesiaci posunie na posledný deň. */
fun occurrence(month: YearMonth, dayOfMonth: Int): LocalDate = month.atDay(minOf(dayOfMonth, month.lengthOfMonth()))

/** Mesiace od nextMonth, ktorých výskyt už nastal (do today vrátane). */
fun dueMonths(r: Recurring, today: LocalDate): List<YearMonth> =
    generateSequence(monthOf(r.nextMonth)) { it.plusMonths(1) }
        .takeWhile { !occurrence(it, r.dayOfMonth).isAfter(today) }
        .toList()

@Dao
abstract class TxnDao {
    @Query("SELECT * FROM txn WHERE day BETWEEN :from AND :to ORDER BY day DESC, id DESC")
    abstract fun observe(from: Long, to: Long): Flow<List<Txn>>

    @Query("SELECT * FROM txn ORDER BY day, id")
    abstract suspend fun all(): List<Txn>

    @Query("SELECT * FROM txn ORDER BY day DESC, id DESC")
    abstract fun observeAll(): Flow<List<Txn>>

    /** Naposledy použité kategórie, najnovšia prvá (rýchly výber vo formulári). */
    @Query("SELECT category FROM txn GROUP BY category ORDER BY MAX(id) DESC LIMIT 12")
    abstract suspend fun recentCategories(): List<Category>

    @Query("SELECT * FROM goal ORDER BY id")
    abstract fun observeGoals(): Flow<List<Goal>>

    @Query("SELECT * FROM goal")
    abstract suspend fun allGoals(): List<Goal>

    @Upsert
    abstract suspend fun upsertGoal(goal: Goal)

    @Delete
    abstract suspend fun deleteGoal(goal: Goal)

    @Query("SELECT * FROM fund ORDER BY kind, id")
    abstract fun observeFunds(): Flow<List<Fund>>

    @Query("SELECT * FROM fund")
    abstract suspend fun allFunds(): List<Fund>

    @Upsert
    abstract suspend fun upsertFund(fund: Fund): Long

    @Delete
    abstract suspend fun deleteFundRow(fund: Fund)

    @Query("UPDATE recurring SET fundId = NULL WHERE fundId = :fundId")
    abstract suspend fun unlinkAll(fundId: Long)

    @Query("UPDATE recurring SET fundId = :fundId WHERE id IN (:ids)")
    abstract suspend fun link(fundId: Long, ids: List<Long>)

    /** Uloží účet a nastaví, ktoré opakované platby doň posielajú peniaze (ostatné od neho odpojí). */
    @Transaction
    open suspend fun saveFund(fund: Fund, linked: List<Long>) {
        val id = upsertFund(fund).takeIf { it > 0 } ?: fund.id
        unlinkAll(id)
        if (linked.isNotEmpty()) link(id, linked)
    }

    /** Zmazanie účtu; opakované platby zostanú, len sa odpoja. */
    @Transaction
    open suspend fun deleteFund(fund: Fund) {
        unlinkAll(fund.id)
        deleteFundRow(fund)
    }

    @Query("DELETE FROM fund")
    abstract suspend fun clearFunds()

    @Insert
    abstract suspend fun insertFunds(list: List<Fund>)

    @Query("DELETE FROM txn")
    abstract suspend fun clearTxns()

    @Query("DELETE FROM recurring")
    abstract suspend fun clearRecurring()

    @Query("DELETE FROM goal")
    abstract suspend fun clearGoals()

    @Insert
    abstract suspend fun insertRecurringAll(list: List<Recurring>)

    @Insert
    abstract suspend fun insertGoals(list: List<Goal>)

    /** Obnova zo zálohy: všetko alebo nič, aby chybný súbor nezmazal údaje napoly. */
    @Transaction
    open suspend fun replaceAll(txns: List<Txn>, recurring: List<Recurring>, goals: List<Goal>, funds: List<Fund>) {
        clearTxns()
        clearRecurring()
        clearGoals()
        clearFunds()
        insertAll(txns)
        insertFunds(funds)
        insertRecurringAll(recurring)
        insertGoals(goals)
    }

    /** Vklad na cieľ: výdavok „Sporenie“ v rozpočte a vyššia nasporená suma. */
    @Transaction
    open suspend fun deposit(goal: Goal, txn: Txn) {
        upsert(txn)
        upsertGoal(goal.copy(savedCents = goal.savedCents + txn.amountCents))
    }

    @Query("SELECT * FROM txn WHERE id = :id")
    abstract suspend fun get(id: Long): Txn?

    @Upsert
    abstract suspend fun upsert(txn: Txn)

    @Delete
    abstract suspend fun delete(txn: Txn)

    @Query("SELECT * FROM recurring ORDER BY dayOfMonth, id")
    abstract fun observeRecurring(): Flow<List<Recurring>>

    @Query("SELECT * FROM recurring")
    abstract suspend fun allRecurring(): List<Recurring>

    @Insert
    abstract suspend fun insertRecurring(r: Recurring): Long

    @Update
    abstract suspend fun updateRecurring(r: Recurring)

    @Delete
    abstract suspend fun deleteRecurring(r: Recurring)

    @Insert
    abstract suspend fun insertAll(txns: List<Txn>)

    /** Zapíše všetky splatné výskyty opakovaných platieb; v transakcii, aby sa nič nezapísalo dvakrát. */
    @Transaction
    open suspend fun materialize(today: LocalDate) {
        for (r in allRecurring()) {
            val due = dueMonths(r, today)
            if (due.isEmpty()) continue
            insertAll(due.map { Txn(amountCents = r.amountCents, category = r.category, day = occurrence(it, r.dayOfMonth).toEpochDay(), note = r.note, recurringId = r.id, account = r.account) })
            updateRecurring(r.copy(nextMonth = due.last().index() + 1))
        }
    }
}

// Bez exportu schémy: debug a release KSP by naraz zapisovali ten istý JSON; migrácie overuje MigrationTest
@Database(entities = [Txn::class, Recurring::class, Goal::class, Fund::class], version = 4, exportSchema = false)
abstract class MesecDatabase : RoomDatabase() {
    abstract fun dao(): TxnDao
}

/** v2: kategórie podľa pripomienok Anity, „Sporenie na ciele“ a „Finančná rezerva“ sa zlúčili do „Sporenie“. */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        for (table in listOf("txn", "recurring")) {
            db.execSQL("UPDATE $table SET category = 'SAVING' WHERE category IN ('GOALS', 'RESERVE')")
        }
    }
}

/** v3: účty (doterajšie pohyby sú z bežného účtu) a ciele sporenia. Zhodu so schémou Roomu overuje MigrationTest. */
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        for (table in listOf("txn", "recurring")) {
            db.execSQL("ALTER TABLE `$table` ADD COLUMN `account` TEXT NOT NULL DEFAULT 'CARD'")
        }
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `goal` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, " +
                "`targetCents` INTEGER NOT NULL, `savedCents` INTEGER NOT NULL, `deadline` INTEGER)",
        )
    }
}

/** v4: hotovosť sa zrušila (pohyby prejdú na bežný účet), sporiace a investičné účty a ich prepojenie s opakovanými platbami. */
val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        for (table in listOf("txn", "recurring")) {
            db.execSQL("UPDATE `$table` SET account = 'CARD' WHERE account = 'CASH'")
        }
        db.execSQL("ALTER TABLE `recurring` ADD COLUMN `fundId` INTEGER")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `fund` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, " +
                "`kind` TEXT NOT NULL, `valueCents` INTEGER NOT NULL, `returnPct` REAL NOT NULL, " +
                "`extraMonthlyCents` INTEGER NOT NULL, `updated` INTEGER NOT NULL)",
        )
    }
}
