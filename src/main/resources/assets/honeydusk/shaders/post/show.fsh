#version 330
#extension GL_ARB_separate_shader_objects : require

// the gathered picture on the screen, a little sharpened
uniform sampler2D PastSampler;

//#past

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

void main() {
    vec2 one = 0.5 * Size.xy * Size.zw;
    vec3 c = texelFetch(PastSampler, ivec2(gl_FragCoord.xy), 0).rgb, a = texture(PastSampler, texCoord + one).rgb, b = texture(PastSampler, texCoord - one).rgb;
    vec3 sharp = clamp(c + (2.0 * c - a - b) * 0.7, min(c, min(a, b)), max(c, max(a, b)));
    float grain = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
    vec2 v = texCoord - 0.5;
    sharp *= 1.0 - Depth.w * smoothstep(0.1, 0.5, dot(v, v));
    fragColor = vec4(sharp + (grain - 0.5) / 255.0, 1.0);
}
