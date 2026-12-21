package pl.cubecast.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Miejsce w rankingu; [exact] = false, gdy wyliczone z próbek (wtedy „ok.”). */
data class RankEstimate(val rank: Int, val exact: Boolean)

/**
 * Ranking jednej konkurencji w jednym regionie, w postaci próbek z posortowanej listy wyników:
 * [pos] – indeks w liście (od 0), [vals] – wynik na tym miejscu. Pierwsze 2000 miejsc jest dokładnie,
 * dalej co 10, a po 20 000 co 100 – plik jest wtedy mały, a pomyłka to najwyżej kilka miejsc.
 */
class RankTable(val total: Int, private val pos: IntArray, private val vals: IntArray) {

    /** Miejsce, jakie dałby wynik [v] (liczba lepszych wyników + 1). */
    fun rankOf(v: Int): RankEstimate {
        if (pos.isEmpty()) return RankEstimate(1, total == 0)
        var lo = 0
        var hi = vals.size
        while (lo < hi) {
            val mid = (lo + hi) / 2
            if (vals[mid] < v) lo = mid + 1 else hi = mid
        }
        val s = lo // pierwsza próbka z wartością >= v
        if (s == vals.size) {
            return RankEstimate(total + 1, pos.last() == total - 1)
        }
        if (s == 0) return RankEstimate(pos[0] + 1, pos[0] == 0)
        val p0 = pos[s - 1]
        val p1 = pos[s]
        if (p1 - p0 == 1) return RankEstimate(p1 + 1, true)
        val span = (vals[s] - vals[s - 1]).coerceAtLeast(1)
        val frac = (v - vals[s - 1]).toDouble() / span
        val less = p0 + 1 + (frac * (p1 - p0 - 1)).toInt()
        return RankEstimate(less + 1, false)
    }

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        /** Plik ranks/<event>.json z gałęzi „ranks” → mapa: "single"/"average" → region → tabela. */
        fun parseFile(text: String): Pair<String, Map<String, Map<String, RankTable>>> {
            val root = json.parseToJsonElement(text).jsonObject
            val date = (root["date"] as? JsonPrimitive)?.contentOrNull ?: ""
            val out = mutableMapOf<String, Map<String, RankTable>>()
            for (type in listOf("single", "average")) {
                val regions = root[type] as? JsonObject ?: continue
                out[type] = regions.mapValues { (_, el) ->
                    val o = el.jsonObject
                    RankTable(
                        total = o["n"]!!.jsonPrimitive.int,
                        pos = (o["p"] as JsonArray).map { it.jsonPrimitive.int }.toIntArray(),
                        vals = (o["v"] as JsonArray).map { it.jsonPrimitive.int }.toIntArray(),
                    )
                }
            }
            return date to out
        }
    }
}
