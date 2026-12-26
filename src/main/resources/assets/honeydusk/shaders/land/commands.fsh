#version 330
#extension GL_ARB_separate_shader_objects : require

uniform usamplerBuffer Commands;
uniform usampler2D Seen;

layout(location = 0) out uint word;

// a command is five words, the second is how often it is drawn and the last its section
void main() {
    int column = int(gl_FragCoord.x), at = int(gl_FragCoord.y) * ROW + column;
    word = texelFetch(Commands, at).r;
#ifdef BOUND_BY_ITSELF
    // the section's place is bound before its draws, and the card may not be able to begin with another instance than the first
    if (column % 5 == 4) word = 0u;
#endif
    if (column % 5 != 1) return;
    int section = int(texelFetch(Commands, at + 3).r);
    if (texelFetch(Seen, ivec2(section % SECTIONS, section / SECTIONS), 0).r == 0u) word = 0u;
}
