package com.willb.batteryhealth.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SamsungBatteryParserTest {

    @Test
    fun `parses samsung fields from dump`() {
        val dump = """
            FEATURE_SAVE_BATTERY_CYCLE: true
              battery FirstUseDate: [20231229]
              mSavedBatteryAsoc: [96]
              mSavedBatteryUsage: [41548]
            BatteryInfoBackUp
              mSavedBatteryBsoh: 100.00
        """.trimIndent()

        val parsed = SamsungBatteryParser.parse(dump, "/sys/class/power_supply/battery/cycle_count=12")

        assertEquals(96, parsed.asocPercent)
        assertEquals(41548L, parsed.usageRaw)
        assertEquals(415.48, parsed.estimatedCycles!!, 0.001)
        assertEquals(100.0, parsed.bsohPercent!!, 0.001)
        assertEquals("2023-12-29", parsed.firstUseDate)
        assertEquals("/sys/class/power_supply/battery/cycle_count=12", parsed.sysfsSummary)
    }

    @Test
    fun `handles missing samsung fields`() {
        val dump = """
            Current Battery Service state:
              level: 83
              health: 2
        """.trimIndent()

        val parsed = SamsungBatteryParser.parse(dump, null)

        assertNull(parsed.asocPercent)
        assertNull(parsed.usageRaw)
        assertNull(parsed.estimatedCycles)
        assertNull(parsed.bsohPercent)
        assertNull(parsed.firstUseDate)
        assertNull(parsed.sysfsSummary)
    }
}
