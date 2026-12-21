package pl.cubecast.core

import kotlin.math.roundToInt

/** Jedno ułożenie wpisane w aplikacji. [raw] to czas bez kar; [plus2] to liczba kar +2. */
data class Attempt(val raw: Int? = null, val plus2: Int = 0, val dnf: Boolean = false) {
    /** Wynik z karami; null = jeszcze nie wpisano. */
    val value: Int?
        get() = when {
            dnf -> DNF
            raw == null -> null
            else -> raw + 200 * plus2
        }
    val isEmpty: Boolean get() = value == null
}

/** Co trzeba zrobić, żeby pobić cel. */
sealed class Needed {
    /** Pobicie celu jest już pewne – nawet DNF w pozostałych ułożeniach. */
    object Guaranteed : Needed()
    /** Celu nie da się już pobić. */
    object Impossible : Needed()
    /** W pozostałych [remaining] ułożeniach potrzeba średnio czasu mniejszego niż [below]. */
    data class Below(val below: Int, val remaining: Int) : Needed()
}

object RoundCalc {

    /** Zaokrąglenie średniej jak w WCA: do setnych, a powyżej 10 minut do pełnych sekund. */
    fun roundAvg(mean: Double): Int =
        if (mean > 60000) ((mean / 100.0).roundToInt() * 100) else mean.roundToInt()

    /** Średnia z kompletu ułożeń (Ao5: odrzuca najlepsze i najgorsze; Mo3: zwykła). */
    fun average(values: List<Int>, type: AvgType): Int {
        val s = values.sorted()
        return when (type) {
            AvgType.AO5 -> {
                if (s.size < 3) return DNF
                val mid = s.subList(1, s.size - 1)
                if (mid.any { it == DNF }) DNF else roundAvg(mid.sum().toDouble() / mid.size)
            }
            AvgType.MO3 -> if (s.any { it == DNF }) DNF else roundAvg(s.sum().toDouble() / s.size)
        }
    }

    /** Średnia, gdyby wszystkie brakujące ułożenia miały czas [fill]. */
    fun project(entered: List<Int>, n: Int, type: AvgType, fill: Int): Int =
        average(entered + List(n - entered.size) { fill }, type)

    /** Bieżąca średnia: komplet = oficjalna średnia; w trakcie = średnia z wpisanych (bez DNF). */
    fun current(entered: List<Int>, n: Int, type: AvgType): Int? {
        if (entered.isEmpty()) return null
        if (entered.size == n) return average(entered, type)
        val ok = entered.filter { it != DNF }
        return if (ok.isEmpty()) DNF else roundAvg(ok.average())
    }

    /**
     * BPA – najlepsza możliwa średnia, WPA – najgorsza możliwa.
     * Po przedostatnim ułożeniu Ao5 dokładnie jak w WCA (ostatnie lepsze od wszystkich / DNF).
     * Wcześniej szacunek: pozostałe ułożenia równe najlepszemu / najgorszemu dotychczas w tej rundzie.
     */
    fun bpaWpa(entered: List<Int>, n: Int, type: AvgType): Pair<Int, Int>? {
        val k = entered.size
        if (k == 0 || k >= n) return null
        if (type == AvgType.AO5 && k == n - 1) {
            return project(entered, n, type, 1) to project(entered, n, type, DNF)
        }
        val best = entered.minOrNull() ?: return null
        val worst = entered.maxOrNull() ?: return null
        return project(entered, n, type, best) to project(entered, n, type, worst)
    }

    /** Ile trzeba (średnio, w każdym z pozostałych ułożeń), żeby średnia była lepsza niż [target]. */
    fun neededForAverage(entered: List<Int>, n: Int, type: AvgType, target: Int): Needed? {
        val m = n - entered.size
        if (m <= 0 || target <= 0 || target == DNF) return null
        if (project(entered, n, type, DNF) < target) return Needed.Guaranteed
        if (project(entered, n, type, 1) >= target) return Needed.Impossible
        var lo = 1
        var hi = 360000
        while (lo < hi) {
            val mid = (lo + hi + 1) / 2
            if (project(entered, n, type, mid) < target) lo = mid else hi = mid - 1
        }
        return Needed.Below(lo + 1, m)
    }

    /** Pojedyncze ułożenie lepsze od [pbSingle]? */
    fun isNewSingle(value: Int?, pbSingle: Int?): Boolean =
        value != null && value != DNF && pbSingle != null && pbSingle > 0 && value < pbSingle
}
