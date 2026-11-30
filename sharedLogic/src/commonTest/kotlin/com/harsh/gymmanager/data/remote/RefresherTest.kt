package com.harsh.gymmanager.data.remote

import com.harsh.gymmanager.domain.NoConnectionException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse

@OptIn(ExperimentalCoroutinesApi::class)
class RefresherTest {
    @Test
    fun reloadWaitsForEveryWatchedReadToComeBack() = runTest {
        val refresher = Refresher()
        var server = 1
        var slow = CompletableDeferred(Unit)
        val seen = mutableListOf<Int>()
        val watching = launch { refresher.observe { slow.await(); server }.toList(seen) }
        runCurrent()
        assertEquals(listOf(1), seen)

        server = 2
        slow = CompletableDeferred()
        val reload = async { refresher.reload() }
        runCurrent()
        assertFalse(reload.isCompleted, "Still waiting for the read")

        slow.complete(Unit)
        reload.await()
        assertEquals(listOf(1, 2), seen)
        watching.cancel()
    }

    @Test
    fun reloadSaysWhyAReadFailed() = runTest {
        val refresher = Refresher()
        var offline = false
        val watching = launch { refresher.observe { if (offline) throw NoConnectionException() else 1 }.collect {} }
        runCurrent()

        offline = true
        assertFailsWith<NoConnectionException> { refresher.reload() }

        offline = false
        refresher.reload()
        watching.cancel()
    }

    @Test
    fun reloadWithNothingWatchedReturnsAtOnce() = runTest {
        val refresher = Refresher()
        refresher.reload()
    }
}
