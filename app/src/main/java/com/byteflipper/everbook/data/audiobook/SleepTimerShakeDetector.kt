/*
 * EverBook — a modified fork of Book's Story, a free and open-source Material You eBook reader.
 * Copyright (C) 2024-2025 Acclorite
 * Modified by ByteFlipper for EverBook
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.byteflipper.everbook.data.audiobook

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Lightweight accelerometer listener used ONLY while an audiobook sleep timer is active
 * (or during its brief post-pause grace window) so there is zero battery impact otherwise.
 *
 * Requires two sharp acceleration spikes within 450 ms to avoid false triggers from
 * setting the phone down on a nightstand.
 */
@Singleton
class SleepTimerShakeDetector @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val sensorManager: SensorManager? =
        context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val accelerometer: Sensor? =
        sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    private var active = false
    private var callback: (() -> Unit)? = null
    private var lastSpikeMs = 0L
    private var spikeCount = 0
    private var lastTriggerMs = 0L

    private val listener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            if (!active) return
            val gx = event.values[0] / SensorManager.GRAVITY_EARTH
            val gy = event.values[1] / SensorManager.GRAVITY_EARTH
            val gz = event.values[2] / SensorManager.GRAVITY_EARTH
            val gForce = sqrt(gx * gx + gy * gy + gz * gz)
            val deltaFromRest = abs(gForce - 1.0f)

            if (deltaFromRest < SHAKE_DELTA_G_THRESHOLD) return

            val now = SystemClock.elapsedRealtime()
            if (now - lastTriggerMs < TRIGGER_COOLDOWN_MS) return

            if (now - lastSpikeMs > SPIKE_WINDOW_MS) {
                spikeCount = 1
            } else {
                spikeCount++
            }
            lastSpikeMs = now

            if (spikeCount >= REQUIRED_SPIKES) {
                spikeCount = 0
                lastTriggerMs = now
                callback?.invoke()
            }
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    }

    fun start(onShake: () -> Unit) {
        callback = onShake
        if (active) return
        val sensor = accelerometer ?: return
        val mgr = sensorManager ?: return
        spikeCount = 0
        lastSpikeMs = 0L
        active = mgr.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
    }

    fun stop() {
        callback = null
        if (!active) return
        active = false
        sensorManager?.unregisterListener(listener)
    }

    private companion object {
        const val SHAKE_DELTA_G_THRESHOLD = 1.25f
        const val SPIKE_WINDOW_MS = 450L
        const val REQUIRED_SPIKES = 2
        const val TRIGGER_COOLDOWN_MS = 2_500L
    }
}
