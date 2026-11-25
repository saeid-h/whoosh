# 0003. Native Kotlin with a small own OpenGL ES renderer

- Status: accepted
- Date: 2026-11-25

## Context

The games draw over a live camera picture and must react to fast arm swings. Options were native
Kotlin, web games in a WebView, Godot and Unity. For drawing in Kotlin, Google's Filament was
considered first. The chosen look is a comic: ink lines, halftone dots, flat toon shading and a paint
layer that brings colour back.

## Decision

Native Kotlin with CameraX and MediaPipe, and our own OpenGL ES 3 renderer that implements exactly
the passes this look needs. Filament is strong at realistic lighting, needs an extra material
compiler on every machine that builds, and would need workarounds for the comic passes.

## Consequences

- Lowest delay, one toolchain, nothing extra to install, and full control of the picture sent to the
  TV.
- We maintain the renderer ourselves and keep it to what the games draw.
- If a later game needs realistic lighting or complex animated characters, revisit this record.
