package pl.cubecast.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

data class Ranks(val world: Int?, val continent: Int?, val country: Int?)

/** Rekord osobisty z WCA (wartości w setnych sekundy). */
data class PersonalRecord(
    val single: Int?,
    val average: Int?,
    val singleRanks: Ranks?,
    val averageRanks: Ranks?,
)

data class Person(
    val wcaId: String,
    val name: String,
    val countryIso2: String,
    val countryName: String,
    val continentId: String,
    val competitions: Int,
    val records: Map<String, PersonalRecord>,
)

/** Jedna runda zawodnika na zawodach WCA, z wszystkimi ułożeniami. */
data class RoundResult(
    val id: Long,
    val competitionId: String,
    val eventId: String,
    val roundTypeId: String,
    val formatId: String,
    /** Ułożenia w kolejności (setne sekundy, DNF = [DNF]); puste pozycje pominięte. */
    val attempts: List<Int>,
    val best: Int?,
    val average: Int?,
)

object Wca {
    const val BASE = "https://www.worldcubeassociation.org/api/v0"
    fun personUrl(id: String) = "$BASE/persons/${id.trim().uppercase()}"
    fun resultsUrl(id: String) = "$BASE/persons/${id.trim().uppercase()}/results"
    fun isValidId(id: String) = Regex("^\\d{4}[A-Z]{4}\\d{2}$").matches(id.trim().uppercase())

    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    private fun JsonObject.str(k: String) = (this[k] as? JsonPrimitive)?.contentOrNull
    private fun JsonObject.int(k: String) = (this[k] as? JsonPrimitive)?.intOrNull

    private fun ranks(o: JsonObject?): Ranks? = o?.let {
        Ranks(it.int("world_rank"), it.int("continent_rank"), it.int("country_rank"))
    }

    fun parsePerson(text: String): Person {
        val root = json.parseToJsonElement(text).jsonObject
        val p = root["person"]?.jsonObject ?: throw IllegalArgumentException("Brak danych zawodnika")
        val country = p["country"] as? JsonObject
        val records = mutableMapOf<String, PersonalRecord>()
        (root["personal_records"] as? JsonObject)?.forEach { (ev, el) ->
            val o = el as? JsonObject ?: return@forEach
            val s = o["single"] as? JsonObject
            val a = o["average"] as? JsonObject
            records[ev] = PersonalRecord(
                single = s?.int("best")?.let { Times.fromWca(it) },
                average = a?.int("best")?.let { Times.fromWca(it) },
                singleRanks = ranks(s),
                averageRanks = ranks(a),
            )
        }
        return Person(
            wcaId = p.str("wca_id") ?: "",
            name = p.str("name") ?: "",
            countryIso2 = p.str("country_iso2") ?: country?.str("iso2") ?: "",
            countryName = country?.str("name") ?: "",
            continentId = country?.str("continent_id") ?: country?.str("continentId") ?: "",
            competitions = (root["competition_count"] as? JsonPrimitive)?.intOrNull ?: 0,
            records = records,
        )
    }

    fun parseResults(text: String): List<RoundResult> {
        val arr = json.parseToJsonElement(text) as? JsonArray ?: return emptyList()
        return arr.mapNotNull { el ->
            val o = el as? JsonObject ?: return@mapNotNull null
            val attempts = (o["attempts"] as? JsonArray)?.mapNotNull {
                (it as? JsonPrimitive)?.intOrNull?.let { v -> Times.fromWca(v) }
            } ?: emptyList()
            RoundResult(
                id = (o["id"] as? JsonPrimitive)?.longOrNull ?: 0L,
                competitionId = o.str("competition_id") ?: "",
                eventId = o.str("event_id") ?: "",
                roundTypeId = o.str("round_type_id") ?: "",
                formatId = o.str("format_id") ?: "",
                attempts = attempts,
                best = o.int("best")?.let { Times.fromWca(it) },
                average = o.int("average")?.let { Times.fromWca(it) },
            )
        }.sortedBy { it.id }
    }

    /** Polskie nazwy kontynentów z identyfikatorów WCA. */
    fun continentName(id: String): String = when (id) {
        "_Europe" -> "Europa"
        "_Asia" -> "Azja"
        "_Africa" -> "Afryka"
        "_North America" -> "Ameryka Płn."
        "_South America" -> "Ameryka Płd."
        "_Oceania" -> "Oceania"
        else -> "Kontynent"
    }

    /** Kontynent z kodu kraju, gdy API nie poda go wprost (wystarczy dla Europy). */
    fun guessContinent(iso2: String): String =
        if (iso2 in EUROPE) "_Europe" else ""

    private val EUROPE = setOf(
        "PL", "DE", "CZ", "SK", "UA", "LT", "BY", "GB", "FR", "ES", "IT", "NL", "BE", "AT", "CH", "HU", "RO",
        "BG", "DK", "SE", "NO", "FI", "EE", "LV", "IE", "PT", "GR", "HR", "SI", "RS", "BA", "ME", "MK", "AL",
        "MD", "LU", "IS", "MT", "CY", "XK", "AD", "MC", "SM", "LI",
    )
}
