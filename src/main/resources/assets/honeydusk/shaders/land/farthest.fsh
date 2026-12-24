#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D Nearer;

layout(location = 0) out float farthest;

// the farthest depth of STEP by STEP texels, nearer is larger
void main() {
    ivec2 last = textureSize(Nearer, 0) - 1, from = ivec2(gl_FragCoord.xy) * STEP;
    farthest = 1.0;
    for (int y = 0; y < STEP; y++) {
        for (int x = 0; x < STEP; x++) farthest = min(farthest, texelFetch(Nearer, min(from + ivec2(x, y), last), 0).r);
    }
}
