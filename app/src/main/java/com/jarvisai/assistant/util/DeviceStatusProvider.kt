package com.jarvisai.assistant.util

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import com.jarvisai.assistant.domain.model.DeviceStatus
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Emits live battery level, network connectivity, clock time, and public device model name
 * using official Android APIs only (no restricted hardware IDs).
 */
class DeviceStatusProvider(private val context: Context) {

    private data class BatterySnapshot(val percent: Int, val isCharging: Boolean)
    private data class NetworkSnapshot(val isOnline: Boolean, val label: String)
    private data class TimeSnapshot(val time: String, val date: String)

    private val deviceModelName: String by lazy {
        val manufacturer = Build.MANUFACTURER.orEmpty().trim()
        val model = Build.MODEL.orEmpty().trim()
        if (model.startsWith(manufacturer, ignoreCase = true)) {
            model
        } else {
            "$manufacturer $model".trim().replaceFirstChar {
                if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString()
            }
        }
    }

    fun observeDeviceStatus(): Flow<DeviceStatus> {
        return combine(
            observeBattery(),
            observeNetwork(),
            observeClock()
        ) { battery, network, clock ->
            DeviceStatus(
                batteryPercent = battery.percent,
                isCharging = battery.isCharging,
                isOnline = network.isOnline,
                connectionLabel = network.label,
                formattedTime = clock.time,
                formattedDate = clock.date,
                deviceModel = deviceModelName
            )
        }.distinctUntilChanged()
    }

    private fun observeBattery(): Flow<BatterySnapshot> = callbackFlow {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (intent != null) {
                    trySend(extractBattery(intent))
                }
            }
        }
        val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        val stickyIntent = runCatching { context.registerReceiver(receiver, filter) }.getOrNull()
        if (stickyIntent != null) {
            trySend(extractBattery(stickyIntent))
        } else {
            trySend(BatterySnapshot(percent = 0, isCharging = false))
        }
        awaitClose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }.distinctUntilChanged()

    private fun extractBattery(intent: Intent): BatterySnapshot {
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        val percent = if (level >= 0 && scale > 0) ((level * 100f) / scale).toInt().coerceIn(0, 100) else 0
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        return BatterySnapshot(percent = percent, isCharging = charging)
    }

    private fun observeNetwork(): Flow<NetworkSnapshot> = callbackFlow {
        val connectivityManager =
            context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        if (connectivityManager == null) {
            trySend(NetworkSnapshot(isOnline = false, label = "Unavailable"))
            awaitClose { }
            return@callbackFlow
        }

        fun currentSnapshot(): NetworkSnapshot {
            val activeNetwork = connectivityManager.activeNetwork
                ?: return NetworkSnapshot(isOnline = false, label = "Offline")
            val caps = connectivityManager.getNetworkCapabilities(activeNetwork)
                ?: return NetworkSnapshot(isOnline = false, label = "Offline")
            val hasInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
            if (!hasInternet) {
                return NetworkSnapshot(isOnline = false, label = "No Internet")
            }
            val label = when {
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Cellular"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "VPN"
                else -> "Online"
            }
            return NetworkSnapshot(isOnline = true, label = label)
        }

        trySend(currentSnapshot())

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                trySend(currentSnapshot())
            }

            override fun onLost(network: Network) {
                trySend(currentSnapshot())
            }

            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                trySend(currentSnapshot())
            }
        }

        val registered = runCatching {
            connectivityManager.registerDefaultNetworkCallback(callback)
        }.isSuccess

        awaitClose {
            if (registered) {
                runCatching { connectivityManager.unregisterNetworkCallback(callback) }
            }
        }
    }.distinctUntilChanged()

    private fun observeClock(): Flow<TimeSnapshot> = flow {
        val timeFmt = SimpleDateFormat("HH:mm", Locale.getDefault())
        val dateFmt = SimpleDateFormat("EEE, MMM d", Locale.getDefault())
        while (true) {
            val now = Date()
            emit(TimeSnapshot(time = timeFmt.format(now), date = dateFmt.format(now)))
            delay(15_000L)
        }
    }.distinctUntilChanged()
}
