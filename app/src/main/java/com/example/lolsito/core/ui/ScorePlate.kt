package com.example.lolsito.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.lolsito.ui.theme.LabelText
import com.example.lolsito.ui.theme.LolSitoTheme

/**
 * The middle of a match card: the score, the start time or "vs" on a plate that is the same width on every card, so
 * the logos at both sides line up from one card to the next. It only grows for text that does not fit.
 */
@Composable
fun ScorePlate(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = LabelText.Score,
    color: Color = MaterialTheme.colorScheme.onSurface,
) {
    Box(
        modifier
            .sizeIn(minWidth = 84.dp, minHeight = 36.dp)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest, Shapes.Plate)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = style, color = color, maxLines = 1, softWrap = false)
    }
}

@Preview
@Composable
private fun ScorePlatePreview() {
    LolSitoTheme { ScorePlate("2 - 1") }
}
