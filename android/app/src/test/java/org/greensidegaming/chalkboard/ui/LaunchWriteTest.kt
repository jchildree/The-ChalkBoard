package org.greensidegaming.chalkboard.ui

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class LaunchWriteTest {
    @Test
    fun writeFinishesWhenScopeIsCancelledStraightAway() = runBlocking {
        val scope = CoroutineScope(coroutineContext + Job())
        val steps = mutableListOf<String>()
        val job = scope.launchWrite {
            delay(10)
            steps += "read"
            delay(10)
            steps += "write"
        }
        scope.cancel()
        job.join()
        assertEquals(listOf("read", "write"), steps)
    }
}
