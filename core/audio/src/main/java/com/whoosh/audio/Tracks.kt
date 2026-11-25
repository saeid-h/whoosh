package com.whoosh.audio

/** Where music fits. */
enum class Mood { HUB, KID, HERO, RESULT }

/** A bundled track the owner approved. [file] is in `assets/music`. */
data class Track(val file: String, val title: String, val by: String, val bpm: Int, val moods: Set<Mood>)

object Tracks {
    private const val MACLEOD = "Kevin MacLeod (incompetech.com)"
    private const val OURS = "Whoosh"

    private fun track(title: String, bpm: Int, vararg moods: Mood) =
        Track(title.lowercase().replace(' ', '_') + ".opus", title, MACLEOD, bpm, moods.toSet())

    val all = listOf(
        track("Paradise Found", 105, Mood.HUB),
        track("Adventures in Adventureland", 135, Mood.HUB),
        track("Funky Chunk", 115, Mood.KID),
        track("Street Party", 114, Mood.KID),
        track("Blue Ska", 110, Mood.KID),
        Track("reng_e_shadi.opus", "Reng-e Shadi", OURS, 120, setOf(Mood.KID)),
        track("Rocket Power", 120, Mood.HERO),
        track("Quirky Dog", 155, Mood.HERO),
        track("Getting it Done", 135, Mood.HERO),
        track("At Launch", 102, Mood.RESULT),
        // For the beat game.
        track("Voxel Revolution", 122),
        track("Newer Wave", 110),
        track("Realizer", 125),
        track("Derp Nugget", 100),
    )

    val licensed: List<Track> get() = all.filter { it.by != OURS }
}
