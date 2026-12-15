package io.github.andru1001.centi.centi

import android.provider.Settings
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import io.github.andru1001.centi.ui.theme.CentiTheme
import io.github.andru1001.centi.ui.theme.LocalCentiColors
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.sin

/** Poses y trazados reutilizables (nada se asigna en cada fotograma). */
class CentiScratch {
    val path = Path()
    val eye = FloatArray(2)
}

/**
 * Controlador de Centi. `frameNanos` es el único estado que cambia por fotograma y solo se lee al dibujar.
 * Las peticiones de `play` se copian a campos normales dentro de la fase de dibujo.
 */
@Stable
class CentiController {
    internal val frameNanos = mutableLongStateOf(0L)
    private val requestSeq = mutableIntStateOf(0)
    private var requestMode = CentiMode.IDLE

    // Campos de la fase de dibujo.
    internal var originNanos = 0L
    private var seenSeq = 0
    private var shotMode: CentiMode? = null
    private var shotStart = 0L
    private var curMode: CentiMode? = null
    private var curStart = 0L
    private var prevMode: CentiMode? = null
    private var prevStart = 0L
    private var switchNanos = -1L
    private val a = CentiPose()
    private val b = CentiPose()

    /** WALK/HAPPY/ANGRY de una vez; IDLE cancela. Repetir reinicia. */
    fun play(mode: CentiMode) {
        requestMode = mode
        requestSeq.intValue = requestSeq.intValue + 1
    }

    internal fun onFrame(now: Long) {
        if (originNanos == 0L) originNanos = now
        frameNanos.longValue = now
    }

    internal fun requestCount(): Int = requestSeq.intValue

    /** Milisegundos que le quedan a la animación de una vez (0 si no hay). */
    internal fun shotRemainingMs(now: Long): Long {
        val m = shotMode ?: return 0L
        val d = m.durationMs ?: return 0L
        return maxOf(0L, d - (now - shotStart) / 1_000_000L)
    }

    private fun poseOf(mode: CentiMode, start: Long, now: Long, out: CentiPose) {
        val ms = (now - start) / 1_000_000.0
        val t = ms / CentiMotion.LOOP_MS
        val looped = if (mode == CentiMode.IDLE || mode == CentiMode.WALK) t - floor(t) else t
        CentiMotion.pose(mode, looped.toFloat(), out)
    }

    internal fun computePose(nowNanos: Long, baseMode: CentiMode, reduceMotion: Boolean, out: CentiPose) {
        val now = if (nowNanos == 0L) 1L else nowNanos
        if (originNanos == 0L) originNanos = now
        val seq = requestSeq.intValue
        if (seq != seenSeq) {
            seenSeq = seq
            if (requestMode == CentiMode.IDLE) {
                shotMode = null
            } else {
                shotMode = requestMode
                shotStart = now
            }
        }
        val shot = shotMode
        val active = shot != null && shot.durationMs != null && (now - shotStart) / 1_000_000L < shot.durationMs
        if (!active) shotMode = null

        val elapsedMs = (now - originNanos) / 1_000_000L
        if (reduceMotion) {
            out.reset()
            out.eyeClosed = CentiMotion.blinkClosed(elapsedMs)
            if (active && shot == CentiMode.ANGRY) {
                out.angry = true
                out.eyeClosed = false
            }
            return
        }

        val wantMode = if (active) shot!! else baseMode
        val wantStart = if (active) shotStart else originNanos
        if (curMode == null) {
            curMode = wantMode; curStart = wantStart
        } else if (wantMode != curMode || wantStart != curStart) {
            prevMode = curMode; prevStart = curStart
            curMode = wantMode; curStart = wantStart
            switchNanos = now
        }
        poseOf(curMode!!, curStart, now, b)
        val sinceSwitch = if (switchNanos < 0) Long.MAX_VALUE else (now - switchNanos) / 1_000_000L
        val pm = prevMode
        if (pm != null && sinceSwitch < CentiMotion.BLEND_MS) {
            poseOf(pm, prevStart, now, a)
            CentiMotion.blend(a, b, sinceSwitch / CentiMotion.BLEND_MS.toFloat(), out)
        } else {
            out.copyFrom(b)
        }
        if (!out.angry && CentiMotion.blinkClosed(elapsedMs)) out.eyeClosed = true
    }
}

@Composable
fun rememberCentiController(): CentiController = remember { CentiController() }

private fun animationsOff(ctx: android.content.Context): Boolean =
    Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f

/** `true` si el usuario quitó las animaciones del sistema (One UI: "Quitar animaciones"). */
@Composable
fun rememberReduceMotion(): Boolean {
    val ctx = LocalContext.current
    var off by remember { mutableStateOf(animationsOff(ctx)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { off = animationsOff(ctx) }
    return off
}

/**
 * Centi animado a partir del logo original: un solo Canvas, el tiempo se lee solo al dibujar.
 * Sin recorte (`clip`) en el propio Centi: los saltitos suben unas unidades por encima del lienzo.
 */
@Composable
fun AnimatedCenti(
    width: Dp,
    modifier: Modifier = Modifier,
    controller: CentiController = rememberCentiController(),
    baseMode: CentiMode = CentiMode.IDLE,
    color: Color = LocalCentiColors.current.centiBody,
    reduceMotion: Boolean = rememberReduceMotion(),
) {
    val res = LocalContext.current.resources
    val sprites = remember(res) { CentiSpriteCache.get(res) }
    val height = width * (CentiRig.HEIGHT / CentiRig.WIDTH)

    LaunchedEffect(controller, reduceMotion) {
        if (!reduceMotion) {
            var last = 0L
            while (true) {
                androidx.compose.runtime.withFrameNanos { t ->
                    if (t - last >= 15_000_000L) {
                        last = t
                        controller.onFrame(t)
                    }
                }
            }
        } else {
            while (true) {
                val now = androidx.compose.runtime.withFrameNanos { t -> controller.onFrame(t); t }
                val elapsed = (now - controller.originNanos) / 1_000_000L
                val shot = controller.shotRemainingMs(now)
                val wait = when {
                    CentiMotion.blinkClosed(elapsed) -> 30L
                    else -> min(CentiMotion.msToNextBlink(elapsed), if (shot > 0) shot + 20L else Long.MAX_VALUE)
                }
                val seq = controller.requestCount()
                withTimeoutOrNull(wait) {
                    snapshotFlow { controller.requestCount() }.first { it != seq }
                }
            }
        }
    }

    Spacer(
        modifier
            .size(width, height)
            .clearAndSetSemantics { }
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithCache {
                val tint = ColorFilter.tint(color, BlendMode.SrcIn)
                val scratch = CentiScratch()
                val pose = CentiPose()
                onDrawBehind {
                    controller.computePose(controller.frameNanos.longValue, baseMode, reduceMotion, pose)
                    val s = size.width / CentiRig.WIDTH
                    withTransform({ scale(s, s, Offset.Zero) }) {
                        drawCenti(sprites, tint, color, pose, scratch)
                    }
                }
            },
    )
}

private val SEG_PARTS: Array<RigPart> by lazy {
    Array(CentiRig.SEGMENTS) { s -> CentiRig.parts.first { it.kind == PartKind.SEG && it.seg == s } }
}

private val SEG_INDEX: IntArray by lazy { IntArray(CentiRig.SEGMENTS) { s -> CentiRig.parts.indexOf(SEG_PARTS[s]) } }

private fun Canvas.rotateAbout(degrees: Float, x: Float, y: Float) {
    translate(x, y)
    rotate(degrees)
    translate(-x, -y)
}

/** Dibuja la pose en el lienzo de 520x400 (el llamador ya escaló). */
fun DrawScope.drawCenti(
    sprites: List<ImageBitmap>,
    tint: ColorFilter,
    color: Color,
    pose: CentiPose,
    scratch: CentiScratch,
) {
    val parts = CentiRig.parts
    val canvas = drawContext.canvas
    // 1. Patas y antenas: siguen a su segmento y giran sobre su unión.
    for (i in parts.indices) {
        val p = parts[i]
        if (p.kind == PartKind.SEG) continue
        val sg = SEG_PARTS[p.seg]
        canvas.save()
        canvas.translate(pose.dx[p.seg], pose.dy[p.seg])
        canvas.rotateAbout(-pose.ang[p.seg], sg.pivotX, sg.pivotY)
        canvas.rotateAbout(-CentiMotion.appendageAngle(p, pose), p.attachX, p.attachY)
        drawImage(sprites[i], Offset(p.left.toFloat(), p.top.toFloat()), colorFilter = tint)
        canvas.restore()
    }
    // 2. Segmentos: cabeza primero, la cola encima.
    for (r in 0 until CentiRig.SEGMENTS) {
        val sg = SEG_PARTS[r]
        canvas.save()
        canvas.translate(pose.dx[r], pose.dy[r])
        canvas.rotateAbout(-pose.ang[r], sg.pivotX, sg.pivotY)
        drawImage(sprites[SEG_INDEX[r]], Offset(sg.left.toFloat(), sg.top.toFloat()), colorFilter = tint)
        canvas.restore()
    }
    // 3. Ojo, ceja y símbolo de enojo, con la transformación de la cabeza.
    val head = SEG_PARTS[0]
    val ex = CentiRig.EYE_X
    val ey = CentiRig.EYE_Y
    val er = CentiRig.EYE_R
    if (pose.eyeClosed || pose.angry) {
        canvas.save()
        canvas.translate(pose.dx[0], pose.dy[0])
        canvas.rotateAbout(-pose.ang[0], head.pivotX, head.pivotY)
        if (pose.eyeClosed) {
            drawCircle(color, 1.2f * er, Offset(ex, ey))
            drawOval(
                Color.Black,
                topLeft = Offset(ex - 1.15f * er, ey - 0.22f * er),
                size = Size(2.3f * er, 0.44f * er),
                blendMode = BlendMode.Clear,
            )
        }
        if (pose.angry) {
            drawLine(
                Color.Black,
                Offset(ex - 2.2f * er, ey - 2.6f * er),
                Offset(ex + 1.6f * er, ey - 1.2f * er),
                strokeWidth = 12f,
                cap = StrokeCap.Butt,
                blendMode = BlendMode.Clear,
            )
            val mx = ex - 70f
            val my = ey - 175f
            for (k in 0..3) {
                val a = ((45 + 90 * k) * PI / 180.0)
                val cx = mx + 18f * cos(a).toFloat()
                val cy = my + 18f * sin(a).toFloat()
                drawArc(
                    color,
                    startAngle = 90f * k - 45f,
                    sweepAngle = 120f,
                    useCenter = false,
                    topLeft = Offset(cx - 16f, cy - 16f),
                    size = Size(32f, 32f),
                    style = Stroke(9f),
                )
            }
        }
        canvas.restore()
    }
    // 4. Destellos alrededor del ojo transformado.
    if (pose.stars > 0f) {
        CentiMotion.eyeCenter(pose, scratch.eye)
        drawStar(scratch.path, color, scratch.eye[0] - 90f, scratch.eye[1] - 120f, 22f * pose.stars)
        drawStar(scratch.path, color, scratch.eye[0] + 40f, scratch.eye[1] - 150f, 16f * pose.stars)
    }
}

private fun DrawScope.drawStar(path: Path, color: Color, x: Float, y: Float, r: Float) {
    path.reset()
    path.moveTo(x, y - r)
    path.lineTo(x + 0.3f * r, y - 0.3f * r)
    path.lineTo(x + r, y)
    path.lineTo(x + 0.3f * r, y + 0.3f * r)
    path.lineTo(x, y + r)
    path.lineTo(x - 0.3f * r, y + 0.3f * r)
    path.lineTo(x - r, y)
    path.lineTo(x - 0.3f * r, y - 0.3f * r)
    path.close()
    drawPath(path, color, style = Fill)
}

@Preview(showBackground = true, widthDp = 220, heightDp = 160)
@Composable
private fun AnimatedCentiPreviewLight() {
    CentiTheme(darkTheme = false) { AnimatedCenti(width = 176.dp, reduceMotion = true) }
}

@Preview(showBackground = true, widthDp = 220, heightDp = 160, backgroundColor = 0xFF141218)
@Composable
private fun AnimatedCentiPreviewDark() {
    CentiTheme(darkTheme = true) { AnimatedCenti(width = 176.dp, reduceMotion = true) }
}

@Preview(showBackground = true, widthDp = 220, heightDp = 160)
@Composable
private fun AnimatedCentiPreviewAngry() {
    CentiTheme(darkTheme = false) {
        val c = remember { CentiController().also { it.play(CentiMode.ANGRY) } }
        AnimatedCenti(width = 176.dp, controller = c, reduceMotion = true)
    }
}
