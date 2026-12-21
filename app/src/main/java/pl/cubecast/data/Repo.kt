package pl.cubecast.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import pl.cubecast.BuildConfig
import pl.cubecast.core.Attempt
import pl.cubecast.core.Person
import pl.cubecast.core.RankTable
import pl.cubecast.core.RoundResult
import pl.cubecast.core.Wca
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

class NotFoundException(msg: String) : Exception(msg)

/**
 * Dane aplikacji: zawodnicy (pliki z API WCA zapisane na telefonie, więc działają bez internetu),
 * cele „z palca”, bieżące rundy i tabele rankingów.
 */
class Repo(private val ctx: Context) {
    private val prefs = ctx.getSharedPreferences("cubecast", Context.MODE_PRIVATE)
    private val dir = File(ctx.filesDir, "wca").apply { mkdirs() }
    private val ranksDir = File(ctx.filesDir, "ranks").apply { mkdirs() }

    // ------------------------------------------------------------- HTTP

    private fun get(url: String): String {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 10_000
        conn.readTimeout = 20_000
        conn.setRequestProperty("Accept", "application/json")
        conn.setRequestProperty("User-Agent", "CubeCast-Android/1.0")
        try {
            val code = conn.responseCode
            if (code == 404) throw NotFoundException("Nie znaleziono")
            if (code != 200) throw IOException("Serwer odpowiedział kodem $code")
            return conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    // -------------------------------------------------------- zawodnicy

    var competitorIds: List<String>
        get() = prefs.getString("competitors", "")!!.split(",").filter { it.isNotBlank() }
        set(v) { prefs.edit().putString("competitors", v.joinToString(",")).apply() }

    var selectedId: String?
        get() = prefs.getString("selected", null)
        set(v) { prefs.edit().putString("selected", v).apply() }

    var selectedEvent: String
        get() = prefs.getString("event", "333")!!
        set(v) { prefs.edit().putString("event", v).apply() }

    fun lastRefresh(id: String): Long = prefs.getLong("refresh_$id", 0)

    /** Pobiera zawodnika i wszystkie jego wyniki z WCA, zapisuje na telefonie. */
    suspend fun download(id: String): Pair<Person, List<RoundResult>> = withContext(Dispatchers.IO) {
        val wcaId = id.trim().uppercase()
        val personText = try {
            get(Wca.personUrl(wcaId))
        } catch (e: NotFoundException) {
            throw NotFoundException("Nie ma zawodnika o WCA ID $wcaId")
        }
        val person = Wca.parsePerson(personText)
        val resultsText = get(Wca.resultsUrl(wcaId))
        val results = Wca.parseResults(resultsText)
        File(dir, "person_$wcaId.json").writeText(personText)
        File(dir, "results_$wcaId.json").writeText(resultsText)
        prefs.edit().putLong("refresh_$wcaId", System.currentTimeMillis()).apply()
        if (wcaId !in competitorIds) competitorIds = competitorIds + wcaId
        person to results
    }

    /** Zapisane dane zawodnika (bez internetu). */
    suspend fun cached(id: String): Pair<Person, List<RoundResult>>? = withContext(Dispatchers.IO) {
        val p = File(dir, "person_$id.json")
        val r = File(dir, "results_$id.json")
        if (!p.exists()) return@withContext null
        try {
            Wca.parsePerson(p.readText()) to (if (r.exists()) Wca.parseResults(r.readText()) else emptyList())
        } catch (e: Exception) {
            null
        }
    }

    fun remove(id: String) {
        competitorIds = competitorIds - id
        File(dir, "person_$id.json").delete()
        File(dir, "results_$id.json").delete()
        if (selectedId == id) selectedId = competitorIds.firstOrNull()
    }

    // ----------------------------------------------------------- cele

    fun customTarget(id: String, event: String): Int? =
        prefs.getInt("target_${id}_$event", 0).takeIf { it > 0 }

    fun setCustomTarget(id: String, event: String, cs: Int?) {
        val e = prefs.edit()
        if (cs == null) e.remove("target_${id}_$event") else e.putInt("target_${id}_$event", cs)
        e.apply()
    }

    fun useCustomTarget(id: String, event: String): Boolean = prefs.getBoolean("usecustom_${id}_$event", false)
    fun setUseCustomTarget(id: String, event: String, v: Boolean) =
        prefs.edit().putBoolean("usecustom_${id}_$event", v).apply()

    // ------------------------------------------------ bieżąca runda

    fun loadRound(id: String, event: String, n: Int): List<Attempt> {
        val s = prefs.getString("round_${id}_$event", null)
        val list = s?.split(";")?.map { part ->
            val f = part.split(":")
            Attempt(
                raw = f.getOrNull(0)?.toIntOrNull(),
                plus2 = f.getOrNull(1)?.toIntOrNull() ?: 0,
                dnf = f.getOrNull(2) == "1",
            )
        } ?: emptyList()
        return List(n) { list.getOrNull(it) ?: Attempt() }
    }

    fun saveRound(id: String, event: String, attempts: List<Attempt>) {
        val s = attempts.joinToString(";") { "${it.raw ?: ""}:${it.plus2}:${if (it.dnf) 1 else 0}" }
        prefs.edit().putString("round_${id}_$event", s).apply()
    }

    // --------------------------------------------------------- rankingi

    val ranksAvailable: Boolean get() = BuildConfig.RANKS_REPO.isNotBlank()

    /** Tabele rankingów dla konkurencji; z pamięci, a gdy starsze niż 20 h – świeże z GitHuba. */
    suspend fun ranks(event: String, refresh: Boolean): Pair<String, Map<String, Map<String, RankTable>>>? =
        withContext(Dispatchers.IO) {
            val f = File(ranksDir, "$event.json")
            val age = System.currentTimeMillis() - f.lastModified()
            if (ranksAvailable && (refresh || !f.exists() || age > 20 * 3600 * 1000L)) {
                try {
                    val url = "https://raw.githubusercontent.com/${BuildConfig.RANKS_REPO}/ranks/$event.json"
                    f.writeText(get(url))
                } catch (_: Exception) {
                    // brak internetu albo tabel jeszcze nie ma – zostają zapisane
                }
            }
            if (!f.exists()) return@withContext null
            try { RankTable.parseFile(f.readText()) } catch (_: Exception) { null }
        }
}
