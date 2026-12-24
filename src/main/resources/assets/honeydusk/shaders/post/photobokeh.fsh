#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D InSampler;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 InSize;
};

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

//#photo

const int TAPS = 120;

float lit(vec3 c) {
    float light = max(c.r, max(c.g, c.b));
    return 1.0 + 5.0 * max(0.0, light - 0.72) * light;
}

// every tap that is blurred wide enough to reach this place gives it a share of its colour
void main() {
    if (Lens.y < 0.0001) {
        fragColor = vec4(0.0);
        return;
    }
    vec4 own = texture(InSampler, texCoord);
    float ownBlur = own.a * 2.0 - 1.0, ownWide = abs(ownBlur) * Lens.y, soft = 1.0 / OutSize.y;
    vec3 sum = own.rgb * lit(own.rgb) * 0.5;
    float weight = lit(own.rgb) * 0.5, front = 0.0;
    vec2 turn = vec2(1.0, 0.0);
    // the golden angle, a step of the spiral
    const mat2 spin = mat2(-0.7373688, 0.6754903, -0.6754903, -0.7373688);
    for (int tap = 0; tap < TAPS; tap++) {
        turn = spin * turn;
        float reach = sqrt((float(tap) + 0.5) / float(TAPS)) * Lens.y;
        vec4 there = texture(InSampler, texCoord + turn * reach / vec2(Lens.z, 1.0));
        float blur = there.a * 2.0 - 1.0, wide = abs(blur) * Lens.y;
        // what lies behind does not spill over a sharper thing in front of it
        if (blur > ownBlur) wide = min(wide, ownWide * 1.4);
        float covers = clamp((wide - reach) / soft + 0.5, 0.0, 1.0);
        float share = covers * lit(there.rgb);
        sum += there.rgb * share;
        weight += share;
        if (blur < 0.0) front += covers * min(4.0, 1.0 / max(0.05, blur * blur));
    }
    float blurred = smoothstep(0.7, 2.4, ownWide * OutSize.y);
    fragColor = vec4(sum / weight, max(blurred, clamp(front / float(TAPS) * 1.3, 0.0, 1.0)));
}
