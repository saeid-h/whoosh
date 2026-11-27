package com.whoosh.ui

import com.whoosh.audio.Song
import com.whoosh.audio.SongDeck
import com.whoosh.audio.SongShelf
import com.whoosh.audio.Sounds
import com.whoosh.audio.Voice
import com.whoosh.game.Level
import com.whoosh.game.Player
import com.whoosh.game.Vec2
import com.whoosh.render.PaintMask
import com.whoosh.render.Painter
import com.whoosh.render.TextPainter
import com.whoosh.render.ToonPass

/** What a game draws and sounds with. [words] are the comic burst words in the current language. */
class Kit(
    val painter: Painter,
    val text: TextPainter,
    val toon: ToonPass,
    val paint: PaintMask,
    val sounds: Sounds,
    val voice: Voice,
    val words: List<String>,
    val shelf: SongShelf,
    val deck: SongDeck,
    /** The hero of the player in a slot. */
    val hero: (Int) -> Hero,
    val figure: HeroFigure,
    /** Seconds from a beat leaving the phone until a player's answer is in a picture. */
    val delayS: () -> Float,
) {
    /** Lettering in the look's usual colours. */
    fun say(text: String, at: Vec2, height: Float, fill: Int = Tokens.PAPER, align: Float = 0.5f) =
        this.text.draw(text, at, height, fill, Tokens.INK, align)
}

/** One game of the family. Adding a game is one of these, in a module of its own. */
interface Game {
    /** [title] is a string resource. */
    val title: Int

    /** The colour of its card, which the phone remote shows too. */
    val colour: Int

    fun drawCard(kit: Kit, at: Vec2, size: Float, time: Float)

    /** Whether a song is chosen before a round. */
    val needsSong: Boolean get() = false

    fun start(kit: Kit, level: Level, people: Int, seed: Int, song: Song?): GameRound

    /** Gives back GL memory. */
    fun release()
}

/** A round being played. Called on the drawing thread. */
interface GameRound {
    /** How much colour has come back, 0 to 1. */
    val colour: Float

    /** Null while playing. */
    val stars: Int?

    /** [fresh] says whether [players] come from a new camera picture, taken at [timeNs] since boot. */
    fun update(dt: Float, players: List<Player>, fresh: Boolean, timeNs: Long)

    fun draw(players: List<Player>)

    fun pause() = Unit

    fun resume() = Unit

    fun release()
}
