package sk.rezo.mesec

import android.app.Application
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Density
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import sk.rezo.mesec.data.Account
import sk.rezo.mesec.data.Category
import sk.rezo.mesec.data.Fund
import sk.rezo.mesec.data.FundKind
import sk.rezo.mesec.data.Goal
import sk.rezo.mesec.data.Recurring
import sk.rezo.mesec.data.index
import sk.rezo.mesec.ui.CalculatorsScreen
import sk.rezo.mesec.ui.FundsContent
import sk.rezo.mesec.ui.InflationCalculator
import sk.rezo.mesec.ui.LatteCalculator
import sk.rezo.mesec.ui.RefinanceCalculator
import sk.rezo.mesec.ui.WageCalculator
import sk.rezo.mesec.data.PlanState
import sk.rezo.mesec.data.Txn
import sk.rezo.mesec.ui.FireCalculator
import sk.rezo.mesec.ui.GoalsContent
import sk.rezo.mesec.ui.HealthCalculator
import sk.rezo.mesec.ui.HomeActions
import sk.rezo.mesec.ui.HomeContent
import sk.rezo.mesec.ui.HousingCalculator
import sk.rezo.mesec.ui.LockScreen
import sk.rezo.mesec.ui.OnboardingScreen
import sk.rezo.mesec.ui.TransactionsContent
import sk.rezo.mesec.ui.TrendsContent
import sk.rezo.mesec.ui.theme.MesecTheme
import java.io.File
import java.time.YearMonth

/** Náhľady hlavných obrazoviek do app/build/screenshots (CI ich nahrá ako artefakt). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], application = Application::class, qualifiers = "sk-rSK-w360dp-h800dp-xxhdpi")
open class ScreenshotTest {
    @get:Rule val rule = createComposeRule()

    /** StoreAssetsTest ukladá tie isté obrazovky v rozmere pre Google Play inam. */
    protected open val outDir = "build/screenshots"

    private val month = YearMonth.of(2026, 12)

    // Vymyslené ukážkové sumy, nie údaje klienta.
    private val sample = listOf(
        Txn(1, 210000, Category.SALARY, month.atDay(1).toEpochDay()),
        Txn(2, 45000, Category.MORTGAGE, month.atDay(2).toEpochDay(), recurringId = 1),
        Txn(3, 21000, Category.INVESTING, month.atDay(2).toEpochDay(), "ETF", recurringId = 2),
        Txn(4, 3500, Category.LIFE_INSURANCE, month.atDay(3).toEpochDay(), recurringId = 3),
        Txn(5, 38000, Category.FOOD, month.atDay(5).toEpochDay()),
        Txn(6, 12000, Category.HOUSING, month.atDay(6).toEpochDay(), "energie"),
        Txn(7, 6500, Category.EATING_OUT, month.atDay(7).toEpochDay(), account = Account.SAVINGS),
        Txn(8, 9000, Category.KIDS, month.atDay(7).toEpochDay(), "krúžky"),
        Txn(9, 30000, Category.SAVING, month.atDay(8).toEpochDay(), account = Account.SAVINGS),
    )

    // Šesť predchádzajúcich mesiacov s mierne inými výdavkami pre graf vývoja
    private val history = sample + (1..6).flatMap { back ->
        val m = month.minusMonths(back.toLong())
        listOf(
            Txn(100L + back * 2, 205000, Category.SALARY, m.atDay(1).toEpochDay()),
            Txn(101L + back * 2, 150000L + back * 9000, Category.FOOD, m.atDay(10).toEpochDay()),
        )
    }

    private val plan = PlanState(
        incomeCents = 210000, reserveCents = 650000, onboarded = true,
        limits = mapOf(Category.FOOD to 40000L, Category.EATING_OUT to 8000L),
    )

    private val goals = listOf(
        Goal(1, "Dovolenka v Chorvátsku", targetCents = 250000, savedCents = 90000, deadline = month.plusMonths(6).atDay(1).toEpochDay()),
        Goal(2, "Nové auto", targetCents = 1500000, savedCents = 320000),
    )

    private val actions = HomeActions({}, {}, {}, {})

    // Vymyslené účty: ETF s prepojenou mesačnou investíciou (opakovaná platba 2) a III. pilier s príspevkom zamestnávateľa
    private val funds = listOf(
        Fund(1, "ETF portfólio", FundKind.INVESTMENT, 845_000, returnPct = 7.2, updated = month.atDay(1).toEpochDay()),
        Fund(2, "Doplnkové dôchodkové sporenie", FundKind.PILLAR3, 412_000, returnPct = 4.1, extraMonthlyCents = 2_000, updated = month.atDay(1).toEpochDay()),
    )
    private val recurring = listOf(
        Recurring(2, 21000, Category.INVESTING, 2, "ETF", month.plusMonths(1).index(), fundId = 1),
        Recurring(3, 3500, Category.PILLAR3, 3, "DDS", month.plusMonths(1).index(), fundId = 2),
    )

    protected fun shoot(name: String, dark: Boolean = false, content: @Composable () -> Unit) {
        rule.setContent { MesecTheme(dark = dark) { content() } }
        rule.waitForIdle()
        val dir = File(outDir).apply { mkdirs() }
        File(dir, "$name.png").outputStream().use {
            rule.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    @Test fun home() = shoot("1-prehlad") { HomeContent(month, sample, history, plan, goals, {}, actions, funds, recurring) }

    @Test fun homeDark() = shoot("1-prehlad-tmavy", dark = true) { HomeContent(month, sample, history, plan, goals, {}, actions) }

    /** Písmo na 200 % (nastavenie prístupnosti): nič sa nesmie orezať ani prekryť. */
    @Test fun homeLargeFont() = shoot("1-prehlad-velke-pismo") {
        val d = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(d.density, fontScale = 2f)) {
            HomeContent(month, sample, history, plan, goals, {}, actions)
        }
    }

    @Test fun transactions() = shoot("2-pohyby") { TransactionsContent(month, sample, {}, {}, {}, {}) }

    @Test fun housing() = shoot("3-byvanie") { HousingCalculator {} }

    @Test fun health() = shoot("4-financne-zdravie") { HealthCalculator {} }

    @Test fun fire() = shoot("5-fire") { FireCalculator {} }

    @Test fun onboarding() = shoot("6-sprievodca") { OnboardingScreen(PlanState()) {} }

    @Test fun onboardingMode() = shoot("6-sprievodca-rezim") { OnboardingScreen(PlanState(), initialStep = 1) {} }

    @Test fun goalsScreen() = shoot("7-ciele") { GoalsContent(goals, {}, {}, {}, { _, _ -> }, today = month.atDay(9)) }

    @Test fun trends() = shoot("8-vyvoj") { TrendsContent(history, month) {} }

    @Test fun lock() = shoot("9-zamok") { LockScreen {} }

    @Test fun fundsScreen() = shoot("10-sporenie-investicie") { FundsContent(funds, recurring, {}, { _, _ -> }, {}, today = month.atDay(9)) }

    @Test fun wage() = shoot("11-cista-mzda") { WageCalculator {} }

    @Test fun inflation() = shoot("12-inflacia") { InflationCalculator {} }

    @Test fun refinance() = shoot("13-refinancovanie") { RefinanceCalculator {} }

    @Test fun latte() = shoot("14-latte") { LatteCalculator {} }

    @Test fun calculators() = shoot("15-kalkulacky") { CalculatorsScreen {} }
}
