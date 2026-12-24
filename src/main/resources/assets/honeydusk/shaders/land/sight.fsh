#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:globals.glsl>
#include <minecraft:projection.glsl>
#include <minecraft:terrainglobals.glsl>

// a section's origin and, five bits a side, the box its faces fill
uniform isamplerBuffer Boxes;
uniform sampler2D Depth;
uniform sampler2D Far0;
uniform sampler2D Far1;
uniform sampler2D Far2;
uniform sampler2D Far3;

layout(location = 0) out uint seen;

const int WIDEST = 8;

float far(int level, ivec2 at) {
    if (level == 0) return texelFetch(Far0, at, 0).r;
    if (level == 1) return texelFetch(Far1, at, 0).r;
    if (level == 2) return texelFetch(Far2, at, 0).r;
    return texelFetch(Far3, at, 0).r;
}

bool shows(mat4 view, vec3 low, vec3 high) {
    vec2 least = vec2(2.0), most = vec2(-2.0);
    float nearest = 0.0;
    for (int corner = 0; corner < 8; corner++) {
        vec4 at = view * vec4(mix(low, high, vec3(corner & 1, corner >> 1 & 1, corner >> 2)), 1.0);
        // a box that reaches the viewer has no outline
        if (at.w < 0.1) return true;
        vec3 place = at.xyz / at.w;
        least = min(least, place.xy);
        most = max(most, place.xy);
        nearest = max(nearest, place.z);
    }
    if (any(greaterThan(least, vec2(1.0))) || any(lessThan(most, vec2(-1.0)))) return false;
    ivec2 size = textureSize(Depth, 0);
    ivec2 from = clamp(ivec2(floor((least * 0.5 + 0.5) * vec2(size))) - 1, ivec2(0), size - 1) >> 2;
    ivec2 to = clamp(ivec2(floor((most * 0.5 + 0.5) * vec2(size))) + 1, ivec2(0), size - 1) >> 2;
    int level = 0;
    while (any(greaterThanEqual((to >> level) - (from >> level), ivec2(WIDEST)))) {
        if (++level == 4) return true;
    }
    from >>= level;
    to >>= level;
    float reach = nearest * 1.00001;
    for (int y = from.y; y <= to.y; y++) {
        for (int x = from.x; x <= to.x; x++) {
            if (far(level, ivec2(x, y)) <= reach) return true;
        }
    }
    return false;
}

void main() {
    ivec4 box = texelFetch(Boxes, int(gl_FragCoord.y) * ROW + int(gl_FragCoord.x));
    vec3 origin = vec3(box.xyz - CameraBlockPos) + CameraOffset;
    // near the viewer the wind moves plants, water and lanterns a little out of their place
    float moves = length(origin + 8.0) < 64.0 ? 0.6 : 0.02;
    vec3 low = vec3(box.w & 31, box.w >> 5 & 31, box.w >> 10 & 31) - 1.0;
    vec3 high = vec3(box.w >> 15 & 31, box.w >> 20 & 31, box.w >> 25 & 31) - 1.0;
    mat4 view = ProjMat * ModelViewMat;
    seen = shows(view, origin + low - moves, origin + high + moves) ? 1u : 0u;
}
