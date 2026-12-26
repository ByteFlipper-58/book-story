package com.byteflipper.everbook.data.ads

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.annotation.MainThread
import com.google.android.gms.ads.MobileAds

/** Main-thread callers share one initialization. Keep only the latest request per manager. */
internal object AdMobInitializer {
    private val waiting = mutableMapOf<Any, () -> Unit>()
    private var started = false
    var ready = false
        private set

    @MainThread
    fun whenReady(context: Context, owner: Any, action: () -> Unit) {
        if (ready) return action()
        waiting[owner] = action
        if (started) return
        started = true
        MobileAds.initialize(context.applicationContext) {
            Handler(Looper.getMainLooper()).post {
                ready = true
                val callbacks = waiting.values.toList()
                waiting.clear()
                callbacks.forEach { it() }
            }
        }
    }

    @MainThread
    fun cancel(owner: Any) {
        waiting.remove(owner)
    }
}
