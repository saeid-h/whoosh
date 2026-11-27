package com.whoosh.play

import android.Manifest
import android.app.LocaleManager
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.Uri
import android.os.Bundle
import android.os.LocaleList
import android.os.PowerManager
import android.provider.Settings
import android.util.Log
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import androidx.core.content.res.ResourcesCompat
import androidx.core.net.toUri
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.whoosh.audio.Music
import com.whoosh.audio.SongDeck
import com.whoosh.audio.SongShelf
import com.whoosh.audio.Sounds
import com.whoosh.audio.Voice
import com.whoosh.beat.BeatGame
import com.whoosh.bop.BopGame
import com.whoosh.freeze.FreezeGame
import com.whoosh.run.RunGame
import com.whoosh.dance.DanceGame
import com.whoosh.fruit.FruitGame
import com.whoosh.game.LagMeter
import com.whoosh.game.Level
import com.whoosh.render.GlStage
import com.whoosh.tracking.Facing
import com.whoosh.ui.Game

class MainActivity : ComponentActivity() {
    private lateinit var scene: WhooshScene
    private lateinit var mirror: MirrorScreen
    private lateinit var sounds: Sounds
    private lateinit var music: Music
    private lateinit var shelf: SongShelf
    private lateinit var voice: Voice
    private lateinit var deck: SongDeck
    private lateinit var stage: GlStage
    private lateinit var session: Session
    private lateinit var tv: TvOutput
    private var tone: ToneGenerator? = null

    private var choice by mutableStateOf(Choice())
    private var problem by mutableStateOf<String?>(null)
    private var tvName by mutableStateOf<String?>(null)
    private var allowed by mutableStateOf(false)
    private var lag by mutableStateOf<String?>(null)
    private var taping by mutableStateOf(false)
    @Volatile private var delayMs = 0
    private var musicOn by mutableStateOf(true)
    private var remoteOn by mutableStateOf(false)
    private var targets by mutableStateOf(emptyList<Target>())
    private val settings by lazy { getSharedPreferences("whoosh", MODE_PRIVATE) }

    private val power by lazy { getSystemService(PowerManager::class.java) }
    private val heatListener = PowerManager.OnThermalStatusChangedListener { session.heat = it }

    /** Test builds can stay on the phone's own screen: `--ez phone true`. */
    private val useTv get() = !(debuggable && intent.getBooleanExtra("phone", false))

    private val debuggable get() = applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0

    private val ask = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        allowed = it
        if (it) restart()
    }

    private val pickSong =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { addSong(it) }

    override fun onCreate(saved: Bundle?) {
        super.onCreate(saved)
        // Players stand away from the phone and never touch it during a round.
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val persian = resources.configuration.locales[0].language == "fa"
        val font = if (persian) com.whoosh.ui.R.font.lalezar else com.whoosh.ui.R.font.bangers
        sounds = Sounds(this)
        music = Music(this)
        voice = Voice(this)
        voice.load(if (persian) "fa" else "en")
        shelf = SongShelf(this)
        deck = SongDeck(this)
        // Test builds can be run at night: `--ez quiet true`.
        val quiet = debuggable && intent.getBooleanExtra("quiet", false)
        sounds.muted = quiet
        voice.muted = quiet
        deck.muted = quiet
        musicOn = settings.getBoolean(MUSIC, true) && !quiet
        music.on = musicOn
        remoteOn = settings.getBoolean(REMOTE, false)
        mirror = newMirror()
        scene = WhooshScene(
            face = checkNotNull(ResourcesCompat.getFont(this, font)),
            games = GAMES,
            first = ::firstScreen,
            title = { getString(it) },
            words = resources.getStringArray(R.array.burst_words).toList(),
            comicWords = resources.getStringArray(R.array.comic).toList(),
            progress = Progress(settings, pretend = fromIntent().source != SourceKind.CAMERA),
            sounds = sounds,
            voice = voice,
            shelf = shelf,
            deck = deck,
            delayS = { delayMs / 1000f },
            stats = ::stats,
            onPeople = { people -> runOnUiThread { people(people) } },
            onFrame = { runOnUiThread { session.frameAgain() } },
            onMusic = { mood -> runOnUiThread { music.play(mood) } },
            isDark = { session.dark },
            onLively = { lively -> runOnUiThread { session.lively = lively } },
            onTargets = { now -> runOnUiThread { targets = now } },
        )
        stage = GlStage(scene)
        session = Session(this, scene::offer) { runOnUiThread { problem = it } }
        tv = TvOutput(this, stage) {
            tvName = it
            delayMs = storedDelay()
        }
        delayMs = storedDelay()
        choice = fromIntent()
        allowed = checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        setContent {
            ParentPanel(
                PanelState(choice, allowed, problem, tvName, lag, taping, musicOn, debuggable, remoteOn, targets),
                stage,
                PanelActions(
                    onTap = scene::tap,
                    onHub = { scene.request(Hub()) },
                    onConnectTv = ::connectTv,
                    onMirror = { mirror = newMirror(); scene.request(mirror) },
                    onMusic = ::toggleMusic,
                    onRemote = ::toggleRemote,
                    onLanguage = ::switchLanguage,
                    onAddSong = { pickSong.launch(arrayOf("audio/*")) },
                    onForgetSongs = shelf::removeOwn,
                    onChoice = ::choose,
                    onColour = { mirror.toggleColour() },
                    onStats = { scene.showStats = !scene.showStats },
                    onZero = { mirror.resetCounts() },
                    onFrame = { session.frameAgain() },
                    onLagTest = { lag = null; mirror.startLagTest() },
                    onTape = { session.setTaping(!session.taping); taping = session.taping },
                    onDeleteTapes = { session.deleteTapes(); taping = false },
                    onAllow = { ask.launch(Manifest.permission.CAMERA) },
                ),
            )
        }
    }

    override fun onResume() {
        super.onResume()
        power.addThermalStatusListener(heatListener)
        if (useTv) tv.start()
        music.show(true)
        if (allowed || choice.source != SourceKind.CAMERA) restart()
        else ask.launch(Manifest.permission.CAMERA)
    }

    override fun onPause() {
        music.show(false)
        // A round cannot go on unseen.
        deck.stop()
        session.stop()
        taping = false
        power.removeThermalStatusListener(heatListener)
        if (useTv) tv.stop()
        super.onPause()
    }

    override fun onDestroy() {
        stage.release()
        sounds.release()
        voice.release()
        music.release()
        deck.stop()
        tone?.release()
        super.onDestroy()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        // The bars come back after dialogs and calls, so hide them on every focus gain.
        if (hasFocus) hideSystemBars()
    }

    private fun choose(new: Choice) {
        choice = new.copy(facing = null)
        restart()
    }

    /** A screen asked for this many players; the camera restarts only when that changes. */
    private fun people(count: Int) {
        if (choice.people != count) choose(choice.copy(people = count))
    }

    /** Android recreates the activity in the other language. */
    private fun switchLanguage() {
        val persian = resources.configuration.locales[0].language == "fa"
        getSystemService(LocaleManager::class.java).applicationLocales =
            LocaleList.forLanguageTags(if (persian) "en" else "fa")
    }

    /**
     * Only the system may connect a TV, so the parent does it on the system's own screen. On a Samsung phone
     * Android's standard screen finds Google Cast only, so Smart View comes first.
     */
    private fun connectTv() {
        val smartView = Intent(Intent.ACTION_VIEW, "applink://com.samsung.android.smartmirroring/launchActivity".toUri())
        for (screen in listOf(smartView, Intent(Settings.ACTION_CAST_SETTINGS))) {
            try {
                return startActivity(screen)
            } catch (e: ActivityNotFoundException) {
                Log.i("Whoosh.Tv", "not on this phone: $screen")
            } catch (e: SecurityException) {
                Log.w("Whoosh.Tv", "not for other apps: $screen", e)
            }
        }
        problem = getString(R.string.no_tv_screen)
    }

    private fun toggleMusic() {
        musicOn = !musicOn
        music.on = musicOn
        settings.edit { putBoolean(MUSIC, musicOn) }
    }

    private fun toggleRemote() {
        remoteOn = !remoteOn
        settings.edit { putBoolean(REMOTE, remoteOn) }
    }

    /** Measured per output. Until then a guess, which the beat game's wide Kid window forgives. */
    private fun storedDelay(): Int =
        settings.getInt(DELAY + (tvName ?: "phone"), if (tvName == null) GUESS_PHONE_MS else GUESS_TV_MS)

    private fun keepDelay(result: LagMeter.Result?) {
        lag = describe(result)
        if (result == null) return
        settings.edit { putInt(DELAY + (tvName ?: "phone"), result.delayMs) }
        delayMs = result.delayMs
    }

    private fun addSong(uri: Uri?) {
        if (uri == null) return
        contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        shelf.add(uri)
    }

    private fun newMirror() = MirrorScreen(::beep) { runOnUiThread { keepDelay(it) } }

    /** Test builds can jump to a round: `--es screen fruit --es level hero`. */
    private fun firstScreen(): Screen {
        val level = if (intent.getStringExtra("level") == "hero") Level.HERO else Level.KID
        val people = peopleFromIntent()
        return when (if (debuggable) intent.getStringExtra("screen") else null) {
            "mirror" -> mirror
            "fruit" -> StepIn(Plan(GAMES[0], people, level))
            "beat" -> StepIn(Plan(GAMES[1], people, level, shelf.songs.first()))
            "dance" -> StepIn(Plan(GAMES[2], people, level, shelf.songs.first()))
            "bop" -> StepIn(Plan(GAMES[3], people, level))
            "run" -> StepIn(Plan(GAMES[4], people, level))
            "freeze" -> StepIn(Plan(GAMES[5], people, level, shelf.songs.first()))
            "hero" -> PickHero(Plan(GAMES[0], people, level))
            "book" -> BookScreen()
            "result" -> Result(Plan(GAMES[0], people, level), intent.getIntExtra("stars", 3).coerceIn(1, 3))
            "songs" -> PickSong(Plan(GAMES[1], people, level))
            else -> Hub()
        }
    }

    private fun restart() {
        problem = null
        session.start(choice.copy(rotation = display.rotation))
        taping = false
    }

    /** One, two, or anything more for a party: `--ei people 4`. */
    private fun peopleFromIntent(): Int = intent.getIntExtra("people", 1).let { if (it > 2) PARTY else it.coerceAtLeast(1) }

    /** Test builds can be started on a script: `--es source scripted --ei people 2`. */
    private fun fromIntent(): Choice {
        if (!debuggable) return Choice()
        return Choice(
            people = peopleFromIntent(),
            source = SourceKind.entries.firstOrNull {
                it.name.equals(intent.getStringExtra("source"), ignoreCase = true)
            } ?: SourceKind.CAMERA,
            facing = Facing.entries.firstOrNull {
                it.name.equals(intent.getStringExtra("facing"), ignoreCase = true)
            },
            capes = if (intent.hasExtra("capes")) intent.getBooleanExtra("capes", false) else null,
        )
    }

    private fun stats(): String {
        return "${session.stats()}, heat ${session.heat}"
    }

    private fun beep() {
        val made = tone ?: ToneGenerator(AudioManager.STREAM_MUSIC, 80).also { tone = it }
        made.startTone(ToneGenerator.TONE_PROP_BEEP, 90)
    }

    private fun describe(result: LagMeter.Result?): String =
        if (result == null) getString(R.string.lag_unclear)
        else getString(R.string.lag_result, result.delayMs, result.spreadMs, result.claps)

    private fun hideSystemBars() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
    }
}

/** The family. A new game is one module and one line here. */
private val GAMES: List<Game> = listOf(FruitGame(), BeatGame(), DanceGame(), BopGame(), RunGame(), FreezeGame())

private const val MUSIC = "music"
private const val REMOTE = "remote"
private const val DELAY = "delay:"
private const val GUESS_PHONE_MS = 120
private const val GUESS_TV_MS = 300
