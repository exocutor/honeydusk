// the air of the night lies in layers: a pale seam along the land's edge, dark over and under it, and an aurora's green in the north
vec3 honeyduskNight(vec3 base, vec3 look, float night, float aurora) {
    float seam = exp(-abs(look.y - 0.01) * 24.0);
    base += base * (vec3(-0.5, -0.45, -0.34) + vec3(0.62, 0.55, 0.4) * seam) * night * exp(-max(look.y, 0.0) * 7.0);
    if (aurora > 0.002) {
        float north = 0.5 - 0.5 * look.z * inversesqrt(dot(look.xz, look.xz) + 0.00001);
        base += (1.0 - base) * vec3(0.05, 0.3, 0.19) * (aurora * north * north * exp(-abs(look.y - 0.05) * 4.0));
    }
    return base;
}

// the bright heart of a glow, which goes down with the sun. toward: 1 where the look meets the sun, -1 at the moon
vec3 honeyduskHeart(float toward, vec4 air) {
    float off = abs(toward) - 1.0;
    if (off < -0.14) return vec3(0.0);
    float wide = exp(off * 64.0), core = exp(off * 540.0);
    if (toward < 0.0) return vec3(0.56, 0.68, 1.0) * air.w * (0.28 * wide + 0.3 * core);
    vec3 low = vec3(1.0, 0.88, 0.62) * air.y * smoothstep(-0.1, 0.0, cos(air.x)) * (0.42 * wide + 0.3 * core);
    vec3 day = vec3(1.0, 0.97, 0.88) * air.z * (0.42 * wide + 0.45 * core);
    return low + day - low * day;
}

// the light the sun and the moon spill into the air that lies towards them
// air: the sun's turn, how low and golden it stands, the strength of the high sun, the strength of the moon
vec3 honeyduskAirlight(vec3 base, vec3 look, vec4 air) {
    float toward = dot(look.xy, vec2(-sin(air.x), cos(air.x)));
    float high = max(look.y, 0.0);
    if (air.y > 0.001) {
        float side = 0.5 + 0.5 * toward, away = (1.0 - side) * (1.0 - side), near = exp((toward - 1.0) * 5.0);
        // rose over the sun's side and a rose belt over the earth's blue shadow on the other
        float rose = exp(-(high - 0.34) * (high - 0.34) * 22.0) * (0.12 + 0.42 * side);
        base = mix(base, vec3(0.93, 0.5, 0.6), air.y * rose);
        base = mix(base, vec3(0.86, 0.6, 0.72), air.y * away * 0.5 * exp(-(high - 0.2) * (high - 0.2) * 90.0));
        base = mix(base, vec3(0.36, 0.42, 0.62), air.y * away * 0.45 * exp(-high * high * 120.0));
        // ember along the land, gold about the sun
        vec3 ember = mix(vec3(1.0, 0.44, 0.22), vec3(1.0, 0.76, 0.4), near);
        base = mix(base, ember, air.y * min(0.94, exp(-high * 5.0) * (0.06 + 0.8 * side * side * side) + near * 0.55));
    }
    if (air.z > 0.001) base += (1.0 - base) * vec3(1.0, 0.97, 0.88) * air.z * 0.2 * exp((toward - 1.0) * 9.0);
    if (air.w > 0.001) base += (1.0 - base) * vec3(0.56, 0.68, 1.0) * air.w * 0.16 * exp((-toward - 1.0) * 7.0);
    return base;
}
