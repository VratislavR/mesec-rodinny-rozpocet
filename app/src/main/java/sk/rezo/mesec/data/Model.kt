package sk.rezo.mesec.data

import androidx.annotation.StringRes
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
import kotlinx.coroutines.flow.Flow
import sk.rezo.mesec.R
import java.time.LocalDate
import java.time.YearMonth

/** Rozdelenie príjmu podľa pravidla 10/20/30/40, ktoré odporúča Anita Klimková. */
enum class Group(@param:StringRes val label: Int, val share: Int, val isLimit: Boolean) {
    INVEST(R.string.group_invest, 10, isLimit = false),
    SECURITY(R.string.group_security, 20, isLimit = false),
    LOANS(R.string.group_loans, 30, isLimit = true),
    SPENDING(R.string.group_spending, 40, isLimit = true),
}

/** Kategórie podľa šablóny rodinného rozpočtu; group == null znamená príjem. Názov enumu je uložený v databáze. */
enum class Category(@param:StringRes val label: Int, val group: Group?) {
    SALARY(R.string.cat_salary, null),
    BUSINESS(R.string.cat_business, null),
    BENEFITS(R.string.cat_benefits, null),
    RENT_INCOME(R.string.cat_rent_income, null),
    INVEST_INCOME(R.string.cat_invest_income, null),
    OTHER_INCOME(R.string.cat_other_income, null),

    INVESTING(R.string.cat_investing, Group.INVEST),
    GOALS(R.string.cat_goals, Group.INVEST),

    RESERVE(R.string.cat_reserve, Group.SECURITY),
    LIFE_INSURANCE(R.string.cat_life_insurance, Group.SECURITY),
    INSURANCE(R.string.cat_insurance, Group.SECURITY),
    TAXES(R.string.cat_taxes, Group.SECURITY),

    MORTGAGE(R.string.cat_mortgage, Group.LOANS),
    CONSUMER_LOAN(R.string.cat_consumer_loan, Group.LOANS),
    CAR_LOAN(R.string.cat_car_loan, Group.LOANS),
    CREDIT_CARD(R.string.cat_credit_card, Group.LOANS),
    OTHER_LOAN(R.string.cat_other_loan, Group.LOANS),

    HOUSING(R.string.cat_housing, Group.SPENDING),
    FOOD(R.string.cat_food, Group.SPENDING),
    TRANSPORT(R.string.cat_transport, Group.SPENDING),
    KIDS(R.string.cat_kids, Group.SPENDING),
    HEALTH(R.string.cat_health, Group.SPENDING),
    PHONE(R.string.cat_phone, Group.SPENDING),
    EATING_OUT(R.string.cat_eating_out, Group.SPENDING),
    SUBSCRIPTIONS(R.string.cat_subscriptions, Group.SPENDING),
    HOBBIES(R.string.cat_hobbies, Group.SPENDING),
    SELF_CARE(R.string.cat_self_care, Group.SPENDING),
    CLOTHES(R.string.cat_clothes, Group.SPENDING),
    GIFTS(R.string.cat_gifts, Group.SPENDING),
    PETS(R.string.cat_pets, Group.SPENDING),
    TRAVEL(R.string.cat_travel, Group.SPENDING),
    BUSINESS_COSTS(R.string.cat_business_costs, Group.SPENDING),
    OTHER(R.string.cat_other, Group.SPENDING);

    val isIncome get() = group == null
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
)

/** Mesačne opakovaná platba; nextMonth = index mesiaca (rok × 12 + mesiac − 1) najbližšieho nezapísaného výskytu. */
@Entity(tableName = "recurring")
data class Recurring(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val amountCents: Long,
    val category: Category,
    val dayOfMonth: Int,
    val note: String = "",
    val nextMonth: Int,
)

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
            insertAll(due.map { Txn(amountCents = r.amountCents, category = r.category, day = occurrence(it, r.dayOfMonth).toEpochDay(), note = r.note, recurringId = r.id) })
            updateRecurring(r.copy(nextMonth = due.last().index() + 1))
        }
    }
}

@Database(entities = [Txn::class, Recurring::class], version = 1)
abstract class MesecDatabase : RoomDatabase() {
    abstract fun dao(): TxnDao
}
