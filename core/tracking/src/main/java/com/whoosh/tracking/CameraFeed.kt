package com.whoosh.tracking

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.ImageFormat
import android.hardware.HardwareBuffer
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.CaptureResult
import android.hardware.camera2.TotalCaptureResult
import android.hardware.camera2.params.OutputConfiguration
import android.hardware.camera2.params.SessionConfiguration
import android.media.ImageReader
import android.os.Handler
import android.util.Log
import android.util.Range
import com.whoosh.render.Picture
import java.util.concurrent.Executor

/**
 * One camera stream into GPU buffers. Camera2 directly: one stream, a locked frame rate and the
 * sensor's own time stamps are all that is needed.
 *
 * Everything happens on [handler]'s thread.
 */
class CameraFeed(
    private val context: Context,
    private val handler: Handler,
    private val onPicture: () -> Unit,
    private val onError: (String) -> Unit,
) {
    private val executor = Executor { handler.post(it) }
    private var reader: ImageReader? = null
    private var device: CameraDevice? = null
    private var session: CameraCaptureSession? = null
    private var request: CaptureRequest.Builder? = null
    private var light = LightMeter()
    private var rotation = 0
    @Volatile private var running = false

    @Volatile var gain = 0
        private set

    /** The most the camera should deliver; light may allow less. Half speed lets the sensor rest. */
    private var cap = 60

    val fps: Int get() = minOf(light.fps, cap)

    val dark: Boolean get() = light.fps < 60

    fun limit(wanted: Int) {
        val new = if (wanted > 30) 60 else 30
        if (new == cap) return
        cap = new
        Log.i(TAG, "paced, now $fps fps")
        repeat()
    }

    /** The caller has made sure that the camera permission was granted. */
    @SuppressLint("MissingPermission")
    fun start(facing: Facing, displayRotation: Int) {
        stop()
        running = true
        light = LightMeter()
        cap = 60
        try {
            val lens = Lens.choose(context, facing)
            rotation = lens.rotation(displayRotation)
            Log.i(TAG, "camera ${lens.id} $facing rotation $rotation")
            reader = ImageReader.newInstance(
                WIDTH, HEIGHT, ImageFormat.PRIVATE, BUFFERS, HardwareBuffer.USAGE_GPU_SAMPLED_IMAGE,
            ).apply { setOnImageAvailableListener({ onPicture() }, handler) }
            context.getSystemService(CameraManager::class.java)
                .openCamera(lens.id, executor, Opened())
        } catch (e: Exception) {
            fail("open", e)
        }
    }

    /** The newest picture, or null. The caller closes it. */
    fun take(): Picture? {
        val image = try {
            reader?.acquireLatestImage()
        } catch (e: IllegalStateException) {
            // All buffers are still being shown; this picture is skipped.
            Log.w(TAG, "no free buffer")
            null
        } ?: return null
        val buffer = image.hardwareBuffer
        if (buffer == null) {
            image.close()
            return null
        }
        image.fence.use { it.awaitForever() }
        return Picture(image.timestamp, buffer, rotation) { image.close() }
    }

    fun stop() {
        running = false
        session?.close()
        session = null
        device?.close()
        device = null
        request = null
        // Pictures already handed out stay valid until they are closed.
        reader?.close()
        reader = null
    }

    private inner class Opened : CameraDevice.StateCallback() {
        override fun onOpened(camera: CameraDevice) {
            val surface = reader?.surface
            if (!running || surface == null) return camera.close()
            device = camera
            try {
                val output = listOf(OutputConfiguration(surface))
                camera.createCaptureSession(
                    SessionConfiguration(
                        SessionConfiguration.SESSION_REGULAR, output, executor, Configured(camera),
                    )
                )
            } catch (e: Exception) {
                fail("session", e)
            }
        }

        override fun onDisconnected(camera: CameraDevice) {
            camera.close()
            if (running) onError("camera taken by another app")
        }

        override fun onError(camera: CameraDevice, error: Int) {
            camera.close()
            if (running) onError("camera error $error")
        }
    }

    private inner class Configured(private val camera: CameraDevice) :
        CameraCaptureSession.StateCallback() {
        override fun onConfigured(made: CameraCaptureSession) {
            val surface = reader?.surface
            if (!running || surface == null) return made.close()
            session = made
            request = camera.createCaptureRequest(CameraDevice.TEMPLATE_RECORD).apply {
                addTarget(surface)
                // Stabilising crops the view and adds delay; sharpening adds noise to the ink lines.
                set(
                    CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE,
                    CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE_OFF,
                )
                set(
                    CaptureRequest.NOISE_REDUCTION_MODE,
                    CaptureRequest.NOISE_REDUCTION_MODE_FAST,
                )
            }
            repeat()
        }

        override fun onConfigureFailed(made: CameraCaptureSession) = onError("camera setup failed")
    }

    private fun repeat() {
        val builder = request ?: return
        builder.set(CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE, Range(fps, fps))
        try {
            session?.setSingleRepeatingRequest(builder.build(), executor, Metered())
        } catch (e: Exception) {
            fail("repeat", e)
        }
    }

    private inner class Metered : CameraCaptureSession.CaptureCallback() {
        override fun onCaptureCompleted(
            s: CameraCaptureSession,
            r: CaptureRequest,
            result: TotalCaptureResult,
        ) {
            gain = result[CaptureResult.SENSOR_SENSITIVITY] ?: return
            val time = result[CaptureResult.SENSOR_TIMESTAMP] ?: return
            if (running && light.update(gain, time)) {
                Log.i(TAG, "light changed, now ${light.fps} fps")
                repeat()
            }
        }
    }

    private fun fail(what: String, e: Exception) {
        Log.e(TAG, what, e)
        onError("camera: ${e.message}")
    }

    companion object {
        private const val TAG = "Whoosh.Camera"
        const val WIDTH = 1920
        const val HEIGHT = 1440
        private const val BUFFERS = 8
    }
}
