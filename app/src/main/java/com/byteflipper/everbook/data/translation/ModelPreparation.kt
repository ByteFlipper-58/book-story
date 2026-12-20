package com.byteflipper.everbook.data.translation

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

/** Call while holding the language lock. A failed SDK task may still have installed the model. */
internal suspend fun prepareModel(
    installed: suspend () -> Boolean,
    checkNetwork: () -> Unit,
    retryable: (Exception) -> Boolean,
    download: suspend () -> Unit
) {
    if (installed()) return
    checkNetwork()
    try {
        download()
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        if (!retryable(error)) throw error
        delay(1_000)
        if (installed()) return
        checkNetwork()
        download()
    }
}
