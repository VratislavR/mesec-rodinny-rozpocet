package sk.rezo.mesec

import android.app.Application
import org.json.JSONException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import sk.rezo.mesec.data.Account
import sk.rezo.mesec.data.Category
import sk.rezo.mesec.data.Goal
import sk.rezo.mesec.data.PlanState
import sk.rezo.mesec.data.Recurring
import sk.rezo.mesec.data.Txn
import sk.rezo.mesec.data.decodeLimits
import sk.rezo.mesec.data.encodeLimits
import sk.rezo.mesec.data.index
import sk.rezo.mesec.data.limitStatus
import sk.rezo.mesec.data.monthlyNeeded
import sk.rezo.mesec.data.monthlyTotals
import sk.rezo.mesec.data.parseBackup
import sk.rezo.mesec.data.searchKey
import sk.rezo.mesec.data.toJson
import sk.rezo.mesec.data.yearlyTotals
import java.time.LocalDate
import java.time.YearMonth

// Robolectric kvôli org.json v zálohe; ostatné testy sú čistá logika.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class FeatureTest {
    private val dec = YearMonth.of(2026, 12)
    private fun day(m: YearMonth, d: Int) = m.atDay(d).toEpochDay()

    @Test fun backupRoundTrip() {
        val txns = listOf(
            Txn(1, 150000, Category.SALARY, day(dec, 1)),
            Txn(2, 2350, Category.FOOD, day(dec, 3), "obchod", account = Account.CASH),
        )
        val recurring = listOf(Recurring(3, 4500, Category.LIFE_INSURANCE, 5, "poistka", dec.plusMonths(1).index(), Account.SAVINGS))
        val goals = listOf(Goal(4, "Dovolenka", 200000, 50000, day(dec.plusMonths(6), 1)), Goal(5, "Rezerva", 300000))
        val plan = PlanState(incomeCents = 250000, reserveCents = 900000, limits = mapOf(Category.FOOD to 40000L))

        val b = parseBackup(toJson(txns, plan, recurring, goals))

        assertEquals(txns, b.txns)
        assertEquals(recurring, b.recurring)
        assertEquals(goals, b.goals)
        assertEquals(250000L, b.plan.incomeCents)
        assertEquals(900000L, b.plan.reserveCents)
        assertEquals(mapOf(Category.FOOD to 40000L), b.plan.limits)
    }

    @Test fun backupRejectsForeignFile() {
        assertThrows { parseBackup("""{"format":"iny-program","version":1}""") }
        assertThrows { parseBackup("nie je json") }
        assertThrows { parseBackup("""{"format":"mesec-export","version":2,"transactions":[{"category":"FOOD","amountCents":-5,"date":"2026-12-01"}]}""") }
    }

    private fun assertThrows(block: () -> Unit) {
        val failed = try {
            block()
            false
        } catch (_: IllegalArgumentException) {
            true
        } catch (_: JSONException) {
            true
        } catch (_: java.time.DateTimeException) {
            true
        }
        assertTrue("neplatná záloha mala byť odmietnutá", failed)
    }

    @Test fun limits() {
        assertEquals(mapOf(Category.FOOD to 30000L, Category.EATING_OUT to 8000L), decodeLimits(encodeLimits(mapOf(Category.FOOD to 30000L, Category.EATING_OUT to 8000L))))
        assertEquals(emptyMap<Category, Long>(), decodeLimits(null))
        val txns = listOf(Txn(1, 25000, Category.FOOD, day(dec, 2)), Txn(2, 9000, Category.EATING_OUT, day(dec, 2)))
        val s = limitStatus(txns, mapOf(Category.FOOD to 30000L, Category.EATING_OUT to 8000L))
        assertEquals(Category.EATING_OUT, s.first().category)
        assertTrue(s.first().over)
        assertTrue(s.last().near)
        assertFalse(s.last().over)
    }

    @Test fun trends() {
        val txns = listOf(
            Txn(1, 100000, Category.SALARY, day(dec, 1)),
            Txn(2, 40000, Category.FOOD, day(dec, 2)),
            Txn(3, 30000, Category.FOOD, day(dec.minusMonths(2), 2)),
            Txn(4, 5000, Category.FOOD, day(YearMonth.of(2025, 5), 2)),
        )
        val m = monthlyTotals(txns, dec, 3)
        assertEquals(listOf(dec.minusMonths(2), dec.minusMonths(1), dec), m.map { it.first })
        assertEquals(30000L, m[0].second.expenses)
        assertEquals(0L, m[1].second.expenses)
        assertEquals(60000L, m[2].second.balance)
        assertEquals(listOf("2026", "2025"), yearlyTotals(txns).map { it.label })
    }

    @Test fun goalMonthlyNeeded() {
        val today = LocalDate.of(2026, 12, 9)
        // 1 500 € chýba, 6 mesiacov do júna vrátane decembra = 7 vkladov, zaokrúhlené nahor
        assertEquals(21429L, Goal(name = "Auto", targetCents = 200000, savedCents = 50000, deadline = LocalDate.of(2027, 6, 1).toEpochDay()).monthlyNeeded(today))
        assertNull(Goal(name = "Bez termínu", targetCents = 100).monthlyNeeded(today))
        assertNull(Goal(name = "Po termíne", targetCents = 100, deadline = LocalDate.of(2026, 1, 1).toEpochDay()).monthlyNeeded(today))
    }

    @Test fun searchIgnoresDiacritics() {
        assertEquals("kavicky s anitou", searchKey("Kávičky s Anitou"))
        assertTrue(searchKey("Potraviny a drogéria").contains(searchKey("DROGERIA")))
    }
}
