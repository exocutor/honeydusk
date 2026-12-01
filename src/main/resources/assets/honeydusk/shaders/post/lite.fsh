#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D SceneDepthSampler;
uniform sampler2D AoSampler;
uniform sampler2D LightSampler;
uniform sampler2D CloudsSampler;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 SceneDepthSize;
    vec2 AoSize;
    vec2 LightSize;
    vec2 CloudsSize;
};

//#frame

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

const vec3 LUMA = vec3(0.2126, 0.7152, 0.0722);
// caustic patterns repeat every 256 blocks, matching the wrapped camera position
const float WRAP = 6.2831853 / 256.0;

void main() {
    mat3 viewToWorld = mat3(ViewToWorldX.xyz, ViewToWorldY.xyz, ViewToWorldZ.xyz);
    float time = TimeFog.x;
    float fogFar = TimeFog.y;
    float skyExposure = TimeFog.z;
    float medium = Looks.w;
    float clarity = medium > 0.5 && medium < 1.5 ? GradeColor.w : 0.0;

    float d0 = texture(SceneDepthSampler, texCoord).r;
    bool sky = isSky(d0);
    float z0 = sky ? fogFar * 2.0 : linearDepth(d0);
    float fog = smoothstep(fogFar * 0.3, fogFar * 0.85, z0);

    // a little lift makes up for the vibrance the full pipeline gives
    vec3 m = vec3(1.04);

    if (Passes.z > 0.5 && !sky) {
        m *= mix(1.0, pow(texture(AoSampler, texCoord).r, CloudMap.w), 1.0 - fog);
    }
    if (Cloud.w > 0.0 && !sky) {
        vec3 shaded = viewToWorld * viewAt(texCoord, d0);
        float taken = (1.0 - cloudLight(CloudsSampler, shaded)) * clearOfFog(length(shaded));
        m *= vec3(1.0) - taken * vec3(1.0, 0.93, 0.8);
    }

    if (!sky && (LightCount.x > 0.5 || LightCount.y > 0.0)) {
        vec3 from = viewToWorld * viewAt(texCoord, d0);
        vec3 added = vec3(0.0);
        vec3 hue = vec3(0.0);
        float reached = 0.0;
        int lights = int(LightCount.x + 0.5);
        for (int i = 0; i < lights; i++) {
            float f = max(0.0, 1.0 - length(LightPlace[i].xyz - from) / LightPlace[i].w) * (1.0 - fog);
            f *= f * (1.0 - Glow.w * 0.07 * (1.0 + sin(time * 9.0 + float(i) * 2.4) * sin(time * 5.3 + float(i))));
            added += LightColor[i].rgb * (f * LightColor[i].a * LightCount.z);
            hue += LightColor[i].rgb * (f * LightColor[i].a);
            reached += f * LightColor[i].a;
        }
        float inside = LightCount.y > 0.0
                ? (1.0 - smoothstep(48.0, 60.0, max(abs(from.x), abs(from.z)))) * (1.0 - smoothstep(22.0, 30.0, abs(from.y))) : 0.0;
        if (inside > 0.0) {
            vec3 cell = (from + CamPos.xyz) * 0.5;
            vec2 inLayer = clamp(fract(cell.xz / 64.0) * 64.0, 0.5, 63.5);
            float level = cell.y - 0.5;
            float low = mod(floor(level), 32.0), high = mod(low + 1.0, 32.0);
            vec4 below = texture(LightSampler, (inLayer + vec2(mod(low, 8.0), floor(low / 8.0)) * 64.0) / LightSize);
            vec4 above = texture(LightSampler, (inLayer + vec2(mod(high, 8.0), floor(high / 8.0)) * 64.0) / LightSize);
            vec4 lamp = mix(below, above, fract(level));
            vec3 air = from + CamPos.xyz;
            float breath = 1.0 - Glow.w * 0.12 * (0.5 + 0.5 * sin(time * 1.6 + air.x * 0.31 + air.z * 0.27 + air.y * 0.19));
            // light does not colour the fog: it thins out as the fog closes over what it falls on
            float arrives = lamp.a * inside * breath * (1.0 - fog);
            hue += lamp.rgb * arrives;
            reached += arrives;
            added += lamp.rgb * (arrives * 0.2 * LightCount.y);
        }
        if (reached > 0.0005) {
            vec3 tint = hue / max(dot(hue, LUMA), 0.0001);
            float share = clamp(reached * 1.3, 0.0, 1.0) * max(LightCount.y, LightCount.z);
            m *= mix(vec3(1.0), tint, 0.32 * share);
        }
        m *= 1.0 + added * 0.7;
    }

    if (medium > 0.5 && medium < 1.5 && !sky) {
        vec3 pw = viewToWorld * viewAt(texCoord, d0) + CamPos.xyz;
        vec2 q = vec2(pw.x + pw.y * 0.5, pw.z - pw.y * 0.5) * WRAP;
        float a = sin(q.x * 150.0 + sin(q.y * 110.0 + time * 1.1) * 1.8 + time * 1.5);
        float b = sin(q.y * 170.0 + sin(q.x * 90.0 - time * 1.3) * 1.8 - time * 1.2);
        float caustic = pow(1.0 - abs(a + b) * 0.5, 10.0);
        m *= (1.0 + (0.12 * skyExposure + 0.35 * clarity) * caustic * (1.0 - fog)) * (1.0 + 0.6 * clarity);
    }

    if (Looks.x > 0.5) {
        m *= mix(ShadowTint.rgb, HighTint.rgb, 0.5);
        if (ShadowTint.w > 0.0) {
            vec3 tint = GradeColor.rgb / max(dot(GradeColor.rgb, LUMA), 0.05);
            m = mix(m, m * tint, ShadowTint.w * 0.6 * mix(0.45, 1.0, smoothstep(4.0, 48.0, z0)));
        }
    }

    if (medium > 0.5) {
        float depthFade = sky ? 1.0 : 1.0 - exp(-z0 * 0.06);
        m *= mix(MediumColor.rgb, MediumDeep.rgb * 1.1, depthFade * 0.25);
    }

    if (Looks.x > 0.5) {
        vec2 v = texCoord - 0.5;
        m *= 1.0 - FogColor.w * smoothstep(0.1, 0.5, dot(v, v));
    }

    fragColor = vec4(clamp(m, 0.0, 2.0) * 0.5, 0.5);
}
