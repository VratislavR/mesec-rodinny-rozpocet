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
import sk.rezo.mesec.data.Calc
import sk.rezo.mesec.data.Category
import sk.rezo.mesec.data.Fund
import sk.rezo.mesec.data.FundKind
import sk.rezo.mesec.data.valueInYear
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
            Txn(2, 2350, Category.FOOD, day(dec, 3), "obchod", account = Account.SAVINGS),
        )
        val funds = listOf(
            Fund(7, "ETF", FundKind.INVESTMENT, 1_250_000, returnPct = -2.5, updated = day(dec, 9)),
            Fund(8, "DDS", FundKind.PILLAR3, 300_000, returnPct = 4.0, extraMonthlyCents = 2000, updated = day(dec, 1)),
        )
        val recurring = listOf(
            Recurring(3, 4500, Category.LIFE_INSURANCE, 5, "poistka", dec.plusMonths(1).index(), Account.SAVINGS),
            Recurring(6, 10000, Category.INVESTING, 10, "ETF", dec.plusMonths(1).index(), fundId = 7),
        )
        val goals = listOf(Goal(4, "Dovolenka", 200000, 50000, day(dec.plusMonths(6), 1)), Goal(5, "Rezerva", 300000))
        val plan = PlanState(incomeCents = 250000, reserveCents = 900000, limits = mapOf(Category.FOOD to 40000L))

        val b = parseBackup(toJson(txns, plan, recurring, goals, funds))

        assertEquals(txns, b.txns)
        assertEquals(recurring, b.recurring)
        assertEquals(goals, b.goals)
        assertEquals(funds, b.funds)
        assertEquals(250000L, b.plan.incomeCents)
        assertEquals(900000L, b.plan.reserveCents)
        assertEquals(mapOf(Category.FOOD to 40000L), b.plan.limits)
    }

    /** Záloha z 1.2 s hotovosťou a odkazom na neexistujúci účet sa obnoví: hotovosť → bežný účet, odkaz sa zahodí. */
    @Test fun oldBackupWithCash() {
        val b = parseBackup(
            """{"format":"mesec-export","version":2,"plan":{"incomeCents":0,"reserveCents":0},
               "transactions":[{"id":1,"date":"2026-12-01","category":"FOOD","amountCents":500,"note":"","recurringId":null,"account":"CASH"}],
               "recurring":[{"id":2,"category":"SAVING","amountCents":100,"dayOfMonth":1,"nextMonth":"2027-01","note":"","account":"CASH","fundId":99}]}""",
        )
        assertEquals(Account.CARD, b.txns.single().account)
        assertEquals(Account.CARD, b.recurring.single().account)
        assertNull(b.recurring.single().fundId)
    }

    @Test fun netWage2026() {
        // priemerná hrubá mzda: odvody 14,4 %, nezdaniteľná časť 497,23 €, daň 19 %
        val w = Calc.netWage(1707.0)
        assertEquals(160.46, w.social, 0.01)
        assertEquals(85.35, w.health, 0.01)
        assertEquals(183.15, w.tax, 0.01)
        assertEquals(1278.04, w.net, 0.01)
        // nižšia mzda: základ 856 €, daň 19 % z 358,77 €, plný bonus na dve deti ostane pod limitom 36 % základu
        val low = Calc.netWage(1000.0, kidsUnder15 = 2)
        assertEquals(68.17, low.tax, 0.01)
        assertEquals(200.0, low.bonus, 0.01)
        // vysoká mzda: nezdaniteľná časť klesne na 0 a bonus sa skráti na nulu
        val high = Calc.netWage(6000.0, kidsUnder15 = 1)
        assertEquals(0.0, high.allowance, 0.01)
        assertEquals(0.0, high.bonus, 0.01)
        assertTrue(high.tax > 0.25 * (high.gross - high.social - high.health - 3665.28))
    }

    @Test fun anitaCalculators() {
        // hodnoty z kalkulačiek na webe anitaklimkova.sk
        assertEquals(7440.94, Calc.afterInflation(10000.0, 3.0, 10), 0.01)
        assertEquals(13439.16, Calc.grown(10000.0, 3.0, 10), 0.01)
        assertEquals(10511.40, Calc.grown(10000.0, 0.5, 10), 0.01)
        assertEquals(152.08, Calc.latteMonthly(2.5, 2.0, 0), 0.001)
        val r = Calc.refinance(100000.0, 15, 4.5, 3.0, 1250.0)
        assertEquals(764.99, r.oldPayment, 0.01)
        assertEquals(690.58, r.newPayment, 0.01)
        assertEquals((r.oldPayment - r.newPayment) * 180, r.saving, 0.001)
        assertEquals(r.saving - 1250, r.savingAfterCosts, 0.001)
    }

    @Test fun fundInYear() {
        val f = Fund(name = "Sporiaci", kind = FundKind.SAVINGS, valueCents = 100_000, returnPct = 0.0, updated = 0)
        assertEquals(100_000L + 12 * 5_000, f.valueInYear(5_000))
        val grown = f.copy(returnPct = 12.0).valueInYear(0)
        assertEquals(112_683L, grown) // 1 000 € pri 1 % mesačne počas 12 mesiacov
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
