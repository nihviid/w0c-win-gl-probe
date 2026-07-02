// THROWAWAY SPIKE — Wave 0b feasibility probe, not product code, delete freely.
// Column-major 4x4 matrix helpers (OpenGL convention). Minimal, no math lib dep.
package spike

import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

object Mat4 {
    fun identity() = floatArrayOf(1f,0f,0f,0f, 0f,1f,0f,0f, 0f,0f,1f,0f, 0f,0f,0f,1f)

    fun perspective(fovyRad: Float, aspect: Float, near: Float, far: Float): FloatArray {
        val f = 1f / tan(fovyRad / 2f)
        val nf = 1f / (near - far)
        return floatArrayOf(
            f/aspect,0f,0f,0f,
            0f,f,0f,0f,
            0f,0f,(far+near)*nf,-1f,
            0f,0f,2f*far*near*nf,0f
        )
    }

    fun translate(x: Float, y: Float, z: Float): FloatArray {
        val m = identity(); m[12]=x; m[13]=y; m[14]=z; return m
    }
    fun scale(s: Float): FloatArray {
        val m = identity(); m[0]=s; m[5]=s; m[10]=s; return m
    }
    fun rotX(a: Float): FloatArray {
        val c=cos(a); val s=sin(a); val m=identity(); m[5]=c; m[6]=s; m[9]=-s; m[10]=c; return m
    }
    fun rotY(a: Float): FloatArray {
        val c=cos(a); val s=sin(a); val m=identity(); m[0]=c; m[2]=-s; m[8]=s; m[10]=c; return m
    }

    fun mul(a: FloatArray, b: FloatArray): FloatArray {
        val r = FloatArray(16)
        for (col in 0..3) for (row in 0..3) {
            var sum = 0f
            for (k in 0..3) sum += a[k*4+row] * b[col*4+k]
            r[col*4+row] = sum
        }
        return r
    }
    fun mulAll(vararg mats: FloatArray): FloatArray {
        var acc = identity()
        for (m in mats) acc = mul(acc, m)
        return acc
    }
}
