package com.willb.batteryhealth.data

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import com.willb.batteryhealth.shizuku.ShizukuManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

class BatteryRepository(
    private val context: Context,
    private val shizukuManager: ShizukuManager,
) {

    suspend fun refresh(): BatterySnapshot = withContext(Dispatchers.IO) {
        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val batteryManager = context.getSystemService(BatteryManager::class.java)
        val shizukuStatus = shizukuManager.currentStatus()

        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)?.takeIf { it >= 0 }
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1)?.takeIf { it > 0 }
        val levelPercent = if (level != null && scale != null) {
            (level * 100f / scale).roundToInt()
        } else {
            null
        }

        val temperatureTenths = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
            ?.takeIf { it != Int.MIN_VALUE }
        val voltageMillivolts = batteryIntent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, Int.MIN_VALUE)
            ?.takeIf { it != Int.MIN_VALUE }

        val chargeCounterMicroAh = batteryManager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER)
            ?.takeUnless { it == Int.MIN_VALUE || it == 0 }

        val androidCycleCount = readAndroidCycleCount(batteryIntent)
        val samsungDetails = shizukuManager.readSamsungBatteryDetails()

        val primaryCycle = when {
            androidCycleCount != null && androidCycleCount > 0 -> androidCycleCount
            samsungDetails?.estimatedCycles != null -> samsungDetails.estimatedCycles.roundToInt()
            else -> null
        }
        val cycleCountLabel = if (androidCycleCount != null && androidCycleCount > 0) {
            "Cycle count"
        } else {
            "Estimated cycles"
        }
        val cycleCountSource = when {
            androidCycleCount != null && androidCycleCount > 0 -> "Android API"
            samsungDetails?.estimatedCycles != null -> "Samsung dumpsys"
            else -> "Unavailable"
        }

        BatterySnapshot(
            levelPercent = levelPercent,
            statusLabel = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1)?.let(::statusLabel),
            healthLabel = batteryIntent?.getIntExtra(BatteryManager.EXTRA_HEALTH, -1)?.let(::healthLabel),
            temperatureCelsius = temperatureTenths?.div(10.0),
            voltageVolts = voltageMillivolts?.div(1000.0),
            chargeCounterMah = chargeCounterMicroAh?.div(1000.0),
            cycleCount = primaryCycle,
            cycleCountLabel = cycleCountLabel,
            cycleCountSource = cycleCountSource,
            samsungAsocPercent = samsungDetails?.asocPercent,
            samsungUsageRaw = samsungDetails?.usageRaw,
            samsungEstimatedCycles = samsungDetails?.estimatedCycles,
            samsungBsohPercent = samsungDetails?.bsohPercent,
            samsungFirstUseDate = samsungDetails?.firstUseDate,
            shizukuStatus = shizukuStatus,
            rawDetails = RawDetails(
                androidSummary = buildAndroidSummary(
                    levelPercent = levelPercent,
                    status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1),
                    health = batteryIntent?.getIntExtra(BatteryManager.EXTRA_HEALTH, -1),
                    temperatureCelsius = temperatureTenths?.div(10.0),
                    voltageVolts = voltageMillivolts?.div(1000.0),
                    chargeCounterMah = chargeCounterMicroAh?.div(1000.0),
                    androidCycleCount = androidCycleCount,
                ),
                privilegedDump = samsungDetails?.privilegedDump,
                sysfsSummary = samsungDetails?.sysfsSummary,
            ),
            refreshedAtMillis = System.currentTimeMillis(),
        )
    }

    private fun readAndroidCycleCount(batteryIntent: Intent?): Int? {
        if (batteryIntent == null || Build.VERSION.SDK_INT < 34) return null
        return batteryIntent.getIntExtra(BatteryManager.EXTRA_CYCLE_COUNT, Int.MIN_VALUE)
            .takeUnless { it == Int.MIN_VALUE || it == 0 }
    }

    private fun buildAndroidSummary(
        levelPercent: Int?,
        status: Int?,
        health: Int?,
        temperatureCelsius: Double?,
        voltageVolts: Double?,
        chargeCounterMah: Double?,
        androidCycleCount: Int?,
    ): String {
        return buildString {
            appendLine("levelPercent=$levelPercent")
            appendLine("status=${status?.let(::statusLabel)}")
            appendLine("health=${health?.let(::healthLabel)}")
            appendLine("temperatureCelsius=$temperatureCelsius")
            appendLine("voltageVolts=$voltageVolts")
            appendLine("chargeCounterMah=$chargeCounterMah")
            append("androidCycleCount=$androidCycleCount")
        }
    }

    private fun statusLabel(status: Int): String {
        return when (status) {
            BatteryManager.BATTERY_STATUS_CHARGING -> "Charging"
            BatteryManager.BATTERY_STATUS_DISCHARGING -> "Discharging"
            BatteryManager.BATTERY_STATUS_FULL -> "Full"
            BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "Not charging"
            BatteryManager.BATTERY_STATUS_UNKNOWN -> "Unknown"
            else -> "Other ($status)"
        }
    }

    private fun healthLabel(health: Int): String {
        return when (health) {
            BatteryManager.BATTERY_HEALTH_GOOD -> "Good"
            BatteryManager.BATTERY_HEALTH_COLD -> "Cold"
            BatteryManager.BATTERY_HEALTH_DEAD -> "Dead"
            BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Over voltage"
            BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Overheat"
            BatteryManager.BATTERY_HEALTH_UNSPECIFIED_FAILURE -> "Failure"
            BatteryManager.BATTERY_HEALTH_UNKNOWN -> "Unknown"
            else -> "Other ($health)"
        }
    }
}
