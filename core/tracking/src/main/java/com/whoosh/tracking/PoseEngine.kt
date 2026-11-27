package com.whoosh.tracking

import android.content.Context
import android.util.Log
import com.google.mediapipe.framework.image.ByteBufferExtractor
import com.google.mediapipe.framework.image.ByteBufferImageBuilder
import com.google.mediapipe.framework.image.MPImage
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.core.Delegate
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarker
import com.whoosh.game.Body
import com.whoosh.game.Joint
import com.whoosh.game.Point
import com.whoosh.game.Vec2
import java.nio.ByteBuffer

/**
 * Finds one person, or up to [people]. It blocks until the bodies in this very picture are known.
 * MediaPipe's several-person mode searches the whole picture whenever someone is missing, so it suits
 * only a slow search for who is there, not following players picture by picture.
 */
class PoseEngine(context: Context, val cutOut: Boolean = false, private val people: Int = 1) : AutoCloseable {
    private val landmarker: PoseLandmarker
    private var lastMs = 0L
    private var onGpu = true

    /**
     * How surely each pixel of the last picture shows the person, row by row: four bytes each, of which the
     * first counts. MediaPipe calls them floats, which is only true on the CPU; PoseCostTest notices when
     * that changes. Without the GPU there is no cut-out, but a game.
     */
    var mask: ByteBuffer? = null
        private set

    init {
        landmarker = create(context, Delegate.GPU)
            ?: create(context, Delegate.CPU)?.also { onGpu = false }
            ?: error("the pose model does not start")
    }

    private fun create(context: Context, delegate: Delegate): PoseLandmarker? =
        try {
            val base = BaseOptions.builder().setModelAssetPath(MODEL).setDelegate(delegate)
            PoseLandmarker.createFromOptions(
                context,
                PoseLandmarker.PoseLandmarkerOptions.builder()
                    .setBaseOptions(base.build())
                    .setRunningMode(RunningMode.VIDEO)
                    .setNumPoses(people)
                    .setOutputSegmentationMasks(cutOut)
                    .build(),
            ).also { Log.i(TAG, "pose on $delegate") }
        } catch (e: RuntimeException) {
            Log.w(TAG, "$delegate: ${e.message}")
            null
        }

    /** [place] turns a fraction of the small picture into stage units. */
    fun find(
        rgba: ByteBuffer,
        width: Int,
        height: Int,
        timeNs: Long,
        place: (Float, Float) -> Vec2,
    ): Body? = findAll(rgba, width, height, timeNs, place).firstOrNull()

    /** Everyone found, up to [people]. */
    fun findAll(
        rgba: ByteBuffer,
        width: Int,
        height: Int,
        timeNs: Long,
        place: (Float, Float) -> Vec2,
    ): List<Body> {
        rgba.rewind()
        val image = ByteBufferImageBuilder(rgba, width, height, MPImage.IMAGE_FORMAT_RGBA).build()
        // MediaPipe refuses a time that does not grow.
        lastMs = maxOf(lastMs + 1, timeNs / 1_000_000)
        val result = image.use { landmarker.detectForVideo(it, lastMs) }
        if (cutOut && onGpu) {
            mask = result.segmentationMasks().orElse(null)?.firstOrNull()?.let(ByteBufferExtractor::extract)
        }
        return result.landmarks().filter { it.size == Joint.COUNT }.map { points ->
            Body(points.map { Point(place(it.x(), it.y()), it.visibility().orElse(1f)) })
        }
    }

    override fun close() = landmarker.close()

    private companion object {
        const val TAG = "Whoosh.Pose"
        const val MODEL = "pose_landmarker_full.task"
    }
}
