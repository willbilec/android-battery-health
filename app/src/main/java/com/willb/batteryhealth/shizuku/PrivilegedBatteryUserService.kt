package com.willb.batteryhealth.shizuku

import android.content.Context
import android.os.Bundle
import androidx.annotation.Keep
import java.io.File

class PrivilegedBatteryUserService() : IPrivilegedBatteryService.Stub() {

    @Suppress("unused")
    @Keep
    constructor(context: Context) : this()

    override fun readBatteryDetails(): Bundle {
        val bundle = Bundle()
        bundle.putString(ShizukuManager.KEY_DUMPSYS, runCommand("/system/bin/dumpsys", "battery"))
        bundle.putString(ShizukuManager.KEY_SYSFS_SUMMARY, collectSysfsSummary())
        return bundle
    }

    override fun destroy() {
        System.exit(0)
    }

    private fun runCommand(vararg command: String): String {
        return runCatching {
            val process = ProcessBuilder(*command)
                .redirectErrorStream(true)
                .start()
            val output = process.inputStream.bufferedReader().use { it.readText() }
            process.waitFor()
            output
        }.getOrElse { throwable ->
            "Command failed: ${throwable.message}"
        }
    }

    private fun collectSysfsSummary(): String {
        val candidates = listOf(
            "/sys/class/power_supply/battery/cycle_count",
            "/sys/class/power_supply/battery/battery_cycle",
            "/sys/class/power_supply/battery/fg_asoc",
            "/sys/class/power_supply/battery/charge_full",
            "/sys/class/power_supply/battery/charge_full_design",
        )
        val lines = candidates.mapNotNull { path ->
            val file = File(path)
            if (!file.exists() || !file.canRead()) return@mapNotNull null
            runCatching { "$path=${file.readText().trim()}" }.getOrNull()
        }
        return if (lines.isEmpty()) {
            "No readable sysfs battery files were found."
        } else {
            lines.joinToString(separator = "\n")
        }
    }
}
