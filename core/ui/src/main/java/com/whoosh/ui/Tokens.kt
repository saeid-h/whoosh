package com.whoosh.ui

/** The comic look's colours as 0xAARRGGBB. DESIGN.md explains what each role is for. */
object Tokens {
    const val INK = 0xFF17131F.toInt()
    const val PAPER = 0xFFFFF6E3.toInt()

    const val LEFT = 0xFF2C6BE0.toInt()
    const val RIGHT = 0xFFFF8A1F.toInt()

    const val P1 = 0xFFE5342E.toInt()
    const val P2 = 0xFF1FA65A.toInt()
    const val P3 = 0xFF2CB5E0.toInt()
    const val P4 = 0xFFB14FD8.toInt()

    /** The colour of the player in [slot]: up to four in a party. */
    fun player(slot: Int) = intArrayOf(P1, P2, P3, P4)[slot.coerceIn(0, 3)]

    const val GOOD = 0xFFFFCF2E.toInt()
    const val QUIET = 0xFF9A93A8.toInt()

    /** Fruit and paint. */
    val PAINT = intArrayOf(
        0xFFE5342E.toInt(), 0xFFFF8A1F.toInt(), 0xFFFFD84A.toInt(),
        0xFF5CC23E.toInt(), 0xFF2CB5E0.toInt(), 0xFFB14FD8.toInt(),
    )

    /** Hold-to-choose. DESIGN.md: 220 px wide at 1080p, 1.2 s. */
    const val TARGET = 0.125f
    const val HOLD_S = 1.2f
    const val PAUSE_HOLD_S = 2f

    /** A default choice takes itself after this long with nobody choosing. */
    const val AUTO_S = 10f
}
