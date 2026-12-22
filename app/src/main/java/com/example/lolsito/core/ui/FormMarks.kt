package com.example.lolsito.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.lolsito.feature.match.domain.FormEntry
import com.example.lolsito.feature.match.domain.FormOutcome
import com.example.lolsito.ui.theme.LabelText
import com.example.lolsito.ui.theme.WinGreen

/** A mark per series of a team's recent form, in the order of [entries] (most recent first). */
@Composable
fun FormMarks(entries: List<FormEntry>, modifier: Modifier = Modifier) {
    FlowRow(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        entries.forEach { entry -> FormMark(entry) }
    }
}

/** "W" or "L" on a tile tinted green or red, over the opponent's code. */
@Composable
fun FormMark(entry: FormEntry) {
    val won = entry.outcome == FormOutcome.WIN
    val color = if (won) WinGreen else MaterialTheme.colorScheme.error
    Column(
        Modifier.clearAndSetSemantics {
            contentDescription = (if (won) "Win against " else "Loss against ") + entry.opponentCode
        },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .sizeIn(minWidth = 34.dp, minHeight = 28.dp)
                .background(color.copy(alpha = 0.16f), Shapes.Block)
                .padding(horizontal = 6.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(if (won) "W" else "L", style = LabelText.Number, fontWeight = FontWeight.Bold, color = color)
        }
        Spacer(Modifier.height(2.dp))
        Text(
            entry.opponentCode,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}
