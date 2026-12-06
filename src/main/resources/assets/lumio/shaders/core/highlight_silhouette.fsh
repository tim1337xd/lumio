#version 330

#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:projection.glsl>

// The game's outline draw of a glowing entity (its rendertype_outline), with one test more for Lumio's own outline (see HighlightOutlines): a pixel
// of an entity drawn in the code of a slot (its mark in green and blue) is left out where the world is nearer than the entity itself, so its
// silhouette holds only the pixels where the entity is seen; it is the same draw, with the same place and pose, as the entity's own in this frame.
// Every other silhouette (the game's own glow) is drawn as the game draws it.

uniform sampler2D Sampler0;
uniform sampler2D Sampler1;

in vec4 vertexColor;
in vec2 texCoord0;

out vec4 fragColor;

const int MARK_GREEN = 0x13;
const int MARK_BLUE = 0x7B;
// how much nearer than the entity's own pixel the world may be and still not hide it: the entity's own depth there (drawn by its own shader), a
// little more far away
const float SLACK_BLOCKS = 0.05;
const float SLACK_SHARE = 0.002;

// how far a depth is along the view (reversed: the sky is 0)
float alongView(float depth) {
    return abs(ProjMat[3][2] / max(depth + ProjMat[2][2], 1e-6));
}

void main() {
    vec4 color = texture(Sampler0, texCoord0);
    if (color.a == 0.0) {
        discard;
    }
    ivec3 code = ivec3(vertexColor.rgb * 255.0 + 0.5);
    if (code.g == MARK_GREEN && code.b == MARK_BLUE && code.r > 0) {
        float own = alongView(gl_FragCoord.z);
        float world = alongView(texelFetch(Sampler1, ivec2(gl_FragCoord.xy), 0).r);
        if (world < own - SLACK_BLOCKS - own * SLACK_SHARE) {
            discard;
        }
    }
    fragColor = vec4(ColorModulator.rgb * vertexColor.rgb, ColorModulator.a);
}
