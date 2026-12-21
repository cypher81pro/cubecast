package pl.cubecast.core

/** Jak liczy się średnia rundy: Ao5 (odrzucamy najlepszy i najgorszy) albo Mo3 (zwykła średnia z 3). */
enum class AvgType { AO5, MO3 }

/**
 * Konkurencja WCA na czas (bez FMC i Multi-Blind).
 * @param attempts liczba ułożeń w rundzie
 * @param singleRanked true dla konkurencji BLD, gdzie o miejscu decyduje najlepsze ułożenie
 */
data class EventDef(
    val id: String,
    val name: String,
    val attempts: Int,
    val avgType: AvgType,
    val singleRanked: Boolean = false,
) {
    val formatLabel: String
        get() = when {
            singleRanked -> "Bo$attempts"
            avgType == AvgType.MO3 -> "Mo3"
            else -> "Ao5"
        }
}

object Events {
    /** Kolejność jak na stronie WCA. */
    val all: List<EventDef> = listOf(
        EventDef("333", "3x3x3", 5, AvgType.AO5),
        EventDef("222", "2x2x2", 5, AvgType.AO5),
        EventDef("444", "4x4x4", 5, AvgType.AO5),
        EventDef("555", "5x5x5", 5, AvgType.AO5),
        EventDef("666", "6x6x6", 3, AvgType.MO3),
        EventDef("777", "7x7x7", 3, AvgType.MO3),
        EventDef("333bf", "3x3 Blindfolded", 5, AvgType.AO5, singleRanked = true),
        EventDef("333oh", "3x3 One-Handed", 5, AvgType.AO5),
        EventDef("clock", "Clock", 5, AvgType.AO5),
        EventDef("minx", "Megaminx", 5, AvgType.AO5),
        EventDef("pyram", "Pyraminx", 5, AvgType.AO5),
        EventDef("skewb", "Skewb", 5, AvgType.AO5),
        EventDef("sq1", "Square-1", 5, AvgType.AO5),
        EventDef("444bf", "4x4 Blindfolded", 3, AvgType.MO3, singleRanked = true),
        EventDef("555bf", "5x5 Blindfolded", 3, AvgType.MO3, singleRanked = true),
        EventDef("fto", "FTO", 5, AvgType.AO5),
    )

    private val byId = all.associateBy { it.id }
    fun get(id: String): EventDef = byId[id] ?: all.first()
    fun isSupported(id: String) = byId.containsKey(id)
}
