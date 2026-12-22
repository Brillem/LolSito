package com.example.lolsito.core.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * The card of one match in a list: a rounded surface a step lighter than the black background, inset
 * from the screen edges and from its neighbours. A [live] one is outlined in the accent color. Not clickable
 * without [onClick].
 */
@Composable
fun MatchCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    live: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    AppCard(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.Screen, vertical = Spacing.CardGap / 2),
        onClick = onClick,
        horizontalAlignment = Alignment.CenterHorizontally,
        border = if (live) liveBorder() else null,
        content = content,
    )
}

/** The outline of a card whose match is being played. */
@Composable
fun liveBorder(): BorderStroke = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.7f))
