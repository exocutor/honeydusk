#version 330
#extension GL_ARB_separate_shader_objects : require

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

// the same sums for every pixel of every frame, so the time they take tells the clock of the graphics card
void main() {
    vec4 sum = vec4(texCoord, 1.0 - texCoord);
    for (int each = 0; each < 48; each++) sum = fract(sum * 1.37 + sum.wxyz * 0.61 + 0.123);
    fragColor = sum;
}
