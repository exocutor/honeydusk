#version 330
#extension GL_ARB_separate_shader_objects : require

// brings the smaller picture of the world up to the screen: along an edge it is smoothed, across it the step is kept short
uniform sampler2D WorldSampler;

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

const vec3 LUMA = vec3(0.299, 0.587, 0.114);
// how fast a place loses its say with distance: where there is no edge, across one, along one
const float ROUND = 2.6, NARROW = 5.0, WIDE = 1.9;
// how much shorter the step across an edge is made
const float STEEP = 1.5;

void main() {
    ivec2 size = textureSize(WorldSampler, 0), last = size - 1;
    vec2 at = texCoord * vec2(size) - 0.5, f = fract(at);
    ivec2 base = ivec2(floor(at));
    #define TAP(right, below) texelFetch(WorldSampler, clamp(base + ivec2(right, below), ivec2(0), last), 0).rgb
    vec3 c5 = TAP(0, 0), c6 = TAP(1, 0), c9 = TAP(0, 1), c10 = TAP(1, 1);
    vec4 inner = vec4(dot(c5, LUMA), dot(c6, LUMA), dot(c9, LUMA), dot(c10, LUMA));
    float low = min(min(inner.x, inner.y), min(inner.z, inner.w)), high = max(max(inner.x, inner.y), max(inner.z, inner.w));
    vec4 near = vec4((1.0 - f.x) * (1.0 - f.y), f.x * (1.0 - f.y), (1.0 - f.x) * f.y, f.x * f.y);
    // most of the sky and of far fog is even, and is done here
    if (high - low < 0.02) {
        fragColor = vec4(c5 * near.x + c6 * near.y + c9 * near.z + c10 * near.w, 1.0);
        return;
    }
    vec3 c1 = TAP(0, -1), c2 = TAP(1, -1), c4 = TAP(-1, 0), c7 = TAP(2, 0), c8 = TAP(-1, 1), c11 = TAP(2, 1), c13 = TAP(0, 2), c14 = TAP(1, 2);
    float l1 = dot(c1, LUMA), l2 = dot(c2, LUMA), l4 = dot(c4, LUMA), l7 = dot(c7, LUMA), l8 = dot(c8, LUMA), l11 = dot(c11, LUMA), l13 = dot(c13, LUMA), l14 = dot(c14, LUMA);
    // which way the brightness changes, and how surely it is one edge
    vec4 across = vec4(inner.y - l4, l7 - inner.x, inner.w - l8, l11 - inner.z), down = vec4(inner.z - l1, inner.w - l2, l13 - inner.x, l14 - inner.y);
    vec4 share = near + 0.05;
    float xx = dot(across * across, share), yy = dot(down * down, share), xy = dot(across * down, share);
    float span = sqrt((xx - yy) * (xx - yy) + 4.0 * xy * xy), sure = span / (xx + yy + 0.00001);
    float turn = (xx - yy) / (span + 0.000001);
    vec2 way = vec2(sqrt(max(0.0, 0.5 + 0.5 * turn)), sqrt(max(0.0, 0.5 - 0.5 * turn)) * (xy < 0.0 ? -1.0 : 1.0));
    float narrow = mix(ROUND, NARROW, sure * sure), wide = mix(ROUND, WIDE, sure * sure);
    vec4 sum = vec4(0.0);
    #define ADD(tap, right, below) { vec2 d = vec2(right, below) - f; float p = dot(d, way), q = d.y * way.x - d.x * way.y; sum += vec4(tap, 1.0) * exp(-(p * p * narrow + q * q * wide)); }
    ADD(c5, 0.0, 0.0) ADD(c6, 1.0, 0.0) ADD(c9, 0.0, 1.0) ADD(c10, 1.0, 1.0)
    ADD(c1, 0.0, -1.0) ADD(c2, 1.0, -1.0) ADD(c4, -1.0, 0.0) ADD(c7, 2.0, 0.0)
    ADD(c8, -1.0, 1.0) ADD(c11, 2.0, 1.0) ADD(c13, 0.0, 2.0) ADD(c14, 1.0, 2.0)
    vec3 color = sum.rgb / sum.a;
    // between the darkest and the brightest of the four nearest the step is made as short as at full size
    vec3 dark = c5, bright = c5;
    float darkest = inner.x, brightest = inner.x;
    if (inner.y < darkest) { dark = c6; darkest = inner.y; } else if (inner.y > brightest) { bright = c6; brightest = inner.y; }
    if (inner.z < darkest) { dark = c9; darkest = inner.z; } else if (inner.z > brightest) { bright = c9; brightest = inner.z; }
    if (inner.w < darkest) { dark = c10; } else if (inner.w > brightest) { bright = c10; }
    float stands = clamp((dot(color, LUMA) - low) / (high - low), 0.0, 1.0);
    float moved = clamp((stands - 0.5) * STEEP + 0.5, 0.0, 1.0) - stands;
    fragColor = vec4(clamp(color + (bright - dark) * moved, min(min(c5, c6), min(c9, c10)), max(max(c5, c6), max(c9, c10))), 1.0);
}
