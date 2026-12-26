#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D SceneSampler;
uniform sampler2D SceneDepthSampler;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 SceneSize;
    vec2 SceneDepthSize;
};

// written by honeydusk.visuals.HeatPass
layout(std140) uniform HoneyduskHeat {
    vec4 Depth; // depth terms A and B, depth range (0 for -1..1, 1 for 0..1), depth of the open sky
    vec4 Lens; // projection x and y scale, how far the view has spread in blocks, how much of the sky it has
    vec4 AxisX; // view space to world axes by columns, and the places in use
    vec4 AxisY; // and the seconds
    vec4 AxisZ;
    vec4 Eye; // the eye within its block
    vec4 Low[12]; // the low corner of each place from the eye's block, its heat
    vec4 High[12]; // the high corner, how much of the mark is there
};

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

const float PIXEL = 1.0 / 16.0;

vec3 ramp(float heat) {
    vec3 calm = vec3(0.42, 0.84, 0.66), honey = vec3(1.0, 0.76, 0.32), red = vec3(1.0, 0.33, 0.27);
    return heat < 0.5 ? mix(calm, honey, heat * 2.0) : mix(honey, red, heat * 2.0 - 1.0);
}

void main() {
    vec3 c = texture(SceneSampler, texCoord).rgb;
    float d = texture(SceneDepthSampler, texCoord).r;
    float l = dot(c, vec3(0.2627, 0.6480, 0.0893));
    // what is not marked goes quiet: little colour, toward dusk
    vec3 quiet = mix(c, mix(vec3(0.055, 0.065, 0.13), vec3(0.62, 0.70, 0.88), l), 0.8);
    if (abs(d - Depth.w) < 0.00001) {
        fragColor = vec4(mix(c, quiet, Lens.w), 1.0);
        return;
    }
    float z = Depth.y / ((Depth.z > 0.5 ? d : d * 2.0 - 1.0) + Depth.x);
    vec3 ray = AxisX.xyz * ((texCoord.x * 2.0 - 1.0) * z / Lens.x) + AxisY.xyz * ((texCoord.y * 2.0 - 1.0) * z / Lens.y) - AxisZ.xyz * z;
    float away = length(ray);
    // a hair toward the eye, so a face lies on one side of the grid only
    vec3 at = Eye.xyz + ray * (1.0 - 0.02 / max(away, 0.05));
    vec3 cell = (floor(at / PIXEL) + 0.5) * PIXEL;
    float spread = Lens.z - floor(length(cell - Eye.xyz) * 4.0) * 0.25;
    if (spread <= 0.0) {
        fragColor = vec4(c, 1.0);
        return;
    }
    float heat = -1.0, there = 0.0, edge = 0.0, outside = 9.0;
    bool ground = false;
    int count = int(AxisX.w + 0.5);
    for (int each = 0; each < count; each++) {
        vec3 over = max(Low[each].xyz - cell, cell - High[each].xyz);
        if (over.y > 0.0) continue;
        float side = max(over.x, over.z);
        if (side > 0.0) {
            outside = min(outside, side);
        } else if (Low[each].w > heat) {
            heat = Low[each].w;
            there = High[each].w;
            edge = -side;
            ground = cell.y < Low[each].y + 0.42;
        }
    }
    vec3 result = quiet;
    if (heat >= 0.0) {
        vec3 tint = ramp(heat) * (1.0 + 0.07 * heat * sin(AxisY.w * 3.4));
        vec3 body = tint * (0.2 + 1.05 * l);
        float amount = 0.86;
        if (ground) {
            // the floor under a place: a frame, and a mesh of small squares
            ivec2 grid = ivec2(floor(at.xz / PIXEL)) & 7;
            bool dot = (grid.x == 3 || grid.x == 4) && (grid.y == 3 || grid.y == 4);
            amount = edge < 2.0 * PIXEL ? 0.92 : dot ? 0.62 : 0.4;
            body = edge < 2.0 * PIXEL ? tint * (0.62 + 0.4 * l) : dot ? tint * (0.45 + 0.7 * l) : tint * (0.12 + 0.95 * l);
        }
        result = mix(quiet, body, amount * there);
    } else if (outside < 2.0 * PIXEL) {
        result *= 0.55;
    }
    // the front of the wave
    float front = 1.0 - clamp(spread / 1.25, 0.0, 1.0);
    result = mix(result, vec3(1.0, 0.80, 0.42) * (0.35 + l), front * 0.75 * (1.0 - Lens.w));
    fragColor = vec4(clamp(result, 0.0, 1.0), 1.0);
}
