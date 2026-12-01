#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D InSampler;

layout(std140) uniform ShaftConfig {
    float Step; // share of the distance to the source per sample
    float Decay; // weight kept from one sample to the next
};

//#frame

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

void main() {
    // no shafts while the sun and the moon are out of sight
    if (Passes.y < 0.5) {
        fragColor = vec4(0.0, 0.0, 0.0, 1.0);
        return;
    }
    vec2 delta = (Sun.xy - texCoord) * Step;
    vec2 uv = texCoord + delta * grain(gl_FragCoord.xy);
    float sum = 0.0;
    float wsum = 0.0;
    float w = 1.0;
    for (int i = 0; i < 12; i++) {
        sum += texture(InSampler, uv).r * w;
        wsum += w;
        w *= Decay;
        uv += delta;
    }
    float s = sum / wsum;
    fragColor = vec4(s, s, s, 1.0);
}