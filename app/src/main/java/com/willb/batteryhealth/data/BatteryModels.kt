package com.willb.batteryhealth.data

data class BatterySnapshot(
    val levelPercent: Int?,
    val statusLabel: String?,
    val healthLabel: String?,
    val temperatureCelsius: Double?,
    val voltageVolts: Double?,
    val chargeCounterMah: Double?,
    val cycleCount: Int?,
    val cycleCountLabel: String,
    val cycleCountSource: String,
    val samsungAsocPercent: Int?,
    val samsungUsageRaw: Long?,
    val samsungEstimatedCycles: Double?,
    val samsungBsohPercent: Double?,
    val samsungFirstUseDate: String?,
    val shizukuStatus: ShizukuStatus,
    val rawDetails: RawDetails,
    val refreshedAtMillis: Long,
)

data class RawDetails(
    val androidSummary: String,
    val privilegedDump: String?,
    val sysfsSummary: String?,
)

enum class ShizukuState {
    NOT_INSTALLED,
    NOT_RUNNING,
    PERMISSION_REQUIRED,
    PERMISSION_DENIED,
    READY,
    ERROR,
}

data class ShizukuStatus(
    val state: ShizukuState,
    val title: String,
    val detail: String,
)

data class SamsungBatteryDetails(
    val asocPercent: Int?,
    val usageRaw: Long?,
    val estimatedCycles: Double?,
    val bsohPercent: Double?,
    val firstUseDate: String?,
    val privilegedDump: String?,
    val sysfsSummary: String?,
)
