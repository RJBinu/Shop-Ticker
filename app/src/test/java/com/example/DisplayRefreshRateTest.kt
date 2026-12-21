package com.example

import com.example.data.RefreshRatePreference
import com.example.ui.DisplayModeCandidate
import com.example.ui.selectDisplayRefreshTarget
import org.junit.Assert.assertEquals
import org.junit.Test

class DisplayRefreshRateTest {

    @Test
    fun discrete90HzMode_selects90HzModeIdAndRate() {
        val mode60 = DisplayModeCandidate(1, 1080, 2400, 60f)
        val mode90 = DisplayModeCandidate(2, 1080, 2400, 90f)

        val target = selectDisplayRefreshTarget(
            currentMode = mode60,
            supportedModes = listOf(mode60, mode90)
        )

        assertEquals(2, target.preferredDisplayModeId)
        assertEquals(90f, target.preferredRefreshRate, 0.01f)
    }

    @Test
    fun seamlessAlternative90Hz_doesNotPin60HzModeId() {
        val mode60WithAlt90 = DisplayModeCandidate(
            modeId = 1,
            physicalWidth = 1080,
            physicalHeight = 2400,
            refreshRate = 60f,
            alternativeRefreshRates = listOf(90f)
        )

        val target = selectDisplayRefreshTarget(
            currentMode = mode60WithAlt90,
            supportedModes = listOf(mode60WithAlt90)
        )

        assertEquals(0, target.preferredDisplayModeId)
        assertEquals(90f, target.preferredRefreshRate, 0.01f)
    }

    @Test
    fun suggestedHigh90Hz_overridesHigher120HzPanelToMatchSystemCap() {
        val mode60 = DisplayModeCandidate(1, 1080, 2400, 60f)
        val mode90 = DisplayModeCandidate(2, 1080, 2400, 90f)
        val mode120 = DisplayModeCandidate(3, 1080, 2400, 120f)

        val target = selectDisplayRefreshTarget(
            currentMode = mode60,
            supportedModes = listOf(mode60, mode90, mode120),
            suggestedHighRefreshRate = 90f
        )

        assertEquals(2, target.preferredDisplayModeId)
        assertEquals(90f, target.preferredRefreshRate, 0.01f)
    }

    @Test
    fun filtersByCurrentResolutionBeforePickingRefreshRate() {
        val fhd60 = DisplayModeCandidate(1, 1080, 2400, 60f)
        val fhd90 = DisplayModeCandidate(2, 1080, 2400, 90f)
        val qhd120 = DisplayModeCandidate(3, 1440, 3200, 120f)

        val target = selectDisplayRefreshTarget(
            currentMode = fhd60,
            supportedModes = listOf(fhd60, fhd90, qhd120)
        )

        assertEquals(2, target.preferredDisplayModeId)
        assertEquals(90f, target.preferredRefreshRate, 0.01f)
    }

    @Test
    fun explicit60HzPreference_selects60HzModeEvenWhenHigherRatesExist() {
        val mode60 = DisplayModeCandidate(1, 1080, 2400, 60f)
        val mode90 = DisplayModeCandidate(2, 1080, 2400, 90f)
        val mode120 = DisplayModeCandidate(3, 1080, 2400, 120f)

        val target = selectDisplayRefreshTarget(
            currentMode = mode90,
            supportedModes = listOf(mode60, mode90, mode120),
            suggestedHighRefreshRate = 90f,
            preference = RefreshRatePreference.HZ_60
        )

        assertEquals(1, target.preferredDisplayModeId)
        assertEquals(60f, target.preferredRefreshRate, 0.01f)
    }

    @Test
    fun explicit90HzPreference_selects90HzModeOn120HzPanel() {
        val mode60 = DisplayModeCandidate(1, 1080, 2400, 60f)
        val mode90 = DisplayModeCandidate(2, 1080, 2400, 90f)
        val mode120 = DisplayModeCandidate(3, 1080, 2400, 120f)

        val target = selectDisplayRefreshTarget(
            currentMode = mode60,
            supportedModes = listOf(mode60, mode90, mode120),
            preference = RefreshRatePreference.HZ_90
        )

        assertEquals(2, target.preferredDisplayModeId)
        assertEquals(90f, target.preferredRefreshRate, 0.01f)
    }

    @Test
    fun explicit120HzPreference_fallsBackTo90HzOn90HzPanel() {
        val mode60 = DisplayModeCandidate(1, 1080, 2400, 60f)
        val mode90 = DisplayModeCandidate(2, 1080, 2400, 90f)

        val target = selectDisplayRefreshTarget(
            currentMode = mode60,
            supportedModes = listOf(mode60, mode90),
            preference = RefreshRatePreference.HZ_120
        )

        assertEquals(2, target.preferredDisplayModeId)
        assertEquals(90f, target.preferredRefreshRate, 0.01f)
    }
}
