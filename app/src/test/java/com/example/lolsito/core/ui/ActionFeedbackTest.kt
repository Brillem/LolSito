package com.example.lolsito.core.ui

import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import org.junit.Assert.assertEquals
import org.junit.Test

class ActionFeedbackTest {

    private val ticks = mutableListOf<HapticFeedbackType>()
    private val messages = mutableListOf<String?>()
    private val feedback = ActionFeedback(
        object : HapticFeedback {
            override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
                ticks += hapticFeedbackType
            }
        },
        messages::add,
    )

    @Test
    fun `a toggle ticks and says what it did`() {
        feedback.toggled(on = true, message = "Results hidden")
        feedback.toggled(on = false, message = "Results shown")

        assertEquals(listOf(HapticFeedbackType.ToggleOn, HapticFeedbackType.ToggleOff), ticks)
        assertEquals(listOf<String?>("Results hidden", "Results shown"), messages)
    }

    @Test
    fun `without a message it only ticks`() {
        feedback.toggled(on = true)

        assertEquals(1, ticks.size)
        assertEquals(emptyList<String?>(), messages)
    }

    @Test
    fun `dismissing takes the message away`() {
        feedback.dismissMessage()

        assertEquals(listOf<String?>(null), messages)
        assertEquals(emptyList<HapticFeedbackType>(), ticks)
    }
}
