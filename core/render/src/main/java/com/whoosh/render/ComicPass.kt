package com.whoosh.render

import android.opengl.GLES30.*

/** Draws the background: the camera as a comic, or a printed backdrop when there is no camera. */
class ComicPass(private val textures: PictureTextures) {
    private val camera = Uniforms(program(FULLSCREEN, HEADER + CAMERA))
    private val backdrop = Uniforms(program(FULLSCREEN, BACKDROP))

    private class Uniforms(val program: Int) {
        val map = glGetUniformLocation(program, "uMap")
        val size = glGetUniformLocation(program, "uSize")
        val colour = glGetUniformLocation(program, "uColour")
        val paint = glGetUniformLocation(program, "uPaint")
        val camera = glGetUniformLocation(program, "uCam")
    }

    /**
     * [colour] 0 is the ink-and-paper world, 1 is full colour; between, colour spreads in blots.
     * Where [paint] landed there is colour in any case.
     */
    fun draw(
        picture: Picture?,
        map: PictureMap,
        width: Int,
        height: Int,
        colour: Float,
        paint: PaintMask,
    ) {
        val u = if (picture == null) backdrop else camera
        glDisable(GL_BLEND)
        glUseProgram(u.program)
        glUniform2f(u.size, width.toFloat(), height.toFloat())
        glUniform1f(u.colour, colour)
        glUniform1i(u.paint, 1)
        glActiveTexture(GL_TEXTURE1)
        glBindTexture(GL_TEXTURE_2D, paint.texture)
        if (picture != null) {
            glUniformMatrix3fv(u.map, 1, false, map.columns(), 0)
            glUniform1i(u.camera, 0)
            glActiveTexture(GL_TEXTURE0)
            textures.bind(picture)
        }
        glDrawArrays(GL_TRIANGLES, 0, 3)
        glActiveTexture(GL_TEXTURE0)
    }

    private companion object {
        const val HALFTONE = """
uniform sampler2D uPaint;
// How far the colour has come back here. The edge of a blot is sharp, like wet paint.
float reveal(vec2 uv, float colour) {
  vec2 p = uv * vec2(5.3, 3.0);
  float blots = 0.5 + 0.22 * sin(p.x * 1.7 + 1.3 * sin(p.y * 1.9)) + 0.18 * sin(p.y * 2.3 - p.x * 0.8 + 2.0)
    + 0.10 * sin(p.x * 4.1 - p.y * 3.3);
  float spread = smoothstep(blots - 0.03, blots + 0.03, colour * 1.16 - 0.08);
  return max(spread, texture(uPaint, vec2(uv.x, 1.0 - uv.y)).r);
}
// A printed dot: 1 inside, 0 outside. amount 0..1 sets its size, the grid is turned 45 degrees.
float dots(vec2 px, float cell, float amount) {
  vec2 r = mat2(0.7071, 0.7071, -0.7071, 0.7071) * px / cell;
  float d = length(fract(r) - 0.5);
  float radius = 0.72 * sqrt(clamp(amount, 0.0, 1.0));
  return amount <= 0.02 ? 0.0 : 1.0 - smoothstep(radius - 0.09, radius + 0.09, d);
}
"""
        const val HEADER = """#version 300 es
#extension GL_OES_EGL_image_external_essl3 : require
precision highp float;
uniform samplerExternalOES uCam;
uniform mat3 uMap;
uniform vec2 uSize;
uniform float uColour;
in vec2 vUv;
out vec4 outColor;
const vec3 INK = vec3(0.090, 0.075, 0.122);
const vec3 PAPER = vec3(1.0, 0.965, 0.890);
$HALFTONE"""
        const val CAMERA = """
vec3 cam(vec2 p) { return texture(uCam, (uMap * vec3(p, 1.0)).xy).rgb; }
float luma(vec3 c) { return dot(c, vec3(0.299, 0.587, 0.114)); }
void main() {
  // Sizes follow the picture's height so that phone and TV look the same.
  float unit = uSize.y / 1080.0;
  vec2 px = vUv * uSize;
  vec2 e = 2.2 * unit / uSize;
  vec3 c = cam(vUv);
  float tl = luma(cam(vUv + e * vec2(-1.0, -1.0))), t = luma(cam(vUv + e * vec2(0.0, -1.0)));
  float tr = luma(cam(vUv + e * vec2(1.0, -1.0))), l = luma(cam(vUv + e * vec2(-1.0, 0.0)));
  float r = luma(cam(vUv + e * vec2(1.0, 0.0))), bl = luma(cam(vUv + e * vec2(-1.0, 1.0)));
  float b = luma(cam(vUv + e * vec2(0.0, 1.0))), br = luma(cam(vUv + e * vec2(1.0, 1.0)));
  float gx = tr + 2.0 * r + br - tl - 2.0 * l - bl;
  float gy = bl + 2.0 * b + br - tl - 2.0 * t - tr;
  float line = smoothstep(0.30, 0.65, length(vec2(gx, gy)));
  float y = (luma(c) * 4.0 + t + l + r + b) / 8.0;

  // Ink world: white paper, dots for the mid tones, solid ink for the darkest.
  float shade = clamp((0.62 - y) / 0.50, 0.0, 1.0);
  vec3 print = mix(PAPER, INK, dots(px, 11.0 * unit, shade * 0.85));
  print = mix(print, INK, smoothstep(0.16, 0.10, y));

  // Colour world: flatter and livelier than the camera.
  vec3 flatColour = c * (floor(y * 5.0 + 0.5) / 5.0 + 0.06) / max(y, 0.06);
  vec3 lively = clamp(mix(vec3(luma(flatColour)), flatColour, 1.35) * 1.06, 0.0, 1.0);
  vec3 colour = mix(c, lively, 0.65);

  float back = reveal(vUv, uColour);
  vec3 result = mix(print, colour, back);
  result = mix(result, INK, line * mix(0.9, 0.7, back));
  float far = length((vUv - 0.5) * vec2(1.0, 0.9));
  result = mix(result, INK, 0.75 * dots(px, 16.0 * unit, (far - 0.46) * 2.2));
  outColor = vec4(result, 1.0);
}"""
        const val BACKDROP = """#version 300 es
precision highp float;
uniform vec2 uSize;
uniform float uColour;
in vec2 vUv;
out vec4 outColor;
$HALFTONE
void main() {
  float unit = uSize.y / 1080.0;
  vec3 paper = vec3(1.0, 0.965, 0.890);
  vec3 tint = mix(vec3(0.80), vec3(0.45, 0.72, 0.95), reveal(vUv, uColour));
  float far = length((vUv - vec2(0.5, 0.55)) * vec2(1.0, 0.9));
  outColor = vec4(mix(paper, tint, dots(vUv * uSize, 26.0 * unit, far * 1.5 - 0.15)), 1.0);
}"""
    }
}
