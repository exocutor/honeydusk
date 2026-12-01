#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D SceneSampler;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 SceneSize;
};

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

vec3 tap(float x, float y) {
    return texture(SceneSampler, texCoord + vec2(x, y) / SceneSize).rgb;
}

//#frame

void main() {
    // nothing blurs while depth of field is off
    if (Passes.w < 0.5) {
        fragColor = vec4(0.0, 0.0, 0.0, 1.0);
        return;
    }
    vec3 inner = tap(-1.0, -1.0) + tap(1.0, -1.0) + tap(-1.0, 1.0) + tap(1.0, 1.0);
    vec3 corners = tap(-2.0, -2.0) + tap(2.0, -2.0) + tap(-2.0, 2.0) + tap(2.0, 2.0);
    vec3 edges = tap(0.0, -2.0) + tap(-2.0, 0.0) + tap(2.0, 0.0) + tap(0.0, 2.0);
    vec3 c = inner * 0.125 + corners * 0.03125 + edges * 0.0625 + tap(0.0, 0.0) * 0.125;
    fragColor = vec4(c, 1.0);
}