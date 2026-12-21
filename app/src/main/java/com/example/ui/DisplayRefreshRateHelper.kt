package com.example.ui

import android.app.Activity
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Display
import android.view.View
import android.view.ViewGroup
import com.example.data.RefreshRatePreference
import kotlin.math.abs

internal data class DisplayModeCandidate(
    val modeId: Int,
    val physicalWidth: Int,
    val physicalHeight: Int,
    val refreshRate: Float,
    val alternativeRefreshRates: List<Float> = emptyList()
)

internal data class RefreshRateTarget(
    val preferredDisplayModeId: Int,
    val preferredRefreshRate: Float
)

internal fun selectDisplayRefreshTarget(
    currentMode: DisplayModeCandidate,
    supportedModes: List<DisplayModeCandidate>,
    suggestedHighRefreshRate: Float? = null,
    preference: RefreshRatePreference = RefreshRatePreference.AUTO
): RefreshRateTarget {
    val sameResolutionModes = supportedModes.filter { mode ->
        mode.physicalWidth == currentMode.physicalWidth &&
            mode.physicalHeight == currentMode.physicalHeight
    }.ifEmpty { supportedModes.ifEmpty { listOf(currentMode) } }

    val allAvailableRates = sameResolutionModes
        .flatMap { mode -> listOf(mode.refreshRate) + mode.alternativeRefreshRates }
        .filter { it > 0f }

    val maxAvailableRate = allAvailableRates.maxOrNull() ?: currentMode.refreshRate

    val requestedTargetHz = preference.targetHz
    val effectiveTargetRate = when {
        requestedTargetHz != null -> {
            val exactOrNear = allAvailableRates
                .filter { abs(it - requestedTargetHz) <= 1.0f }
                .minByOrNull { abs(it - requestedTargetHz) }
            exactOrNear
                ?: allAvailableRates
                    .filter { it <= requestedTargetHz + 0.5f }
                    .maxOrNull()
                ?: allAvailableRates.minOrNull()
                ?: requestedTargetHz
        }
        suggestedHighRefreshRate != null && suggestedHighRefreshRate > 60f -> {
            allAvailableRates
                .minByOrNull { abs(it - suggestedHighRefreshRate) }
                ?.takeIf { abs(it - suggestedHighRefreshRate) <= 1.0f }
                ?: suggestedHighRefreshRate
        }
        else -> maxAvailableRate
    }

    val matchingDiscreteMode = sameResolutionModes
        .filter { abs(it.refreshRate - effectiveTargetRate) <= 0.5f }
        .maxByOrNull { it.refreshRate }

    return if (matchingDiscreteMode != null) {
        RefreshRateTarget(
            preferredDisplayModeId = matchingDiscreteMode.modeId,
            preferredRefreshRate = matchingDiscreteMode.refreshRate
        )
    } else {
        RefreshRateTarget(
            preferredDisplayModeId = 0,
            preferredRefreshRate = effectiveTargetRate
        )
    }
}

internal class HighRefreshRateController(
    private val activity: Activity
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var displayManager: DisplayManager? = null
    private var listenerRegistered = false
    private var currentPreference: RefreshRatePreference = RefreshRatePreference.AUTO

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) {
            apply()
        }

        override fun onDisplayRemoved(displayId: Int) = Unit

        override fun onDisplayChanged(displayId: Int) {
            val activeDisplayId = resolveActiveDisplay()?.displayId
            if (activeDisplayId == null || activeDisplayId == displayId) {
                apply()
            }
        }
    }

    fun startListening() {
        if (listenerRegistered) return
        runCatching {
            val manager = activity.getSystemService(DisplayManager::class.java) ?: return
            displayManager = manager
            manager.registerDisplayListener(displayListener, mainHandler)
            listenerRegistered = true
        }
    }

    fun stopListening() {
        if (!listenerRegistered) return
        runCatching {
            displayManager?.unregisterDisplayListener(displayListener)
        }
        listenerRegistered = false
    }

    fun apply(preference: RefreshRatePreference = currentPreference) {
        currentPreference = preference
        runCatching {
            val activeDisplay = resolveActiveDisplay() ?: return
            val currentMode = activeDisplay.mode
            val currentCandidate = currentMode.toCandidate()
            val supportedCandidates = activeDisplay.supportedModes.map { it.toCandidate() }

            val suggestedHigh = if (
                preference == RefreshRatePreference.AUTO &&
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM
            ) {
                runCatching {
                    activeDisplay.getSuggestedFrameRate(Display.FRAME_RATE_CATEGORY_HIGH)
                }.getOrNull()?.takeIf { it > 0f }
            } else {
                null
            }

            val target = selectDisplayRefreshTarget(
                currentMode = currentCandidate,
                supportedModes = supportedCandidates,
                suggestedHighRefreshRate = suggestedHigh,
                preference = preference
            )

            val window = activity.window ?: return
            val params = window.attributes
            var changed = false

            if (params.preferredDisplayModeId != target.preferredDisplayModeId) {
                params.preferredDisplayModeId = target.preferredDisplayModeId
                changed = true
            }
            if (abs(params.preferredRefreshRate - target.preferredRefreshRate) > 0.01f) {
                params.preferredRefreshRate = target.preferredRefreshRate
                changed = true
            }
            if (changed) {
                window.attributes = params
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) {
                val forceStandard = preference == RefreshRatePreference.HZ_60
                window.isFrameRatePowerSavingsBalanced = forceStandard
                runCatching { window.setFrameRateBoostOnTouchEnabled(!forceStandard) }

                val requestedRate = when {
                    forceStandard -> 60f
                    target.preferredRefreshRate > 60f -> target.preferredRefreshRate
                    else -> View.REQUESTED_FRAME_RATE_CATEGORY_HIGH
                }
                applyRequestedFrameRateToHierarchy(window.decorView, requestedRate)
            }
        }
    }

    private fun resolveActiveDisplay(): Display? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            activity.display ?: activity.getSystemService(DisplayManager::class.java)
                ?.getDisplay(Display.DEFAULT_DISPLAY)
        } else {
            @Suppress("DEPRECATION")
            activity.windowManager.defaultDisplay
        }
    }

    private fun Display.Mode.toCandidate(): DisplayModeCandidate {
        val altRates = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alternativeRefreshRates.toList()
        } else {
            emptyList()
        }
        return DisplayModeCandidate(
            modeId = modeId,
            physicalWidth = physicalWidth,
            physicalHeight = physicalHeight,
            refreshRate = refreshRate,
            alternativeRefreshRates = altRates
        )
    }

    private fun applyRequestedFrameRateToHierarchy(root: View, requestedRate: Float) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) return
        if (abs(root.requestedFrameRate - requestedRate) > 0.01f) {
            root.requestedFrameRate = requestedRate
        }
        if (root is ViewGroup) {
            for (i in 0 until root.childCount) {
                applyRequestedFrameRateToHierarchy(root.getChildAt(i), requestedRate)
            }
        }
    }
}
