package io.github.andru1001.centi.centi

import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

class CentiBoundsTest {
    private class Box(var minX: Float = Float.MAX_VALUE, var maxX: Float = -Float.MAX_VALUE, var minY: Float = Float.MAX_VALUE, var maxY: Float = -Float.MAX_VALUE) {
        fun add(x: Float, y: Float) {
            if (x < minX) minX = x
            if (x > maxX) maxX = x
            if (y < minY) minY = y
            if (y > maxY) maxY = y
        }
    }

    private fun rotate(x: Float, y: Float, cx: Float, cy: Float, degrees: Float): Pair<Float, Float> {
        val t = degrees * PI / 180.0
        val c = cos(t).toFloat()
        val s = sin(t).toFloat()
        return (cx + (x - cx) * c - (y - cy) * s) to (cy + (x - cx) * s + (y - cy) * c)
    }

    private val segParts: List<RigPart> =
        (0 until CentiRig.SEGMENTS).map { s -> CentiRig.parts.first { it.kind == PartKind.SEG && it.seg == s } }

    private fun headTransform(pose: CentiPose, x: Float, y: Float): Pair<Float, Float> {
        val head = segParts[0]
        val r = rotate(x, y, head.pivotX, head.pivotY, -pose.ang[0])
        return (r.first + pose.dx[0]) to (r.second + pose.dy[0])
    }

    private fun extent(pose: CentiPose): Box {
        val box = Box()
        for (p in CentiRig.parts) {
            val sg = segParts[p.seg]
            val corners = listOf(
                p.left.toFloat() to p.top.toFloat(),
                (p.left + p.width).toFloat() to p.top.toFloat(),
                p.left.toFloat() to (p.top + p.height).toFloat(),
                (p.left + p.width).toFloat() to (p.top + p.height).toFloat(),
            )
            for ((x0, y0) in corners) {
                var x = x0
                var y = y0
                if (p.kind != PartKind.SEG) {
                    val r = rotate(x, y, p.attachX, p.attachY, -CentiMotion.appendageAngle(p, pose))
                    x = r.first
                    y = r.second
                }
                val r2 = rotate(x, y, sg.pivotX, sg.pivotY, -pose.ang[p.seg])
                box.add(r2.first + pose.dx[p.seg], r2.second + pose.dy[p.seg])
            }
        }
        if (pose.angry) {
            val mx = CentiRig.EYE_X + CentiMotion.MARK_DX
            val my = CentiRig.EYE_Y + CentiMotion.MARK_DY
            val reach = CentiMotion.MARK_ARC + CentiMotion.MARK_STROKE / 2f
            for (k in 0..3) {
                val a = (45 + 90 * k) * PI / 180.0
                val cx = mx + CentiMotion.MARK_RING * cos(a).toFloat()
                val cy = my + CentiMotion.MARK_RING * sin(a).toFloat()
                val c = headTransform(pose, cx, cy)
                box.add(c.first - reach, c.second - reach)
                box.add(c.first + reach, c.second + reach)
            }
        }
        if (pose.stars > 0f) {
            val eye = FloatArray(2)
            CentiMotion.eyeCenter(pose, eye)
            val r1 = CentiMotion.STAR1_R * pose.stars
            val r2 = CentiMotion.STAR2_R * pose.stars
            box.add(eye[0] + CentiMotion.STAR1_DX - r1, eye[1] + CentiMotion.STAR1_DY - r1)
            box.add(eye[0] + CentiMotion.STAR1_DX + r1, eye[1] + CentiMotion.STAR1_DY + r1)
            box.add(eye[0] + CentiMotion.STAR2_DX - r2, eye[1] + CentiMotion.STAR2_DY - r2)
            box.add(eye[0] + CentiMotion.STAR2_DX + r2, eye[1] + CentiMotion.STAR2_DY + r2)
        }
        return box
    }

    private fun pose(m: CentiMode, t: Float) = CentiPose().also { CentiMotion.pose(m, t, it) }

    private fun overall(mode: CentiMode): Box {
        val all = Box()
        for (i in 0..1000) {
            val b = extent(pose(mode, i / 1000f))
            all.add(b.minX, b.minY)
            all.add(b.maxX, b.maxY)
        }
        return all
    }

    @Test fun allModesFitPaddedCanvas() {
        for (mode in CentiMode.entries) {
            val b = overall(mode)
            assertTrue("$mode minX ${b.minX}", b.minX >= -CentiMotion.PAD_LEFT + 4f)
            assertTrue("$mode maxX ${b.maxX}", b.maxX <= CentiRig.WIDTH + CentiMotion.PAD_RIGHT - 4f)
            assertTrue("$mode minY ${b.minY}", b.minY >= -CentiMotion.PAD_TOP + 4f)
            assertTrue("$mode maxY ${b.maxY}", b.maxY <= CentiRig.HEIGHT + CentiMotion.PAD_BOTTOM - 4f)
        }
    }

    @Test fun withoutPadsItWouldClip() {
        assertTrue(overall(CentiMode.ANGRY).minX < 0f)
        assertTrue(overall(CentiMode.HAPPY).minY < 0f)
    }

    @Test fun restPoseInsideOriginalCanvas() {
        val b = extent(CentiPose())
        assertTrue(b.minX >= 0f && b.minY >= 0f)
        assertTrue(b.maxX <= CentiRig.WIDTH && b.maxY <= CentiRig.HEIGHT)
    }
}
