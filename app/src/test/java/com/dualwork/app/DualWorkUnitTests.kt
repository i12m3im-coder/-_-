package com.dualwork.app

import com.dualwork.app.data.Formatters
import com.dualwork.app.scheduler.AutoPauseScheduler
import com.dualwork.app.shuttle.FileShuttleManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.util.Calendar

class DualWorkUnitTests {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun formatBytes_scalesUnitsCorrectly() {
        assertEquals("—", Formatters.formatBytes(0))
        assertEquals("512 KB", Formatters.formatBytes(512 * 1024L))
        assertEquals("2.5 MB", Formatters.formatBytes((2.5 * 1024 * 1024).toLong()))
        assertEquals("1.50 GB", Formatters.formatBytes((1.5 * 1024 * 1024 * 1024).toLong()))
    }

    @Test
    fun formatDurationLabel_handlesMinutesAndHours() {
        assertEquals("Tắt", Formatters.formatDurationLabel(0))
        assertEquals("15 phút", Formatters.formatDurationLabel(15))
        assertEquals("2 giờ", Formatters.formatDurationLabel(120))
        assertEquals("1g 30p", Formatters.formatDurationLabel(90))
    }

    @Test
    fun sanitizeFileName_replacesReservedCharacters() {
        val cleaned = FileShuttleManager.sanitizeFileName("bao:cao/2026*final?.pdf")
        assertEquals("bao_cao_2026_final_.pdf", cleaned)
    }

    @Test
    fun uniqueFileName_appendsNumericSuffixOnCollision() {
        val dir = tempFolder.newFolder("shuttle")
        File(dir, "photo.jpg").writeText("1")
        File(dir, "photo (1).jpg").writeText("2")
        assertEquals("photo (2).jpg", FileShuttleManager.uniqueFileName(dir, "photo.jpg"))
        assertEquals("other.jpg", FileShuttleManager.uniqueFileName(dir, "other.jpg"))
    }

    @Test
    fun computeNextDelayMillis_rollsToNextDayWhenPassed() {
        val base = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 29, 20, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val delaySameDay = AutoPauseScheduler.computeNextDelayMillis(21, 0, base)
        assertEquals(60L * 60L * 1000L, delaySameDay)

        val delayNextDay = AutoPauseScheduler.computeNextDelayMillis(18, 0, base)
        assertEquals(22L * 60L * 60L * 1000L, delayNextDay)
        assertTrue(delayNextDay > 0)
    }
}
