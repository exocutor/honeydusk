#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D SceneSampler;
uniform sampler2D SceneDepthSampler;

//#frame

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

const vec3 LUMA = vec3(0.2126, 0.7152, 0.0722);
const float DECAY = 0.95;

float source(vec2 uv) {
    if (!isSky(texture(SceneDepthSampler, uv).r)) return 0.0;
    vec2 d = (uv - Sun.xy) * vec2(Sun.w, 1.0);
    float fall = 1.0 - smoothstep(0.0, 0.6, length(d));
    return fall * fall * (0.35 + 0.65 * dot(texture(SceneSampler, uv).rgb, LUMA)) * Passes.y;
}

void main() {
    // no shafts while the sun and the moon are out of sight
    if (Passes.y < 0.5) {
        fragColor = vec4(0.0, 0.0, 0.0, 1.0);
        return;
    }
    vec2 delta = (Sun.xy - texCoord) / 12.0;
    vec2 uv = texCoord + delta * grain(gl_FragCoord.xy);
    float sum = 0.0;
    float wsum = 0.0;
    float w = 1.0;
    for (int i = 0; i < 12; i++) {
        sum += source(uv) * w;
        wsum += w;
        w *= DECAY;
        uv += delta;
    }
    float s = sum / wsum;
    fragColor = vec4(s, s, s, 1.0);
}