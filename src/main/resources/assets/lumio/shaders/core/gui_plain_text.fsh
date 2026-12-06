#version 330

uniform sampler2D Sampler0;

in vec4 vertexColor;
in vec2 texCoord;
flat in vec4 cell;
flat in float layer;
flat in float bright;

out vec4 fragColor;

// How Plain HUD text is drawn over the game (PlainText, PlainColors; 2026-11-29: the outline alone carries it, no band behind): every glyph gets a
// dark outline the same width all around, and beyond it a soft dark halo, both from the glyph's distance field, so they stay sharp at every size.
// Over a dark scene and a normal day sky the outline is thin and crisp with a faint halo; only over a very bright scene (snow, clouds, the sun, as
// PlainVeil measures it) it gets its strong version, and even then its hard edge stays narrow enough that the gap between two letters shows: the
// extra contrast comes from a wider, darker halo. The outline lies only outside the letter: a dimmed letter shows the game
// through it, not its own outline. The outlines of a text are drawn first and its fills after, so the outline of one letter never cuts into the next.
const vec3 OUTLINE = vec3(0.02, 0.024, 0.04);
// the outline's width and opacity, over a dark scene and over a bright one; widths in screen pixels
const float OUTLINE_PIXELS = 1.0;
const float OUTLINE_PIXELS_BRIGHT = 1.3;
const float OUTLINE_ALPHA = 0.9;
const float OUTLINE_ALPHA_BRIGHT = 1.0;
// the soft halo around the outline: how far it reaches past it and how strong it is
const float HALO_PIXELS = 1.2;
const float HALO_PIXELS_BRIGHT = 3.0;
const float HALO_ALPHA = 0.18;
const float HALO_ALPHA_BRIGHT = 0.38;
// the hard edge never more than this share of the letters' size: small letters stand closer, and a wider edge closed the gap between two of them
// ("33.33 %" on snow); the em in screen pixels is 1.5 field units, as PlainText builds the atlas (EM 36, RANGE 12)
const float MOST_EDGE_PER_EM = 0.055;
// the halo reaches at most this share of the letters' size past the letter: on small letters it stays light in the gap between two of them
const float MOST_HALO_PER_EM = 0.16;
const float EM_FIELD = 1.5;
// a dimmed text is less dimmed over a bright scene, where faint letters wash out
const float LEAST_DIM_BRIGHT = 0.5;
// how much of the field's reach the outline and halo may use: further out the field ends at the glyph's quad
const float MOST_REACH = 0.45;
// how far the channels' median may stray from the true distance, in the field's units (about one atlas pixel)
const float NEAR_EDGE = 0.05;

float median(float r, float g, float b) {
    return max(min(r, g), min(max(r, g), b));
}

// the text's opacity, raised over a bright scene: 0 stays 0, so fades still end unseen
float opacity() {
    float a = vertexColor.a;
    return mix(a, sqrt(a), bright * LEAST_DIM_BRIGHT * 2.0 * (1.0 - a));
}

void main() {
    if (layer > 0.5) {
        vec4 field = texture(Sampler0, texCoord);
        // the channels' median keeps the corners sharp near the edge; away from it the true distance rules: where the channels clash far from a
        // letter, the median alone drew a stray mark without an outline (the dash after a large "k")
        float trueDistance = field.a - 0.5;
        float distance = clamp(median(field.r, field.g, field.b) - 0.5, trueDistance - NEAR_EDGE, trueDistance + NEAR_EDGE);
        float pixel = max(fwidth(distance), 1e-4);
        // small text a little heavier, as the lyrics' letters
        float heavier = clamp((pixel * 12.0 - 1.5) * 0.35, 0.0, 1.0) / 12.0;
        float fill = smoothstep(-pixel, pixel, distance + heavier);
        if (fill < 0.01) {
            discard;
        }
        fragColor = vec4(vertexColor.rgb, opacity() * fill);
        return;
    }
    // the true distance (alpha) for the outline and the halo: it is clean also further from the edge, where the three channels are not
    float edge = texture(Sampler0, texCoord).a - 0.5;
    float pixel = max(fwidth(edge), 1e-4);
    float em = EM_FIELD / pixel;
    float width = min(min(mix(OUTLINE_PIXELS, OUTLINE_PIXELS_BRIGHT, bright), em * MOST_EDGE_PER_EM) * pixel, MOST_REACH * 0.6);
    float reach = min(width + min(mix(HALO_PIXELS, HALO_PIXELS_BRIGHT, bright), em * MOST_HALO_PER_EM) * pixel, MOST_REACH);
    float inside = smoothstep(-pixel, pixel, edge);
    float outline = smoothstep(-pixel, pixel, edge + width) * mix(OUTLINE_ALPHA, OUTLINE_ALPHA_BRIGHT, bright);
    float halo = smoothstep(-reach, -width, edge) * mix(HALO_ALPHA, HALO_ALPHA_BRIGHT, bright);
    // the outline over the halo, both dark, and none under the letter itself
    float alpha = (outline + halo * (1.0 - outline)) * (1.0 - inside);
    if (alpha < 0.004) {
        discard;
    }
    fragColor = vec4(OUTLINE, alpha * opacity());
}
