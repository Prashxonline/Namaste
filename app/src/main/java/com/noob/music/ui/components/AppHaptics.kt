package com.noob.music.ui.components

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Reliable view-backed haptic feedback for Android 11+ OEM devices (avoids Compose's overly
 * faint TEXT_HANDLE_MOVE constant that feels invisible on phones like realme RMX3231).
 */
interface AppHaptics {
    fun tap()
    fun tab()
    fun toggle()
    fun longPress()
    fun seekTick()
}

object NoAppHaptics : AppHaptics {
    override fun tap() = Unit
    override fun tab() = Unit
    override fun toggle() = Unit
    override fun longPress() = Unit
    override fun seekTick() = Unit
}

/** [strength]: 0 = Soft, 1 = Crisp. */
class ViewAppHaptics(
    private val view: View,
    private val strength: Int,
) : AppHaptics {
    private val flags = HapticFeedbackConstants.FLAG_IGNORE_VIEW_SETTING

    override fun tap() {
        val code = if (strength >= 1) {
            HapticFeedbackConstants.VIRTUAL_KEY
        } else {
            HapticFeedbackConstants.CLOCK_TICK
        }
        view.performHapticFeedback(code, flags)
    }

    override fun tab() {
        val code = if (strength >= 1) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                HapticFeedbackConstants.CONFIRM
            } else {
                HapticFeedbackConstants.VIRTUAL_KEY
            }
        } else {
            HapticFeedbackConstants.CLOCK_TICK
        }
        view.performHapticFeedback(code, flags)
    }

    override fun toggle() {
        val code = if (strength >= 1) {
            HapticFeedbackConstants.CONTEXT_CLICK
        } else {
            HapticFeedbackConstants.CLOCK_TICK
        }
        view.performHapticFeedback(code, flags)
    }

    override fun longPress() {
        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS, flags)
    }

    override fun seekTick() {
        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK, flags)
    }
}

val LocalAppHaptics = staticCompositionLocalOf<AppHaptics> { NoAppHaptics }
