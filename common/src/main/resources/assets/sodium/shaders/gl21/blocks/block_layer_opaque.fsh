#version 120

#ifdef USE_TEXTURE_LOD
#extension GL_ARB_shader_texture_lod : require
#endif

#include <sodium:globals.glsl>
#include <sodium:fog.glsl>
#include <sodium:chunk_material.glsl>
#include <minecraft:oit.glsl>

varying vec4 v_Color;
varying vec2 v_TexCoord;
varying vec2 v_LightCoord;
varying float v_MipFactor;

#ifdef USE_FOG
varying vec2 v_FragDistance;
#else
const vec2 v_FragDistance = vec2(0.0);
#endif

uniform sampler2D u_BlockTex;

#ifndef OIT_ALPHA_ONLY
uniform sampler2D u_LightTex;
#endif

vec4 calculateFinalColor(vec4 color) {
    #ifdef OIT_ACCUMULATE
        color = sampleColorForAccumulation(color);
        vec4 fogColor = vec4(u_FogColor.rgb * color.a, u_FogColor.a);
    #else
        vec4 fogColor = u_FogColor;
    #endif

    return _linearFog(color, v_FragDistance, fogColor, u_EnvironmentFog, u_RenderFog, 1.0);
}

#ifdef USE_TEXTURE_LOD
vec4 sampleNearest(sampler2D source, vec2 uv, vec2 pixelSize, vec2 du, vec2 dv, vec2 texelScreenSize) {
    vec2 uvTexelCoords = uv / pixelSize;
    vec2 texelCenter = floor(uvTexelCoords + 0.5) - 0.5;
    vec2 texelOffset = uvTexelCoords - texelCenter;

    texelOffset = (texelOffset - 0.5) * pixelSize / texelScreenSize + 0.5;
    texelOffset = clamp(texelOffset, 0.0, 1.0);

    uv = (texelCenter + texelOffset) * pixelSize;
    return texture2DGradARB(source, uv, du * v_MipFactor, dv * v_MipFactor);
}

vec4 sampleNearest(sampler2D source, vec2 uv, vec2 pixelSize) {
    vec2 du = dFdx(uv);
    vec2 dv = dFdy(uv);
    vec2 texelScreenSize = sqrt(du * du + dv * dv);
    return sampleNearest(source, uv, pixelSize, du, dv, texelScreenSize);
}

vec4 sampleRGSS(sampler2D source, vec2 uv, vec2 pixelSize) {
    vec2 du = dFdx(uv);
    vec2 dv = dFdy(uv);

    vec2 texelScreenSize = sqrt(du * du + dv * dv);
    float maxTexelSize = max(texelScreenSize.x, texelScreenSize.y);

    float minPixelSize = min(pixelSize.x, pixelSize.y);

    float transitionStart = minPixelSize * 1.0;
    float transitionEnd = minPixelSize * 2.0;
    float blendFactor = smoothstep(transitionStart, transitionEnd, maxTexelSize);

    float duLength = length(du);
    float dvLength = length(dv);
    float minDerivative = min(duLength, dvLength);
    float maxDerivative = max(duLength, dvLength);

    float effectiveDerivative = sqrt(minDerivative * maxDerivative);

    float mipLevelExact = max(0.0, log2(effectiveDerivative / minPixelSize)) * v_MipFactor;

    vec4 rgssColor = texture2DLod(source, uv + vec2(0.125, 0.375) * pixelSize, mipLevelExact);
    rgssColor += texture2DLod(source, uv + vec2(-0.125, -0.375) * pixelSize, mipLevelExact);
    rgssColor += texture2DLod(source, uv + vec2(0.375, -0.125) * pixelSize, mipLevelExact);
    rgssColor += texture2DLod(source, uv + vec2(-0.375, 0.125) * pixelSize, mipLevelExact);
    rgssColor *= 0.25;

    vec4 nearestColor = sampleNearest(source, uv, pixelSize, du, dv, texelScreenSize);

    return mix(nearestColor, rgssColor, blendFactor);
}

vec4 sampleBlockTexture() {
    return u_UseRGSS ? sampleRGSS(u_BlockTex, v_TexCoord, u_TexelSize) : sampleNearest(u_BlockTex, v_TexCoord, u_TexelSize);
}
#else
vec4 sampleBlockTexture() {
    return texture2D(u_BlockTex, v_TexCoord, v_MipFactor > 0.5 ? 0.0 : -16.0);
}
#endif

void main() {
    vec4 color = sampleBlockTexture();
    color *= v_Color;

#ifdef ALPHA_CUTOUT
    if (color.a < ALPHA_CUTOUT) {
        discard;
    }
#endif

#ifndef OIT_ALPHA_ONLY
    color.rgb *= texture2D(u_LightTex, v_LightCoord).rgb;
#endif

    #ifdef OIT_ALPHA_ONLY
    executeAlphaOnlyPhase(gl_FragCoord.z, color.a);
    #else
    gl_FragData[0] = calculateFinalColor(color);
    #endif
}
