package io.github.andru1001.centi.centi

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.andru1001.centi.ui.theme.CentiTheme
import io.github.andru1001.centi.ui.theme.LocalCentiColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

private val GlassesColor = Color(0xFF1F1A2E)
private val TWO_PI = (2.0 * PI).toFloat()

/**
 * Centi dibujado en Canvas: serpentina de segmentos separados por huecos transparentes, patas finas,
 * antenas con bolitas, ojo, y accesorios según las patas.
 */
@Composable
fun CentiView(
    legs: Int,
    modifier: Modifier = Modifier,
    segments: Int? = null,
    drawnLegs: Int? = null,
    bodyColor: Color = LocalCentiColors.current.centiBody,
    celebrateKey: Long = 0L,
    animate: Boolean = true,
) {
    val seg = segments ?: CentiLayout.segmentsFor(legs)
    val drawn = drawnLegs ?: if (segments != null) 2 * seg else min(legs, 2 * seg)
    val acc = accessoriesFor(legs)

    val phase: State<Float> = if (animate) {
        rememberInfiniteTransition(label = "centi").animateFloat(
            initialValue = 0f,
            targetValue = TWO_PI,
            animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart),
            label = "phase",
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }
    val blink = remember { Animatable(1f) }
    val jump = remember { Animatable(0f) }
    val pop = remember { Animatable(1f) }

    if (animate) {
        LaunchedEffect(Unit) {
            val rnd = Random(42)
            while (true) {
                delay(2500 + rnd.nextLong(3500))
                blink.animateTo(0.1f, tween(70))
                blink.animateTo(1f, tween(90))
            }
        }
        LaunchedEffect(celebrateKey) {
            if (celebrateKey != 0L) {
                launch {
                    jump.animateTo(-0.22f, tween(160))
                    jump.animateTo(0f, spring(dampingRatio = 0.4f, stiffness = 300f))
                }
                pop.animateTo(1.08f, tween(140))
                pop.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = 400f))
            }
        }
    }

    Box(
        modifier
            .graphicsLayer {
                compositingStrategy = CompositingStrategy.Offscreen
                translationY = jump.value * size.height
                scaleX = pop.value
                scaleY = pop.value
            }
            .drawWithCache {
                val g = CentiLayout.layout(seg, size.width, size.height)
                val board = Path()
                onDrawBehind {
                    drawCenti(g, drawn, bodyColor, acc, phase.value, blink.value, board)
                }
            },
    )
}

private fun DrawScope.drawCenti(
    g: CentiGeometry,
    drawnLegs: Int,
    body: Color,
    acc: Accessories,
    phi: Float,
    blink: Float,
    board: Path,
) {
    val s = g.s
    val a = 0.62f * s
    val b = 0.80f * s
    val hr = 0.95f * s
    val n = g.segments.size
    val legStroke = 0.16f * s

    // 1. Patas.
    for (i in 1..n) {
        val c = g.segments[i - 1]
        val tx = cos(c.angle)
        val ty = sin(c.angle)
        for (k in 0..1) {
            val front = k == 0
            val needed = if (front) 2 * i - 1 else 2 * i
            if (needed > drawnLegs) continue
            val dir = if (front) -0.25f * a else 0.25f * a
            val hip = Offset(c.x + c.nx * 0.7f * b + tx * dir, c.y + c.ny * 0.7f * b + ty * dir)
            val sw = 0.12f * s * sin(phi * 2f - i * 0.9f)
            val knee = Offset(hip.x + c.nx * 0.4f * s + tx * sw, hip.y + c.ny * 0.4f * s + ty * sw)
            val foot = Offset(knee.x + c.nx * 0.35f * s - tx * 0.1f * s, knee.y + c.ny * 0.35f * s - ty * 0.1f * s)
            drawLine(body, hip, knee, legStroke, StrokeCap.Round)
            drawLine(body, knee, foot, legStroke, StrokeCap.Round)
        }
    }

    // 2. Segmentos, de la cola a la cabeza; el contorno Clear deja el hueco entre segmentos.
    for (i in n downTo 1) {
        val c = g.segments[i - 1]
        val wave = 0.06f * s * sin(phi - i * 0.8f)
        val cx = c.x + c.nx * wave
        val cy = c.y + c.ny * wave
        val deg = c.angle * 180f / PI.toFloat()
        withTransform({ rotate(deg, Offset(cx, cy)) }) {
            drawOval(
                Color.Black, Offset(cx - a, cy - b), Size(2 * a, 2 * b),
                style = Stroke(0.14f * s), blendMode = BlendMode.Clear,
            )
            drawOval(body, Offset(cx - a, cy - b), Size(2 * a, 2 * b))
        }
    }

    // 3. Cabeza. La mirada es contraria a la tangente en t = 0.
    val h = Offset(g.head.x, g.head.y)
    val fx = -cos(g.head.angle)
    val fy = -sin(g.head.angle)
    drawCircle(Color.Black, hr, h, style = Stroke(0.14f * s), blendMode = BlendMode.Clear)
    drawCircle(body, hr, h)

    // 4. Ojo.
    val e = Offset(h.x + fx * 0.35f * hr, h.y + fy * 0.35f * hr - 0.1f * hr)
    val er = 0.3f * hr
    drawOval(Color.Black, Offset(e.x - er, e.y - er * blink), Size(2 * er, 2 * er * blink), blendMode = BlendMode.Clear)
    if (blink >= 0.3f) drawCircle(body, 0.13f * hr, e)

    // 5. Sombrero.
    drawHat(acc.hat, h, hr, fx, board)

    // 6. Antenas.
    val baseUp = if (acc.hat == Hat.NONE) 0.75f * hr else 1.25f * hr
    val osc = 6f * sin(phi)
    drawAntenna(Offset(h.x + fx * 0.25f * hr, h.y - baseUp + fy * 0.25f * hr), fx, fy, 8f + osc, s, body)
    drawAntenna(Offset(h.x - fx * 0.15f * hr, h.y - baseUp - fy * 0.15f * hr), fx, fy, -8f - osc, s, body)

    // 7. Lentes.
    if (acc.glasses) {
        val sw = 0.1f * hr
        drawCircle(GlassesColor, 0.45f * hr, e, style = Stroke(sw))
        drawLine(GlassesColor, Offset(e.x + fx * 0.45f * hr, e.y), Offset(e.x + fx * 0.75f * hr, e.y), 0.08f * hr, StrokeCap.Round)
        drawLine(GlassesColor, Offset(e.x - fx * 0.45f * hr, e.y), Offset(h.x - fx * 0.9f * hr, h.y), 0.08f * hr, StrokeCap.Round)
    }
}

private fun DrawScope.drawAntenna(base: Offset, fx: Float, fy: Float, degrees: Float, s: Float, body: Color) {
    var vx = fx * 0.45f
    var vy = -0.9f
    val len = hypot(vx, vy)
    vx /= len
    vy /= len
    val rad = degrees * PI.toFloat() / 180f
    val rx = vx * cos(rad) - vy * sin(rad)
    val ry = vx * sin(rad) + vy * cos(rad)
    val tip = Offset(base.x + rx * 1.1f * s, base.y + ry * 1.1f * s)
    drawLine(body, base, tip, 0.14f * s, StrokeCap.Round)
    drawCircle(body, 0.18f * s, tip)
}

private fun DrawScope.drawHat(hat: Hat, h: Offset, r: Float, fx: Float, board: Path) {
    when (hat) {
        Hat.NONE -> Unit
        Hat.CAP -> {
            val dome = Color(0xFFF59E0B)
            val visor = Color(0xFFD97706)
            val c = Offset(h.x, h.y - 0.7f * r)
            drawArc(dome, 180f, 180f, true, Offset(c.x - 0.85f * r, c.y - 0.55f * r), Size(1.7f * r, 1.1f * r))
            val vc = Offset(h.x + fx * 0.85f * r, h.y - 0.7f * r)
            drawOval(visor, Offset(vc.x - 0.45f * r, vc.y - 0.11f * r), Size(0.9f * r, 0.22f * r))
        }
        Hat.HARD_HAT -> {
            val dome = Color(0xFFFACC15)
            val trim = Color(0xFFEAB308)
            val c = Offset(h.x, h.y - 0.65f * r)
            drawArc(dome, 180f, 180f, true, Offset(c.x - 0.95f * r, c.y - 0.95f * r), Size(1.9f * r, 1.9f * r))
            drawRoundRect(
                trim, Offset(h.x - 1.25f * r, h.y - 0.72f * r), Size(2.5f * r, 0.2f * r),
                androidx.compose.ui.geometry.CornerRadius(0.1f * r),
            )
            drawRect(trim, Offset(h.x - 0.09f * r, h.y - 1.55f * r), Size(0.18f * r, 0.9f * r))
        }
        Hat.MORTARBOARD -> {
            val cap = Color(0xFF1F1A2E)
            val tassel = Color(0xFFFBBF24)
            drawRect(cap, Offset(h.x - 0.6f * r, h.y - 1.05f * r), Size(1.2f * r, 0.45f * r))
            board.reset()
            board.moveTo(h.x - 1.3f * r, h.y - 1.05f * r)
            board.lineTo(h.x, h.y - 1.35f * r)
            board.lineTo(h.x + 1.3f * r, h.y - 1.05f * r)
            board.lineTo(h.x, h.y - 0.8f * r)
            board.close()
            drawPath(board, cap)
            val p1 = Offset(h.x, h.y - 1.08f * r)
            val p2 = Offset(h.x - fx * 1.1f * r, h.y - 0.9f * r)
            val p3 = Offset(p2.x, h.y - 0.45f * r)
            drawLine(tassel, p1, p2, 0.06f * r, StrokeCap.Round)
            drawLine(tassel, p2, p3, 0.06f * r, StrokeCap.Round)
            drawCircle(tassel, 0.12f * r, p3)
        }
    }
}

@Preview(widthDp = 320, heightDp = 360, showBackground = true)
@Composable
private fun CentiViewPreviewLight() {
    CentiTheme(darkTheme = false) {
        Column(Modifier.padding(8.dp)) {
            CentiView(legs = 34, modifier = Modifier.size(200.dp, 110.dp), animate = false)
            CentiView(legs = 100, modifier = Modifier.size(200.dp, 110.dp), animate = false)
            CentiView(legs = 12, segments = CentiLayout.MINI_SEGMENTS, modifier = Modifier.size(72.dp, 64.dp), animate = false)
        }
    }
}

@Preview(widthDp = 320, heightDp = 360, showBackground = true, backgroundColor = 0xFF141218)
@Composable
private fun CentiViewPreviewDark() {
    CentiTheme(darkTheme = true) {
        Box(Modifier.fillMaxSize()) {
            Column(Modifier.padding(8.dp)) {
                CentiView(legs = 76, modifier = Modifier.size(200.dp, 110.dp), animate = false)
                CentiView(legs = 52, segments = CentiLayout.MINI_SEGMENTS, modifier = Modifier.size(72.dp, 64.dp), animate = false)
            }
        }
    }
}
