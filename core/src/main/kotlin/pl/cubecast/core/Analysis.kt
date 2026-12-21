package pl.cubecast.core

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlin.random.Random

/** Wynik symulacji przebiegu rundy. Prawdopodobieństwa 0..1 albo null (brak danych / nie dotyczy). */
data class Chance(
    val pbAverage: Double?,
    val pbSingle: Double?,
    val expectedAverage: Int?,
    val note: String?,
)

/**
 * Model zawodnika w jednej konkurencji, zbudowany z jego wszystkich oficjalnych ułożeń WCA.
 *
 * Uwzględnia:
 *  - aktualną formę (mediana ostatnich ułożeń z zawodów),
 *  - które ułożenie w rundzie (1., 2., …) wychodzi mu zwykle wolniej lub szybciej,
 *  - jak reaguje na dobry albo słaby początek rundy,
 *  - jak reaguje, gdy rekord jest „na styk” w zasięgu (presja),
 *  - prawdopodobieństwo DNF na danej pozycji,
 *  - dzisiejszą formę z już wpisanych ułożeń.
 * Wszystkie współczynniki są „ściągane” w stronę neutralnej wartości, gdy danych jest mało.
 */
class History(val event: EventDef, allRounds: List<RoundResult>) {
    private val n = event.attempts
    private val rounds = allRounds.filter { it.eventId == event.id }.sortedBy { it.id }
    /** Rundy z kompletem ułożeń (bez rund przerwanych cutoffem). */
    val fullRounds = rounds.filter { it.attempts.size == n }

    private val allAttempts = rounds.flatMap { it.attempts }
    private val okAttempts = allAttempts.filter { it != DNF }

    val hasData: Boolean = okAttempts.size >= 10

    /** Poziom: mediana ostatnich 25 ułożeń (bez DNF). */
    val level: Double = median(okAttempts.takeLast(25).map { it.toDouble() }) ?: 0.0

    private fun median(xs: List<Double>): Double? {
        if (xs.isEmpty()) return null
        val s = xs.sorted()
        return if (s.size % 2 == 1) s[s.size / 2] else (s[s.size / 2 - 1] + s[s.size / 2]) / 2
    }

    private fun roundMedian(r: RoundResult): Double? {
        val ok = r.attempts.filter { it != DNF }
        if (ok.size < 2) return null
        return median(ok.map { it.toDouble() })
    }

    /** Odchylenia pojedynczych ułożeń od mediany ich rundy (ostatnie 40 rund), znormalizowane do mediany 1. */
    private val ratioPool: DoubleArray = run {
        val raw = rounds.takeLast(40).flatMap { r ->
            val med = roundMedian(r) ?: return@flatMap emptyList()
            r.attempts.filter { it != DNF }.map { it / med }
        }
        val m = median(raw) ?: 1.0
        if (raw.isEmpty()) doubleArrayOf(1.0) else raw.map { it / m }.toDoubleArray()
    }

    private val globalDnf: Double = run {
        val recent = allAttempts.takeLast(100)
        if (recent.isEmpty()) 0.03 else (recent.count { it == DNF } + 0.5) / (recent.size + 10.0)
    }

    private fun shrink(mean: Double, count: Int, k: Double, toward: Double = 1.0) =
        (mean * count + toward * k) / (count + k)

    /** Średni stosunek j-tego ułożenia do mediany rundy (ściągnięty do 1). */
    val positionFactor: DoubleArray
    val positionDnf: DoubleArray
    /** Jak często j-te ułożenie było najgorsze / najlepsze w rundzie. */
    val worstShare: DoubleArray
    val bestShare: DoubleArray
    private val goodStartAdj: Double
    private val badStartAdj: Double
    private val pressureAdj: Double

    init {
        val sums = DoubleArray(n)
        val counts = IntArray(n)
        val dnfs = IntArray(n)
        val worst = IntArray(n)
        val best = IntArray(n)
        var goodSum = 0.0; var goodCnt = 0
        var badSum = 0.0; var badCnt = 0
        var presSum = 0.0; var presCnt = 0
        var allSum = 0.0; var allCnt = 0
        var pbAvg: Int? = null

        for (r in fullRounds) {
            val med = roundMedian(r)
            val a = r.attempts
            val worstIdx = a.indices.maxByOrNull { a[it] } ?: 0
            val bestIdx = a.indices.minByOrNull { a[it] } ?: 0
            worst[worstIdx]++
            best[bestIdx]++
            for (j in 0 until n) {
                if (a[j] == DNF) { dnfs[j]++; continue }
                if (med == null) continue
                val ratio = a[j] / med
                sums[j] += ratio; counts[j]++
                if (j == 0) continue
                allSum += ratio; allCnt++
                val prev = a.subList(0, j)
                val prevGood = prev.none { it == DNF } && prev.map { it / med }.average() < 1.0
                if (prevGood) { goodSum += ratio; goodCnt++ } else { badSum += ratio; badCnt++ }
                val pb = pbAvg
                if (pb != null) {
                    val need = RoundCalc.neededForAverage(prev, n, event.avgType, pb)
                    if (need is Needed.Below && need.below in (0.85 * med).toInt()..(1.15 * med).toInt()) {
                        presSum += ratio; presCnt++
                    }
                }
            }
            val avg = r.average
            if (avg != null && avg != DNF && (pbAvg == null || avg < pbAvg!!)) pbAvg = avg
        }
        val rc = fullRounds.size.coerceAtLeast(1)
        positionFactor = DoubleArray(n) { j -> if (counts[j] == 0) 1.0 else shrink(sums[j] / counts[j], counts[j], 8.0) }
        positionDnf = DoubleArray(n) { j -> shrink(dnfs[j].toDouble() / rc, fullRounds.size, 10.0, globalDnf) }
        worstShare = DoubleArray(n) { worst[it].toDouble() / rc }
        bestShare = DoubleArray(n) { best[it].toDouble() / rc }
        val allMean = if (allCnt > 0) allSum / allCnt else 1.0
        goodStartAdj = if (goodCnt > 0) shrink((goodSum / goodCnt) / allMean, goodCnt, 15.0) else 1.0
        badStartAdj = if (badCnt > 0) shrink((badSum / badCnt) / allMean, badCnt, 15.0) else 1.0
        pressureAdj = if (presCnt > 0) shrink((presSum / presCnt) / allMean, presCnt, 15.0) else 1.0
    }

    /**
     * Miejsce wyniku [value] na pozycji [position] (0 = 1. ułożenie) wśród wszystkich jego
     * oficjalnych ułożeń z tej samej pozycji, razem z dzisiejszym. Zwraca (miejsce, liczba).
     * DNF liczy się jako najgorszy; rundy przerwane cutoffem wchodzą tylko na swoich pozycjach.
     */
    fun positionRank(position: Int, value: Int): Pair<Int, Int> {
        val hist = rounds.mapNotNull { it.attempts.getOrNull(position) }
        val better = hist.count { it < value }
        return (better + 1) to (hist.size + 1)
    }

    /** Średnie z ostatnich [max] oficjalnych rund (bez DNF), od najstarszej. */
    fun recentAverages(max: Int = 5): List<Int> =
        fullRounds.mapNotNull { it.average }.filter { it != DNF }.takeLast(max)

    /** Jaki odsetek jego dotychczasowych średnich jest gorszy od [avg]. */
    fun betterThanShare(avg: Int): Double? {
        val past = fullRounds.mapNotNull { it.average }.filter { it != DNF }
        if (past.isEmpty()) return null
        return past.count { it > avg }.toDouble() / past.size
    }

    private fun pct(f: Double) = (abs(f - 1) * 100).roundToInt()

    /** Krótki opis tego, co model wie o następnym ułożeniu. */
    fun noteFor(position: Int, pressure: Boolean): String? {
        if (!hasData || position >= n) return null
        val f = positionFactor[position]
        val parts = mutableListOf<String>()
        if (pct(f) >= 2) {
            parts += "${position + 1}. ułożenie bywa u niego " +
                (if (f > 1) "wolniejsze" else "szybsze") + " o ok. ${pct(f)}%"
        }
        if (pressure && pct(pressureAdj) >= 2) {
            parts += "gdy rekord jest w zasięgu, zwykle jest " +
                (if (pressureAdj > 1) "wolniejszy" else "szybszy") + " o ok. ${pct(pressureAdj)}%"
        }
        return parts.joinToString("; ").replaceFirstChar { it.uppercase() }.ifEmpty { null }
    }

    /**
     * Symulacja Monte Carlo reszty rundy.
     * @param targetAvg cel dla średniej (null = bez celu)
     * @param pbSingle obecny rekord pojedynczego ułożenia
     */
    fun simulate(entered: List<Int>, targetAvg: Int?, pbSingle: Int?, iterations: Int = 4000, seed: Int = 7): Chance? {
        if (!hasData || level <= 0) return null
        val k = entered.size
        if (k >= n) return null

        // Dzisiejsza forma z wpisanych ułożeń, ściągnięta do 1 przy małej liczbie danych.
        val logs = entered.withIndex().filter { it.value != DNF }
            .map { ln(it.value / (level * positionFactor[it.index])) }
        val form = if (logs.isEmpty()) 1.0 else exp(logs.average() * logs.size / (logs.size + 4.0))
        val base = level * form

        val rnd = Random(seed)
        var pbAvgHits = 0
        var pbSingleHits = 0
        val avgs = IntArray(iterations)
        val singleAlready = entered.any { RoundCalc.isNewSingle(it, pbSingle) }
        var pressureNow = false

        for (it in 0 until iterations) {
            val cur = ArrayList<Int>(entered)
            var newSingle = singleAlready
            for (j in k until n) {
                var f = positionFactor[j]
                val prevOk = cur.none { v -> v == DNF }
                val prevGood = prevOk && cur.isNotEmpty() && cur.map { v -> v / base }.average() < 1.0
                if (cur.isNotEmpty()) f *= if (prevGood) goodStartAdj else badStartAdj
                if (targetAvg != null && cur.isNotEmpty()) {
                    val need = RoundCalc.neededForAverage(cur, n, event.avgType, targetAvg)
                    val pressure = need is Needed.Below && need.below in (0.85 * base).toInt()..(1.15 * base).toInt()
                    if (pressure) f *= pressureAdj
                    if (j == k) pressureNow = pressure
                }
                val v = if (rnd.nextDouble() < positionDnf[j]) DNF
                else (base * f * ratioPool[rnd.nextInt(ratioPool.size)]).roundToInt().coerceAtLeast(1)
                if (RoundCalc.isNewSingle(v, pbSingle)) newSingle = true
                cur += v
            }
            val avg = RoundCalc.average(cur, event.avgType)
            avgs[it] = avg
            if (targetAvg != null && avg < targetAvg) pbAvgHits++
            if (newSingle) pbSingleHits++
        }
        avgs.sort()
        val expected = avgs[iterations / 2]
        return Chance(
            pbAverage = targetAvg?.let { pbAvgHits.toDouble() / iterations },
            pbSingle = pbSingle?.let { pbSingleHits.toDouble() / iterations },
            expectedAverage = if (expected == DNF) null else expected,
            note = noteFor(k, pressureNow),
        )
    }
}
