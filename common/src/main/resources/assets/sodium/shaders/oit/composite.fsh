#version 330 core

uniform sampler2D Accumulation;
uniform sampler2D Transmittance;

layout(location = 0) out vec4 fragColor;

void main() {
    ivec2 pixel = ivec2(gl_FragCoord.xy);
    vec4 accumulated = texelFetch(Accumulation, pixel, 0);
    float coverage = 1.0 - exp(-texelFetch(Transmittance, pixel, 0).w);

    if (coverage < 0.00001 && dot(accumulated.rgb, vec3(1.0)) < 0.00001) {
        discard;
    }

    float normalization = accumulated.a > 0.00001 ? coverage / accumulated.a : 1.0;
    fragColor = vec4(accumulated.rgb * normalization, coverage);
}
