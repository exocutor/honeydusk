// smooth noise over a map of 256 cells, with lumps of two cells to the power of size
float honeyduskSoft(ivec2 at, int size) {
    ivec2 low = at >> size, next = (low + 1) & (255 >> size);
    vec2 part = vec2(at - (low << size)) * exp2(-float(size));
    part = part * part * (3.0 - 2.0 * part);
    vec4 corners = fract(sin(vec2(low.x, next.x).xyxy * 12.9898 + vec2(low.y, next.y).xxyy * 78.233 + float(size)) * 43758.547);
    vec2 across = mix(corners.xz, corners.yw, part.x);
    return mix(across.x, across.y, part.y);
}

// how thick the cloud hangs over a corner of its cells, told by the corner's place on the cloud map
float honeyduskThick(ivec2 corner, bool upper) {
    corner = (corner + 256) & 255;
    return smoothstep(0.2, 0.8, upper ? honeyduskSoft(corner, 1) : honeyduskSoft(corner, 3) * 0.6 + honeyduskSoft(corner, 2) * 0.4);
}

// how much darker than its top the game draws a cloud's side
float honeyduskShade(int side) { return side == 1 ? 0.0 : side == 0 ? 0.3 : side < 4 ? 0.2 : 0.1; }

// what the sun, the moon or a flash makes of a cloud's side. at: the corner within its cell, brim: whether the cell looks out of its cloud towards the light, storm: how deep a storm has made the clouds
vec3 honeyduskCloudlight(vec3 color, vec3 look, int side, vec3 at, float shade, float thick, bool brim, float storm, bool upper) {
    if (HoneyduskSun < 0.0) return color;
    float flash = floor(HoneyduskSun / 4194304.0), rest = HoneyduskSun - flash * 4194304.0;
    float strength = floor(rest / 2048.0), turn = rest * 0.0030679616;
    // the game's grey turned to the blue of a lit sky
    color *= 1.0 + shade * (vec3(0.0, 0.35, 1.0) + shade * vec3(1.9, 1.7, 1.1));
    // a floor is dark where its cloud hangs thick, and the sides clear from the floor to the top
    vec3 floored = mix(mix(vec3(1.1), vec3(0.7, 0.75, 0.82), thick), mix(vec3(0.86, 0.88, 0.92), vec3(0.44, 0.48, 0.55), thick), storm);
    if (upper) color *= mix(vec3(1.02), vec3(0.86, 0.9, 0.95), thick);
    else if (side != 1) color *= side == 0 ? floored : mix(floored * 0.9, vec3(1.1 - 0.26 * storm), at.y);
    vec2 stands = vec2(-sin(turn), cos(turn));
    if (flash > 0.5) {
        // the flash burns inside: some of the cloud lets it through and some stands dark before it
        float toward = 0.5 + 0.5 * dot(look.xz, vec2(stands.y, -stands.x)) / (length(look.xz) + 0.001);
        float lit = strength / 2047.0 * (0.12 + 0.88 * toward * toward * toward) * (0.2 + (1.0 - thick) * (1.0 - thick));
        return color + (1.0 - color) * vec3(0.8, 0.85, 1.0) * min(1.0, lit * 1.25);
    }
    strength = (strength - 1024.0) / 1023.0;
    float light = abs(strength), day = clamp(stands.y * 4.0, 0.0, 1.0);
    // the sun, or the moon across from it
    if (strength <= 0.001 && stands.y <= 0.0) stands = -stands;
    float edge = brim && (at.x > 0.5) == (stands.x > 0.0) ? 1.0 - 0.9 * storm : 0.0;
    // by day the outlines towards the sun shine
    color += (1.0 - color) * edge * 0.75 * day * (1.0 - light);
    if (light < 0.002) return color;
    float toward = max(dot(look.xy, stands) / length(look), 0.0);
    float caught = max(side == 0 ? -stands.y : side == 1 ? stands.y : side < 4 ? 0.0 : side == 4 ? -stands.x : stands.x, 0.0);
    // light comes through the clouds that stand before it
    float through = toward * toward * toward;
    if (strength < 0.0) return color + (1.0 - color) * vec3(0.3, 0.38, 0.6) * light * (0.12 + 0.55 * caught + 0.5 * edge + 0.5 * through * through);
    // they still burn for a while after the land has gone dark
    float bright = 0.5 + 0.5 * max(color.r, max(color.g, color.b));
    // under a sun at the land's edge the floors burn too where they are thin, and the high veils most of all
    if (upper) caught = 0.85 - 0.45 * thick;
    else if (side == 0) caught = (0.62 - 0.5 * abs(stands.y)) * (1.15 - 0.95 * thick);
    float burns = clamp(caught * 0.85 + through * (0.85 - 0.5 * thick) + edge * 0.7, 0.0, 1.0);
    vec3 ember = mix(vec3(0.6, 0.47, 0.66), vec3(0.4, 0.36, 0.58), thick);
    vec3 fire = mix(vec3(1.0, 0.5, 0.42) + (upper ? vec3(0.0, 0.12, 0.2) : vec3(0.0)), vec3(1.0, 0.87, 0.6), max(through, edge * 0.7));
    return mix(color, mix(ember, fire, burns) * bright, min(1.0, light) * 0.88);
}
