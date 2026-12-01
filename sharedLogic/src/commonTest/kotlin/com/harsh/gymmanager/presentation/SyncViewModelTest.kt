package com.harsh.gymmanager.presentation

import com.harsh.gymmanager.domain.NoConnectionException
import com.harsh.gymmanager.domain.repository.GymSync
import com.harsh.gymmanager.presentation.sync.SyncViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class SyncViewModelTest {
    private val dispatcher = StandardTestDispatcher()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun spinsUntilTheServerAnswers() = runTest(dispatcher) {
        val answered = CompletableDeferred<Unit>()
        var syncs = 0
        val vm = SyncViewModel(GymSync { syncs++; answered.await() })
        assertTrue(vm.canRefresh)

        vm.refresh()
        runCurrent()
        assertTrue(vm.isRefreshing.value)
        // Pulling again while it's under way doesn't start another.
        vm.refresh()
        runCurrent()
        assertEquals(1, syncs)

        answered.complete(Unit)
        runCurrent()
        assertFalse(vm.isRefreshing.value)
    }

    @Test
    fun saysWhenTheServerCantBeReached() = runTest(dispatcher) {
        val vm = SyncViewModel(GymSync { throw NoConnectionException() })
        vm.refresh()
        runCurrent()
        assertFalse(vm.isRefreshing.value)
        assertEquals(UiMessage.NoConnection, vm.messages.first())
    }

    @Test
    fun recordsOnThePhoneHaveNothingToFetch() = runTest(dispatcher) {
        val vm = SyncViewModel(null)
        assertFalse(vm.canRefresh)
        vm.refresh()
        runCurrent()
        assertFalse(vm.isRefreshing.value)
    }
}
