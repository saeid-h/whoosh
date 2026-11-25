package com.whoosh.tracking

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.view.Surface

enum class Facing { FRONT, REAR_WIDE }

/** The camera chosen for a [Facing] and how its pictures must be turned. */
class Lens private constructor(val id: String, private val facing: Facing, private val sensor: Int) {
    /** Clockwise degrees that make a picture upright. [displayRotation] is a Surface.ROTATION_ value. */
    fun rotation(displayRotation: Int): Int {
        val display = when (displayRotation) {
            Surface.ROTATION_90 -> 90
            Surface.ROTATION_180 -> 180
            Surface.ROTATION_270 -> 270
            else -> 0
        }
        return if (facing == Facing.FRONT) (sensor + display) % 360 else (sensor - display + 360) % 360
    }

    companion object {
        fun choose(context: Context, facing: Facing): Lens {
            val manager = context.getSystemService(CameraManager::class.java)
            val want =
                if (facing == Facing.FRONT) CameraCharacteristics.LENS_FACING_FRONT
                else CameraCharacteristics.LENS_FACING_BACK
            val found = manager.cameraIdList
                .map { it to manager.getCameraCharacteristics(it) }
                .filter { it.second[CameraCharacteristics.LENS_FACING] == want }
            // The widest view is the largest sensor for the focal length. Front: the first is the main one.
            val (id, info) =
                (if (facing == Facing.FRONT) found.firstOrNull() else found.maxByOrNull { view(it.second) })
                    ?: error("no $facing camera")
            return Lens(id, facing, info[CameraCharacteristics.SENSOR_ORIENTATION] ?: 0)
        }

        private fun view(info: CameraCharacteristics): Float {
            val focal = info[CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS]?.minOrNull()
            val size = info[CameraCharacteristics.SENSOR_INFO_PHYSICAL_SIZE]
            return if (focal == null || size == null) 0f else size.width / focal
        }
    }
}
