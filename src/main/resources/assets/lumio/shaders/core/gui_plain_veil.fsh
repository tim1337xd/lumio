#version 330

in vec4 vertexColor;
in vec2 local;
flat in vec4 shape;

out vec4 fragColor;

// One even, soft band behind a line of text: the same darkness along the whole line, from its first word to its last number, fading out only at
// its two ends and above and below the letters, so it never reads as a box nor as a smudge behind each word.
void main() {
    vec2 feather = max(shape.zw, vec2(1.0));
    vec2 inner = max(shape.xy - feather, vec2(0.0));
    vec2 outside = max(abs(local) - inner, vec2(0.0)) / feather;
    float depth = clamp(1.0 - length(outside), 0.0, 1.0);
    // eased, so the fade has no visible start
    float alpha = depth * depth * (3.0 - 2.0 * depth);
    if (alpha * vertexColor.a < 0.003) {
        discard;
    }
    fragColor = vec4(vertexColor.rgb, vertexColor.a * alpha);
}
