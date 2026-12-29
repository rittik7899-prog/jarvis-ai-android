package com.jarvisai.assistant.domain.model

/**
 * Snapshot of non-sensitive device telemetry shown on the Dashboard.
 * Never includes IMEI, serial numbers, or restricted hardware identifiers.
 */
data class DeviceStatus(
    val batteryPercent: Int = 0,
    val isCharging: Boolean = false,
    val isOnline: Boolean = false,
    val connectionLabel: String = "Offline",
    val formattedTime: String = "--:--",
    val formattedDate: String = "",
    val deviceModel: String = ""
)
