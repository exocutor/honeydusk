// what the passes that gather the world's picture over the frames know, written by honeydusk.budget.WorldPast
layout(std140) uniform HoneyduskPast {
    mat4 Back; // from a place in this frame's picture and its depth to where the camera saw it in the last one
    mat4 Place; // from this frame's picture to blocks from the camera
    mat4 Before; // from blocks from this frame's camera to the last frame's picture
    vec4 Shift; // how far this frame's small picture is shifted, and the last one's, in its own pixels
    vec4 Size; // the small picture's part of the screen's width and height, then one of its pixels
    vec4 Depth; // what a depth is multiplied by and then added to for one over its distance, the depth range (0 for -1..1, 1 for 0..1), how dark the picture's edges are
    vec4 Keep; // whether there is a last frame, how many moving bodies, the screen's width and height
    vec4 Wind; // the wind, then the camera's place within the gusts
    vec4 WindThen; // the wind of the last frame, how much of it shows, the camera's height within a section
    vec4 Gust; // how far the gusts have run, the time of day
    vec4 GustThen; // the same in the last frame
    vec4 Bodies[72]; // each moving body: its middle and the cosine of its turn, half its size and the sine, its way since the last frame
};
