package com.harsh.gymmanager.ui.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * Whether the phone has a network that can reach the internet: the current answer first, then each
 * change as the system reports it. Nothing is polled.
 */
@Composable
expect fun rememberOnlineFlow(): Flow<Boolean>

/** [rememberOnlineFlow] as state; assumes online until the first answer so nothing flashes at launch. */
@Composable
fun rememberIsOnline(): Boolean {
    val flow = rememberOnlineFlow()
    val online by remember(flow) { flow.distinctUntilChanged() }.collectAsState(initial = true)
    return online
}
