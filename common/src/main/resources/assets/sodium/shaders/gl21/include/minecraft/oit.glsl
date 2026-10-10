#ifndef NATRIA_OIT_GLSL
#define NATRIA_OIT_GLSL

#ifdef OIT
const float OIT_MIN_TRANSMITTANCE = 1.0 / 64.0;
const float OIT_ALPHA_EPSILON = 0.01;
const float OIT_BIN_COUNT = float(OIT_COEFF_COUNT);

float oitLinearDepth(float deviceDepth) {
    mat4 projection = u_ProjectionMatrix;
    return projection[3][2] / (deviceDepth * 2.0 - 1.0 + projection[2][2]);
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

vec2 oitScreenCoord() {
    return gl_FragCoord.xy * u_ScreenTexelSize;
}

#if defined(OIT_TRANSMITTANCE) || defined(OIT_ACCUMULATE)
uniform sampler2D DepthBoundsSampler;

float oitNormalizedDepth(float deviceDepth) {
    vec2 bounds = texture2D(DepthBoundsSampler, oitScreenCoord()).rg;
    float nearest = -bounds.x;
    float range = max(bounds.y - nearest, 0.0001);

    return clamp((oitLinearDepth(deviceDepth) - nearest) / range, 0.0, 1.0);
}
#endif

#if defined(OIT_DEPTH_BOUNDS)
void executeAlphaOnlyPhase(float deviceDepth, float alpha) {
    if (alpha < OIT_ALPHA_EPSILON) {
        discard;
    }

    float linearDepth = oitLinearDepth(deviceDepth);
    gl_FragData[0] = vec4(-linearDepth, linearDepth, 0.0, 0.0);
}
#elif defined(OIT_TRANSMITTANCE)
void executeAlphaOnlyPhase(float deviceDepth, float alpha) {
    float absorbance = oitAbsorbance(alpha);
    float binPosition = oitNormalizedDepth(deviceDepth) * OIT_BIN_COUNT;

    gl_FragData[0] = absorbance * oitBinCoverage(0, binPosition);
#if OIT_COEFF_ATTACHMENT_COUNT > 1
    gl_FragData[1] = absorbance * oitBinCoverage(1, binPosition);
#endif
#if OIT_COEFF_ATTACHMENT_COUNT > 2
    gl_FragData[2] = absorbance * oitBinCoverage(2, binPosition);
    gl_FragData[3] = absorbance * oitBinCoverage(3, binPosition);
#endif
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

float oitOccluding(vec4 coefficients, int target, float absorbance, float binPosition, float samplePosition) {
    vec4 others = coefficients - absorbance * oitBinCoverage(target, binPosition);
    vec4 weights = max(1.0 - abs(oitBinIndices(target) - samplePosition), 0.0);

    return dot(others, weights);
}

vec4 sampleColorForAccumulation(vec4 color) {
    vec2 coord = oitScreenCoord();
    float absorbance = oitAbsorbance(color.a);
    float binPosition = oitNormalizedDepth(gl_FragCoord.z) * OIT_BIN_COUNT;
    float samplePosition = min(binPosition - 0.5, OIT_BIN_COUNT - 1.0);

    float occluding = oitOccluding(texture2D(Coeff0, coord), 0, absorbance, binPosition, samplePosition);
#if OIT_COEFF_ATTACHMENT_COUNT > 1
    occluding += oitOccluding(texture2D(Coeff1, coord), 1, absorbance, binPosition, samplePosition);
#endif
#if OIT_COEFF_ATTACHMENT_COUNT > 2
    occluding += oitOccluding(texture2D(Coeff2, coord), 2, absorbance, binPosition, samplePosition);
    occluding += oitOccluding(texture2D(Coeff3, coord), 3, absorbance, binPosition, samplePosition);
#endif

    float transmittance = exp(-max(occluding, 0.0));

    return vec4(color.rgb * color.a, color.a) * transmittance;
}
#endif
#endif

#endif
