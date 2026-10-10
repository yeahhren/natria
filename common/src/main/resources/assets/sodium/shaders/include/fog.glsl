const int FOG_SHAPE_SPHERICAL = 0;
const int FOG_SHAPE_CYLINDRICAL = 1;

const int FOG_MODE_LINEAR = 0;
const int FOG_MODE_EXP = 1;
const int FOG_MODE_EXP2 = 2;

float linear_fog_value(float vertexDistance, float fogStart, float fogEnd) {
    if (vertexDistance <= fogStart) {
        return 0.0;
    } else if (vertexDistance >= fogEnd) {
        return 1.0;
    }

    return (vertexDistance - fogStart) / (fogEnd - fogStart);
}

float environmental_fog_value(float vertexDistance, float fogStart, float fogEnd) {
    if (u_FogMode == FOG_MODE_EXP) {
        return 1.0 - exp(-u_FogDensity * vertexDistance);
    } else if (u_FogMode == FOG_MODE_EXP2) {
        float scaledDistance = u_FogDensity * vertexDistance;
        return 1.0 - exp(-scaledDistance * scaledDistance);
    }

    return linear_fog_value(vertexDistance, fogStart, fogEnd);
}

float total_fog_value(float sphericalVertexDistance, float cylindricalVertexDistance, float environmentalStart, float environmantalEnd, float renderDistanceStart, float renderDistanceEnd) {
    return max(environmental_fog_value(sphericalVertexDistance, environmentalStart, environmantalEnd), linear_fog_value(cylindricalVertexDistance, renderDistanceStart, renderDistanceEnd));
}

vec4 _linearFog(vec4 fragColor, vec2 fragDistance, vec4 fogColor, vec2 environmentFog, vec2 renderFog, float fadeFactor) {
#ifdef USE_FOG
    float fogValue = max(1.0 - fadeFactor, total_fog_value(fragDistance.y, fragDistance.x, environmentFog.x, environmentFog.y, renderFog.x, renderFog.y));
    return vec4(mix(fragColor.rgb, fogColor.rgb, fogValue * fogColor.a), fragColor.a);
#else
    return fragColor;
#endif
}

vec2 getFragDistance(vec3 position, vec3 viewPosition) {
#ifdef FOG_RADIAL
    return vec2(max(length(position.xz), abs(position.y)), length(viewPosition));
#else
    return vec2(max(length(position.xz), abs(position.y)), abs(viewPosition.z));
#endif
}