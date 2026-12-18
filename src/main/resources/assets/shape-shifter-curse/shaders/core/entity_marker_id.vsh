#version 330
#extension GL_ARB_separate_shader_objects : require

layout(std140) uniform MarkerUniforms {
    mat4 WorldVP;
};

layout(location = 0) in vec3 Position;
layout(location = 1) in vec2 UV0;
layout(location = 2) in vec4 Color;

layout(location = 0) out vec2 texCoord;
layout(location = 1) flat out float id;

void main() {
    gl_Position = WorldVP * vec4(Position, 1.0);
    texCoord = UV0;
    id = Color.r;
}
