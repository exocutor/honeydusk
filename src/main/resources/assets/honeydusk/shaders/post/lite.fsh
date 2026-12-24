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
    float time = TimeFog.x;
    float medium = Looks.w;

    float d = texture(SceneDepthSampler, texCoord).r;
    bool sky = isSky(d);
    float away = sky ? TimeFog.y * 2.0 : linearDepth(d);
    vec3 m = Tone.rgb * (1.0 + Lean.rgb * mix(0.45, 1.0, smoothstep(4.0, 48.0, away)));

    if (!sky) {
        vec3 from = (RayStart.xyz + RayAcross.xyz * texCoord.x + RayUp.xyz * texCoord.y) * away;
        // effects thin out as the fog closes over what they fall on
        float clear = clamp(away * RayStart.w - 0.54545455, 0.0, 1.0);
        clear = 1.0 - clear * clear * (3.0 - 2.0 * clear);

        if (Passes.z > 0.5) {
            float shade = texture(AoSampler, texCoord).r;
            if (CloudMap.w != 1.0) shade = pow(shade, CloudMap.w);
            m *= mix(1.0, shade, clear);
        }
        if (Cloud.w > 0.0) {
            float taken = (1.0 - cloudLight(CloudsSampler, from)) * clearOfFog(length(from));
            m *= vec3(1.0) - taken * vec3(1.0, 0.93, 0.8);
        }

        vec3 hue = vec3(0.0);
        float reached = 0.0;
        int lights = dot(from, from) < LightCount.w ? int(LightCount.x + 0.5) : 0;
        for (int i = 0; i < lights; i++) {
            float f = max(0.0, 1.0 - length(LightPlace[i].xyz - from) / LightPlace[i].w);
            f *= f * clear * clear * LightColor[i].a;
            hue += LightColor[i].rgb * f;
            reached += f;
        }
        // the land is lit by the light itself, this is only the glow in its colour
        vec3 added = hue * (LightCount.z * 0.35);
        if (LightCount.y > 0.0) {
            vec3 off = abs(from);
            vec2 edge = clamp(vec2(max(off.x, off.z) - 48.0, (off.y - 22.0) * 1.5) / 12.0, 0.0, 1.0);
            edge = 1.0 - edge * edge * (3.0 - 2.0 * edge);
            float inside = edge.x * edge.y * clear;
            if (inside > 0.0) {
                vec3 air = from + CamPos.xyz;
                vec3 cell = air * 0.5;
                vec2 inLayer = fract(cell.xz / 64.0) * 64.0 + 1.0;
                float level = cell.y - 0.5, low = floor(level);
                ivec2 layers = ivec2(int(low), int(low) + 1) & 31;
                vec2 texel = 1.0 / LightSize;
                vec4 below = texture(LightSampler, (inLayer + vec2(layers.x & 7, layers.x >> 3) * 66.0) * texel);
                vec4 above = texture(LightSampler, (inLayer + vec2(layers.y & 7, layers.y >> 3) * 66.0) * texel);
                vec4 lamp = mix(below, above, level - low);
                if (lamp.a > 0.0) {
                    float breath = 1.0 - Glow.w * 0.12 * (0.5 + 0.5 * sin(time * 1.6 + dot(air, vec3(0.31, 0.19, 0.27))));
                    float arrives = lamp.a * inside * breath;
                    hue += lamp.rgb * arrives;
                    reached += arrives;
                    added += lamp.rgb * (arrives * 0.2 * LightCount.y);
                }
            }
        }
        if (reached > 0.0005) {
            vec3 tint = hue / max(dot(hue, LUMA), 0.0001);
            float share = clamp(reached * 1.3, 0.0, 1.0) * max(LightCount.y, LightCount.z);
            m *= mix(vec3(1.0), tint, 0.32 * share) * (1.0 + added * 0.7);
        }

        if (medium > 0.5 && medium < 1.5) {
            float clarity = GradeColor.w;
            vec3 pw = from + CamPos.xyz;
            vec2 q = vec2(pw.x + pw.y * 0.5, pw.z - pw.y * 0.5) * WRAP;
            float a = sin(q.x * 150.0 + sin(q.y * 110.0 + time * 1.1) * 1.8 + time * 1.5);
            float b = sin(q.y * 170.0 + sin(q.x * 90.0 - time * 1.3) * 1.8 - time * 1.2);
            float caustic = pow(1.0 - abs(a + b) * 0.5, 10.0);
            m *= (1.0 + (0.12 * TimeFog.z + 0.35 * clarity) * caustic * clear) * (1.0 + 0.6 * clarity);
        }
    }

    if (medium > 0.5) {
        float depthFade = sky ? 1.0 : 1.0 - exp(-away * 0.06);
        m *= mix(MediumColor.rgb, MediumDeep.rgb * 1.1, depthFade * 0.25);
    }

    vec2 v = texCoord - 0.5;
    m *= 1.0 - Tone.w * smoothstep(0.1, 0.5, dot(v, v));

    fragColor = vec4(clamp(m, 0.0, 2.0) * 0.5, 0.5);
}
