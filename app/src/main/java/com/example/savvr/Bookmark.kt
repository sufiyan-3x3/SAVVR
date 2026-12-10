package com.example.savvr

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

// Proportions taken from savvr-logo.svg's bookmark glyph: 70 wide x 120 tall, notch apex 32 deep.
private const val ASPECT = 70f / 120f
private const val NOTCH = 32f / 120f

/** Signature motif: a rectangle with a V notch cut into the bottom, matching the Savvr "A". */
@Composable
fun BookmarkIcon(
    modifier: Modifier = Modifier,
    iconSize: Dp = 24.dp,
    filled: Boolean = false,
    color: Color = Color.Unspecified
) {
    val tint = if (color == Color.Unspecified) LocalContentColor.current else color
    Canvas(modifier.size(width = iconSize * ASPECT, height = iconSize)) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(0f, 0f)
            lineTo(w, 0f)
            lineTo(w, h)
            lineTo(w / 2f, h - h * NOTCH)
            lineTo(0f, h)
            close()
        }
        if (filled) {
            drawPath(path, tint)
        } else {
            drawPath(path, tint, style = Stroke(width = 1.5.dp.toPx(), join = StrokeJoin.Miter))
        }
    }
}

/** Secondary motif: the double V. Use sparingly - a loading mark or a section divider. */
@Composable
fun DoubleV(
    modifier: Modifier = Modifier,
    iconSize: Dp = 20.dp,
    color: Color = Color.Unspecified
) {
    val tint = if (color == Color.Unspecified) LocalContentColor.current else color
    Canvas(modifier.size(iconSize)) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = 1.5.dp.toPx(), join = StrokeJoin.Miter)
        for (offsetX in listOf(0f, w / 2f)) {
            val path = Path().apply {
                moveTo(offsetX, 0f)
                lineTo(offsetX + w / 4f, h)
                lineTo(offsetX + w / 2f, 0f)
            }
            drawPath(path, tint, style = stroke)
        }
    }
}
