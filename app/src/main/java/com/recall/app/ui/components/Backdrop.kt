@file:OptIn(ExperimentalMaterial3Api::class)

package com.recall.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.recall.app.ui.theme.Space

/** True when the current colour scheme is dark. */
@Composable
fun isDarkScheme(): Boolean = MaterialTheme.colorScheme.background.luminance() < 0.5f

/**
 * The app-wide backdrop: a faint 40dp square grid with a soft glow at the top,
 * modelled on the Score Mantra site background. Drawn once behind every screen.
 */
@Composable
fun GridBackdrop(modifier: Modifier = Modifier) {
    val dark = isDarkScheme()
    val bg = MaterialTheme.colorScheme.background
    val line = if (dark) Color.White.copy(alpha = 0.035f) else Color.Black.copy(alpha = 0.045f)
    val glow = if (dark) MaterialTheme.colorScheme.primary.copy(alpha = 0.10f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
    Canvas(modifier.fillMaxSize()) {
        drawRect(bg)
        val step = 40.dp.toPx()
        val stroke = 1.dp.toPx()
        var x = 0f
        while (x <= size.width) {
            drawLine(line, Offset(x, 0f), Offset(x, size.height), strokeWidth = stroke)
            x += step
        }
        var y = 0f
        while (y <= size.height) {
            drawLine(line, Offset(0f, y), Offset(size.width, y), strokeWidth = stroke)
            y += step
        }
        // Soft elliptical glow centred at the top edge.
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(glow, Color.Transparent),
                center = Offset(size.width / 2f, 0f),
                radius = size.width * 0.9f,
            ),
        )
    }
}

/**
 * A raised panel: slightly lifted surface, hairline border, 16dp corners.
 * Groups related content so each part of a screen reads as one clear block.
 */
@Composable
fun Panel(
    modifier: Modifier = Modifier,
    contentPadding: Dp = Space.l,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val dark = isDarkScheme()
    val container = if (dark) MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.92f)
    else MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.94f)
    val border = BorderStroke(1.dp, if (dark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.08f))
    val shape = RoundedCornerShape(16.dp)
    if (onClick != null) {
        Surface(onClick = onClick, modifier = modifier.fillMaxWidth(), shape = shape, color = container, contentColor = MaterialTheme.colorScheme.onSurface, border = border) {
            Column(Modifier.padding(contentPadding), content = content)
        }
    } else {
        Surface(modifier = modifier.fillMaxWidth(), shape = shape, color = container, contentColor = MaterialTheme.colorScheme.onSurface, border = border) {
            Column(Modifier.padding(contentPadding), content = content)
        }
    }
}

/** Panel with no inner padding, for lists of rows that manage their own padding. */
@Composable
fun ListPanel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) =
    Panel(modifier.padding(horizontal = Space.l), contentPadding = 0.dp, content = content)
