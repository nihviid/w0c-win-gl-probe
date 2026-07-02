THROWAWAY SPIKE — Wave 0c Windows GL probe. Delete freely.

GitHub Actions windows-latest compiles + runs the same offscreen LWJGL/OpenGL
renderer used on macOS/Linux, to measure whether a usable GL context + FBO render
+ PNG output happens on Windows (native WGL, else Mesa3D software fallback).
