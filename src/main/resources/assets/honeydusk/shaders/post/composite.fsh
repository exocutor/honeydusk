#version 330
#extension GL_ARB_separate_shader_objects : require

// final world pass, kept close to the plain world image
uniform sampler2D SceneSampler;
uniform sampler2D SceneDepthSampler;
uniform sampler2D BloomSampler;
uniform sampler2D BloomFineSampler;
uniform sampler2D HazeSampler;
uniform sampler2D ShaftsSampler;
uniform sampler2D AoSampler;
uniform sampler2D DofSampler;
uniform sampler2D LightSampler;
uniform sampler2D CloudsSampler;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 SceneSize;
    vec2 SceneDepthSize;
    vec2 BloomSize;
    vec2 BloomFineSize;
    vec2 HazeSize;
    vec2 ShaftsSize;
    vec2 AoSize;
    vec2 DofSize;
    vec2 LightSize;
    vec2 CloudsSize;
};

//#frame

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

const vec3 LUMA = vec3(0.2126, 0.7152, 0.0722);
const float WHITE = 0.96;
// caustic patterns repeat every 256 blocks, matching the wrapped camera position
const float WRAP = 6.2831853 / 256.0;
// share of the glow that the finest bloom level adds itself
const float FINE_WEIGHT = 0.16;

float lumaOf(vec3 c) {
    return dot(c, vec3(0.299, 0.587, 0.114));
}

// the scene at a point, with its edges smoothed
vec3 sceneAt(vec2 uv, float z) {
    vec3 m = texture(SceneSampler, uv).rgb;
    if (abs(Looks.z - 1.0) > 0.5) return m;
    vec2 texel = 1.0 / SceneSize;
    float lM = lumaOf(m);
    float lNW = lumaOf(texture(SceneSampler, uv + vec2(-0.5, 0.5) * texel).rgb);
    float lNE = lumaOf(texture(SceneSampler, uv + vec2(0.5, 0.5) * texel).rgb);
    float lSW = lumaOf(texture(SceneSampler, uv + vec2(-0.5, -0.5) * texel).rgb);
    float lSE = lumaOf(texture(SceneSampler, uv + vec2(0.5, -0.5) * texel).rgb);
    float lMin = min(lM, min(min(lNW, lNE), min(lSW, lSE)));
    float lMax = max(lM, max(max(lNW, lNE), max(lSW, lSE)));
    if (lMax - lMin < max(0.05, lMax * 0.18)) return m;

    float amount = smoothstep(10.0, 28.0, z);
    if (amount < 1.0) {
        float zx = linearDepth(texture(SceneDepthSampler, uv + vec2(texel.x, 0.0)).r);
        float zy = linearDepth(texture(SceneDepthSampler, uv + vec2(0.0, texel.y)).r);
        float jump = max(abs(zx - z), abs(zy - z)) / max(min(z, min(zx, zy)), 0.05);
        amount = max(amount, smoothstep(0.04, 0.12, jump));
    }
    if (amount <= 0.0) return m;

    vec2 dir = vec2(-((lNW + lNE) - (lSW + lSE)), (lNW + lSW) - (lNE + lSE));
    float reduce = max((lNW + lNE + lSW + lSE) * 0.03125, 0.0078125);
    float scale = 1.0 / (min(abs(dir.x), abs(dir.y)) + reduce);
    dir = clamp(dir * scale, vec2(-6.0), vec2(6.0)) * texel;
    vec3 two = (texture(SceneSampler, uv - dir * 0.1667).rgb + texture(SceneSampler, uv + dir * 0.1667).rgb) * 0.5;
    vec3 four = two * 0.5 + 0.25 * (texture(SceneSampler, uv - dir * 0.5).rgb + texture(SceneSampler, uv + dir * 0.5).rgb);
    float lFour = lumaOf(four);
    vec3 soft = (lFour < lMin || lFour > lMax) ? two : four;
    return mix(m, soft, amount);
}

void main() {
    vec2 texel = 1.0 / SceneSize;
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

    vec2 uv = texCoord;
    float heat = Looks.y;
    if (heat > 0.0) {
        float reach = smoothstep(1.5, 24.0, z0);
        vec2 wave = vec2(sin(texCoord.y * 140.0 + time * 3.7 + sin(texCoord.x * 37.0 + time * 1.3)),
                cos(texCoord.x * 115.0 - time * 3.1 + sin(texCoord.y * 29.0 - time * 1.9)));
        uv += wave * vec2(texel.x / texel.y, 1.0) * (0.0011 * heat * reach);
    }

    vec3 c = sceneAt(uv, sky ? fogFar * 2.0 : z0);

    if (Passes.w > 0.5) {
        float focus = linearDepth(texture(SceneDepthSampler, vec2(0.5, 0.5)).r);
        float coc = clamp((abs(z0 - focus) / (focus * 0.5 + 6.0) - 0.15) * (Passes.w - 1.0), 0.0, 1.0);
        vec2 h = texel * 3.0;
        vec3 blur = texture(DofSampler, uv + vec2(h.x, h.y)).rgb;
        blur += texture(DofSampler, uv + vec2(-h.x, h.y)).rgb;
        blur += texture(DofSampler, uv + vec2(h.x, -h.y)).rgb;
        blur += texture(DofSampler, uv + vec2(-h.x, -h.y)).rgb;
        c = mix(c, blur * 0.25, coc * 0.85);
    }

    if (Passes.z > 0.5 && !sky) {
        float ao = texture(AoSampler, texCoord).r;
        c *= mix(1.0, pow(ao, CloudMap.w), 1.0 - fog);
    }
    if (Cloud.w > 0.0 && !sky) {
        vec3 shaded = viewToWorld * viewAt(texCoord, d0);
        float taken = (1.0 - cloudLight(CloudsSampler, shaded)) * clearOfFog(length(shaded));
        c *= vec3(1.0) - taken * vec3(1.0, 0.93, 0.8);
    }

    // lights
    if (!sky && (LightCount.x > 0.5 || LightCount.y > 0.0)) {
        vec3 from = viewToWorld * viewAt(texCoord, d0);
        vec3 added = vec3(0.0);
        vec3 hue = vec3(0.0);
        float reached = 0.0;
        int lights = dot(from, from) < LightCount.w ? int(LightCount.x + 0.5) : 0;
        for (int i = 0; i < lights; i++) {
            float f = max(0.0, 1.0 - length(LightPlace[i].xyz - from) / LightPlace[i].w) * (1.0 - fog);
            f *= f;
            // the land is lit by the light itself, this is only the glow in its colour
            added += LightColor[i].rgb * (f * LightColor[i].a * LightCount.z * 0.35);
            hue += LightColor[i].rgb * (f * LightColor[i].a);
            reached += f * LightColor[i].a;
        }
        float inside = LightCount.y > 0.0
                ? (1.0 - smoothstep(48.0, 60.0, max(abs(from.x), abs(from.z)))) * (1.0 - smoothstep(22.0, 30.0, abs(from.y))) : 0.0;
        if (inside > 0.0) {
            vec3 cell = (from + CamPos.xyz) * 0.5;
            vec2 inLayer = fract(cell.xz / 64.0) * 64.0 + 1.0;
            float level = cell.y - 0.5;
            float low = mod(floor(level), 32.0), high = mod(low + 1.0, 32.0);
            vec4 below = texture(LightSampler, (inLayer + vec2(mod(low, 8.0), floor(low / 8.0)) * 66.0) / LightSize);
            vec4 above = texture(LightSampler, (inLayer + vec2(mod(high, 8.0), floor(high / 8.0)) * 66.0) / LightSize);
            vec4 lamp = mix(below, above, fract(level));
            // the light of lamps breathes: a slow swell passing through the air
            vec3 air = from + CamPos.xyz;
            float breath = 1.0 - Glow.w * 0.12 * (0.5 + 0.5 * sin(time * 1.6 + air.x * 0.31 + air.z * 0.27 + air.y * 0.19));
            // light does not colour the fog: it thins out as the fog closes over what it falls on
            float arrives = lamp.a * inside * breath * (1.0 - fog);
            hue += lamp.rgb * arrives;
            reached += arrives;
            // a lamp set in the world also gives some light of its own colour, as a carried one does
            added += lamp.rgb * (arrives * 0.2 * LightCount.y);
        }
        float l = dot(c, LUMA);
        if (reached > 0.0005) {
            vec3 tint = hue / max(dot(hue, LUMA), 0.0001);
            float share = clamp(reached * 1.3, 0.0, 1.0) * max(LightCount.y, LightCount.z) * (1.0 - smoothstep(0.55, 1.0, l));
            c *= mix(vec3(1.0), tint, 0.36 * share);
        }
        vec3 body = c / (l + 0.045);
        float room = 1.0 - smoothstep(0.2, 0.85, l);
        c += body * added * (0.42 * room * room);
    }

    if (medium > 0.5 && medium < 1.5 && !sky) {
        vec3 pw = viewToWorld * viewAt(texCoord, d0) + CamPos.xyz;
        vec2 q = vec2(pw.x + pw.y * 0.5, pw.z - pw.y * 0.5) * WRAP;
        float a = sin(q.x * 150.0 + sin(q.y * 110.0 + time * 1.1) * 1.8 + time * 1.5);
        float b = sin(q.y * 170.0 + sin(q.x * 90.0 - time * 1.3) * 1.8 - time * 1.2);
        float caustic = pow(1.0 - abs(a + b) * 0.5, 10.0);
        c *= 1.0 + (0.12 * skyExposure + 0.35 * clarity) * caustic * (1.0 - fog);
        c = c * (1.0 + 1.5 * clarity) + MediumDeep.rgb * (0.3 * clarity);
    }

    vec3 x = min(c, vec3(1.0)) * WHITE;
    vec3 hdr = x / (1.0 - x);
    float room = 1.0 - 0.85 * smoothstep(0.5, 0.95, max(c.r, max(c.g, c.b)));
    if (Passes.x > 0.5) {
        float bloomReach = Glow.y + Glow.z;
        float reach = sky ? 1.0 : 1.0 - smoothstep(bloomReach, bloomReach + 16.0, z0);
        // the glow: its finest level at its own weight, and the wider ones already summed
        vec3 glow = texture(BloomFineSampler, texCoord).rgb * FINE_WEIGHT + texture(BloomSampler, texCoord).rgb;
        hdr += glow * (ShaftColor.w * reach * room);
        hdr += texture(HazeSampler, texCoord).rgb * (MediumDeep.w * room * smoothstep(3.0, fogFar * 0.6, z0));
    }
    if (Passes.y > 0.5) {
        hdr += texture(ShaftsSampler, texCoord).r * ShaftColor.rgb;
    }
    vec3 col = hdr / (1.0 + hdr) / WHITE;

    if (Looks.x > 0.5) {
        float l = dot(col, LUMA);
        float shadow = 1.0 - smoothstep(0.0, 0.45, l);
        float high = smoothstep(0.45, 1.0, l);
        col *= mix(vec3(1.0), ShadowTint.rgb, shadow) * mix(vec3(1.0), HighTint.rgb, high);
        col = mix(vec3(dot(col, LUMA)), col, SkyColor.w);

        if (ShadowTint.w > 0.0) {
            vec3 tint = GradeColor.rgb / max(dot(GradeColor.rgb, LUMA), 0.05);
            float g = ShadowTint.w * mix(0.45, 1.0, smoothstep(4.0, 48.0, z0)) * (1.0 - smoothstep(0.55, 0.95, dot(col, LUMA)));
            col = mix(col, col * tint, g);
        }

        // vibrance: muted colours gain saturation, already vivid ones stay as they are
        if (HighTint.w > 0.0) {
            float hi = max(col.r, max(col.g, col.b));
            float sat = (hi - min(col.r, min(col.g, col.b))) / max(hi, 0.0001);
            col = mix(vec3(dot(col, LUMA)), col, 1.0 + HighTint.w * (1.0 - sat));
        }
    }

    if (medium > 0.5) {
        float depthFade = sky ? 1.0 : 1.0 - exp(-z0 * 0.06);
        float l = dot(col, LUMA);
        col = mix(col * MediumColor.rgb, MediumDeep.rgb * (0.5 + 0.7 * l), depthFade * 0.25);
        if (medium < 1.5 && clarity > 0.0) {
            vec3 pr = sky ? normalize(vec3((texCoord * 2.0 - 1.0) / Proj.xy, -1.0)) * 40.0 : viewAt(texCoord, d0);
            float reach = min(length(pr), 32.0);
            vec3 dirW = viewToWorld * normalize(pr);
            vec3 down = normalize(vec3(SunDir.x * 0.7, max(SunDir.y, 0.3), SunDir.z * 0.7));
            float sunUp = smoothstep(0.02, 0.35, SunDir.y) * skyExposure;
            vec3 across = normalize(cross(down, vec3(0.0, 0.0, 1.0)));
            vec3 along = cross(down, across);
            float jitter = grain(gl_FragCoord.xy);
            float beams = 0.0;
            for (int i = 0; i < 8; i++) {
                float s = (float(i) + jitter) * 0.125 * reach;
                vec3 p = CamPos.xyz + dirW * s;
                float a = dot(p, across);
                float b = dot(p, along);
                float sheet = sin(a * 1.7 + sin(b * 0.6 + time * 0.5) * 1.3 + time * 0.35);
                float under = max(MediumColor.w - dirW.y * s, 0.0);
                beams += pow(max(sheet, 0.0), 6.0) * exp(-under * 0.12 - s * 0.03);
            }
            col += ShaftColor.rgb / max(max(ShaftColor.r, max(ShaftColor.g, ShaftColor.b)), 0.001) * vec3(0.6, 0.62, 0.5) * (beams * 0.3 * clarity * sunUp);
        }
    }

    if (Looks.x > 0.5) {
        vec2 v = texCoord - 0.5;
        col *= 1.0 - FogColor.w * smoothstep(0.1, 0.5, dot(v, v));
    }

    col += (grain(gl_FragCoord.xy) - 0.5) / 255.0;
    col = clamp(col, 0.0, 1.0);
    fragColor = vec4(col, Looks.z > 1.5 ? texture(SceneSampler, texCoord).a : 1.0);
}