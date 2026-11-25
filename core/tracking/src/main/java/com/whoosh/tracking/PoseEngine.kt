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
 * Finds one person. It blocks until the body in this very picture is known. MediaPipe's own
 * several-person mode is not used: it searches the whole picture whenever someone is missing.
 */
class PoseEngine(context: Context, val cutOut: Boolean = false) : AutoCloseable {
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
                    .setNumPoses(1)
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
    ): Body? {
        rgba.rewind()
        val image = ByteBufferImageBuilder(rgba, width, height, MPImage.IMAGE_FORMAT_RGBA).build()
        // MediaPipe refuses a time that does not grow.
        lastMs = maxOf(lastMs + 1, timeNs / 1_000_000)
        val result = image.use { landmarker.detectForVideo(it, lastMs) }
        if (cutOut && onGpu) {
            mask = result.segmentationMasks().orElse(null)?.firstOrNull()?.let(ByteBufferExtractor::extract)
        }
        return result.landmarks().firstOrNull { it.size == Joint.COUNT }?.let { points ->
            Body(points.map { Point(place(it.x(), it.y()), it.visibility().orElse(1f)) })
        }
    }

    override fun close() = landmarker.close()

    private companion object {
        const val TAG = "Whoosh.Pose"
        const val MODEL = "pose_landmarker_full.task"
    }
}
