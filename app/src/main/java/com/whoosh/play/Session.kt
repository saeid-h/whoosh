package com.whoosh.play

import android.content.Context
import android.util.Log
import com.whoosh.tracking.CameraSetup
import com.whoosh.tracking.CameraSource
import com.whoosh.tracking.Facing
import com.whoosh.tracking.ReplaySource
import com.whoosh.tracking.ScriptedSource
import com.whoosh.tracking.Seen
import com.whoosh.tracking.SkeletonTape
import com.whoosh.tracking.TrackingSource
import java.io.File
import java.io.Writer
import java.util.Locale

enum class SourceKind { CAMERA, SCRIPTED, REPLAY }

data class Choice(
    val people: Int = 1,
    val source: SourceKind = SourceKind.CAMERA,
    val rotation: Int = 0,
    /** Normally follows from [people]; test builds can force it. */
    val facing: Facing? = null,
    /** Two players' cut-outs cost a quarter of the tracking speed, so only test builds force them. */
    val capes: Boolean? = null,
)

/** Runs one source of players and, in test builds, tapes their skeletons. */
class Session(
    private val context: Context,
    private val onSeen: (Seen) -> Unit,
    private val onError: (String) -> Unit,
) {
    private var source: TrackingSource? = null
    @Volatile private var tape: Writer? = null

    var lively = false
        set(value) {
            field = value
            pace()
        }

    var heat = 0
        set(value) {
            field = value
            pace()
        }

    /** The camera has slowed down for lack of light. */
    val dark: Boolean get() = (source as? CameraSource)?.dark == true

    val taping: Boolean get() = tape != null

    /** Readable over adb, in the app's own folder; never leaves the phone by itself. */
    private val tapes = File(context.getExternalFilesDir(null), "skeletons")

    fun start(choice: Choice) {
        stop()
        val made = when (choice.source) {
            SourceKind.CAMERA -> CameraSource(
                context,
                CameraSetup(
                    choice.facing ?: if (choice.people == 1) Facing.FRONT else Facing.REAR_WIDE,
                    choice.people, choice.rotation, cutOut = choice.capes ?: (choice.people == 1),
                ),
                onError,
            )
            SourceKind.SCRIPTED -> ScriptedSource(choice.people)
            SourceKind.REPLAY -> newestTape()?.let { ReplaySource(it, choice.people) }
                ?: return onError("no recording yet")
        }
        source = made
        pace()
        made.start { seen ->
            tape?.let { synchronized(it) { if (tape === it) SkeletonTape.write(it, seen.tracked) } }
            onSeen(seen)
        }
    }

    fun stop() {
        source?.stop()
        source = null
        setTaping(false)
    }

    private fun pace() {
        val pace = (source as? CameraSource)?.pace ?: return
        pace.lively = lively
        pace.heat = heat
    }

    fun frameAgain() = (source as? CameraSource)?.frameAgain()

    fun setTaping(on: Boolean) {
        val old = tape
        tape = null
        // The tracking thread may be writing its last line.
        old?.let { synchronized(it) { it.close() } }
        if (on) {
            tapes.mkdirs()
            tape = File(tapes, "${System.currentTimeMillis()}.txt").bufferedWriter()
        }
    }

    fun deleteTapes() {
        setTaping(false)
        tapes.deleteRecursively()
    }

    fun stats(): String {
        val camera = source as? CameraSource ?: return source?.javaClass?.simpleName ?: "stopped"
        val perSecond = camera.gapMs.average().let { if (it > 0) 1000 / it else 0f }
        val cost = camera.trackMs.mapIndexedNotNull { people, ms ->
            if (ms.average() == 0f) null
            else String.format(
                Locale.ROOT, "%dp %.0f/%.0f ms", people, ms.percentile(0.5f), ms.percentile(0.95f),
            )
        }
        return String.format(
            Locale.ROOT, "%.0f/s of %d, sees %d, %s, camera %d fps, gain %d",
            perSecond, camera.pace.wanted, camera.playersSeen, cost.joinToString(", "), camera.cameraFps, camera.gain,
        )
    }

    private fun newestTape(): List<SkeletonTape.Entry>? = try {
        tapes.listFiles()?.maxByOrNull { it.name }?.bufferedReader()?.use(SkeletonTape::read)
    } catch (e: RuntimeException) {
        Log.w("Whoosh.Session", "unreadable tape", e)
        null
    }
}
