#version 330
#extension GL_ARB_separate_shader_objects : require

layout(std140) uniform DepthScanUniforms {
    mat4 InvViewProj;
    vec4 OriginRadius;
};

uniform sampler2D Sampler0;

layout(location = 0) in vec2 texCoord;

layout(location = 0) out vec4 fragColor;

void main() {
    float depth = texture(Sampler0, texCoord).r;
    if (depth <= 0.0 || depth > 0.44) {
        discard;
    }
    vec4 p = InvViewProj * vec4(texCoord * 2.0 - 1.0, depth * 2.0 - 1.0, 1.0);
    float offset = abs(length(p.xyz / p.w - OriginRadius.xyz) - OriginRadius.w);
    if (offset >= 0.7) {
        discard;
    }
    fragColor = vec4(0.27, 0.93, 1.0, 0.9 * (1.0 - smoothstep(0.12, 0.7, offset)));
    gl_FragDepth = min(1.0, depth + 0.000001);
}
