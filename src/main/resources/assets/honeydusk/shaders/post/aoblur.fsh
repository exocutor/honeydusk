#version 330
#extension GL_ARB_separate_shader_objects : require

// depth-aware blur of the occlusion, one axis per pass
uniform sampler2D InSampler;
uniform sampler2D SceneDepthSampler;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
    vec2 SceneDepthSize;
};

layout(std140) uniform BlurConfig {
    vec2 Dir; // the blur axis
};

//#frame

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

void main() {
    // no shading while creases are left plain
    if (Passes.z < 0.5) {
        fragColor = vec4(1.0);
        return;
    }
    float zc = linearDepth(texture(SceneDepthSampler, texCoord).r);
    float tolerance = 0.04 * zc + 0.05;
    float sum = 0.0;
    float wsum = 0.0;
    for (int i = -2; i <= 2; i++) {
        vec2 uv = texCoord + Dir / InSize * float(i);
        float z = linearDepth(texture(SceneDepthSampler, uv).r);
        float w = (1.0 - abs(float(i)) * 0.3) * max(1.0 - abs(z - zc) / tolerance, 0.0);
        sum += texture(InSampler, uv).r * w;
        wsum += w;
    }
    float ao = wsum > 0.0001 ? sum / wsum : texture(InSampler, texCoord).r;
    fragColor = vec4(ao, ao, ao, 1.0);
}