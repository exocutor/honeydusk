#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D NearSampler;
uniform sampler2D MidSampler;
uniform sampler2D FarSampler;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 NearSize;
    vec2 MidSize;
    vec2 FarSize;
};

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

// a coarse image read as the mean of four points half a pixel of its own out
vec3 spread(sampler2D image, vec2 uv, vec2 h) {
    return (texture(image, uv + h).rgb + texture(image, uv - h).rgb + texture(image, uv + vec2(h.x, -h.y)).rgb + texture(image, uv + vec2(-h.x, h.y)).rgb) * 0.25;
}

void main() {
    vec3 sum = texture(NearSampler, texCoord).rgb * 0.22
            + spread(MidSampler, texCoord, 0.5 / MidSize) * 0.28 + spread(FarSampler, texCoord, 0.5 / FarSize) * 0.34;
    fragColor = vec4(sum, 1.0);
}