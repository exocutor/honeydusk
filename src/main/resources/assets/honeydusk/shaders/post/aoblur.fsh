#version 330
#extension GL_ARB_separate_shader_objects : require

// depth-aware blur of the occlusion, one axis per pass
uniform sampler2D InSampler;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

layout(std140) uniform BlurConfig {
    vec2 Dir; // the blur axis
};

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

float distanceIn(vec4 shade) {
    float near = shade.g + shade.b / 255.0;
    return near * near * 1024.0;
}

void main() {
    ivec2 at = ivec2(gl_FragCoord.xy), last = ivec2(InSize) - 1, along = ivec2(Dir);
    vec4 middle = texelFetch(InSampler, at, 0);
    float zc = distanceIn(middle);
    float tolerance = 1.0 / (0.04 * zc + 0.05);
    float sum = middle.r;
    float wsum = 1.0;
    for (int i = 1; i <= 2; i++) {
        vec4 before = texelFetch(InSampler, max(at - along * i, ivec2(0)), 0);
        vec4 after = texelFetch(InSampler, min(at + along * i, last), 0);
        vec2 w = (1.0 - float(i) * 0.3) * max(1.0 - abs(vec2(distanceIn(before), distanceIn(after)) - zc) * tolerance, 0.0);
        sum += before.r * w.x + after.r * w.y;
        wsum += w.x + w.y;
    }
    fragColor = vec4(sum / wsum, middle.gb, 1.0);
}
