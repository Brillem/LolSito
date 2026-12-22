package com.example.lolsito.core.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

/** The distances every screen shares, so lists and cards line up from one screen to the next. */
object Spacing {
    /** From the screen edge to content and to cards. */
    val Screen = 16.dp

    /** Between two cards of a list. */
    val CardGap = 8.dp

    /** Inside a card, between its edge and its content. */
    val CardPadding = 12.dp
}

/** Space after the last item of a list, so it does not run into the bottom bar. */
val ListEndPadding = PaddingValues(bottom = Spacing.Screen)

object Shapes {
    val Card = RoundedCornerShape(14.dp)
    val Block = RoundedCornerShape(6.dp)

    /** What sits inside a card: the plate of a score. */
    val Plate = RoundedCornerShape(8.dp)

    /** The selected option of a segmented toggle, inset 4dp in its card. */
    val Toggle = RoundedCornerShape(10.dp)

    /** A small mark over a picture or next to text: the LIVE badge, a champion's level. */
    val Badge = RoundedCornerShape(4.dp)
}
