// what photo mode has chosen, written by honeydusk.visuals.PhotoPass
layout(std140) uniform HoneyduskPhoto {
    vec4 Depth; // depth terms A and B, depth range (0 for -1..1, 1 for 0..1), depth of the open sky
    vec4 Lens; // blocks to what is sharp, widest blur as a share of the height, width / height
    vec4 Tone; // light, warmth, contrast, colour
    vec4 Filter; // the filter it was, the filter it is, how far it has turned, its strength
    vec4 Film; // darkened corners, grain, seed of the grain
    vec4 Picture; // half the width and height of what is kept and its middle, in uv
};
