package io.github.andru1001.centi.centi

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

enum class CentiMode(val durationMs: Long?) { IDLE(null), WALK(1200), HAPPY(2400), ANGRY(2400) }

/**
 * Pose de un instante. Unidades del lienzo 520x400; ángulos en grados con la convención del logo
 * (positivo = antihorario).
 */
class CentiPose {
    val dx = FloatArray(CentiRig.SEGMENTS)
    val dy = FloatArray(CentiRig.SEGMENTS)
    val ang = FloatArray(CentiRig.SEGMENTS)
    val leg = FloatArray(CentiRig.SEGMENTS)
    var ant = 0f
    var eyeClosed = false
    var angry = false

    /** Escala de las estrellas, 0..1. */
    var stars = 0f

    /** Todo a 0/false = Centi idéntico al logo. */
    fun reset() {
        dx.fill(0f); dy.fill(0f); ang.fill(0f); leg.fill(0f)
        ant = 0f; eyeClosed = false; angry = false; stars = 0f
    }

    fun copyFrom(o: CentiPose) {
        o.dx.copyInto(dx); o.dy.copyInto(dy); o.ang.copyInto(ang); o.leg.copyInto(leg)
        ant = o.ant; eyeClosed = o.eyeClosed; angry = o.angry; stars = o.stars
    }
}

/** Movimiento de Centi: fórmulas de design/centi-anim/render.py (función `frame`). */
object CentiMotion {
    const val LOOP_MS = 2400L
    const val BLEND_MS = 180L
    const val BLINK_MS = 140L
    val BLINK_AT_MS = longArrayOf(3600, 8800, 13200)
    private const val BLINK_CYCLE_MS = 13200L

    private fun frac(x: Float): Float = x - floor(x)

    /** t = ms / LOOP_MS. IDLE y WALK son periódicos. El parpadeo de IDLE/WALK lo pone el controlador. */
    fun pose(mode: CentiMode, t: Float, out: CentiPose) {
        out.reset()
        val w = (2.0 * PI * t).toFloat()
        for (r in 0 until CentiRig.SEGMENTS) {
            when (mode) {
                CentiMode.IDLE -> {
                    out.dy[r] = 4f * sin(w - 0.55f * r)
                    out.ang[r] = 1.5f * cos(w - 0.55f * r)
                    out.leg[r] = 5f * sin(2f * w + r)
                }
                CentiMode.WALK -> {
                    out.dy[r] = 7f * sin(2f * w - 0.7f * r)
                    out.ang[r] = 3f * cos(2f * w - 0.7f * r)
                    out.leg[r] = 16f * sin(4f * w + r * PI.toFloat())
                }
                CentiMode.HAPPY -> {
                    val h2 = frac(2f * (t - 0.012f * r))
                    if (h2 < 0.7f) {
                        out.dy[r] = -55f * sin(PI.toFloat() * h2 / 0.7f)
                        out.ang[r] = 4f * sin(2f * PI.toFloat() * h2)
                    }
                    out.leg[r] = 18f * sin(6f * w + r)
                }
                CentiMode.ANGRY -> {
                    out.dx[r] = 9f * sin(16f * w) * (if (t < 0.6f) 1f else 0.2f)
                    out.leg[r] = 4f * sin(8f * w + r)
                }
            }
        }
        when (mode) {
            CentiMode.IDLE -> out.ant = 7f * sin(2f * w)
            CentiMode.WALK -> out.ant = 10f * sin(4f * w)
            CentiMode.HAPPY -> {
                out.ant = 14f * sin(4f * w)
                val h = frac(2f * t)
                out.eyeClosed = h > 0.75f
                out.stars = if (h > 0.15f && h < 0.65f) sin(PI.toFloat() * (h - 0.15f) / 0.5f) else 0f
            }
            CentiMode.ANGRY -> {
                out.ant = -10f + 6f * sin(8f * w)
                out.angry = true
            }
        }
    }

    /** Mezcla lineal; los booleanos y `stars` salen de `b` si w >= 0,5. */
    fun blend(a: CentiPose, b: CentiPose, w: Float, out: CentiPose) {
        val k = w.coerceIn(0f, 1f)
        for (i in 0 until CentiRig.SEGMENTS) {
            out.dx[i] = a.dx[i] + (b.dx[i] - a.dx[i]) * k
            out.dy[i] = a.dy[i] + (b.dy[i] - a.dy[i]) * k
            out.ang[i] = a.ang[i] + (b.ang[i] - a.ang[i]) * k
            out.leg[i] = a.leg[i] + (b.leg[i] - a.leg[i]) * k
        }
        out.ant = a.ant + (b.ant - a.ant) * k
        val src = if (k >= 0.5f) b else a
        out.eyeClosed = src.eyeClosed
        out.angry = src.angry
        out.stars = src.stars
    }

    fun blinkClosed(elapsedMs: Long): Boolean {
        val m = Math.floorMod(elapsedMs, BLINK_CYCLE_MS)
        for (s in BLINK_AT_MS) if (m >= s - BLINK_MS && m < s) return true
        return false
    }

    /** Milisegundos hasta el próximo inicio de parpadeo (para el modo sin animaciones). */
    fun msToNextBlink(elapsedMs: Long): Long {
        val m = Math.floorMod(elapsedMs, BLINK_CYCLE_MS)
        for (s in BLINK_AT_MS) if (m < s - BLINK_MS) return s - BLINK_MS - m
        return BLINK_CYCLE_MS - m + BLINK_AT_MS[0] - BLINK_MS
    }

    /** Ángulo propio de un apéndice (antena o pierna). */
    fun appendageAngle(part: RigPart, pose: CentiPose): Float = when (part.kind) {
        PartKind.ANTENNA -> if (part.index == 0) pose.ant else -0.8f * pose.ant
        PartKind.LEG -> pose.leg[part.seg] * (if (part.index % 2 == 0) 1f else -1f)
        PartKind.SEG -> 0f
    }

    private val head: RigPart by lazy { CentiRig.parts.first { it.name == "centi_seg00" } }

    /** Ojo transformado por la cabeza: out[0] = x, out[1] = y. */
    fun eyeCenter(pose: CentiPose, out: FloatArray) {
        val a = (-pose.ang[0] * PI / 180.0).toFloat()
        val px = head.pivotX
        val py = head.pivotY
        val ca = cos(a)
        val sa = sin(a)
        out[0] = px + (CentiRig.EYE_X - px) * ca - (CentiRig.EYE_Y - py) * sa + pose.dx[0]
        out[1] = py + (CentiRig.EYE_X - px) * sa + (CentiRig.EYE_Y - py) * ca + pose.dy[0]
    }
}
