package com.example.core.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn

enum class BandwidthTier {
    OFFLINE,
    LOW_BANDWIDTH,
    MEDIUM_BANDWIDTH,
    HIGH_BANDWIDTH
}

data class NetworkStatus(
    val tier: BandwidthTier,
    val isConnected: Boolean,
    val isMetered: Boolean,
    val downstreamKbps: Int,
    val transportLabel: String
)

class NetworkMonitor(private val context: Context) {
    private val cm: ConnectivityManager by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    }

    fun currentStatus(dataSaverForced: Boolean = false): NetworkStatus {
        val activeNetwork = cm.activeNetwork
        val caps = activeNetwork?.let { cm.getNetworkCapabilities(it) }
        if (activeNetwork == null || caps == null ||
            !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        ) {
            return NetworkStatus(
                tier = BandwidthTier.OFFLINE,
                isConnected = false,
                isMetered = true,
                downstreamKbps = 0,
                transportLabel = "No active network"
            )
        }

        val downstream = caps.linkDownstreamBandwidthKbps.coerceAtLeast(0)
        val metered = cm.isActiveNetworkMetered
        val transport = when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Cellular"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            else -> "Network"
        }

        val tier = when {
            dataSaverForced -> BandwidthTier.LOW_BANDWIDTH
            downstream in 1..400 -> BandwidthTier.LOW_BANDWIDTH
            downstream in 401..2500 -> BandwidthTier.MEDIUM_BANDWIDTH
            downstream > 2500 -> BandwidthTier.HIGH_BANDWIDTH
            metered -> BandwidthTier.MEDIUM_BANDWIDTH
            else -> BandwidthTier.HIGH_BANDWIDTH
        }

        return NetworkStatus(
            tier = tier,
            isConnected = true,
            isMetered = metered,
            downstreamKbps = downstream,
            transportLabel = transport
        )
    }

    fun observeStatus(dataSaverForced: Boolean = false): Flow<NetworkStatus> = callbackFlow {
        trySend(currentStatus(dataSaverForced))
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                trySend(currentStatus(dataSaverForced))
            }

            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                trySend(currentStatus(dataSaverForced))
            }

            override fun onLost(network: Network) {
                trySend(currentStatus(dataSaverForced))
            }
        }
        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()
        runCatching { cm.registerNetworkCallback(request, callback) }
        awaitClose {
            runCatching { cm.unregisterNetworkCallback(callback) }
        }
    }.flowOn(Dispatchers.IO)
}
