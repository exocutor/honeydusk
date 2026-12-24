#version 330
#extension GL_ARB_separate_shader_objects : require

//#storm
//#transforms
//#airlight

layout(location = 0) in vec4 skyColor;
layout(location = 1) in vec4 skyLook;

layout(location = 0) out vec4 fragColor;

#ifdef STORM
// red: lobes and rags, green: shreds, blue: curtains of rain
uniform sampler2D Sampler0;

layout(location = 2) in vec3 skyClear;
layout(location = 3) in vec3 skyKept;
layout(location = 4) in vec3 skyAdded;
layout(location = 5) in vec4 skyEdges;
layout(location = 6) in vec4 skyDeep;

// the ceiling of a storm between its two edges. veiled: how much of the haze its rain leaves
vec3 stormed(vec3 slate, float broad, float fine, float veiled) {
    vec3 haze = ModelOffset * abs(TextureMat[1].a), color = skyClear;
    if (TextureMat[0].y + TextureMat[0].z + TextureMat[0].w > 0.0) color += (1.0 - color) * honeyduskHeart(skyLook.x * inversesqrt(dot(skyLook.yzw, skyLook.yzw)), TextureMat[0]);
    float grey = dot(haze, vec3(0.3, 0.5, 0.2)), light = min(1.0, grey * 2.38), under = 1.0;
    // under an evening sky the clouds take on its hue
    slate *= (0.4 + haze * (0.6 / (grey + 0.001))) * light;
    // a storm that has come over whole shows no edge
    if (TextureMat[3].y < 1.199 || TextureMat[3].z > -1.199) {
        // its edges bow outwards and break up into lobes and shreds
        vec2 edges = skyEdges.xy + (broad * 1.02 + fine * 0.2 - 0.61) * skyEdges.zw;
        float front = 1.0 - smoothstep(-0.26, 0.0, edges.x), back = smoothstep(0.0, 0.3, edges.y);
        under = front * back;
        // a pale cold strip of day is left low under the ceiling that closes over it
        color += (vec3(0.8, 0.88, 0.93) * light - color) * (skyDeep.x * (1.0 - front));
        // the front comes over with a dark lip, and what is left of the storm has a warm hem
        slate *= 1.0 - 1.2 * front * (1.0 - front);
        slate += (1.0 - slate) * vec3(1.0, 0.86, 0.62) * (light * light * 1.5 * back * (1.0 - back));
    }
    slate += (mix(color, haze, skyDeep.w * 2.5) * veiled - slate) * skyDeep.y;
    if (TextureMat[2].z > 0.0) {
        float clear = 1.0 - broad * 0.8 - fine * 0.2;
        slate += (1.0 - slate) * vec3(0.74, 0.8, 1.0) * (skyDeep.z * (0.15 + 1.1 * clear * clear));
    }
    return (color + (slate - color) * under) * skyKept + skyAdded;
}
#endif

void main() {
    #ifdef STORM
    vec2 rolls = skyLook.zw * (vec2(1.1, 0.65) / 16.0) / (skyLook.y + 0.14);
    // the time turns over at 2400 seconds, by when each layer has gone a whole number of its widths
    float time = TextureMat[3].w, broad = textureLod(Sampler0, vec2(rolls.x - time * (8.0 / 2400.0), rolls.y), 0.0).r;
    float fine = textureLod(Sampler0, mat2(1.2936, 4.4352, -4.4352, 1.2936) * rolls - time * (vec2(14.0, 38.0) / 2400.0), 0.0).g;
    // rain hangs from the ceiling in leaning curtains
    float curtain = textureLod(Sampler0, normalize(skyLook.zw) * 0.375 + vec2(0.0, skyLook.y * 0.1875) + time * 0.00125, 0.0).b;
    // all three reads are on their way before the first is made use of
    float veiled = 1.0 - skyDeep.w * curtain, shade = clamp(broad * 1.6 + (fine * 0.4 - 0.5), 0.0, 1.0);
    shade *= shade * (3.0 - 2.0 * shade);
    vec3 color;
    // below zero stand the clouds' own colours, for a storm over all of the sky: the pale one, and in the third row what the thick parts lack of it
    if (TextureMat[0].y < 0.0) color = mix(TextureMat[2].xyz * shade - TextureMat[0].xyz, ModelOffset * veiled, skyDeep.y);
    else color = stormed(vec3(0.45, 0.5, 0.57) - vec3(0.24, 0.255, 0.265) * shade, broad, fine, veiled);
    #else
    float toward = skyLook.x * inversesqrt(dot(skyLook.yzw, skyLook.yzw));
    vec3 color = skyColor.rgb + (1.0 - skyColor.rgb) * honeyduskHeart(toward, TextureMat[0]);
    #endif
    // a grain finer than a step of colour keeps the slow gradients free of bands
    float grain = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
    fragColor = vec4(color + (grain - 0.5) / 255.0, skyColor.a);
}
