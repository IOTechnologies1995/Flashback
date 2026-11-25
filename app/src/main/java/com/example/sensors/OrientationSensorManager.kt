package com.example.sensors

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import com.example.model.DeviceOrientation
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

class OrientationSensorManager(context: Context) {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager

    fun observeOrientation(): Flow<DeviceOrientation> = callbackFlow {
        val rotationSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        val accelSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val magSensor = sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)

        if (rotationSensor == null && (accelSensor == null || magSensor == null)) {
            trySend(DeviceOrientation(azimuthDegrees = 0f, pitchDegrees = 0f, hasHardwareSensor = false))
            awaitClose { }
            return@callbackFlow
        }

        val rotationMatrix = FloatArray(9)
        val remappedMatrix = FloatArray(9)
        val orientationAngles = FloatArray(3)
        val gravity = FloatArray(3)
        val geomagnetic = FloatArray(3)
        var hasGravity = false
        var hasMagnetic = false

        // Circular exponential moving average state for jitter-free AR compass
        var smoothSin = 0.0
        var smoothCos = 1.0
        var smoothPitch = 0f
        var initialized = false
        val alpha = 0.16

        fun emitOrientation(rawAzimuthDeg: Float, rawPitchDeg: Float, rawRollDeg: Float) {
            val rad = Math.toRadians(rawAzimuthDeg.toDouble())
            if (!initialized) {
                smoothSin = sin(rad)
                smoothCos = cos(rad)
                smoothPitch = rawPitchDeg
                initialized = true
            } else {
                smoothSin = smoothSin * (1.0 - alpha) + sin(rad) * alpha
                smoothCos = smoothCos * (1.0 - alpha) + cos(rad) * alpha
                smoothPitch = smoothPitch * (1f - alpha.toFloat()) + rawPitchDeg * alpha.toFloat()
            }

            val filteredAzimuth = ((Math.toDegrees(atan2(smoothSin, smoothCos)) + 360.0) % 360.0).toFloat()
            trySend(
                DeviceOrientation(
                    azimuthDegrees = filteredAzimuth,
                    pitchDegrees = smoothPitch,
                    rollDegrees = rawRollDeg,
                    hasHardwareSensor = true
                )
            )
        }

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                when (event.sensor.type) {
                    Sensor.TYPE_ROTATION_VECTOR -> {
                        SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                        // Remap for phone held upright looking outward through rear camera
                        SensorManager.remapCoordinateSystem(
                            rotationMatrix,
                            SensorManager.AXIS_X,
                            SensorManager.AXIS_Z,
                            remappedMatrix
                        )
                        SensorManager.getOrientation(remappedMatrix, orientationAngles)
                        val azimuth = ((Math.toDegrees(orientationAngles[0].toDouble()) + 360.0) % 360.0).toFloat()
                        val pitch = Math.toDegrees(orientationAngles[1].toDouble()).toFloat()
                        val roll = Math.toDegrees(orientationAngles[2].toDouble()).toFloat()
                        emitOrientation(azimuth, pitch, roll)
                    }

                    Sensor.TYPE_ACCELEROMETER -> {
                        System.arraycopy(event.values, 0, gravity, 0, 3)
                        hasGravity = true
                        if (hasMagnetic && SensorManager.getRotationMatrix(rotationMatrix, null, gravity, geomagnetic)) {
                            SensorManager.remapCoordinateSystem(
                                rotationMatrix,
                                SensorManager.AXIS_X,
                                SensorManager.AXIS_Z,
                                remappedMatrix
                            )
                            SensorManager.getOrientation(remappedMatrix, orientationAngles)
                            val azimuth = ((Math.toDegrees(orientationAngles[0].toDouble()) + 360.0) % 360.0).toFloat()
                            val pitch = Math.toDegrees(orientationAngles[1].toDouble()).toFloat()
                            val roll = Math.toDegrees(orientationAngles[2].toDouble()).toFloat()
                            emitOrientation(azimuth, pitch, roll)
                        }
                    }

                    Sensor.TYPE_MAGNETIC_FIELD -> {
                        System.arraycopy(event.values, 0, geomagnetic, 0, 3)
                        hasMagnetic = true
                    }
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        if (rotationSensor != null) {
            sensorManager.registerListener(listener, rotationSensor, SensorManager.SENSOR_DELAY_UI)
        } else {
            accelSensor?.let { sensorManager.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI) }
            magSensor?.let { sensorManager.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI) }
        }

        awaitClose {
            sensorManager.unregisterListener(listener)
        }
    }
}
