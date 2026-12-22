package com.example.lolsito.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.lolsito.ui.theme.LolSitoTheme

@Composable
fun LoadingView(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
}

/**
 * What a pull to refresh does over [status]: after an error it is the same as Retry, since there is nothing on screen
 * to refresh in place.
 */
fun refreshActionFor(status: LoadStatus, onRetry: () -> Unit, onRefresh: () -> Unit): () -> Unit =
    if (status is LoadStatus.Error) onRetry else onRefresh

/** What stands in for content when there is none: an [icon] over the [message] and, when given, a [hint] of what to do. */
@Composable
fun MessageView(message: String, modifier: Modifier = Modifier, hint: String? = null, icon: ImageVector = EmptyIcon) {
    CenteredState(icon, message, hint, modifier)
}

@Composable
fun ErrorView(message: String, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    CenteredState(WarningIcon, "Couldn't load this", message, modifier) {
        Spacer(Modifier.height(16.dp))
        Button(onClick = onRetry) { Text("Retry") }
    }
}

/**
 * An icon on a disc, a title, a line of secondary text and an optional [action], in the middle of the space given. It
 * scrolls even when it fits, so a screen with pull to refresh offers it here too, and large text is never cut.
 */
@Composable
private fun CenteredState(
    icon: ImageVector,
    title: String,
    text: String?,
    modifier: Modifier = Modifier,
    action: @Composable () -> Unit = {},
) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .heightIn(min = maxHeight)
                .padding(32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                Modifier.size(64.dp).background(MaterialTheme.colorScheme.surfaceContainerHigh, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(28.dp))
            }
            Spacer(Modifier.height(16.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
            if (text != null) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
            action()
        }
    }
}

/** Material "event busy"-like calendar: nothing to list. Drawn here because the project has no icon library. */
private val EmptyIcon: ImageVector =
    ImageVector.Builder("Empty", defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
        .addPath(
            pathData = addPathNodes("M19,4h-1V2h-2v2H8V2H6v2H5C3.89,4 3,4.9 3,6v14c0,1.1 0.89,2 2,2h14c1.1,0 2,-0.9 2,-2V6C21,4.9 20.1,4 19,4zM19,20H5V10h14V20zM19,8H5V6h14V8z"),
            fill = SolidColor(Color.Black),
        )
        .build()

/** Material "error outline". Drawn here because the project has no icon library. */
private val WarningIcon: ImageVector =
    ImageVector.Builder("Warning", defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
        .addPath(
            pathData = addPathNodes("M11,15h2v2h-2zM11,7h2v6h-2zM11.99,2C6.47,2 2,6.48 2,12s4.47,10 9.99,10C17.52,22 22,17.52 22,12S17.52,2 11.99,2zM12,20c-4.42,0 -8,-3.58 -8,-8s3.58,-8 8,-8 8,3.58 8,8 -3.58,8 -8,8z"),
            fill = SolidColor(Color.Black),
        )
        .build()

/**
 * Shows the view for [status]: [loading] (a skeleton shaped like the content, by default a list of
 * match cards) while loading, an error with retry, [emptyMessage] (with [emptyHint]) when there is nothing to
 * show, and [content] once loaded.
 */
@Composable
fun LoadStatusView(
    status: LoadStatus,
    emptyMessage: String,
    onRetry: () -> Unit,
    emptyHint: String? = null,
    loading: @Composable () -> Unit = { MatchListSkeleton() },
    content: @Composable () -> Unit,
) {
    when (status) {
        LoadStatus.Loading -> loading()
        is LoadStatus.Error -> ErrorView(status.message, onRetry)
        LoadStatus.Empty -> MessageView(emptyMessage, hint = emptyHint)
        LoadStatus.Content -> content()
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun ErrorViewPreview() {
    LolSitoTheme { ErrorView(message = "Could not load the schedule", onRetry = {}) }
}
