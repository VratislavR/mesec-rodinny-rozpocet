package sk.rezo.mesec.data

import kotlin.math.pow

/**
 * Vzorce kalkulačiek z anitaklimkova.sk (stav 12/2026), aby appka počítala rovnako ako web.
 * v(kľúč) vráti hodnotu poľa alebo 0. Všetky výsledky sú mesačné sumy v eurách.
 */
object Calc {
    /** Bývanie: splátky a poplatky, energie, poistenie, internet a TV, odpad, údržba a ostatné. */
    fun housing(flat: Boolean, owner: Boolean, loan: Boolean, v: (String) -> Double): List<Double> {
        var payments = if (owner) {
            v("tax") / 12 + (if (loan) v("installment") else 0.0) + (if (flat) v("fund") else 0.0)
        } else {
            v("rent")
        }
        if (flat) payments += v("association")
        return listOf(
            payments,
            v("electricity") + v("gas") + v("heating") + v("water") + v("sewage"),
            v("insurance") / 12,
            v("internet"),
            v("waste") / 12,
            v("maintenance") / 12 + v("other"),
        )
    }

    /** Auto: poistenie, pneumatiky, palivo, servis, poplatky, amortizácia (alebo splátka pri úvere). */
    fun car(cash: Boolean, years: Int, v: (String) -> Double): List<Double> = listOf(
        (v("pzp") + v("casco")) / 12,
        v("tyreChange") * 2 / 12 + v("tyres") / 12,
        v("fuel"),
        (v("service") + v("maintenance")) / 12,
        v("vignette") / 12 + v("cleaning") + v("parking") + v("stk") / 24 + v("fluids") / 12 + v("other"),
        if (cash) (v("price") - v("residual")).coerceAtLeast(0.0) / years.coerceAtLeast(1) / 12 else v("installment"),
    )

    fun costPerKm(monthlyTotal: Double, kmPerYear: Int) = if (kmPerYear > 0) monthlyTotal * 12 / kmPerYear else 0.0

    data class Rent(val needed: Double, val monthly: Double)

    /** Dôchodková renta: potrebná suma (renta bez úročenia počas výplaty) a mesačný vklad. */
    fun rent(monthlyRent: Double, payoutYears: Int, annualReturnPct: Double, yearsToSave: Int): Rent {
        val needed = monthlyRent * 12 * payoutYears
        return Rent(needed, monthlySaving(needed, annualReturnPct, yearsToSave))
    }

    /** Pravidlo 4 %: majetok, z ktorého sa dá ročne vyberať 4 % a pokryť výdavky. */
    fun fireNumber(monthlyIncome: Double) = monthlyIncome * 12 / 0.04

    /** Mesačný vklad, ktorý pri mesačnom úročení narastie na target za years rokov. */
    fun monthlySaving(target: Double, annualReturnPct: Double, years: Int): Double {
        val n = years * 12
        if (n <= 0) return target
        val r = annualReturnPct / 100 / 12
        return if (r == 0.0) target / n else target * r / ((1 + r).pow(n) - 1)
    }

    /** Úroveň finančného zdravia 1 až 7, rovnaké hranice ako na webe. */
    fun healthLevel(income: Double, expenses: Double, savings: Double, investments: Double, passive: Double): Int {
        val reserve = if (expenses > 0) savings / expenses else 0.0
        val passiveShare = if (income > 0) passive / income else 0.0
        return when {
            income - expenses < 0 -> 1
            reserve < 1 -> 2
            reserve < 3 -> 3
            passiveShare < 0.1 && investments < income * 6 -> 4
            passiveShare < 0.5 -> 5
            passiveShare < 1.0 -> 6
            else -> 7
        }
    }

    enum class Status { OK, WARN, BAD }
    enum class RatioKind { RESERVE, DEBT, HOUSING, SAVING, PASSIVE, WEALTH }
    data class Ratio(val kind: RatioKind, val value: Double, val status: Status)

    /** Šesť ukazovateľov: rezerva v mesiacoch, dlh/príjem %, bývanie/príjem %, sporenie %, pasívny príjem %, majetok €. */
    fun healthRatios(
        income: Double, expenses: Double, savings: Double, property: Double,
        investments: Double, passive: Double, housing: Double, loans: Double,
    ): List<Ratio> {
        fun pct(x: Double) = if (income > 0) x / income * 100 else 0.0
        val reserve = if (expenses > 0) savings / expenses else 0.0
        val debt = pct(loans)
        val home = pct(housing)
        val saving = if (income - expenses > 0) pct(income - expenses) else 0.0
        val pass = pct(passive)
        val wealth = savings + property + investments
        fun up(x: Double, ok: Double, warn: Double) = if (x >= ok) Status.OK else if (x >= warn) Status.WARN else Status.BAD
        fun down(x: Double, ok: Double, warn: Double) = if (x <= ok) Status.OK else if (x <= warn) Status.WARN else Status.BAD
        return listOf(
            Ratio(RatioKind.RESERVE, reserve, up(reserve, 3.0, 1.0)),
            Ratio(RatioKind.DEBT, debt, down(debt, 20.0, 35.0)),
            Ratio(RatioKind.HOUSING, home, down(home, 30.0, 40.0)),
            Ratio(RatioKind.SAVING, saving, up(saving, 20.0, 10.0)),
            Ratio(RatioKind.PASSIVE, pass, up(pass, 50.0, 10.0)),
            Ratio(RatioKind.WEALTH, wealth, up(wealth, income * 12, income * 3)),
        )
    }

    // ---------- Hrubá mzda na čistú (zamestnanec, pravidlá 2026) ----------

    /**
     * Parametre roka 2026: životné minimum 284,13 €, odvody zamestnanca 9,4 % sociálne (strop 16 764 €)
     * a 5 % zdravotné, nezdaniteľná časť 497,23 € mesačne, pásma dane 19/25/30/35 %.
     * Zdroj: Finančná správa SR, Sociálna poisťovňa. Pri zmene zákona treba upraviť len tento blok.
     */
    private const val SOCIAL = 0.094
    private const val HEALTH = 0.05
    private const val SOCIAL_CAP = 16_764.0
    private const val ALLOWANCE = 5_966.73 / 12
    private const val ALLOWANCE_FULL_UP_TO = 26_083.13 / 12
    private const val ALLOWANCE_BASE = 14_661.11 / 12
    private val TAX_BANDS = listOf(43_983.32 / 12 to 0.19, 60_349.21 / 12 to 0.25, 75_010.32 / 12 to 0.30, Double.MAX_VALUE to 0.35)
    private const val BONUS_UNDER_15 = 100.0
    private const val BONUS_15_TO_18 = 50.0
    private const val BONUS_REDUCTION_FROM = 2_286.0

    data class Wage(
        val gross: Double,
        val social: Double,
        val health: Double,
        val allowance: Double,
        val tax: Double,
        val bonus: Double,
    ) {
        val net get() = gross - social - health - tax + bonus
    }

    /** Mesačná čistá mzda; daňový bonus sa kráti o 1/10 základu nad 2 286 € a je obmedzený percentom základu podľa počtu detí. */
    fun netWage(gross: Double, kidsUnder15: Int = 0, kids15to18: Int = 0): Wage {
        val social = minOf(gross, SOCIAL_CAP) * SOCIAL
        val health = gross * HEALTH
        val base = (gross - social - health).coerceAtLeast(0.0)
        val allowance = if (base <= ALLOWANCE_FULL_UP_TO) ALLOWANCE else (ALLOWANCE_BASE - base / 3).coerceAtLeast(0.0)
        val taxable = (base - allowance).coerceAtLeast(0.0)
        var tax = 0.0
        var lower = 0.0
        for ((upper, rate) in TAX_BANDS) {
            if (taxable > lower) tax += (minOf(taxable, upper) - lower) * rate
            lower = upper
        }
        val kids = kidsUnder15 + kids15to18
        val reduction = ((base - BONUS_REDUCTION_FROM) / 10).coerceAtLeast(0.0)
        val perChild = (BONUS_UNDER_15 - reduction).coerceAtLeast(0.0) * kidsUnder15 + (BONUS_15_TO_18 - reduction).coerceAtLeast(0.0) * kids15to18
        // limit 29 % základu pri jednom dieťati, každé ďalšie +7 %, najviac 64 % pri šiestich a viac
        val bonus = if (kids == 0) 0.0 else minOf(perChild, base * (0.22 + 0.07 * minOf(kids, 6)))
        return Wage(gross, social, health, allowance, tax, bonus)
    }

    // ---------- Refinancovanie, inflácia, latte faktor (vzorce z webu anitaklimkova.sk) ----------

    /** Anuitná mesačná splátka. */
    fun payment(principal: Double, annualRatePct: Double, years: Int): Double {
        val n = years * 12
        if (n <= 0) return principal
        val r = annualRatePct / 100 / 12
        return if (r == 0.0) principal / n else principal * r * (1 + r).pow(n) / ((1 + r).pow(n) - 1)
    }

    data class Refinance(val oldPayment: Double, val newPayment: Double, val saving: Double, val savingAfterCosts: Double)

    /** Úspora za zvyšok splatnosti; web náklady neodpočítava, appka ukáže aj úsporu po nich. */
    fun refinance(principal: Double, years: Int, oldRatePct: Double, newRatePct: Double, costs: Double): Refinance {
        val old = payment(principal, oldRatePct, years)
        val new = payment(principal, newRatePct, years)
        val saving = (old - new) * 12 * years
        return Refinance(old, new, saving, saving - costs)
    }

    /** Kúpna sila sumy po rokoch inflácie. */
    fun afterInflation(amount: Double, inflationPct: Double, years: Int) = amount / (1 + inflationPct / 100).pow(years)

    /** Suma potrebná o roky na zachovanie dnešnej kúpnej sily; zároveň zhodnotenie sumy pri danom výnose. */
    fun grown(amount: Double, ratePct: Double, years: Int) = amount * (1 + ratePct / 100).pow(years)

    /** Typy investícií z inflačnej kalkulačky na webe a ich ročný výnos v %. */
    val investmentReturns = listOf(0.5, 2.5, 4.0, 6.5, 9.0, 5.5)

    /** Násobok pre „krát za deň / týždeň / mesiac“ na mesačnú sumu (ako na webe: 30,416 dňa, 4 týždne). */
    val lattePeriods = listOf(30.416, 4.0, 1.0)

    fun latteMonthly(price: Double, times: Double, period: Int) = price * times * lattePeriods[period]

    /** Budúca hodnota pravidelného mesačného vkladu pri mesačnom úročení. */
    fun futureValue(monthly: Double, annualReturnPct: Double, years: Int): Double {
        val n = years * 12
        val r = annualReturnPct / 100 / 12
        return if (r == 0.0) monthly * n else monthly * ((1 + r).pow(n) - 1) / r
    }
}
