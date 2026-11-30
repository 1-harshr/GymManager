package com.harsh.gymmanager.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.harsh.gymmanager.LocalAppDependencies
import com.harsh.gymmanager.presentation.sync.SyncViewModel
import com.harsh.gymmanager.ui.LocalSnackbar
import com.harsh.gymmanager.ui.format.resolve
import com.harsh.gymmanager.ui.theme.MyGymTheme

/** Pull down at the top of [content] to refresh it, with the spinner in the app's colours. */
@Composable
fun RefreshBox(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    val state = rememberPullToRefreshState()
    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier,
        state = state,
        enabled = enabled,
        indicator = {
            PullToRefreshDefaults.Indicator(
                state = state,
                isRefreshing = isRefreshing,
                // Below the status bar, unless a banner above already took that room.
                modifier = Modifier.align(Alignment.TopCenter).windowInsetsPadding(WindowInsets.statusBars),
                containerColor = MyGymTheme.colors.surface,
                color = MyGymTheme.colors.accent,
            )
        },
        content = content,
    )
}

/**
 * Pull to refresh for a screen of the gym's records: reads them from the server again and says if
 * that failed. Where the records live on the phone (demo mode) there's nothing to fetch, so it's
 * a plain box.
 */
@Composable
fun GymRefreshBox(
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    val sync = LocalAppDependencies.current.sync
    if (sync == null) {
        Box(modifier, content = content)
        return
    }
    val vm = viewModel { SyncViewModel(sync) }
    val snackbar = LocalSnackbar.current
    LaunchedEffect(vm) { vm.messages.collect { snackbar.showSnackbar(it.resolve()) } }
    val isRefreshing by vm.isRefreshing.collectAsStateWithLifecycle()
    RefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = vm::refresh,
        modifier = modifier,
        enabled = enabled,
        content = content,
    )
}
