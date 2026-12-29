package com.wurknow.kiosk.sync

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import com.wurknow.kiosk.BuildConfig
import com.wurknow.kiosk.data.net.FakeKioskApi
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow

/** Emits true while the tablet has a validated internet connection. */
fun Context.onlineFlow(): Flow<Boolean> {
    if (BuildConfig.USE_FAKE_API) {
        // Demo mode: follow the "simulate offline" switch on the Sync screen.
        return flow { while (true) { emit(FakeKioskApi.online); delay(500) } }.distinctUntilChanged()
    }
    val cm = getSystemService(ConnectivityManager::class.java)
    return callbackFlow {
        fun current(): Boolean = cm.getNetworkCapabilities(cm.activeNetwork)
            ?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) { trySend(current()) }
            override fun onLost(network: Network) { trySend(current()) }
            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) { trySend(current()) }
        }
        trySend(current())
        cm.registerDefaultNetworkCallback(callback)
        awaitClose { cm.unregisterNetworkCallback(callback) }
    }.distinctUntilChanged()
}
