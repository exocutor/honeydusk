#version 330
#extension GL_ARB_separate_shader_objects : require

// screen-space ambient occlusion from the depth buffer alone
uniform sampler2D SceneDepthSampler;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 SceneDepthSize;
};

//#frame

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

const float RADIUS = 0.5;
const float STRENGTH = 1.2;

// the last pixel of the depths, the view's lower left pixel and the way from one to the next, all one block deep
ivec2 last;
vec2 corner, onward;

// a point stands in the middle of the pixel its depth belongs to, so that flat ground comes out flat
vec3 pointAt(ivec2 at) {
    at = clamp(at, ivec2(0), last);
    float z = linearDepth(texelFetch(SceneDepthSampler, at, 0).r);
    return vec3((vec2(at) * onward + corner) * z, -z);
}

// the distance goes along with the shading in two channels, so that the blur reads one image
vec3 withDepth(float ao, float d) {
    float near = sqrt(clamp(linearDepth(d) / 1024.0, 0.0, 1.0)) * 255.0;
    return vec3(ao, floor(near) / 255.0, fract(near));
}

void main() {
    // no shading while creases are left plain
    if (Passes.z < 0.5) {
        fragColor = vec4(1.0);
        return;
    }
    ivec2 at = ivec2(texCoord * SceneDepthSize);
    float d = texelFetch(SceneDepthSampler, at, 0).r;
    // nothing is shaded in lava, where nothing shows through it
    if (isSky(d) || Looks.w > 1.5) {
        fragColor = vec4(withDepth(1.0, d), 1.0);
        return;
    }

    vec2 texel = 1.0 / SceneDepthSize;
    last = ivec2(SceneDepthSize) - 1;
    onward = texel * 2.0 / Proj.xy;
    corner = (texel - 1.0) / Proj.xy;
    vec3 p = pointAt(at);
    float span = RADIUS * Proj.x * 0.5 / (-p.z * texel.x);
    float shown = smoothstep(1.0, 3.0, span) * (1.0 - smoothstep(TimeFog.y * 0.45, TimeFog.y * 0.8, -p.z));
    if (shown <= 0.0) {
        fragColor = vec4(withDepth(1.0, d), 1.0);
        return;
    }
    vec3 pr = pointAt(at + ivec2(2, 0));
    vec3 pl = pointAt(at - ivec2(2, 0));
    vec3 pu = pointAt(at + ivec2(0, 2));
    vec3 pd = pointAt(at - ivec2(0, 2));
    // at the rim of the picture only the side within it counts
    vec3 dx = at.x < 2 || at.x + 2 <= last.x && abs(pr.z - p.z) < abs(p.z - pl.z) ? pr - p : p - pl;
    vec3 dy = at.y < 2 || at.y + 2 <= last.y && abs(pu.z - p.z) < abs(p.z - pd.z) ? pu - p : p - pd;
    vec3 n = normalize(cross(dx, dy));

    float r = clamp(RADIUS * Proj.x * 0.5 / -p.z, texel.x * 3.0, 0.06);
    float spin = grain(gl_FragCoord.xy) * 6.2831853;
    float r2 = RADIUS * RADIUS;
    float occ = 0.0;
    for (int i = 0; i < 6; i++) {
        float fi = float(i);
        float a = spin + fi * 2.3999632;
        vec2 off = vec2(cos(a), sin(a) * Sun.w) * (r * sqrt((fi + 0.5) / 6.0));
        vec3 v = pointAt(ivec2(floor((texCoord + off) * SceneDepthSize))) - p;
        float dist2 = dot(v, v);
        occ += max(dot(v, n) * inversesqrt(dist2 + 0.0001) - 0.12, 0.0) * max(1.0 - dist2 / r2, 0.0);
    }

    float ao = mix(1.0, clamp(1.0 - STRENGTH * occ / 6.0, 0.0, 1.0), shown);
    fragColor = vec4(withDepth(ao, d), 1.0);
}