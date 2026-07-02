// THROWAWAY SPIKE — Wave 0b feasibility probe, not product code, delete freely.
//
// Procedural geometry for the CLOSED enum (torus / box), producing interleaved
// position+normal vertex data + index buffer. Mirrors Wave 0's SCNTorus/SCNBox.

package spike

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

class Mesh(val vertices: FloatArray, val indices: IntArray)

object Geometry {
    // Torus centered at origin in XY-ish plane. ringRadius=paramA, pipeRadius=paramB.
    fun torus(ringRadius: Float, pipeRadius: Float, ringSegs: Int, pipeSegs: Int): Mesh {
        val verts = ArrayList<Float>()
        val idx = ArrayList<Int>()
        for (i in 0..ringSegs) {
            val u = i.toFloat() / ringSegs * 2f * PI.toFloat()
            val cu = cos(u); val su = sin(u)
            for (j in 0..pipeSegs) {
                val v = j.toFloat() / pipeSegs * 2f * PI.toFloat()
                val cv = cos(v); val sv = sin(v)
                val x = (ringRadius + pipeRadius * cv) * cu
                val y = (ringRadius + pipeRadius * cv) * su
                val z = pipeRadius * sv
                // normal
                val nx = cv * cu; val ny = cv * su; val nz = sv
                verts.add(x); verts.add(y); verts.add(z)
                verts.add(nx); verts.add(ny); verts.add(nz)
            }
        }
        val stride = pipeSegs + 1
        for (i in 0 until ringSegs) {
            for (j in 0 until pipeSegs) {
                val a = i * stride + j
                val b = (i + 1) * stride + j
                idx.add(a); idx.add(b); idx.add(a + 1)
                idx.add(b); idx.add(b + 1); idx.add(a + 1)
            }
        }
        return Mesh(verts.toFloatArray(), idx.toIntArray())
    }

    // Axis-aligned box, width=paramA, height=paramB, length=paramA (matches Wave 0).
    fun box(w: Float, h: Float, l: Float): Mesh {
        val hw = w / 2; val hh = h / 2; val hl = l / 2
        // 6 faces, 4 verts each, per-face normal
        data class F(val n: FloatArray, val c: Array<FloatArray>)
        val faces = listOf(
            F(floatArrayOf(0f, 0f, 1f), arrayOf(floatArrayOf(-hw,-hh,hl),floatArrayOf(hw,-hh,hl),floatArrayOf(hw,hh,hl),floatArrayOf(-hw,hh,hl))),
            F(floatArrayOf(0f, 0f, -1f), arrayOf(floatArrayOf(hw,-hh,-hl),floatArrayOf(-hw,-hh,-hl),floatArrayOf(-hw,hh,-hl),floatArrayOf(hw,hh,-hl))),
            F(floatArrayOf(1f, 0f, 0f), arrayOf(floatArrayOf(hw,-hh,hl),floatArrayOf(hw,-hh,-hl),floatArrayOf(hw,hh,-hl),floatArrayOf(hw,hh,hl))),
            F(floatArrayOf(-1f, 0f, 0f), arrayOf(floatArrayOf(-hw,-hh,-hl),floatArrayOf(-hw,-hh,hl),floatArrayOf(-hw,hh,hl),floatArrayOf(-hw,hh,-hl))),
            F(floatArrayOf(0f, 1f, 0f), arrayOf(floatArrayOf(-hw,hh,hl),floatArrayOf(hw,hh,hl),floatArrayOf(hw,hh,-hl),floatArrayOf(-hw,hh,-hl))),
            F(floatArrayOf(0f, -1f, 0f), arrayOf(floatArrayOf(-hw,-hh,-hl),floatArrayOf(hw,-hh,-hl),floatArrayOf(hw,-hh,hl),floatArrayOf(-hw,-hh,hl))),
        )
        val verts = ArrayList<Float>()
        val idx = ArrayList<Int>()
        var base = 0
        for (f in faces) {
            for (c in f.c) {
                verts.add(c[0]); verts.add(c[1]); verts.add(c[2])
                verts.add(f.n[0]); verts.add(f.n[1]); verts.add(f.n[2])
            }
            idx.add(base); idx.add(base + 1); idx.add(base + 2)
            idx.add(base); idx.add(base + 2); idx.add(base + 3)
            base += 4
        }
        return Mesh(verts.toFloatArray(), idx.toIntArray())
    }
}
