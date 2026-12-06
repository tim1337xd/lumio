#version 330

// The game's vignette, as its own pipeline draws it (its texture times its color, multiplied into the picture by the blending), except where lyrics
// stand: Sampler1 holds the lyrics' coverage of each pixel, as their layers (shadow, glow, letters) cover it. A letter's own pixel can be covered
// less than whole (measured 2026-12-06: the letters kept 20 to 60 % of the vignette), so from FULL_COVERAGE on a pixel counts as lyrics in full, and
// the soft edges of the glow below it fade into the vignette. The main depth holds only the hand at this point of the frame, cleared to 0 elsewhere; the hand lies over the
// lyrics, so where it is the vignette counts in full.

uniform sampler2D Sampler0;
uniform sampler2D Sampler1;
uniform sampler2D Sampler2;
uniform sampler2D Sampler3;

const float FULL_COVERAGE = 0.5;

in vec4 vertexColor;
in vec2 texCoord0;

out vec4 fragColor;

void main() {
    vec4 color = texture(Sampler0, texCoord0) * texelFetch(Sampler3, ivec2(0, 0), 0);
    if (color.a == 0.0) {
        discard;
    }
    // by the pixel on the screen: the same on every backend, whichever way up a target lies
    ivec2 pixel = ivec2(gl_FragCoord.xy);
    float lyrics = texelFetch(Sampler2, pixel, 0).r > 0.0 ? 0.0 : smoothstep(0.0, FULL_COVERAGE, texelFetch(Sampler1, pixel, 0).a);
    fragColor = vec4(color.rgb * (1.0 - lyrics), color.a);
}
