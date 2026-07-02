// THROWAWAY SPIKE — Wave 0c Windows probe, not product code, delete freely.
//
// Headless-ONLY subset of the 0b/0c renderer (NO Compose, NO lwjgl-awt). This repo
// exists purely to answer RISK 2(b): does the SAME offscreen GL renderer create a
// GL context + FBO-render + write a PNG on a Windows CI runner (WGL, or Mesa3D/WARP
// software fallback if the runner has no real GL)?

plugins {
    kotlin("jvm") version "2.1.0"
}

group = "spike.w0c.win"
version = "0.0.1"

kotlin { jvmToolchain(21) }

val lwjglVersion = "3.3.3"
// Windows classifier. On the CI runner this is natives-windows (x64).
val lwjglNatives = when {
    System.getProperty("os.name").startsWith("Windows") -> "natives-windows"
    System.getProperty("os.name").startsWith("Linux") -> "natives-linux"
    System.getProperty("os.arch").contains("aarch64") -> "natives-macos-arm64"
    else -> "natives-macos"
}

dependencies {
    implementation(platform("org.lwjgl:lwjgl-bom:$lwjglVersion"))
    implementation("org.lwjgl:lwjgl")
    implementation("org.lwjgl:lwjgl-glfw")
    implementation("org.lwjgl:lwjgl-opengl")
    implementation("org.lwjgl:lwjgl-stb")
    runtimeOnly("org.lwjgl:lwjgl::$lwjglNatives")
    runtimeOnly("org.lwjgl:lwjgl-glfw::$lwjglNatives")
    runtimeOnly("org.lwjgl:lwjgl-opengl::$lwjglNatives")
    runtimeOnly("org.lwjgl:lwjgl-stb::$lwjglNatives")
    implementation("com.fasterxml.jackson.core:jackson-databind:2.17.2")
}

// Prints the runtime classpath so the workflow can run java directly (controlling cwd
// for the Windows Mesa DLL loader) instead of through the Gradle daemon.
tasks.register("printCp") {
    doLast { println(sourceSets["main"].runtimeClasspath.asPath) }
}

tasks.register<JavaExec>("renderGl") {
    group = "spike"
    mainClass.set("spike.GlRenderKt")
    classpath = sourceSets["main"].runtimeClasspath
    // No -XstartOnFirstThread: Windows HotSpot rejects it (macOS-only GLFW flag).
    if (project.hasProperty("args"))
        args = (project.property("args") as String).split(" ").filter { it.isNotBlank() }
}
