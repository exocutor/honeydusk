// how the wind moves leaves and plants, read by the land's shader and by post/way.fsh, which finds them again in the last frame.
// the day's time runs from 0 to 1, so everything turns a whole number of times in it

// gusts are patches that travel with the wind, honeydusk.visuals.Gusts reckons the same ones for what flies in it
float honeyduskGusts(vec2 spot, vec3 phase) {
    vec3 turned = sin(vec3(dot(spot, vec2(9.0, 3.0)), dot(spot, vec2(-4.0, 10.0)), dot(spot, vec2(13.0, -8.0))) * 0.024543693 - phase);
    return smoothstep(0.1, 1.9, turned.x + turned.y + turned.z * 0.6);
}

vec3 honeyduskLeaf(vec2 spot, float height, float time, vec2 wind, float gust) {
    vec3 stirred = vec3(sin(time * 4523.8934 + (spot.x + spot.y + height) * 0.3926991) * 0.03,
            sin(time * 3769.9112 + (height + spot.x) * 0.3926991) * 0.018,
            cos(time * 3392.9201 + (spot.y + height) * 0.3926991) * 0.03);
    return stirred * (0.55 + 1.1 * gust) + vec3(wind.x, 0.0, wind.y) * 0.09 * gust;
}

// plants bow before a gust and tremble in it, and stand quiet where no sky looks in
vec2 honeyduskStem(vec2 spot, float time, vec2 wind, float gust, float open) {
    float force = length(wind);
    vec2 way = wind / max(force, 0.001);
    float lean = (0.02 + (0.07 + 0.36 * force) * gust) * open;
    float shiver = sin(time * 8400.6188 + dot(spot, vec2(1.8899, 2.3071))) * (0.016 + 0.05 * gust * open);
    return way * (lean + shiver * 0.6) + vec2(-way.y, way.x) * shiver * 0.8;
}
