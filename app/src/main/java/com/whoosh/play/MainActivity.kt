package com.whoosh.play

import android.Manifest
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Bundle
import android.os.PowerManager
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.res.ResourcesCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.whoosh.audio.Sounds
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

    private val debuggable get() = applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0

    private val ask = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        allowed = it
        if (it) restart()
    }

    override fun onCreate(saved: Bundle?) {
        super.onCreate(saved)
        // Players stand away from the phone and never touch it during a round.
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val persian = resources.configuration.locales[0].language == "fa"
        val font = if (persian) com.whoosh.ui.R.font.lalezar else com.whoosh.ui.R.font.bangers
        sounds = Sounds(this)
        mirror = newMirror()
        scene = WhooshScene(
            face = checkNotNull(ResourcesCompat.getFont(this, font)),
            games = GAMES,
            first = ::firstScreen,
            title = { getString(it) },
            words = resources.getStringArray(R.array.burst_words).toList(),
            sounds = sounds,
            stats = ::stats,
            onPeople = { people -> runOnUiThread { people(people) } },
            onFrame = { runOnUiThread { session.frameAgain() } },
        )
        stage = GlStage(scene)
        session = Session(this, scene::offer) { runOnUiThread { problem = it } }
        tv = TvOutput(this, stage) { tvName = it }
        choice = fromIntent()
        allowed = checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        setContent {
            ParentPanel(
                PanelState(choice, allowed, problem, tvName, lag, taping, debuggable),
                stage,
                PanelActions(
                    onTap = scene::tap,
                    onHub = { scene.request(Hub()) },
                    onMirror = { mirror = newMirror(); scene.request(mirror) },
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
        tv.start()
        if (allowed || choice.source != SourceKind.CAMERA) restart()
        else ask.launch(Manifest.permission.CAMERA)
    }

    override fun onPause() {
        session.stop()
        taping = false
        tv.stop()
        super.onPause()
    }

    override fun onDestroy() {
        stage.release()
        sounds.release()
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

    private fun newMirror() = MirrorScreen(::beep) { runOnUiThread { lag = describe(it) } }

    /** Test builds can jump to a round: `--es screen fruit --es level hero`. */
    private fun firstScreen(): Screen {
        val level = if (intent.getStringExtra("level") == "hero") Level.HERO else Level.KID
        return when (if (debuggable) intent.getStringExtra("screen") else null) {
            "mirror" -> mirror
            "fruit" -> StepIn(GAMES.first(), intent.getIntExtra("people", 1).coerceIn(1, 2), level)
            else -> Hub()
        }
    }

    private fun restart() {
        problem = null
        session.start(choice.copy(rotation = display.rotation))
        taping = false
    }

    /** Test builds can be started on a script: `--es source scripted --ei people 2`. */
    private fun fromIntent(): Choice {
        if (!debuggable) return Choice()
        return Choice(
            people = intent.getIntExtra("people", 1).coerceIn(1, 2),
            source = SourceKind.entries.firstOrNull {
                it.name.equals(intent.getStringExtra("source"), ignoreCase = true)
            } ?: SourceKind.CAMERA,
            facing = Facing.entries.firstOrNull {
                it.name.equals(intent.getStringExtra("facing"), ignoreCase = true)
            },
        )
    }

    private fun stats(): String {
        val heat = getSystemService(PowerManager::class.java).currentThermalStatus
        return "${session.stats()}, heat $heat"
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
private val GAMES: List<Game> = listOf(FruitGame())
