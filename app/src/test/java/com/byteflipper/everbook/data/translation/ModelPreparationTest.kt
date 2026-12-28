package com.byteflipper.everbook.data.translation

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class ModelPreparationTest {
    @Test fun installedModelWorksOffline() = runTest {
        prepareModel({ true }, { error("Network checked") }, { false }) { error("Download started") }
    }

    @Test fun successfulRetryClearsFailure() = runTest {
        var attempts = 0
        prepareModel({ false }, {}, { true }) {
            if (++attempts == 1) error("Temporary failure")
        }
        assertEquals(2, attempts)
    }

    @Test fun retryChecksDiskAgain() = runTest {
        var attempts = 0
        prepareModel({ attempts > 0 }, {}, { true }) {
            attempts++
            error("Late completion")
        }
        assertEquals(1, attempts)
    }

    @Test(expected = CancellationException::class)
    fun cancellationIsNeverRetried() = runTest {
        prepareModel({ false }, {}, { error("Unexpected retry") }) { throw CancellationException() }
    }
}
