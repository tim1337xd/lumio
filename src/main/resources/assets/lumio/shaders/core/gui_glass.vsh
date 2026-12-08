#version 330

#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:projection.glsl>

// A quad of a glass pane (see GlassPaneState): with each corner what the pane's body is made of, the same at all four, so it never depends on the
// texture of the parameters.
//   Color: the glass color, with its amount as the alpha
//   UV0: the pane's place in the parameter texture (-1 for none), and its part + 4 * the row of this frame's parameters + 8 * its flags
//   UV1, UV2: its width and height, and its left and bottom edge, in pixels of the screen from the bottom left
//   Normal: how much of the pane there is, how blurred what is behind it is, and how much of the Colored theme's colors lie over the world
//   LineWidth: the radius of its corners, in pixels

in vec3 Position;
in vec4 Color;
in vec2 UV0;
in ivec2 UV1;
in ivec2 UV2;
in vec3 Normal;
in float LineWidth;

out vec4 vertexColor;
out vec2 texCoord0;
flat out ivec4 paneRect;
flat out vec4 paneBody;
flat out ivec4 paneSlot;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);

    vertexColor = Color;
    // not "packed": a word GLSL reserves, which NVIDIA's OpenGL driver refuses
    int code = int(UV0.y + 0.5);
    int part = code % 4;
    int row = (code / 4) % 2;
    int flags = code / 8;
    texCoord0 = vec2(UV0.x, float(part));
    paneRect = ivec4(UV2, UV1);
    paneBody = vec4(clamp(Normal, 0.0, 1.0), LineWidth);
    paneSlot = ivec4(int(floor(UV0.x + 0.5)), row, flags, 0);
}
