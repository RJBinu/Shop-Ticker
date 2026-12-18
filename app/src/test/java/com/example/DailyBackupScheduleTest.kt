package com.example

import com.example.data.LocalBackupManager
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class DailyBackupScheduleTest {

    @Test
    fun `never backed up returns due`() {
        assertTrue(LocalBackupManager.isNewBackupDay(0L, System.currentTimeMillis()))
        assertTrue(LocalBackupManager.isNewBackupDay(-1L, System.currentTimeMillis()))
    }

    @Test
    fun `same calendar day returns not due`() {
        val morning = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 17, 6, 30, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val evening = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 17, 22, 45, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        assertFalse(LocalBackupManager.isNewBackupDay(morning, evening))
    }

    @Test
    fun `next calendar day returns due even if under 24 hours`() {
        val lateNight = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 17, 23, 50, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val earlyMorningNextDay = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 18, 7, 15, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        assertTrue(LocalBackupManager.isNewBackupDay(lateNight, earlyMorningNextDay))
    }

    @Test
    fun `after 24 hours returns due`() {
        val day1 = 1_766_000_000_000L
        val day2 = day1 + 24L * 60L * 60L * 1000L
        assertTrue(LocalBackupManager.isNewBackupDay(day1, day2))
    }
}
