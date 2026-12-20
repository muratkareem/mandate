package io.horizontalsystems.walletkit.modules.mandate

import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.dp
import io.horizontalsystems.walletkit.ui.compose.ComposeAppTheme

/** Nested impressions share one path. The center identifies the brand or the status of a signature. */
@Composable
internal fun MandateMark(modifier: Modifier, verified: Boolean = false) {
    val colors = ComposeAppTheme.colors
    val ink = if (verified) colors.remus else colors.jacob
    val amber = colors.contourEnd
    Spacer(modifier.drawWithCache {
        val diameter = size.minDimension
        val layers = when {
            diameter < 40.dp.toPx() -> 2
            diameter < 96.dp.toPx() -> 5
            else -> 11
        }
        val contour = Path().apply {
            moveTo(0f, -43f)
            cubicTo(20f, -45f, 31f, -45f, 35f, -24f)
            cubicTo(39f, -7f, 53f, 3f, 39f, 22f)
            cubicTo(28f, 38f, 20f, 44f, 2f, 41f)
            cubicTo(-15f, 38f, -35f, 45f, -40f, 23f)
            cubicTo(-45f, 3f, -47f, -10f, -35f, -24f)
            cubicTo(-25f, -36f, -21f, -41f, 0f, -43f)
            close()
        }
        val symbol = Path().apply {
            if (verified) {
                moveTo(-14f, 0f)
                lineTo(-4f, 10f)
                lineTo(15f, -11f)
            } else {
                moveTo(-15f, 12f)
                lineTo(-15f, -12f)
                lineTo(-10f, -12f)
                lineTo(0f, 2f)
                lineTo(10f, -12f)
                lineTo(15f, -12f)
                lineTo(15f, 12f)
            }
        }
        val line = if (verified) {
            SolidColor(ink)
        } else {
            Brush.linearGradient(listOf(ink, amber), Offset(-37f, -30f), Offset(42f, 25f))
        }
        val width = if (layers > 5) 1.35.dp.toPx() else 1.dp.toPx()
        onDrawBehind {
            withTransform({
                translate(center.x, center.y)
                scale(diameter / 100f, diameter / 100f, Offset.Zero)
            }) {
                repeat(layers) { index ->
                    val t = index.toFloat() / (layers - 1)
                    val factor = 1.02f - t * if (layers == 2) .23f else .42f
                    withTransform({
                        rotate(-17f + t * 61f, Offset.Zero)
                        scale(factor, factor, Offset.Zero)
                    }) {
                        drawPath(contour, line, alpha = .72f + .28f * t,
                            style = Stroke(width = width * 100f / (factor * diameter)))
                    }
                }
                val weight = if (verified) 7f else 4.5f
                drawPath(symbol, ink, style = Stroke(width = weight, cap = StrokeCap.Round))
            }
        }
    })
}
