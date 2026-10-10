#ifndef NATRIA_OIT_GLSL
#define NATRIA_OIT_GLSL

#ifdef OIT
const float OIT_MIN_TRANSMITTANCE = 1.0 / 64.0;
const float OIT_ALPHA_EPSILON = 0.01;
const float OIT_BIN_COUNT = float(OIT_COEFF_COUNT);

float oitLinearDepth(float deviceDepth) {
    return u_ProjectionMatrix[3][2] / (deviceDepth * 2.0 - 1.0 + u_ProjectionMatrix[2][2]);
}

float oitAbsorbance(float alpha) {
    return -log(max(1.0 - alpha, OIT_MIN_TRANSMITTANCE));
}

vec4 oitBinIndices(int target) {
    return vec4(float(target * 4)) + vec4(0.0, 1.0, 2.0, 3.0);
}

vec4 oitBinCoverage(int target, float binPosition) {
    vec4 coverage = clamp(oitBinIndices(target) + 1.0 - binPosition, 0.0, 1.0);

    if (target == OIT_COEFF_ATTACHMENT_COUNT - 1) {
        coverage.w = 1.0;
    }

    return coverage;
}

#if defined(OIT_TRANSMITTANCE) || defined(OIT_ACCUMULATE)
uniform sampler2D DepthBoundsSampler;

float oitNormalizedDepth(float deviceDepth) {
    vec2 bounds = texelFetch(DepthBoundsSampler, ivec2(gl_FragCoord.xy), 0).rg;
    float nearest = -bounds.x;
    float range = max(bounds.y - nearest, 0.0001);

    return clamp((oitLinearDepth(deviceDepth) - nearest) / range, 0.0, 1.0);
}
#endif

#if defined(OIT_DEPTH_BOUNDS)
layout(location = 0) out vec4 oitDepthBounds;

void executeAlphaOnlyPhase(float deviceDepth, float alpha) {
    if (alpha < OIT_ALPHA_EPSILON) {
        discard;
    }

    float linearDepth = oitLinearDepth(deviceDepth);
    oitDepthBounds = vec4(-linearDepth, linearDepth, 0.0, 0.0);
}
#elif defined(OIT_TRANSMITTANCE)
layout(location = 0) out vec4 oitCoefficients[OIT_COEFF_ATTACHMENT_COUNT];

void executeAlphaOnlyPhase(float deviceDepth, float alpha) {
    float absorbance = oitAbsorbance(alpha);
    float binPosition = oitNormalizedDepth(deviceDepth) * OIT_BIN_COUNT;

    for (int target = 0; target < OIT_COEFF_ATTACHMENT_COUNT; target++) {
        oitCoefficients[target] = absorbance * oitBinCoverage(target, binPosition);
    }
}
#elif defined(OIT_ACCUMULATE)
uniform sampler2D Coeff0;
#if OIT_COEFF_ATTACHMENT_COUNT > 1
uniform sampler2D Coeff1;
#endif
#if OIT_COEFF_ATTACHMENT_COUNT > 2
uniform sampler2D Coeff2;
uniform sampler2D Coeff3;
#endif

vec4 oitFetchCoefficients(int target, ivec2 pixel) {
#if OIT_COEFF_ATTACHMENT_COUNT > 2
    if (target == 3) {
        return texelFetch(Coeff3, pixel, 0);
    } else if (target == 2) {
        return texelFetch(Coeff2, pixel, 0);
    }
#endif
#if OIT_COEFF_ATTACHMENT_COUNT > 1
    if (target == 1) {
        return texelFetch(Coeff1, pixel, 0);
    }
#endif
    return texelFetch(Coeff0, pixel, 0);
}

vec4 sampleColorForAccumulation(vec4 color) {
    ivec2 pixel = ivec2(gl_FragCoord.xy);
    float absorbance = oitAbsorbance(color.a);
    float binPosition = oitNormalizedDepth(gl_FragCoord.z) * OIT_BIN_COUNT;
    float samplePosition = min(binPosition - 0.5, OIT_BIN_COUNT - 1.0);

    float occluding = 0.0;

    for (int target = 0; target < OIT_COEFF_ATTACHMENT_COUNT; target++) {
        vec4 others = oitFetchCoefficients(target, pixel) - absorbance * oitBinCoverage(target, binPosition);
        vec4 weights = max(1.0 - abs(oitBinIndices(target) - samplePosition), 0.0);
        occluding += dot(others, weights);
    }

    float transmittance = exp(-max(occluding, 0.0));

    return vec4(color.rgb * color.a, color.a) * transmittance;
}
#endif
#endif

#endif
