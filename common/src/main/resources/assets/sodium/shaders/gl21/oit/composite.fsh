#version 120

uniform sampler2D Accumulation;
uniform sampler2D Transmittance;

varying vec2 v_TexCoord;

void main() {
    vec4 accumulated = texture2D(Accumulation, v_TexCoord);
    float coverage = 1.0 - exp(-texture2D(Transmittance, v_TexCoord).w);

    if (coverage < 0.00001 && dot(accumulated.rgb, vec3(1.0)) < 0.00001) {
        discard;
    }

    float normalization = accumulated.a > 0.00001 ? coverage / accumulated.a : 1.0;
    gl_FragColor = vec4(accumulated.rgb * normalization, coverage);
}
