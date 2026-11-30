package com.harsh.gymmanager.ui.platform

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOf

@Composable
actual fun rememberOnlineFlow(): Flow<Boolean> {
    val context = LocalContext.current.applicationContext
    return remember(context) { onlineFlow(context) }
}

fun onlineFlow(context: Context): Flow<Boolean> {
    val connectivity = context.getSystemService(ConnectivityManager::class.java) ?: return flowOf(true)
    return callbackFlow {
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                trySend(capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET))
            }
            // The default network went away. If another takes over, onCapabilitiesChanged says so; asking
            // ConnectivityManager here can still see the one being lost.
            override fun onLost(network: Network) { trySend(false) }
            override fun onUnavailable() { trySend(false) }
        }
        val now = connectivity.activeNetwork?.let(connectivity::getNetworkCapabilities)
        trySend(now?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true)
        connectivity.registerDefaultNetworkCallback(callback)
        awaitClose { connectivity.unregisterNetworkCallback(callback) }
    }
}
