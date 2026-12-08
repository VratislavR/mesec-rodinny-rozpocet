package sk.rezo.mesec

import android.app.Application
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import sk.rezo.mesec.data.Category
import sk.rezo.mesec.data.PlanState
import sk.rezo.mesec.data.Txn
import sk.rezo.mesec.ui.FireCalculator
import sk.rezo.mesec.ui.HealthCalculator
import sk.rezo.mesec.ui.HomeContent
import sk.rezo.mesec.ui.HousingCalculator
import sk.rezo.mesec.ui.OnboardingScreen
import sk.rezo.mesec.ui.TransactionsContent
import sk.rezo.mesec.ui.theme.MesecTheme
import java.io.File
import java.time.YearMonth

/** Náhľady hlavných obrazoviek do app/build/screenshots (CI ich nahrá ako artefakt). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], application = Application::class, qualifiers = "sk-rSK-w360dp-h800dp-xxhdpi")
class ScreenshotTest {
    @get:Rule val rule = createComposeRule()

    private val month = YearMonth.of(2026, 12)

    // Vymyslené ukážkové sumy, nie údaje klienta.
    private val sample = listOf(
        Txn(1, 210000, Category.SALARY, month.atDay(1).toEpochDay()),
        Txn(2, 45000, Category.MORTGAGE, month.atDay(2).toEpochDay(), recurringId = 1),
        Txn(3, 21000, Category.INVESTING, month.atDay(2).toEpochDay(), "ETF", recurringId = 2),
        Txn(4, 3500, Category.LIFE_INSURANCE, month.atDay(3).toEpochDay(), recurringId = 3),
        Txn(5, 38000, Category.FOOD, month.atDay(5).toEpochDay()),
        Txn(6, 12000, Category.HOUSING, month.atDay(6).toEpochDay(), "energie"),
        Txn(7, 6500, Category.EATING_OUT, month.atDay(7).toEpochDay()),
        Txn(8, 9000, Category.KIDS, month.atDay(7).toEpochDay(), "krúžky"),
        Txn(9, 30000, Category.RESERVE, month.atDay(8).toEpochDay()),
    )
    private val plan = PlanState(incomeCents = 210000, reserveCents = 650000, onboarded = true)

    private fun shoot(name: String, dark: Boolean = false, content: @Composable () -> Unit) {
        rule.setContent { MesecTheme(dark = dark) { content() } }
        rule.waitForIdle()
        val dir = File("build/screenshots").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use {
            rule.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    @Test fun home() = shoot("1-prehlad") { HomeContent(month, sample, plan, {}, {}, {}, {}, {}) }

    @Test fun homeDark() = shoot("1-prehlad-tmavy", dark = true) { HomeContent(month, sample, plan, {}, {}, {}, {}, {}) }

    @Test fun transactions() = shoot("2-pohyby") { TransactionsContent(month, sample, {}, {}, {}, {}) }

    @Test fun housing() = shoot("3-byvanie") { HousingCalculator {} }

    @Test fun health() = shoot("4-financne-zdravie") { HealthCalculator {} }

    @Test fun fire() = shoot("5-fire") { FireCalculator {} }

    @Test fun onboarding() = shoot("6-sprievodca") { OnboardingScreen(PlanState()) {} }
}
