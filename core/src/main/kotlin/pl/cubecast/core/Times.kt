package pl.cubecast.core

/** Wszystkie czasy w setnych sekundy (tak jak w WCA). DNF to wartość maksymalna. */
const val DNF = Int.MAX_VALUE

object Times {

    /**
     * Wpisywanie samymi cyframi: dwie ostatnie cyfry to setne, dwie wcześniejsze sekundy, reszta minuty.
     * "965" -> 9.65, "10236" -> 1:02.36. Zwraca null, gdy nie da się odczytać (np. 1:75.00).
     */
    fun parseDigits(digits: String): Int? {
        if (digits.isEmpty() || digits.length > 7 || !digits.all { it.isDigit() }) return null
        val d = digits.trimStart('0').ifEmpty { "0" }.padStart(3, '0')
        val cs = d.takeLast(2).toInt()
        val rest = d.dropLast(2)
        val sec = rest.takeLast(2).toInt()
        val min = rest.dropLast(2).ifEmpty { "0" }.toInt()
        if (min > 0 && sec >= 60) return null
        val total = min * 6000 + sec * 100 + cs
        return if (total <= 0) null else total
    }

    fun format(cs: Int?): String {
        if (cs == null) return "-"
        if (cs == DNF) return "DNF"
        if (cs < 0) return "-"
        val min = cs / 6000
        val sec = (cs % 6000) / 100
        val hund = cs % 100
        val frac = "." + hund.toString().padStart(2, '0')
        return if (min > 0) "$min:${sec.toString().padStart(2, '0')}$frac" else "$sec$frac"
    }

    /** Wartość z API WCA: -1 DNF, -2 DNS, 0 brak. */
    fun fromWca(v: Int): Int? = when {
        v > 0 -> v
        v == -1 || v == -2 -> DNF
        else -> null
    }
}
