package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.example.domain.model.EdgeLineStyle
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

fun DrawScope.drawStyledConnectionPath(
    start: Offset,
    end: Offset,
    curvePath: Path,
    color: Color,
    strokeWidth: Float,
    lineStyle: EdgeLineStyle,
    zoom: Float = 1f,
) {
    val safeZoom = zoom.coerceAtLeast(0.35f)
    when (lineStyle) {
        EdgeLineStyle.SOLID -> {
            drawPath(
                path = curvePath,
                color = color,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }
        EdgeLineStyle.DASHED -> {
            drawPath(
                path = curvePath,
                color = color,
                style = Stroke(
                    width = strokeWidth,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                    pathEffect = PathEffect.dashPathEffect(
                        floatArrayOf((18f * safeZoom).coerceAtLeast(6f), (12f * safeZoom).coerceAtLeast(4f)),
                        0f
                    )
                )
            )
        }
        EdgeLineStyle.DOTTED -> {
            drawPath(
                path = curvePath,
                color = color,
                style = Stroke(
                    width = strokeWidth,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                    pathEffect = PathEffect.dashPathEffect(
                        floatArrayOf((4.5f * safeZoom).coerceAtLeast(2f), (10f * safeZoom).coerceAtLeast(4f)),
                        0f
                    )
                )
            )
        }
        EdgeLineStyle.DASH_DOT -> {
            drawPath(
                path = curvePath,
                color = color,
                style = Stroke(
                    width = strokeWidth,
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round,
                    pathEffect = PathEffect.dashPathEffect(
                        floatArrayOf(
                            (20f * safeZoom).coerceAtLeast(7f),
                            (8f * safeZoom).coerceAtLeast(3f),
                            (4.5f * safeZoom).coerceAtLeast(2f),
                            (8f * safeZoom).coerceAtLeast(3f)
                        ),
                        0f
                    )
                )
            )
        }
        EdgeLineStyle.DOUBLE -> {
            val dx = end.x - start.x
            val dy = end.y - start.y
            val len = kotlin.math.hypot(dx, dy).coerceAtLeast(1f)
            val offsetDist = (strokeWidth * 0.78f).coerceAtLeast(2.2f)
            val nx = (-dy / len) * offsetDist
            val ny = (dx / len) * offsetDist
            val subWidth = (strokeWidth * 0.56f).coerceAtLeast(1.3f)

            val pm = PathMeasure()
            pm.setPath(curvePath, false)
            val totalLen = pm.length.coerceAtLeast(1f)
            val steps = (totalLen / (14f * safeZoom).coerceAtLeast(6f)).toInt().coerceIn(8, 48)

            val pathTop = Path()
            val pathBottom = Path()
            for (i in 0..steps) {
                val p = pm.getPosition(totalLen * i / steps)
                if (i == 0) {
                    pathTop.moveTo(p.x + nx, p.y + ny)
                    pathBottom.moveTo(p.x - nx, p.y - ny)
                } else {
                    pathTop.lineTo(p.x + nx, p.y + ny)
                    pathBottom.lineTo(p.x - nx, p.y - ny)
                }
            }
            drawPath(pathTop, color = color, style = Stroke(width = subWidth, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawPath(pathBottom, color = color, style = Stroke(width = subWidth, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        EdgeLineStyle.WAVE -> {
            val pm = PathMeasure()
            pm.setPath(curvePath, false)
            val totalLen = pm.length.coerceAtLeast(1f)
            val waveLen = (18f * safeZoom).coerceAtLeast(8f)
            val amp = (strokeWidth * 1.1f).coerceAtLeast(3.2f)
            val steps = (totalLen / (4f * safeZoom).coerceAtLeast(2.5f)).toInt().coerceIn(16, 120)
            val wavePath = Path()
            for (i in 0..steps) {
                val dist = totalLen * i / steps
                val pos = pm.getPosition(dist)
                val tan = pm.getTangent(dist)
                val nx = -tan.y
                val ny = tan.x
                val env = sin((i.toDouble() / steps) * kotlin.math.PI).toFloat()
                val offset = sin((dist / waveLen) * 2.0 * kotlin.math.PI).toFloat() * amp * env.coerceAtLeast(0.25f)
                val px = pos.x + nx * offset
                val py = pos.y + ny * offset
                if (i == 0) wavePath.moveTo(px, py) else wavePath.lineTo(px, py)
            }
            drawPath(
                path = wavePath,
                color = color,
                style = Stroke(width = (strokeWidth * 0.9f).coerceAtLeast(1.6f), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }
        EdgeLineStyle.ARROW -> {
            drawPath(
                path = curvePath,
                color = color,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            val pm = PathMeasure()
            pm.setPath(curvePath, false)
            val totalLen = pm.length
            if (totalLen > 12f) {
                val sampleDist = (totalLen * 0.56f).coerceIn(8f, totalLen - 6f)
                val tip = pm.getPosition(sampleDist)
                val tan = pm.getTangent(sampleDist)
                val angle = atan2(tan.y.toDouble(), tan.x.toDouble())
                val headLen = (strokeWidth * 3.1f).coerceAtLeast(9f)
                val wingAngle = 0.52
                val left = Offset(
                    x = tip.x - (headLen * cos(angle - wingAngle)).toFloat(),
                    y = tip.y - (headLen * sin(angle - wingAngle)).toFloat()
                )
                val right = Offset(
                    x = tip.x - (headLen * cos(angle + wingAngle)).toFloat(),
                    y = tip.y - (headLen * sin(angle + wingAngle)).toFloat()
                )
                val arrowPath = Path().apply {
                    moveTo(left.x, left.y)
                    lineTo(tip.x, tip.y)
                    lineTo(right.x, right.y)
                }
                drawPath(
                    path = arrowPath,
                    color = color,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
        }
        EdgeLineStyle.GLOW -> {
            drawPath(
                path = curvePath,
                color = color.copy(alpha = 0.24f),
                style = Stroke(width = strokeWidth * 2.8f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            drawPath(
                path = curvePath,
                color = color,
                style = Stroke(width = (strokeWidth * 0.92f).coerceAtLeast(1.8f), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }
    }
}

@Composable
fun ConnectionStylePreviewLine(
    color: Color,
    lineStyle: EdgeLineStyle,
    modifier: Modifier = Modifier.width(64.dp).height(18.dp),
) {
    Canvas(modifier = modifier) {
        val y = size.height / 2f
        val start = Offset(4.dp.toPx(), y)
        val end = Offset(size.width - 4.dp.toPx(), y)
        val path = Path().apply {
            moveTo(start.x, start.y)
            lineTo(end.x, end.y)
        }
        drawStyledConnectionPath(
            start = start,
            end = end,
            curvePath = path,
            color = color,
            strokeWidth = 2.6.dp.toPx(),
            lineStyle = lineStyle,
            zoom = 0.85f
        )
        drawCircle(color = color, radius = 3.dp.toPx(), center = start)
        drawCircle(color = color, radius = 3.dp.toPx(), center = end)
    }
}
