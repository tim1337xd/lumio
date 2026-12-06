#version 330

#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:projection.glsl>

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV1;
in ivec2 UV2;
in vec3 Normal;

out vec4 vertexColor;
out vec2 texCoord;
// the glyph's cell in the atlas, in texture coordinates: the shadow is read from within it only
flat out vec4 cell;
// 0 for the outline and shadow of a glyph, 1 for its fill
flat out float layer;
// how bright the scene behind the text is, from 0 to 1: the outline grows with it
flat out float bright;

// A letter of a Plain HUD panel, see PlainText: one quad over its cell in the distance field atlas, with its corners in UV1 and UV2.
void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    vertexColor = Color;
    texCoord = UV0;
    cell = vec4(vec2(UV1) + 0.5, vec2(UV2) - 0.5) / 1024.0;
    layer = Normal.x;
    bright = clamp(Normal.y, 0.0, 1.0);
}
