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

vec3 viewAt(vec2 uv) {
    return viewAt(uv, texture(SceneDepthSampler, uv).r);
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
    float d = texture(SceneDepthSampler, texCoord).r;
    // nothing is shaded in lava, where nothing shows through it
    if (isSky(d) || Looks.w > 1.5) {
        fragColor = vec4(withDepth(1.0, d), 1.0);
        return;
    }

    vec2 texel = 1.0 / SceneDepthSize;
    vec3 p = viewAt(texCoord, d);
    float span = RADIUS * Proj.x * 0.5 / (-p.z * texel.x);
    float shown = smoothstep(1.0, 3.0, span) * (1.0 - smoothstep(TimeFog.y * 0.45, TimeFog.y * 0.8, -p.z));
    if (shown <= 0.0) {
        fragColor = vec4(withDepth(1.0, d), 1.0);
        return;
    }
    vec2 sx = vec2(texel.x * 2.0, 0.0);
    vec2 sy = vec2(0.0, texel.y * 2.0);
    vec3 pr = viewAt(texCoord + sx);
    vec3 pl = viewAt(texCoord - sx);
    vec3 pu = viewAt(texCoord + sy);
    vec3 pd = viewAt(texCoord - sy);
    vec3 dx = abs(pr.z - p.z) < abs(p.z - pl.z) ? pr - p : p - pl;
    vec3 dy = abs(pu.z - p.z) < abs(p.z - pd.z) ? pu - p : p - pd;
    vec3 n = normalize(cross(dx, dy));

    float r = clamp(RADIUS * Proj.x * 0.5 / -p.z, texel.x * 3.0, 0.06);
    float spin = grain(gl_FragCoord.xy) * 6.2831853;
    float r2 = RADIUS * RADIUS;
    float occ = 0.0;
    for (int i = 0; i < 6; i++) {
        float fi = float(i);
        float a = spin + fi * 2.3999632;
        vec2 off = vec2(cos(a), sin(a) * Sun.w) * (r * sqrt((fi + 0.5) / 6.0));
        vec3 v = viewAt(texCoord + off) - p;
        float dist2 = dot(v, v);
        occ += max(dot(v, n) * inversesqrt(dist2 + 0.0001) - 0.12, 0.0) * max(1.0 - dist2 / r2, 0.0);
    }

    float ao = mix(1.0, clamp(1.0 - STRENGTH * occ / 6.0, 0.0, 1.0), shown);
    fragColor = vec4(withDepth(ao, d), 1.0);
}