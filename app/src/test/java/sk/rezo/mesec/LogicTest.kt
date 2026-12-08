package sk.rezo.mesec

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import sk.rezo.mesec.data.Calc
import sk.rezo.mesec.data.Category
import sk.rezo.mesec.data.CsvLabels
import sk.rezo.mesec.data.Group
import sk.rezo.mesec.data.Recurring
import sk.rezo.mesec.data.Txn
import sk.rezo.mesec.data.UsageMode
import sk.rezo.mesec.data.categoryTotals
import sk.rezo.mesec.data.dueMonths
import sk.rezo.mesec.data.index
import sk.rezo.mesec.data.occurrence
import sk.rezo.mesec.data.parseCents
import sk.rezo.mesec.data.summarize
import sk.rezo.mesec.data.target
import sk.rezo.mesec.data.toCsv
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth

class LogicTest {
    private fun values(vararg p: Pair<String, Double>): (String) -> Double = p.toMap().let { m -> { m[it] ?: 0.0 } }

    @Test fun housingMatchesWebDefaults() {
        val v = values("electricity" to 60.0, "gas" to 40.0, "water" to 15.0, "sewage" to 10.0, "insurance" to 120.0, "internet" to 25.0, "waste" to 60.0)
        assertEquals(165.0, Calc.housing(flat = true, owner = true, loan = false, v).sum(), 1e-9)
        // Nájomník platí nájom, nie daň ani splátku.
        val tenant = Calc.housing(flat = false, owner = false, loan = true, values("rent" to 500.0, "tax" to 120.0, "installment" to 300.0))
        assertEquals(500.0, tenant[0], 1e-9)
    }

    @Test fun carMatchesWebDefaults() {
        val v = values(
            "pzp" to 180.0, "tyreChange" to 60.0, "fuel" to 120.0, "vignette" to 50.0, "service" to 200.0, "maintenance" to 80.0,
            "cleaning" to 10.0, "stk" to 50.0, "fluids" to 20.0, "price" to 15000.0, "residual" to 2000.0, "installment" to 250.0,
        )
        assertEquals(294.583, Calc.car(cash = true, years = 10, v).sum(), 0.001)
        assertEquals(250.0, Calc.car(cash = false, years = 10, v).last(), 1e-9)
        assertEquals(0.25, Calc.costPerKm(250.0, 12000), 1e-9)
    }

    @Test fun fireRent() {
        val r = Calc.rent(800.0, 25, 8.0, 15)
        assertEquals(240000.0, r.needed, 1e-6)
        assertEquals(693.57, r.monthly, 0.1)
        assertEquals(1000.0, Calc.monthlySaving(120000.0, 0.0, 10), 1e-9)
        assertEquals(240000.0, Calc.fireNumber(800.0), 1e-6)
    }

    @Test fun healthLevels() {
        assertEquals(1, Calc.healthLevel(1000.0, 1200.0, 0.0, 0.0, 0.0))
        assertEquals(2, Calc.healthLevel(2000.0, 1500.0, 500.0, 0.0, 0.0))
        assertEquals(3, Calc.healthLevel(2000.0, 1500.0, 3000.0, 0.0, 0.0))
        assertEquals(4, Calc.healthLevel(2000.0, 1500.0, 6000.0, 0.0, 0.0))
        assertEquals(5, Calc.healthLevel(2000.0, 1500.0, 6000.0, 20000.0, 0.0))
        assertEquals(6, Calc.healthLevel(2000.0, 1500.0, 6000.0, 0.0, 1200.0))
        assertEquals(7, Calc.healthLevel(2000.0, 1500.0, 6000.0, 0.0, 2000.0))
    }

    @Test fun healthRatios() {
        val r = Calc.healthRatios(2000.0, 1500.0, 6000.0, 0.0, 0.0, 0.0, housing = 500.0, loans = 800.0)
        assertEquals(Calc.Status.OK, r[0].status) // 4 mesiace rezervy
        assertEquals(Calc.Status.BAD, r[1].status) // 40 % dlhy
        assertEquals(Calc.Status.OK, r[2].status) // 25 % bývanie
        assertEquals(Calc.Status.OK, r[3].status) // 25 % sporenie
        assertEquals(Calc.Status.BAD, r[4].status)
        assertEquals(Calc.Status.WARN, r[5].status) // 6000 € = 3 príjmy
    }

    @Test fun parseCentsHandlesSlovakInput() {
        assertEquals(123456L, parseCents("1 234,56"))
        assertEquals(1250L, parseCents("12.5"))
        assertEquals(1L, parseCents("0,005"))
        assertNull(parseCents(""))
        assertNull(parseCents("-5"))
        assertNull(parseCents("abc"))
    }

    private val day = LocalDate.of(2026, 12, 1).toEpochDay()
    private val sample = listOf(
        Txn(1, 200000, Category.SALARY, day),
        Txn(2, 30000, Category.FOOD, day),
        Txn(3, 10000, Category.FOOD, day, note = "trh; \"bio\""),
        Txn(4, 60000, Category.MORTGAGE, day),
        Txn(5, 20000, Category.INVESTING, day),
    )

    @Test fun summaryAndCategories() {
        val s = summarize(sample)
        assertEquals(200000L, s.income)
        assertEquals(120000L, s.expenses)
        assertEquals(80000L, s.balance)
        assertEquals(40000L, s.byGroup[Group.SPENDING])
        assertEquals(60000L, Group.LOANS.target(200000))
        val totals = categoryTotals(sample)
        assertEquals(listOf(Category.MORTGAGE, Category.FOOD, Category.INVESTING), totals.map { it.category })
        assertEquals(2, totals[1].count)
        // Odvody z podnikania sú výdavok, ale mimo plánu 10/20/30/40.
        val withLevy = summarize(sample + Txn(6, 50000, Category.SOCIAL_LEVY, day))
        assertEquals(170000L, withLevy.expenses)
        assertEquals(120000L, withLevy.byGroup.values.sum())
    }

    @Test fun reminderTimes() {
        val evening = LocalDateTime.of(2026, 12, 8, 21, 0)
        assertEquals(LocalDateTime.of(2026, 12, 9, 20, 0), Reminders.next(UsageMode.DAILY, evening))
        assertEquals(LocalDateTime.of(2026, 12, 8, 20, 0), Reminders.next(UsageMode.DAILY, evening.withHour(9)))
        assertEquals(LocalDateTime.of(2027, 6, 8, 18, 0), Reminders.next(UsageMode.HALF_YEAR, evening))
        assertEquals(LocalDateTime.of(2027, 12, 8, 18, 0), Reminders.next(UsageMode.YEARLY, evening))
    }

    @Test fun csvForSlovakExcel() {
        val csv = toCsv(sample, CsvLabels({ it.name }, { it.name }, "Príjem", "Výdavok"))
        assertTrue(csv.startsWith(0xFEFF.toChar() + "Dátum;"))
        val lines = csv.split("\r\n")
        assertEquals("1.12.2026;Príjem;INCOME;SALARY;2000,00;", lines[1])
        assertEquals("1.12.2026;Výdavok;ESSENTIALS;FOOD;-100,00;\"trh; \"\"bio\"\"\"", lines[3])
    }

    @Test fun recurringOccurrences() {
        assertEquals(LocalDate.of(2027, 2, 28), occurrence(YearMonth.of(2027, 2), 31))
        val r = Recurring(1, 5000, Category.LIFE_INSURANCE, 15, nextMonth = YearMonth.of(2026, 10).index())
        assertEquals(
            listOf(YearMonth.of(2026, 10), YearMonth.of(2026, 11)),
            dueMonths(r, LocalDate.of(2026, 12, 14)),
        )
        assertEquals(3, dueMonths(r, LocalDate.of(2026, 12, 15)).size)
        assertTrue(dueMonths(r, LocalDate.of(2026, 10, 1)).isEmpty())
    }
}
