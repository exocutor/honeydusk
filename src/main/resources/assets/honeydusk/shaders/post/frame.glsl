// what every pass knows about the frame, written by honeydusk.visuals.ShaderFrame
layout(std140) uniform HoneyduskFrame {
    vec4 Proj; // projection: x scale, y scale, depth terms A and B
    vec4 Passes; // bloom, light shafts, ambient occlusion: 1 when on, depth of field: 1 + its strength when on
    vec4 Looks; // grade on, heat haze amount, edge smoothing on (1) or left to the passes that gather the picture (2), medium (0 air, 1 water, 2 lava)
    vec4 TimeFog;
    vec4 Sun; // sun or moon position in uv, how much of it shows, width / height
    vec4 SunDir; // toward the sun or moon in world axes, depth range (0 for -1..1, 1 for 0..1)
    vec4 ShaftColor; // light shaft colour times strength, bloom strength
    vec4 SkyColor; // sky colour, saturation
    vec4 FogColor; // fog colour, vignette
    vec4 ShadowTint; // tint of the shadows, how far mids and shadows lean toward the air colour
    vec4 HighTint; // tint of the highlights, vibrance
    vec4 GradeColor; // the air colour of the biomes around, clarity of the water around the eye
    vec4 MediumColor; // colour the medium lets through, blocks of water above the eye
    vec4 MediumDeep; // colour of the medium in the distance, glow light hanging in the air
    vec4 CamPos; // camera position wrapped to 256 blocks, the depth of the open sky
    vec4 ViewToWorldX; // camera rotation, view space to world axes, by columns
    vec4 ViewToWorldY;
    vec4 ViewToWorldZ;
    vec4 Glow; // lamp strength, distance where glows fade out, their fade range, how much lights breathe (0 or 1)
    vec4 Cloud;
    vec4 CloudMap; // the cloud map's width and height in cells, distance where the fog starts, depth of the crease shadows
    vec4 RayStart; // the ray through the picture's lower left corner in world axes, one block deep, one over the span the fog dims effects across
    vec4 RayAcross; // what the ray gains across the whole picture
    vec4 RayUp; // what the ray gains up the whole picture
    vec4 Tone; // what the fast look multiplies the whole picture by, vignette
    vec4 Lean; // how far that leans toward the air colour in the distance
    vec4 LightCount; // lights in use, strength of their colour, strength of the light they add, the square of how far from the camera any of them reaches
    vec4 LightPlace[16]; // each light from the camera in world axes, its reach in blocks
    vec4 LightColor[16]; // each light's colour, how much light it adds as it flickers now
};

float linearDepth(float d) {
    return Proj.w / ((SunDir.w > 0.5 ? d : d * 2.0 - 1.0) + Proj.z);
}

bool isSky(float d) {
    return abs(d - CamPos.w) < 0.00001;
}

vec3 viewAt(vec2 uv, float d) {
    float z = linearDepth(d);
    return vec3((uv.x * 2.0 - 1.0) * z / Proj.x, (uv.y * 2.0 - 1.0) * z / Proj.y, -z);
}

float clearOfFog(float away) {
    return 1.0 - clamp((away - CloudMap.z) / max(TimeFog.y - CloudMap.z, 1.0), 0.0, 1.0);
}

float cloudLight(sampler2D map, vec3 from) {
    float rise = Cloud.z - from.y;
    if (Cloud.w <= 0.0 || SunDir.y < 0.05 || rise < 4.0) return 1.0;
    vec2 cell = (from.xz + SunDir.xz * (rise / SunDir.y) + Cloud.xy) / 12.0 - 0.5;
    vec2 low = floor(cell);
    float soft = clamp(0.07 + length(from) * 0.0006, 0.07, 0.5);
    vec2 part = smoothstep(0.5 - soft, 0.5 + soft, cell - low);
    vec4 cells = texture(map, (mod(low, CloudMap.xy) + 0.5) / CloudMap.xy);
    float shadow = mix(mix(cells.r, cells.g, part.x), mix(cells.b, cells.a, part.x), part.y);
    return 1.0 - Cloud.w * shadow * smoothstep(4.0, 14.0, rise);
}

float grain(vec2 p) {
    return fract(52.9829189 * fract(dot(p, vec2(0.06711056, 0.00583715))));
}