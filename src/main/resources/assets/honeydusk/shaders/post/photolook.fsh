#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D SceneSampler;
uniform sampler2D SoftSampler;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 SceneSize;
    vec2 SoftSize;
};

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

//#photo

float light(vec3 c) { return dot(c, vec3(0.2627, 0.6480, 0.0893)); }

vec3 curve(vec3 c, float amount) { return mix(c, c * c * (3.0 - 2.0 * c), amount); }

vec3 filtered(int kind, vec3 c) {
    float l = light(c);
    if (kind == 1) {
        c = mix(vec3(l), c, 0.92) * vec3(1.09, 1.0, 0.76) + vec3(0.055, 0.026, 0.0) * (1.0 - l);
        return mix(c, vec3(1.0, 0.94, 0.78), smoothstep(0.62, 1.05, l) * 0.35);
    }
    if (kind == 2) {
        c = mix(vec3(l), c, 0.9) + vec3(0.022, 0.004, 0.07) * (1.0 - l) * (1.0 - l);
        return curve(clamp(c * mix(vec3(0.96, 0.95, 1.06), vec3(1.1, 0.96, 0.88), smoothstep(0.2, 0.8, l)), 0.0, 1.0), 0.2);
    }
    if (kind == 3) {
        return mix(vec3(l), c, 0.72) * vec3(0.88, 1.0, 1.13) + vec3(0.0, 0.012, 0.04) * (1.0 - l);
    }
    if (kind == 4) {
        c = curve(clamp(mix(vec3(l), c, 0.8), 0.0, 1.0), 0.3) * mix(vec3(0.94, 1.02, 1.0), vec3(1.05, 1.0, 0.9), smoothstep(0.15, 0.75, l));
        return c * 0.89 + vec3(0.062, 0.06, 0.07);
    }
    if (kind == 5) {
        return curve(vec3(clamp(dot(c, vec3(0.38, 0.52, 0.10)), 0.0, 1.0)), 0.35);
    }
    return c;
}

float grainAt(vec2 p) {
    vec3 q = fract(vec3(p.xyx) * vec3(0.1031, 0.1030, 0.0973) + Film.z * 0.137);
    q += dot(q, q.yzx + 33.33);
    return fract((q.x + q.y) * q.z);
}

void main() {
    vec3 c = texture(SceneSampler, texCoord).rgb;
    if (Lens.y >= 0.0001) {
        vec2 cell = 0.9 / SoftSize;
        vec4 soft = texture(SoftSampler, texCoord) * 0.2 + (texture(SoftSampler, texCoord + cell) + texture(SoftSampler, texCoord - cell)
                + texture(SoftSampler, texCoord + vec2(cell.x, -cell.y)) + texture(SoftSampler, texCoord + vec2(-cell.x, cell.y))) * 0.2;
        c = mix(c, soft.rgb, clamp(soft.a, 0.0, 1.0));
    }
    c *= Tone.x;
    // added light rolls off where it would burn out
    if (Tone.x > 1.0) c = mix(c, 0.7 + 0.3 * tanh((c - 0.7) / 0.3), step(0.7, c) * smoothstep(1.0, 1.1, Tone.x));
    float before = light(c);
    vec3 warmed = c * (1.0 + Tone.y * vec3(0.17, 0.02, -0.26));
    c = Tone.y == 0.0 ? c : warmed * mix(1.0, before / max(light(warmed), 0.001), 0.6);
    c = clamp(c, 0.0, 1.0);
    c = Tone.z > 0.0 ? curve(c, Tone.z) : mix(c, 0.46 + (c - 0.46) * 0.5, -Tone.z);
    c = clamp(mix(vec3(light(c)), c, 1.0 + Tone.w * (Tone.w > 0.0 ? 0.8 : 1.0)), 0.0, 1.0);
    if (Filter.w > 0.0) {
        vec3 look = mix(filtered(int(Filter.x + 0.5), c), filtered(int(Filter.y + 0.5), c), Filter.z);
        c = clamp(mix(c, look, Filter.w), 0.0, 1.0);
    }
    vec2 off = (texCoord - Picture.zw) / Picture.xy;
    c *= 1.0 - Film.x * 0.8 * smoothstep(0.5, 1.45, length(off));
    if (Film.y > 0.0) {
        // the grain keeps its size against the picture, however large that is
        vec2 p = texCoord * vec2(Lens.z, 1.0) * 540.0, low = floor(p), part = smoothstep(0.0, 1.0, p - low);
        float n = mix(mix(grainAt(low), grainAt(low + vec2(1.0, 0.0)), part.x), mix(grainAt(low + vec2(0.0, 1.0)), grainAt(low + vec2(1.0, 1.0)), part.x), part.y);
        c += (n - 0.5) * 0.3 * Film.y * (1.0 - 0.6 * light(c));
    }
    fragColor = vec4(clamp(c, 0.0, 1.0), 1.0);
}
