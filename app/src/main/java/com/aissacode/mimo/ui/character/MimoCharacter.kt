package com.aissacode.mimo.ui.character

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import kotlinx.coroutines.delay

/**
 * Basic MIMO expressions for the MVP. The final character (full expression
 * library, richer animation set, production assets) is a later phase; this
 * original Canvas drawing is only the first, honest version.
 */
enum class MimoExpression {
    HAPPY,
    ENCOURAGING,
    CURIOUS,
    THINKING,
    WORRIED,
}

private val Fur = Color(0xFFEF8F4C)
private val FurDark = Color(0xFFCE6527)
private val Cream = Color(0xFFFFF3E2)
private val InnerEar = Color(0xFFFFC9A3)
private val Dark = Color(0xFF3B2A24)
private val Blush = Color(0xFFFFB3C1)

/**
 * Original lightweight MIMO drawn in Compose Canvas (no reference image, no
 * external asset). Motion is intentionally cheap: gentle breathing scale,
 * a small bob, tail sway, and periodic blinking.
 */
@Composable
fun MimoCharacter(
    expression: MimoExpression,
    modifier: Modifier = Modifier,
) {
    var blinkOn by remember { mutableStateOf(false) }
    LaunchedEffect(expression) {
        while (true) {
            delay(3000L)
            blinkOn = true
            delay(150L)
            blinkOn = false
        }
    }

    val transition = rememberInfiniteTransition(label = "mimo_idle")
    val breath by transition.animateFloat(
        initialValue = 0.975f,
        targetValue = 1.025f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "mimo_breath",
    )
    val sway by transition.animateFloat(
        initialValue = -6f,
        targetValue = 6f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "mimo_tail_sway",
    )

    Canvas(modifier = modifier) {
        val u = size.minDimension / 200f
        val cx = size.width / 2f
        val headY = size.height * 0.44f
        val baseY = size.height * 0.82f
        val bob = sway * 0.35f * u

        fun oval(color: Color, centerX: Float, centerY: Float, w: Float, h: Float) {
            drawOval(
                color = color,
                topLeft = Offset(centerX - w / 2f, centerY - h / 2f),
                size = Size(w, h),
            )
        }

        fun earPath(tipX: Float, tipY: Float, outerX: Float, innerX: Float, baseYTop: Float): Path {
            val path = Path()
            path.moveTo(outerX, baseYTop)
            path.lineTo(tipX, tipY)
            path.lineTo(innerX, baseYTop + 14f * u)
            path.close()
            return path
        }

        withTransform({
            translate(0f, bob)
            scale(breath, breath, pivot = Offset(cx, baseY))
        }) {
            // Soft ground shadow.
            oval(Color(0x22000000), cx, baseY + 16f * u, 110f * u, 14f * u)

            // Tail behind the body, with a cream tip.
            withTransform({
                translate(cx + 44f * u, baseY - 14f * u)
                rotate(24f + sway, pivot = Offset.Zero)
            }) {
                oval(Fur, 8f * u, 0f, 66f * u, 36f * u)
                oval(Cream, 30f * u, 0f, 28f * u, 30f * u)
            }

            // Body and chest.
            oval(Fur, cx, headY + 42f * u, 90f * u, 68f * u)
            oval(Cream, cx, baseY - 24f * u, 48f * u, 42f * u)

            // Feet.
            oval(FurDark, cx - 26f * u, baseY - 2f * u, 32f * u, 13f * u)
            oval(FurDark, cx + 26f * u, baseY - 2f * u, 32f * u, 13f * u)

            // Ears (original simple shapes) with warm inner ears.
            drawPath(earPath(cx - 58f * u, headY - 74f * u, cx - 50f * u, cx - 14f * u, headY - 20f * u), Fur)
            drawPath(earPath(cx + 58f * u, headY - 74f * u, cx + 50f * u, cx + 14f * u, headY - 20f * u), Fur)
            drawPath(earPath(cx - 50f * u, headY - 60f * u, cx - 44f * u, cx - 20f * u, headY - 24f * u), InnerEar)
            drawPath(earPath(cx + 50f * u, headY - 60f * u, cx + 44f * u, cx + 20f * u, headY - 24f * u), InnerEar)

            // Head and cream muzzle.
            drawCircle(color = Fur, radius = 52f * u, center = Offset(cx, headY))
            oval(Cream, cx, headY + 20f * u, 68f * u, 44f * u)

            // Blush.
            oval(Blush.copy(alpha = 0.55f), cx - 36f * u, headY + 16f * u, 15f * u, 8f * u)
            oval(Blush.copy(alpha = 0.55f), cx + 36f * u, headY + 16f * u, 15f * u, 8f * u)

            val eyeY = headY - 10f * u
            val leftEyeX = cx - 20f * u
            val rightEyeX = cx + 20f * u

            fun drawEye(centerX: Float, isLeft: Boolean) {
                val closedHappy = expression == MimoExpression.HAPPY || expression == MimoExpression.ENCOURAGING
                if (blinkOn && !closedHappy) {
                    drawLine(
                        color = Dark,
                        start = Offset(centerX - 7f * u, eyeY),
                        end = Offset(centerX + 7f * u, eyeY),
                        strokeWidth = 3.5f * u,
                        cap = StrokeCap.Round,
                    )
                    return
                }
                if (closedHappy) {
                    drawArc(
                        color = Dark,
                        startAngle = 180f,
                        sweepAngle = 180f,
                        useCenter = false,
                        topLeft = Offset(centerX - 9f * u, eyeY - 8f * u),
                        size = Size(18f * u, 16f * u),
                        style = Stroke(width = 4f * u, cap = StrokeCap.Round),
                    )
                    return
                }
                // Open eye: white, dark iris, highlight. Pupil direction carries the expression.
                oval(Color.White, centerX, eyeY, 19f * u, 23f * u)
                val pupilShiftX = when (expression) {
                    MimoExpression.THINKING -> if (isLeft) -5f * u else 5f * u
                    MimoExpression.CURIOUS -> 3f * u
                    MimoExpression.WORRIED -> 0f
                    else -> 0f
                }
                val pupilShiftY = when (expression) {
                    MimoExpression.CURIOUS -> -3f * u
                    MimoExpression.WORRIED -> 3f * u
                    else -> 0f
                }
                drawCircle(
                    color = Dark,
                    radius = 6.5f * u,
                    center = Offset(centerX + pupilShiftX, eyeY + pupilShiftY),
                )
                drawCircle(
                    color = Color.White,
                    radius = 2f * u,
                    center = Offset(centerX + pupilShiftX + 2f * u, eyeY + pupilShiftY - 2f * u),
                )
            }
            drawEye(leftEyeX, isLeft = true)
            drawEye(rightEyeX, isLeft = false)

            // Brows: gentle, never angry. Worried brows rise toward the centre.
            val browColor = FurDark.copy(alpha = 0.85f)
            val browWidth = 3.2f * u
            when (expression) {
                MimoExpression.WORRIED -> {
                    drawLine(browColor, Offset(leftEyeX - 9f * u, eyeY - 20f * u), Offset(leftEyeX + 8f * u, eyeY - 25f * u), browWidth, StrokeCap.Round)
                    drawLine(browColor, Offset(rightEyeX + 9f * u, eyeY - 20f * u), Offset(rightEyeX - 8f * u, eyeY - 25f * u), browWidth, StrokeCap.Round)
                }
                MimoExpression.THINKING -> {
                    drawLine(browColor, Offset(leftEyeX - 9f * u, eyeY - 26f * u), Offset(leftEyeX + 9f * u, eyeY - 24f * u), browWidth, StrokeCap.Round)
                    drawLine(browColor, Offset(rightEyeX - 9f * u, eyeY - 21f * u), Offset(rightEyeX + 9f * u, eyeY - 21f * u), browWidth, StrokeCap.Round)
                }
                MimoExpression.CURIOUS -> {
                    drawLine(browColor, Offset(leftEyeX - 9f * u, eyeY - 24f * u), Offset(leftEyeX + 9f * u, eyeY - 25f * u), browWidth, StrokeCap.Round)
                    drawLine(browColor, Offset(rightEyeX - 9f * u, eyeY - 25f * u), Offset(rightEyeX + 9f * u, eyeY - 24f * u), browWidth, StrokeCap.Round)
                }
                else -> {
                    drawLine(browColor, Offset(leftEyeX - 9f * u, eyeY - 22f * u), Offset(leftEyeX + 9f * u, eyeY - 22f * u), browWidth, StrokeCap.Round)
                    drawLine(browColor, Offset(rightEyeX - 9f * u, eyeY - 22f * u), Offset(rightEyeX + 9f * u, eyeY - 22f * u), browWidth, StrokeCap.Round)
                }
            }

            // Nose.
            oval(Dark, cx, headY + 14f * u, 12f * u, 8f * u)

            // Mouth varies by expression; WORRIED stays soft (a small "o"), never a scolding face.
            val mouthY = headY + 28f * u
            when (expression) {
                MimoExpression.HAPPY, MimoExpression.ENCOURAGING -> {
                    val mouth = Path()
                    mouth.moveTo(cx - 12f * u, mouthY)
                    mouth.quadraticTo(cx, mouthY + 20f * u, cx + 12f * u, mouthY)
                    mouth.close()
                    drawPath(mouth, Dark)
                    oval(Color(0xFFFF9FB0), cx, mouthY + 10f * u, 12f * u, 6f * u)
                }
                MimoExpression.WORRIED -> {
                    drawOval(
                        color = Dark.copy(alpha = 0.8f),
                        topLeft = Offset(cx - 4f * u, mouthY - 1f * u),
                        size = Size(8f * u, 9f * u),
                        style = Stroke(width = 3f * u, cap = StrokeCap.Round),
                    )
                }
                MimoExpression.THINKING -> {
                    drawLine(Dark.copy(alpha = 0.8f), Offset(cx - 7f * u, mouthY + 4f * u), Offset(cx + 7f * u, mouthY + 4f * u), 3.2f * u, StrokeCap.Round)
                }
                else -> {
                    drawArc(
                        color = Dark.copy(alpha = 0.85f),
                        startAngle = 20f,
                        sweepAngle = 120f,
                        useCenter = false,
                        topLeft = Offset(cx - 10f * u, mouthY - 8f * u),
                        size = Size(20f * u, 16f * u),
                        style = Stroke(width = 3.5f * u, cap = StrokeCap.Round),
                    )
                }
            }
        }
    }
}
