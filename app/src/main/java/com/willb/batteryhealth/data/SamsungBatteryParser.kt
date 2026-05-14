package com.willb.batteryhealth.data

object SamsungBatteryParser {

    private val asocRegex = Regex("""mSavedBatteryAsoc:\s*\[(\d+)]""")
    private val usageRegex = Regex("""mSavedBatteryUsage:\s*\[(\d+)]""")
    private val bsohRegex = Regex("""mSavedBatteryBsoh:\s*([0-9.]+)""")
    private val firstUseRegex = Regex("""battery FirstUseDate:\s*\[(\d+)]""")

    fun parse(
        dump: String,
        sysfsSummary: String?,
    ): SamsungBatteryDetails {
        val asoc = asocRegex.find(dump)?.groupValues?.get(1)?.toIntOrNull()
        val usageRaw = usageRegex.find(dump)?.groupValues?.get(1)?.toLongOrNull()
        val bsoh = bsohRegex.find(dump)?.groupValues?.get(1)?.toDoubleOrNull()
        val firstUseDate = formatDate(firstUseRegex.find(dump)?.groupValues?.get(1))

        return SamsungBatteryDetails(
            asocPercent = asoc,
            usageRaw = usageRaw,
            estimatedCycles = usageRaw?.div(100.0),
            bsohPercent = bsoh,
            firstUseDate = firstUseDate,
            privilegedDump = dump.ifBlank { null },
            sysfsSummary = sysfsSummary?.ifBlank { null },
        )
    }

    private fun formatDate(raw: String?): String? {
        if (raw == null || raw.length != 8) return raw
        val year = raw.substring(0, 4)
        val month = raw.substring(4, 6)
        val day = raw.substring(6, 8)
        return "$year-$month-$day"
    }
}
