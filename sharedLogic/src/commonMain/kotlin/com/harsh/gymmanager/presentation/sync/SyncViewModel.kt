package com.harsh.gymmanager.presentation.sync

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.harsh.gymmanager.domain.repository.GymSync
import com.harsh.gymmanager.presentation.UiMessage
import com.harsh.gymmanager.presentation.toUiMessage
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

/**
 * Pull to refresh for a screen showing the gym's records: [refresh] reads them from the server again
 * and [isRefreshing] stays true until that's done. A failure is said once through [messages].
 * With no [sync] (demo mode and other phone-only data) there's nothing to fetch, so [canRefresh] is false.
 */
class SyncViewModel(private val sync: GymSync?) : ViewModel() {
    val canRefresh: Boolean get() = sync != null

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    /** Why a refresh failed, said once. */
    private val messageChannel = Channel<UiMessage>(Channel.BUFFERED)
    val messages: Flow<UiMessage> = messageChannel.receiveAsFlow()

    fun refresh() {
        val sync = sync ?: return
        // A second pull while one is under way rides along with it.
        if (_isRefreshing.value) return
        _isRefreshing.value = true
        viewModelScope.launch {
            try {
                sync.syncNow()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                messageChannel.send(e.toUiMessage())
            } finally {
                _isRefreshing.value = false
            }
        }
    }
}
