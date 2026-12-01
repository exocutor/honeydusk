#version 330
#extension GL_ARB_separate_shader_objects : require

// the fast pipeline's full-size pass
uniform sampler2D InSampler;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

void main() {
    // read at the middle of the pixel being written, wherever the half-size image's own pixels fall
    vec2 uv = clamp(gl_FragCoord.xy / OutSize, 0.5 / InSize, 1.0 - 0.5 / InSize);
    float grain = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
    fragColor = vec4(texture(InSampler, mix(texCoord, uv, 0.5)).rgb + (grain - 0.5) / 255.0, 0.5);
}
