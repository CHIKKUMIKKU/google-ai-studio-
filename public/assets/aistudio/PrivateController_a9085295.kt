package com.example.fastdownloader

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlin.math.sqrt

object PrivateHideController {
    private val _hideEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val hideEvents: SharedFlow<Unit> = _hideEvents.asSharedFlow()

    fun trigger() {
        _hideEvents.tryEmit(Unit)
    }
}

class ShakePrivateDetector(
    context: Context,
    private val onShakeTriggered: () -> Unit
) : SensorEventListener {
    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val accelerometer = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private var lastShakeTime = 0L
    private var shakeCount = 0
    private var lastTriggerTime = 0L

    fun start() {
        if (accelerometer != null) {
            sensorManager?.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_UI)
        }
    }

    fun stop() {
        sensorManager?.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent?) {
        val vals = event?.values ?: return
        val gX = vals[0] / SensorManager.GRAVITY_EARTH
        val gY = vals[1] / SensorManager.GRAVITY_EARTH
        val gZ = vals[2] / SensorManager.GRAVITY_EARTH
        val gForce = sqrt(gX * gX + gY * gY + gZ * gZ)

        if (gForce >= 2.7f) {
            val now = System.currentTimeMillis()
            if (now - lastTriggerTime < 1500L) return
            if (now - lastShakeTime > 800L) {
                shakeCount = 0
            }
            lastShakeTime = now
            shakeCount++
            if (shakeCount >= 2) {
                shakeCount = 0
                lastTriggerTime = now
                onShakeTriggered()
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
}
