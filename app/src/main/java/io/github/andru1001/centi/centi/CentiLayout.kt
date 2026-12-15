package io.github.andru1001.centi.centi

import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Punto de la columna de Centi. `angle` = tangente (rad) en sentido cabeza a cola; (`nx`, `ny`) = normal
 * unitaria del lado de las patas (hacia abajo en las filas, hacia fuera en los giros).
 */
data class SpinePoint(
    val x: Float,
    val y: Float,
    val angle: Float,
    val nx: Float = 0f,
    val ny: Float = 1f,
)

data class CentiGeometry(
    val s: Float,
    val head: SpinePoint,
    val segments: List<SpinePoint>,
    val rows: Int,
)

/** Geometría pura de la serpentina de Centi (como el logo: cabeza abajo a la izquierda, filas en S). */
object CentiLayout {
    const val MIN_SEGMENTS = 3
    const val MAX_SEGMENTS = 50
    const val MINI_SEGMENTS = 6

    /** 1 segmento = 2 patas, con mínimo y máximo visuales. */
    fun segmentsFor(legs: Int): Int = ((legs + 1) / 2).coerceIn(MIN_SEGMENTS, MAX_SEGMENTS)

    /** Recorrido de la serpentina para un `s` y un número de filas dados. */
    private class Track(
        val s: Float,
        val rows: Int,
        val x0: Float,
        val x1: Float,
        val y0: Float,
    ) {
        val r = 1.15f * s
        val rowPitch = 2f * r
        val lrow = x1 - x0
        val period = lrow + PI.toFloat() * r
        val total = rows * lrow + (rows - 1) * PI.toFloat() * r

        fun pointAt(t: Float): SpinePoint {
            val tt = max(0f, t)
            val k = if (rows == 1) 0 else min((tt / period).toInt(), rows - 1)
            val u = tt - k * period
            val yk = y0 - k * rowPitch
            val even = k % 2 == 0
            if (u <= lrow || k == rows - 1) {
                return if (even) SpinePoint(x0 + u, yk, 0f, 0f, 1f)
                else SpinePoint(x1 - u, yk, PI.toFloat(), 0f, 1f)
            }
            val phi = (u - lrow) / r
            val cy = yk - r
            val sp = sin(phi)
            val cp = cos(phi)
            return if (even) {
                SpinePoint(x1 + r * sp, cy + r * cp, -phi, sp, cp)
            } else {
                SpinePoint(x0 - r * sp, cy + r * cp, atan2(-sp, -cp), -sp, cp)
            }
        }
    }

    /** Coloca los segmentos separados por `s` (en línea recta) y devuelve null si no caben en `track`. */
    private fun place(track: Track, n: Int): List<SpinePoint>? {
        val s = track.s
        val out = ArrayList<SpinePoint>(n)
        var t = 1.9f * s
        var prev = track.pointAt(t)
        out.add(prev)
        for (i in 2..n) {
            // Distancia entre centros = s también en los giros: se busca el arco con esa cuerda.
            var lo = t + 0.9f * s
            var hi = t + 1.2f * s
            repeat(24) {
                val mid = (lo + hi) / 2f
                val p = track.pointAt(mid)
                if (hypot(p.x - prev.x, p.y - prev.y) < s) lo = mid else hi = mid
            }
            t = (lo + hi) / 2f
            prev = track.pointAt(t)
            out.add(prev)
        }
        return if (t + 0.5f * s <= track.total) out else null
    }

    fun layout(segments: Int, width: Float, height: Float): CentiGeometry {
        val n = segments.coerceIn(1, MAX_SEGMENTS)
        var s = min(height / 2.6f, width / 6f)
        while (s > 1f) {
            val r = 1.15f * s
            val x0 = r + s
            val x1 = width - r - s
            if (x1 - x0 > 2f * s) {
                var rows = 1
                while (true) {
                    val needed = (rows - 1) * 2f * r + 2.6f * s
                    if (needed > height) break
                    val margin = (height - needed) / 2f
                    val y0 = height - 1.7f * s - margin
                    var track = Track(s, rows, x0, x1, y0)
                    var segs = place(track, n)
                    if (segs != null && rows == 1) {
                        // Una sola fila: centrar la longitud usada.
                        val used = segs.last().x + 0.5f * s - x0
                        val shift = (track.lrow - used) / 2f
                        track = Track(s, 1, x0 + shift, x1 + shift, y0)
                        segs = place(track, n)
                    }
                    if (segs != null) {
                        return CentiGeometry(s, track.pointAt(0f), segs, rows)
                    }
                    rows++
                    if (rows > 80) break
                }
            }
            s -= 0.25f
        }
        // Tamaño diminuto: degradar sin romper.
        val sMin = max(1f, s)
        val track = Track(sMin, 1, sMin * 2f, max(sMin * 5f, width - sMin * 2f), height / 2f)
        return CentiGeometry(sMin, track.pointAt(0f), place(track, n) ?: emptyList(), 1)
    }
}
