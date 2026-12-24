#version 330
#extension GL_ARB_separate_shader_objects : require

//#transforms
//#projection
//#airlight

layout(location = 0) in vec3 Position;

// the sky at this corner, and how much it hides of what stands behind it
layout(location = 0) out vec4 skyColor;
// the direction as its share towards the sun, its height, and its shares along and across a storm's way
layout(location = 1) out vec4 skyLook;
// a storm hangs in the clear sky, and the night lies over it
layout(location = 2) out vec3 skyClear;
layout(location = 3) out vec3 skyKept;
layout(location = 4) out vec3 skyAdded;
// where the storm's two edges stand from here, and how far each is torn
layout(location = 5) out vec4 skyEdges;
// the pale strip under the ceiling, the haze before it, a strike's light and the lean of the rain
layout(location = 6) out vec4 skyDeep;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    vec3 look = normalize(Position);
    vec3 haze = ModelOffset, tint = TextureMat[1].rgb;
    vec4 air = TextureMat[0], strike = TextureMat[2], storm = TextureMat[3];
    float opened = abs(TextureMat[1].a), high = max(look.y, 0.0);
    vec2 way = vec2(cos(storm.x), sin(storm.x)), level = look.xz / (length(look.xz) + 0.0001);
    // the haze thins with height, and the clear blue deepens out of it
    vec3 color = mix(ColorModulator.rgb, tint, ColorModulator.a * pow(1.0 - high, 2.4));
    color = mix(color, haze * opened, exp(-high * (6.0 + 5.0 * high)));
    color = honeyduskAirlight(color, look, air);
    float near = 0.5 + 0.5 * dot(level, strike.xy);
    // a strike lights the air on its own side of the sky, over the haze that the far land lies in
    float above = 1.0 - exp(-high * 9.0);
    if (strike.z > 0.001) color += (1.0 - color) * vec3(0.78, 0.82, 1.0) * strike.z * (0.18 + 0.7 * pow(near, 6.0)) * above * exp(-high * 1.6);
    // how dark the night is and how bright its aurora, in one number
    float night = floor(strike.w) / 200.0, aurora = fract(strike.w) / 0.9;
    // below zero where the sky is laid down whole
    float cover = TextureMat[1].a < 0.0 ? 1.0 : smoothstep(0.0, -0.045, look.y);
    vec3 kept = vec3(1.0), added = vec3(0.0);
    if (night > 0.0) {
        added = honeyduskNight(vec3(0.0), look, night, aurora);
        kept = honeyduskNight(vec3(1.0), look, night, aurora) - added;
        // thin banks of mist lie one over the other in the far air
        float round = atan(look.z, look.x), low = high - 0.045 - 0.012 * sin(round * 2.0 + 0.7) - 0.005 * sin(round * 5.0), next = high - 0.1 - 0.016 * sin(round * 3.0 + 2.1);
        added += vec3(0.05, 0.065, 0.09) * night * (exp(-low * low * 6000.0) + 0.6 * exp(-next * next * 3400.0));
        // stars and a low moon sink into the air over the land and into the last light of the sun
        float sunward = 0.5 + 0.5 * dot(look.xy, vec2(-sin(air.x), cos(air.x)));
        cover = max(cover, max(exp(-high * 12.0), min(1.0, air.y * 1.6) * sunward * sunward * exp(-high * 1.6)));
    }
    // under a roof the air the eye itself is in lies far under the land's edge
    float roofed = smoothstep(-0.06, -0.3, look.y) * min(1.0, 1.136 - 1.136 / opened);
    kept *= 1.0 - roofed;
    added = mix(added, haze, roofed);
    skyColor = vec4(color * kept + added, cover);
    skyLook = vec4(dot(look.xy, vec2(-sin(air.x), cos(air.x))), look.y, dot(look.xz, way), dot(look.xz, vec2(-way.y, way.x)));
    skyClear = color;
    skyKept = kept;
    skyAdded = added;
    float at = skyLook.z / (abs(skyLook.z) + high + 0.28), bow = (skyLook.w * skyLook.w / (dot(look.xz, look.xz) + 0.05) - 0.5) * 0.3;
    float ahead = smoothstep(-0.9, -0.35, storm.y) * (1.0 - smoothstep(0.75, 1.2, storm.y)), behind = smoothstep(-1.2, -0.65, storm.z) * (1.0 - smoothstep(0.4, 0.9, storm.z));
    skyEdges = vec4(at + bow * ahead - storm.y, at + bow * behind - storm.z, vec2(ahead, behind) * smoothstep(0.0, 0.16, high));
    skyDeep = vec4(0.6 * smoothstep(-0.6, 0.1, storm.y) * (1.0 - smoothstep(0.75, 1.2, storm.y)) * smoothstep(0.0, 0.15, high) * exp(-(high - 0.1) * (high - 0.1) * 90.0),
            exp(-high * 6.5), strike.z * near * near * near * above, 0.4 * (1.0 - exp(-high * 30.0)));
}
