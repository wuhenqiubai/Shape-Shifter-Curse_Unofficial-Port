#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D Sampler0;
uniform sampler2D Sampler1;

layout(location = 0) in vec2 texCoord;

layout(location = 0) out vec4 fragColor;

void main() {
    int slot = int(round(texture(Sampler0, texCoord).r * 255.0));
    if (slot < 1 || slot > 16) {
        discard;
    }
    fragColor = texelFetch(Sampler1, ivec2(slot - 1, 0), 0);
}
