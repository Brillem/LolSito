package com.example.lolsito.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback

/** Shows a short message over the app, replacing the one on screen; null only takes that one away. */
val LocalActionMessages = staticCompositionLocalOf<(String?) -> Unit> { {} }

/**
 * Confirms what a tap did: a tick under the finger and, when the control itself does not say it, a message at the
 * bottom. Screens call it from the tap (or from the granted permission it was waiting for), never from a state change,
 * so nothing is confirmed that the user did not just do.
 */
class ActionFeedback(private val haptics: HapticFeedback, private val messages: (String?) -> Unit) {
    fun toggled(on: Boolean, message: String? = null) {
        haptics.performHapticFeedback(if (on) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff)
        if (message != null) messages(message)
    }

    /** Takes back a message that turned out not to be true. */
    fun dismissMessage() = messages(null)
}

@Composable
fun rememberActionFeedback(): ActionFeedback {
    val haptics = LocalHapticFeedback.current
    val messages = LocalActionMessages.current
    return remember(haptics, messages) { ActionFeedback(haptics, messages) }
}
