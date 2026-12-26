#version 330
#extension GL_ARB_separate_shader_objects : require

// adds this frame's small picture to what the frames before it have gathered at the screen's size
uniform sampler2D WorldSampler;
uniform sampler2D WaySampler;
uniform sampler2D PastSampler;

//#past

// the color, then how much was gathered here
layout(location = 0) out vec4 fragColor;

const vec3 LUMA = vec3(0.25, 0.5, 0.25);
// how much is gathered at most: where nothing moves, where the camera moves, where something moves by itself
const float STILL = 14.0, MOVING = 1.0, HELD = 3.0;

void main() {
    vec2 place = gl_FragCoord.xy * Size.xy + Shift.xy, off = floor(place) + 0.5 - place;
    vec4 way = texelFetch(WaySampler, ivec2(place), 0);
    // the four small pixels around this place, the nearest of them is its own
    ivec2 corner = ivec2(floor(place - 0.5)), last = textureSize(WorldSampler, 0) - 1;
    #define TAP(right, up) texelFetch(WorldSampler, clamp(corner + ivec2(right, up), ivec2(0), last), 0).rgb
    vec3 a = TAP(0, 0), b = TAP(1, 0), c = TAP(0, 1), d = TAP(1, 1), own = off.y < 0.0 ? off.x < 0.0 ? a : b : off.x < 0.0 ? c : d;
    vec2 between = fract(place - 0.5);
    vec3 soft = mix(mix(a, b, between.x), mix(c, d, between.x), between.y);

    vec3 past = own;
    float kept = 0.0, sharp = 1.4, passing = 0.0;
    if (way.w > 0.0) {
        vec3 dark = min(min(a, b), min(c, d)), bright = max(max(a, b), max(c, d)), wide = bright - dark;
        float span = dot(wide, LUMA) * 0.36, gathered, changed, pace = min(1.0, dot(way.xy, way.xy) * 4.0);
        // what changed as a whole is taken anew: light, a block put there, a picture that moves
        if (pace < 1.0e-4) {
            vec4 there = texelFetch(PastSampler, ivec2(gl_FragCoord.xy), 0);
            past = there.rgb;
            gathered = there.a;
            changed = smoothstep(0.5, 1.5, max(dot(dark - past, LUMA), dot(past - bright, LUMA)) / (span + 0.05));
        } else {
            // a cubic read of the past in five soft samples
            vec2 one = Size.xy * Size.zw, at = gl_FragCoord.xy + way.xy, whole = floor(at - 0.5) + 0.5, f = at - whole;
            vec2 w0 = f * (-0.5 + f * (1.0 - 0.5 * f)), w3 = f * f * (-0.5 + 0.5 * f), w12 = 1.0 - w0 - w3, w2 = f * (0.5 + f * (2.0 - 1.5 * f));
            vec2 before = (whole - 1.0) * one, middle = (whole + w2 / w12) * one, after = (whole + 2.0) * one;
            vec4 p0 = texture(PastSampler, vec2(middle.x, before.y)), p1 = texture(PastSampler, vec2(before.x, middle.y)), p2 = texture(PastSampler, middle),
                    p3 = texture(PastSampler, vec2(after.x, middle.y)), p4 = texture(PastSampler, vec2(middle.x, after.y));
            vec4 weights = vec4(w12.x * w0.y, w0.x * w12.y, w3.x * w12.y, w12.x * w3.y);
            float centre = w12.x * w12.y;
            past = (p0.rgb * weights.x + p1.rgb * weights.y + p2.rgb * centre + p3.rgb * weights.z + p4.rgb * weights.w) / (dot(weights, vec4(1.0)) + centre);
            gathered = p2.a;
            changed = smoothstep(1.0, 2.0, abs(dot((p0.rgb + p1.rgb + p2.rgb + p3.rgb + p4.rgb) * 0.2 - soft, LUMA)) / (span * 0.8 + 0.025));
        }
        // the past stays near what is seen now where the camera or something else moves
        float held = max(way.z, changed);
        vec3 spare = wide * 0.5 + 0.004 + (1.0 - max(held, pace)) * 4.0, bound = clamp(past, dark - spare, bright + spare);
        float moved = min(1.0, abs(dot(bound - past, LUMA)) / (span + 0.02));
        past = bound;
        passing = moved * held;
        sharp -= 0.7 * pace;
        kept = min(gathered, mix(mix(STILL, MOVING, pace), HELD, held)) * (1.0 - 0.7 * changed) * (1.0 - 0.5 * moved) * way.w;
    }
    vec2 grown = off / Size.xy;
    float near = max(0.02, 1.0 - sharp * dot(grown, grown)), all = near * near;
    // where little was gathered, or something passes, a place asks its neighbors as well, for this frame only
    float asked = max(1.4 - kept * 2.8, passing * 2.0);
    fragColor = vec4((past * kept + own * all + soft * asked) / (kept + all + asked), kept + all);
}
