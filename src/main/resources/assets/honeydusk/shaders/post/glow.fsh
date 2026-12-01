#version 330
#extension GL_ARB_separate_shader_objects : require

// first bloom level: what glows in the world image
uniform sampler2D SceneSampler;
uniform sampler2D SceneDepthSampler;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 SceneSize;
    vec2 SceneDepthSize;
};

//#frame

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

void main() {
    // nothing glows while bloom is off
    if (Passes.x < 0.5) {
        fragColor = vec4(0.0, 0.0, 0.0, 1.0);
        return;
    }
    // one pixel here covers four by four of the world image
    vec2 texel = 1.0 / SceneSize;
    vec3 avg = vec3(0.0);
    vec3 glowSum = vec3(0.0);
    vec3 glowTop = vec3(0.0);
    float topLight = 0.0;
    for (int row = 0; row < 4; row++) {
        for (int column = 0; column < 4; column++) {
            vec3 c = texture(SceneSampler, texCoord + (vec2(float(column), float(row)) - 1.5) * texel).rgb;
            avg += c;
            float top = max(c.r, max(c.g, c.b));
            float low = min(c.r, min(c.g, c.b));
            float sat = (top - low) / max(top, 0.0001);
            float bc = min(top, 0.85);
            vec3 lit = c * (bc / max(top, 0.0001)) * smoothstep(0.62, 0.87, bc) * smoothstep(0.18, 0.55, sat);
            lit += c * (smoothstep(0.88, 1.0, top) * smoothstep(0.5, 0.85, sat) * TimeFog.w);
            glowSum += lit;
            float light = max(lit.r, max(lit.g, lit.b));
            if (light > topLight) {
                topLight = light;
                glowTop = lit;
            }
        }
    }
    avg *= 0.0625;
    float d = texture(SceneDepthSampler, texCoord).r;
    float hi = max(avg.r, max(avg.g, avg.b));

    if (isSky(d)) {
        vec2 s = (texCoord - Sun.xy) * vec2(Sun.w, 1.0);
        float w = Sun.z * (1.0 - smoothstep(0.015, 0.1, length(s))) * smoothstep(0.7, 1.0, hi) * 0.6;
        fragColor = vec4(avg * w, 1.0);
        return;
    }

    float z = linearDepth(d);
    float fogFar = TimeFog.y;
    float fade = (1.0 - smoothstep(Glow.y, Glow.y + Glow.z, z)) * (1.0 - smoothstep(fogFar * 0.25, fogFar * 0.8, z));
    fragColor = vec4((glowSum * 0.0625 * 0.5 + glowTop * 0.5) * (Glow.x * fade), 1.0);
}
