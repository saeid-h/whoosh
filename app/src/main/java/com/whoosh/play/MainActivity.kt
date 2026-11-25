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
import com.whoosh.game.LagMeter
import com.whoosh.render.GlStage
import com.whoosh.tracking.Facing

class MainActivity : ComponentActivity() {
    private lateinit var scene: SeeYourselfScene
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
        val face = checkNotNull(ResourcesCompat.getFont(this, com.whoosh.ui.R.font.bangers))
        scene = SeeYourselfScene(face, ::beep, { runOnUiThread { lag = describe(it) } }, ::stats)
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
                    onChoice = ::choose,
                    onColour = { scene.colour = if (scene.colour > 0.5f) 0f else 1f },
                    onStats = { scene.showStats = !scene.showStats },
                    onZero = scene::resetCounts,
                    onFrame = { session.frameAgain() },
                    onLagTest = { lag = null; scene.startLagTest() },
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
        return "${session.stats()}, ${(scene.slowFrames() * 100).toInt()}% slow, heat $heat"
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
