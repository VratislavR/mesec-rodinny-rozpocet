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
}
