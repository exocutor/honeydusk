#version 330
#extension GL_ARB_separate_shader_objects : require

// where each place of the small picture was in the last frame, and how far what was gathered there still holds
uniform sampler2D WorldSampler;
uniform sampler2D WorldDepthSampler;
uniform sampler2D BeforeSampler;
uniform sampler2D BeforeDepthSampler;

//#past

//#sway

layout(location = 0) in vec2 texCoord;
// the way back in pixels of the screen, how tightly the past is held to what is seen now, how much of it stays
layout(location = 0) out vec4 fragColor;

// the land marks what the wind moves with less than this, what is drawn over the land and all else has more
const float FOLLOWED = 0.08;

// where leaves and plants were before the wind moved them on, the mark tells which of them it is
vec3 swayed(vec3 place, float mark) {
    float shown = (1.0 - smoothstep(32.0, 68.0, length(place))) * WindThen.z;
    if (shown <= 0.0) return place;
    vec2 spot = place.xz + Wind.zw;
    float gust = honeyduskGusts(spot, Gust.xyz), blew = honeyduskGusts(spot, GustThen.xyz);
    if (mark > 0.05) {
        float height = place.y + WindThen.w;
        return place - (honeyduskLeaf(spot, height, Gust.w, Wind.xy, gust) - honeyduskLeaf(spot, height, GustThen.w, WindThen.xy, blew)) * shown;
    }
    vec2 bow = honeyduskStem(spot, Gust.w, Wind.xy, gust, 1.0) * shown, bowed = honeyduskStem(spot, GustThen.w, WindThen.xy, blew, 1.0) * shown;
    return place - vec3(bow.x - bowed.x, (dot(bowed, bowed) - dot(bow, bow)) * 0.6, bow.y - bowed.y) * mark / 0.04;
}

// where what belongs to a moving body was, or the place itself
vec3 walked(vec3 place) {
    vec3 found = place;
    float best = 1.0e9;
    for (int i = 0; i < int(Keep.y + 0.5); i++) {
        vec4 middle = Bodies[i * 3], size = Bodies[i * 3 + 1];
        vec3 off = place - middle.xyz;
        float far = dot(off, off);
        if (far > best || any(greaterThan(abs(off), size.xyz))) continue;
        best = far;
        found = middle.xyz + vec3(off.x * middle.w - off.z * size.w, off.y, off.x * size.w + off.z * middle.w) - Bodies[i * 3 + 2].xyz;
    }
    return found;
}

void main() {
    #define DEPTH(right, up) textureOffset(WorldDepthSampler, texCoord, ivec2(right, up)).r
    float depth = DEPTH(0, 0);
    vec4 around = vec4(DEPTH(-1, 0), DEPTH(1, 0), DEPTH(0, -1), DEPTH(0, 1)) * Depth.x + Depth.y;
    float own = depth * Depth.x + Depth.y, front = own;
    vec2 spot = vec2(0.0), rise = abs(around.xz - around.yw), bend = abs(around.xz + around.yw - 2.0 * own);
    float slope = max(rise.x, rise.y) * 0.5, whole = 1.0, mark = texture(WorldSampler, texCoord).a;
    // where a nearer surface ends, its edge goes its way
    if (max(bend.x, bend.y) > own * 0.04) {
        if (around.x > front) { front = around.x; spot = vec2(-1.0, 0.0); }
        if (around.y > front) { front = around.y; spot = vec2(1.0, 0.0); }
        if (around.z > front) { front = around.z; spot = vec2(0.0, -1.0); }
        if (around.w > front) { front = around.w; spot = vec2(0.0, 1.0); }
        slope = whole = 0.0;
        depth = (front - Depth.y) / Depth.x;
        mark = max(mark, texture(WorldSampler, texCoord + spot * Size.zw).a);
    }
    vec2 from = texCoord + (spot - Shift.xy) * Size.zw;
    vec4 seen = vec4(from * 2.0 - 1.0, Depth.z > 0.5 ? depth : depth * 2.0 - 1.0, 1.0), was;
    if (mark > 0.0) {
        vec4 place = Place * seen;
        place.xyz /= place.w;
        was = Before * vec4(mark < FOLLOWED ? swayed(place.xyz, mark) : walked(place.xyz), 1.0);
    } else {
        was = Back * seen / front;
    }
    vec2 to = was.xy / was.w * 0.5 + 0.5;
    if (Keep.x < 0.5 || was.w <= 0.0 || any(greaterThan(abs(to - 0.5), vec2(0.5)))) {
        fragColor = vec4(0.0);
        return;
    }
    // what stood there in the last frame must have been as far away as this place was
    vec2 there = to / Size.zw + Shift.zw, corner = (floor(there - 0.5) + 0.5) * Size.zw;
    #define THEN(right, up) textureOffset(BeforeDepthSampler, corner, ivec2(right, up)).r
    vec4 then = vec4(THEN(0, 0), THEN(1, 0), THEN(0, 1), THEN(1, 1)) * Depth.x + Depth.y;
    float least = min(min(then.x, then.y), min(then.z, then.w)), most = max(max(then.x, then.y), max(then.z, then.w));
    float expected = 1.0 / was.w, spare = expected * 0.04 + slope;
    // what was drawn over this place now or then has no way of its own
    float marked = texture(BeforeSampler, there * Size.zw).a, held = smoothstep(FOLLOWED, 0.25, max(mark, marked));
    // what came or went since then, like rain, takes the past along, at the edges of things their depth tells it
    float stays = 1.0 - whole * smoothstep(0.05, 0.2, abs(mark - marked));
    fragColor = vec4((to - from) * Keep.zw, held, least - spare <= expected && expected <= most + spare ? stays : 0.0);
}
