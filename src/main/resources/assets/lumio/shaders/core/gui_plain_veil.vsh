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
out vec2 local;
// half the veil's width and height, and how far in from its ends and from its top and bottom it fades, in sixteenths of the units of its quad
flat out vec4 shape;

// The veil behind the text of a Plain HUD panel, see PlainVeil: one quad, with the place of the corner from its middle.
void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    vertexColor = Color;
    local = UV0;
    shape = vec4(float(UV1.x), float(UV1.y), float(UV2.x), float(UV2.y)) / 16.0;
}
