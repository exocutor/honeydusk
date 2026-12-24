#version 330
#extension GL_ARB_separate_shader_objects : require

//#transforms

uniform sampler2D Sampler0;

// the corners of the box about the eye carry their own direction as a colour
layout(location = 0) in vec4 vertexColor;

layout(location = 0) out vec4 fragColor;

vec3 scatter(vec3 cell) {
    cell = fract(cell * vec3(0.1031, 0.1030, 0.0973));
    cell += dot(cell, cell.yxz + 33.33);
    return fract((cell.xxy + cell.yxx) * cell.zyx);
}

// where the star of a cell stands, and how far that is from the cell's nearest side: past it a star would be cut off
vec4 star(vec3 cell, vec3 given, float reach) {
    vec3 at = cell + 0.25 + 0.5 * vec3(given.y, given.z, fract(given.x * 57.0)), near = normalize(at) * reach - cell, side = min(near, 1.0 - near);
    return vec4(at, min(side.x, min(side.y, side.z)));
}

void main() {
    vec3 look = normalize(vertexColor.rgb * 2.0 - 1.0);
    // the fog of a boss lies thick on the horizon and thins out upwards
    vec4 veil = TextureMat[2];
    float fog = veil.w * (1.0 - 0.9 * smoothstep(0.05, 0.75, look.y));
    if (fog > 0.999) {
        fragColor = vec4(veil.rgb, 1.0);
        return;
    }
    vec4 flare = TextureMat[0];
    float time = TextureMat[1].x;
    // the clouds are laid out on a sphere folded into a square
    vec3 folded = look / (abs(look.x) + abs(look.y) + abs(look.z));
    vec2 spot = folded.y >= 0.0 ? folded.xz : (1.0 - abs(folded.zx)) * vec2(folded.x >= 0.0 ? 1.0 : -1.0, folded.z >= 0.0 ? 1.0 : -1.0);
    vec2 side = vec2(textureSize(Sampler0, 0));
    vec4 cloud = texture(Sampler0, (spot * 0.5 + 0.5) * (side - 1.0) / side + 0.5 / side);
    vec3 color = cloud.rgb;
    // small stars, fewer where the clouds are thick, each breathing at its own pace
    vec3 cell = floor(look * 74.0), given = scatter(cell);
    if (given.x > 0.92) {
        vec4 at = star(cell, given, 74.0);
        float off = length(at.xyz - look * dot(look, at.xyz)), big = given.z * given.z, size = min(0.07 + 0.17 * big * given.z, at.w);
        if (off < size) color += smoothstep(size, 0.0, off) * (0.35 + 0.85 * big) * (0.72 + 0.28 * sin(time * (0.6 + 1.7 * given.y) + given.z * 40.0)) * (1.0 - 0.7 * cloud.a) * mix(vec3(1.0, 0.8, 1.0), vec3(0.72, 0.94, 1.0), given.y);
    }
    // a few great ones with a glow and four thin rays
    cell = floor(look * 14.0);
    given = scatter(cell + 7.0);
    if (given.x > 0.93) {
        vec4 at = star(cell, given, 14.0);
        vec3 away = at.xyz - look * dot(look, at.xyz);
        float off = length(away), size = min(0.4, at.w);
        if (off < size) {
            float aside = abs(away.z * look.x - away.x * look.z) / max(length(look.xz), 0.001), high = sqrt(max(off * off - aside * aside, 0.0));
            float light = 1.6 * exp(-off * off * 900.0) + 0.3 * exp(-off * 14.0) + 0.6 * (exp(-aside * 110.0 - high * 14.0) + exp(-high * 110.0 - aside * 14.0));
            color += light * smoothstep(size, 0.0, off) * size * (1.0 + 2.0 * given.z) * (0.8 + 0.2 * sin(time * (0.5 + given.y) + given.z * 40.0)) * (1.0 - 0.5 * cloud.a) * mix(vec3(1.0, 0.76, 1.0), vec3(0.66, 0.92, 1.0), given.y);
        }
    }
    // a falling star: a white head and a thread behind it that thins out
    vec4 head = TextureMat[3];
    if (head.w > 0.001) {
        vec3 tail = TextureMat[1].yzw;
        float far = length(tail), along = dot(look, tail) / (far * far), near = length(look - head.xyz);
        float thread = along > 0.0 && dot(look, head.xyz) > 0.0 ? max(1.0 - along, 0.0) : 0.0, wide = abs(dot(look, cross(head.xyz, tail))) / far;
        color += head.w * (thread * thread * exp(-wide / (0.0006 + 0.0016 * thread)) * mix(vec3(0.62, 0.6, 1.0), vec3(1.0, 0.96, 1.0), thread) + vec3(1.0, 0.95, 1.0) * exp(-near * near * 160000.0) + vec3(0.5, 0.42, 0.7) * exp(-near * 130.0));
    }
    // a flash burns behind the clouds and lights them from its place outwards, the farther the stronger it is
    if (flare.w > 0.001) {
        float toward = dot(look, flare.xyz) - 1.0;
        float wide = exp(toward * mix(6.0, 2.0, flare.w)), near = exp(toward * 20.0), core = 0.75 * exp(toward * 420.0) + 0.6 * exp(toward * 90.0);
        color += (1.0 - min(color, 1.0)) * flare.w * (cloud.rgb * 2.1 * wide + vec3(0.62, 0.42, 0.95) * (0.12 * wide + 0.6 * near * (0.4 + cloud.a)) + vec3(0.95, 0.88, 1.0) * core);
    }
    color = mix(color, veil.rgb, fog);
    float grain = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
    fragColor = vec4(color + (grain - 0.5) / 255.0, 1.0);
}
