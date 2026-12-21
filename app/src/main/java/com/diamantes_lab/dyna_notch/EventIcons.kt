package com.diamantes_lab.dyna_notch

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Vector icon for an activity module (SF-Symbols-like, rounded strokes). Draws the shared
 * EventIconData, the same data the real overlay renders, so previews and the island match.
 */
@Composable
fun EventIcon(
    eventId: String,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 22.dp
) {
    val shapes = remember(eventId) {
        EventIconData.parts(eventId).map { part ->
            Pair(PathParser().parsePathString(part.d).toPath(), part.filled)
        }
    }
    Canvas(modifier.size(size)) {
        val u = this.size.minDimension / EventIconData.GRID
        val strokeStyle = Stroke(
            width = EventIconData.STROKE_WIDTH,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )
        withTransform({ scale(u, u, pivot = Offset.Zero) }) {
            shapes.forEach { shape ->
                drawPath(shape.first, tint, style = if (shape.second) Fill else strokeStyle)
            }
        }
    }
}
