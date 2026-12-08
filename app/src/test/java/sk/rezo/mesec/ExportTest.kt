package sk.rezo.mesec

import android.app.Application
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import sk.rezo.mesec.data.Category
import sk.rezo.mesec.data.PlanState
import sk.rezo.mesec.data.Recurring
import sk.rezo.mesec.data.Txn
import sk.rezo.mesec.data.index
import sk.rezo.mesec.data.toJson
import java.time.LocalDate
import java.time.YearMonth

// org.json je v unit testoch len kostra Androidu, preto Robolectric.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class ExportTest {
    @Test fun jsonContainsEverything() {
        val day = LocalDate.of(2026, 12, 5).toEpochDay()
        val json = JSONObject(
            toJson(
                listOf(Txn(7, 4500, Category.LIFE_INSURANCE, day, "poistka", recurringId = 3), Txn(8, 150000, Category.SALARY, day)),
                PlanState(incomeCents = 250000, reserveCents = 900000),
                listOf(Recurring(3, 4500, Category.LIFE_INSURANCE, 5, "poistka", YearMonth.of(2027, 1).index())),
            ),
        )
        assertEquals("mesec-export", json.getString("format"))
        assertEquals(250000L, json.getJSONObject("plan").getLong("incomeCents"))
        assertEquals("2027-01", json.getJSONArray("recurring").getJSONObject(0).getString("nextMonth"))
        val t = json.getJSONArray("transactions")
        assertEquals("2026-12-05", t.getJSONObject(0).getString("date"))
        assertEquals("SECURITY", t.getJSONObject(0).getString("group"))
        assertEquals("INSURANCE", t.getJSONObject(0).getString("section"))
        assertEquals(3L, t.getJSONObject(0).getLong("recurringId"))
        assertEquals("income", t.getJSONObject(1).getString("type"))
        assertTrue(t.getJSONObject(1).isNull("group"))
    }
}
