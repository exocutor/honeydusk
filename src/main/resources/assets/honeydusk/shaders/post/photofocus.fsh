#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D SceneSampler;
uniform sampler2D SceneDepthSampler;

layout(std140) uniform SamplerInfo {
    vec2 OutSize;
    vec2 SceneSize;
    vec2 SceneDepthSize;
};

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

//#photo

// how far out of focus a place is, from -1 in front of the focus to 1 behind it
float away(vec2 uv) {
    float d = texture(SceneDepthSampler, uv).r;
    if (abs(d - Depth.w) < 0.00001) return 1.0;
    float far = max(0.05, Depth.y / ((Depth.z > 0.5 ? d : d * 2.0 - 1.0) + Depth.x));
    float off = (far - Lens.x) / far;
    // a little depth around the focus is wholly sharp
    return clamp(sign(off) * max(0.0, abs(off) - 0.06) * 1.45, -1.0, 1.0);
}

void main() {
    if (Lens.y < 0.0001) {
        fragColor = vec4(0.0, 0.0, 0.0, 0.5);
        return;
    }
    vec2 cell = 0.25 / OutSize;
    vec3 c = texture(SceneSampler, texCoord + cell).rgb + texture(SceneSampler, texCoord - cell).rgb
            + texture(SceneSampler, texCoord + vec2(cell.x, -cell.y)).rgb + texture(SceneSampler, texCoord + vec2(-cell.x, cell.y)).rgb;
    // the nearest of the places a cell covers decides, so thin things in front keep their edge
    float blur = min(min(away(texCoord + cell), away(texCoord - cell)), min(away(texCoord + vec2(cell.x, -cell.y)), away(texCoord + vec2(-cell.x, cell.y))));
    fragColor = vec4(c * 0.25, blur * 0.5 + 0.5);
}
