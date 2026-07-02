// THROWAWAY SPIKE — Wave 0b feasibility probe, not product code, delete freely.
//
// The load-bearing proof for the 3D half of the one-core question:
//   1. Load signed envelope + VERIFY (fail closed, key pinned)  [shared core]
//   2. Build native OpenGL 3.3 geometry from the CLOSED schema (torus/box)
//   3. Drive ONE microanimation from descriptor params (spin / springPulse)
//   4. Render N frames OFFSCREEN via an MSAA FBO -> PNG (headless, CI-able)
//   5. Print per-frame + total timing (framerate evidence)
//
// Mirrors Wave 0's Renderer.swift but on LWJGL/GLFW/OpenGL — the SAME code path
// runs unchanged on Windows/Linux (only the natives jar classifier differs).
//
// Usage: GlRender <signed.json> <outPrefix>
//        GlRender --verify-only <signed.json>

package spike

import org.lwjgl.glfw.GLFW.*
import org.lwjgl.opengl.GL
import org.lwjgl.opengl.GL30.*
import org.lwjgl.stb.STBImageWrite
import org.lwjgl.system.MemoryUtil.NULL
import java.io.File
import java.nio.ByteBuffer
import java.nio.FloatBuffer
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

private const val VERT = """
#version 330 core
layout(location=0) in vec3 aPos;
layout(location=1) in vec3 aNormal;
uniform mat4 uModel;
uniform mat4 uMVP;
out vec3 vNormal;
out vec3 vWorld;
void main() {
    vec4 world = uModel * vec4(aPos, 1.0);
    vWorld = world.xyz;
    vNormal = mat3(uModel) * aNormal;
    gl_Position = uMVP * vec4(aPos, 1.0);
}
"""

private const val FRAG = """
#version 330 core
in vec3 vNormal;
in vec3 vWorld;
out vec4 FragColor;
uniform vec3 uPrimary;   // brand diffuse
uniform vec3 uAccent;    // emissive + fill light tint
uniform float uEmission; // animated emissive intensity
void main() {
    vec3 N = normalize(vNormal);
    // key light (white) + fill light (accent-tinted), two omni lights.
    vec3 keyDir  = normalize(vec3(4.0, 6.0, 8.0) - vWorld);
    vec3 fillDir = normalize(vec3(-6.0, -2.0, 4.0) - vWorld);
    float key  = max(dot(N, keyDir), 0.0) * 1.1;
    float fill = max(dot(N, fillDir), 0.0) * 0.5;
    vec3 diffuse = uPrimary * key + uAccent * fill * 0.6;
    vec3 ambient = uPrimary * 0.12;
    vec3 emissive = uAccent * uEmission;
    vec3 col = ambient + diffuse + emissive;
    FragColor = vec4(pow(col, vec3(1.0/2.2)), 1.0); // gamma
}
"""

private fun compile(type: Int, src: String): Int {
    val s = glCreateShader(type)
    glShaderSource(s, src)
    glCompileShader(s)
    if (glGetShaderi(s, GL_COMPILE_STATUS) == GL_FALSE)
        error("shader compile failed: ${glGetShaderInfoLog(s)}")
    return s
}

fun main(args: Array<String>) {
    val a = args.toMutableList()
    var verifyOnly = false
    a.remove("--verify-only").also { if (it) verifyOnly = true }
    if (a.isEmpty()) refuse("usage: GlRender [--verify-only] <signed.json> [outPrefix]")
    val signedPath = a[0]
    val outPrefix = if (a.size >= 2) a[1] else "out/frame"

    // ---- shared core: verify-before-render, fail closed ----
    val d = loadVerifiedDescriptor(signedPath)
    if (verifyOnly) {
        println("VERIFY-ONLY: descriptor for '${d.appId}' is authentic and schema-valid.")
        return
    }

    val (pr, pg, pb) = hexColor(d.theme("primary", "#00E5C7"))
    val (br, bg, bb) = hexColor(d.theme("background", "#0A1826"))
    val (ar, ag, ab) = hexColor(d.theme("accent", "#FF6B9D"))

    val width = d.renderInt("width", 800)
    val height = d.renderInt("height", 600)
    val frames = d.renderInt("frames", 90)
    val fps = d.renderDbl("fps", 30.0)

    val kind = d.geomKind()
    val paramA = d.geom("paramA", 1.2).toFloat()
    val paramB = d.geom("paramB", 0.42).toFloat()
    val subs = d.geom("subdivisions", 48.0).toInt()

    val mesh = when (kind) {
        "torus" -> Geometry.torus(paramA, paramB, subs, max(12, subs / 2))
        "box" -> Geometry.box(paramA, paramB, paramA)
        else -> refuse("geometry.kind '$kind' not in closed enum")
    }

    val animKind = d.animKind()
    val periodSec = d.anim("periodSec", 2.0)
    val amplitude = d.anim("amplitude", 0.35)
    val damping = d.anim("springDamping", 0.35)
    if (animKind != "spin" && animKind != "springPulse")
        refuse("animation.kind '$animKind' not in closed enum")

    // ---- GLFW hidden-window offscreen context (macOS/Win/Linux, same code) ----
    if (!glfwInit()) refuse("GLFW init failed")
    glfwWindowHint(GLFW_VISIBLE, GLFW_FALSE)
    glfwWindowHint(GLFW_CONTEXT_VERSION_MAJOR, 3)
    glfwWindowHint(GLFW_CONTEXT_VERSION_MINOR, 3)
    glfwWindowHint(GLFW_OPENGL_PROFILE, GLFW_OPENGL_CORE_PROFILE)
    glfwWindowHint(GLFW_OPENGL_FORWARD_COMPAT, GLFW_TRUE) // required on macOS
    val win = glfwCreateWindow(width, height, "w0b", NULL, NULL)
    if (win == NULL) { glfwTerminate(); refuse("GLFW window creation failed (no GL context)") }
    glfwMakeContextCurrent(win)
    GL.createCapabilities()
    System.err.println("GL: ${glGetString(GL_VERSION)} / renderer ${glGetString(GL_RENDERER)}")

    // ---- MSAA offscreen FBO (4x, matching Wave 0) + resolve FBO ----
    val samples = 4
    val msFbo = glGenFramebuffers(); glBindFramebuffer(GL_FRAMEBUFFER, msFbo)
    val msColor = glGenRenderbuffers(); glBindRenderbuffer(GL_RENDERBUFFER, msColor)
    glRenderbufferStorageMultisample(GL_RENDERBUFFER, samples, GL_RGBA8, width, height)
    glFramebufferRenderbuffer(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_RENDERBUFFER, msColor)
    val msDepth = glGenRenderbuffers(); glBindRenderbuffer(GL_RENDERBUFFER, msDepth)
    glRenderbufferStorageMultisample(GL_RENDERBUFFER, samples, GL_DEPTH_COMPONENT24, width, height)
    glFramebufferRenderbuffer(GL_FRAMEBUFFER, GL_DEPTH_ATTACHMENT, GL_RENDERBUFFER, msDepth)
    if (glCheckFramebufferStatus(GL_FRAMEBUFFER) != GL_FRAMEBUFFER_COMPLETE) refuse("MSAA FBO incomplete")

    val resolveFbo = glGenFramebuffers(); glBindFramebuffer(GL_FRAMEBUFFER, resolveFbo)
    val resolveColor = glGenRenderbuffers(); glBindRenderbuffer(GL_RENDERBUFFER, resolveColor)
    glRenderbufferStorage(GL_RENDERBUFFER, GL_RGBA8, width, height)
    glFramebufferRenderbuffer(GL_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_RENDERBUFFER, resolveColor)
    if (glCheckFramebufferStatus(GL_FRAMEBUFFER) != GL_FRAMEBUFFER_COMPLETE) refuse("resolve FBO incomplete")

    // ---- shader + VAO/VBO ----
    val prog = glCreateProgram()
    val vs = compile(GL_VERTEX_SHADER, VERT.trim())
    val fs = compile(GL_FRAGMENT_SHADER, FRAG.trim())
    glAttachShader(prog, vs); glAttachShader(prog, fs); glLinkProgram(prog)
    if (glGetProgrami(prog, GL_LINK_STATUS) == GL_FALSE) error("link: ${glGetProgramInfoLog(prog)}")

    val vao = glGenVertexArrays(); glBindVertexArray(vao)
    val vbo = glGenBuffers(); glBindBuffer(GL_ARRAY_BUFFER, vbo)
    glBufferData(GL_ARRAY_BUFFER, mesh.vertices, GL_STATIC_DRAW)
    val ebo = glGenBuffers(); glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, ebo)
    glBufferData(GL_ELEMENT_ARRAY_BUFFER, mesh.indices, GL_STATIC_DRAW)
    val stride = 6 * 4
    glVertexAttribPointer(0, 3, GL_FLOAT, false, stride, 0L); glEnableVertexAttribArray(0)
    glVertexAttribPointer(1, 3, GL_FLOAT, false, stride, (3 * 4).toLong()); glEnableVertexAttribArray(1)

    glEnable(GL_DEPTH_TEST)
    glEnable(GL_MULTISAMPLE)

    val uModel = glGetUniformLocation(prog, "uModel")
    val uMVP = glGetUniformLocation(prog, "uMVP")
    val uPrimary = glGetUniformLocation(prog, "uPrimary")
    val uAccent = glGetUniformLocation(prog, "uAccent")
    val uEmission = glGetUniformLocation(prog, "uEmission")

    val proj = Mat4.perspective(Math.toRadians(45.0).toFloat(), width.toFloat() / height, 0.1f, 100f)
    val view = Mat4.translate(0f, 0f, -7f) // camera at z=+7 looking -z

    fun springEnvelope(phase: Double): Double {
        val omega = 2 * PI * 1.5
        val zeta = max(0.0, min(0.99, damping))
        val e = exp(-zeta * omega * phase)
        return e * cos(omega * sqrt(1 - zeta * zeta) * phase)
    }

    System.err.println("RENDER: app=${d.appId} kind=$kind anim=$animKind ${width}x$height frames=$frames")
    val frameMillis = DoubleArray(frames)
    val pixels: ByteBuffer = org.lwjgl.system.MemoryUtil.memAlloc(width * height * 4)

    val totalStart = System.nanoTime()
    for (f in 0 until frames) {
        val t = f / fps
        val phase = (t % periodSec) / periodSec

        var model: FloatArray
        var emission: Float
        when (animKind) {
            "spin" -> {
                val angle = (phase * 2 * PI * amplitude * 2).toFloat()
                model = Mat4.mulAll(Mat4.rotX(0.35f), Mat4.rotY(angle + t.toFloat()))
                emission = (0.15 + 0.15 * abs(sin(t * 2))).toFloat()
            }
            else -> { // springPulse
                val env = springEnvelope(phase)
                val s = (1.0 + amplitude * env).toFloat()
                model = Mat4.mulAll(Mat4.rotX(0.35f), Mat4.rotY((t * 0.6).toFloat()), Mat4.scale(s))
                emission = max(0.0, 0.6 * env).toFloat() + 0.1f
            }
        }
        val mvp = Mat4.mulAll(proj, view, model)

        val fStart = System.nanoTime()
        glBindFramebuffer(GL_FRAMEBUFFER, msFbo)
        glViewport(0, 0, width, height)
        glClearColor(br, bg, bb, 1f)
        glClear(GL_COLOR_BUFFER_BIT or GL_DEPTH_BUFFER_BIT)
        glUseProgram(prog)
        glUniformMatrix4fv(uModel, false, model)
        glUniformMatrix4fv(uMVP, false, mvp)
        glUniform3f(uPrimary, pr, pg, pb)
        glUniform3f(uAccent, ar, ag, ab)
        glUniform1f(uEmission, emission)
        glBindVertexArray(vao)
        glDrawElements(GL_TRIANGLES, mesh.indices.size, GL_UNSIGNED_INT, 0L)

        // resolve MSAA -> single-sample, then read pixels
        glBindFramebuffer(GL_READ_FRAMEBUFFER, msFbo)
        glBindFramebuffer(GL_DRAW_FRAMEBUFFER, resolveFbo)
        glBlitFramebuffer(0, 0, width, height, 0, 0, width, height, GL_COLOR_BUFFER_BIT, GL_NEAREST)
        glFinish()
        val fEnd = System.nanoTime()
        frameMillis[f] = (fEnd - fStart) / 1_000_000.0

        if (f == 0 || f == frames / 2 || f == frames - 1) {
            glBindFramebuffer(GL_READ_FRAMEBUFFER, resolveFbo)
            glReadBuffer(GL_COLOR_ATTACHMENT0)
            pixels.clear()
            glReadPixels(0, 0, width, height, GL_RGBA, GL_UNSIGNED_BYTE, pixels)
            STBImageWrite.stbi_flip_vertically_on_write(true)
            val path = "%s_%03d.png".format(outPrefix, f)
            STBImageWrite.stbi_write_png(path, width, height, 4, pixels, width * 4)
        }
    }
    val totalEnd = System.nanoTime()
    val totalMs = (totalEnd - totalStart) / 1_000_000.0

    val avg = frameMillis.average()
    val sorted = frameMillis.sorted()
    val p95 = sorted[min(sorted.size - 1, (sorted.size * 0.95).toInt())]
    val maxMs = sorted.last()
    val effFps = 1000.0 / avg

    println("TIMING app=%s frames=%d total=%.1fms avgFrame=%.2fms p95=%.2fms max=%.2fms effFPS=%.1f"
        .format(d.appId, frames, totalMs, avg, p95, maxMs, effFps))

    org.lwjgl.system.MemoryUtil.memFree(pixels)
    glfwDestroyWindow(win)
    glfwTerminate()
}
