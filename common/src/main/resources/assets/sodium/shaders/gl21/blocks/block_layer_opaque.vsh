#version 120

#include <sodium:globals.glsl>
#include <sodium:fog.glsl>
#include <sodium:chunk_vertex.glsl>
#include <sodium:chunk_material.glsl>

varying vec4 v_Color;
varying vec2 v_TexCoord;
varying vec2 v_LightCoord;
varying float v_MipFactor;

#ifdef USE_FOG
varying vec2 v_FragDistance;
#endif

#ifdef VULKAN
layout(push_constant) uniform PC {
    vec3 u_RegionOffset;
    int u_CurrentTime;
    uint u_RegionID;
};
#else
uniform vec3 u_RegionOffset;
#endif

vec3 _get_draw_translation(float pos) {
    return vec3(floor(pos / 32.0), mod(pos, 4.0), mod(floor(pos / 4.0), 8.0)) * 16.0;
}

void main() {
    _vert_init();

    vec3 translation = u_RegionOffset + _get_draw_translation(_draw_id);
    vec3 position = _vert_position + translation;
    vec4 viewPosition = u_ModelViewMatrix * vec4(position, 1.0);

#ifdef USE_FOG
    v_FragDistance = getFragDistance(position, viewPosition.xyz);
#endif

    gl_Position = u_ProjectionMatrix * viewPosition;

    v_Color = _vert_color;
    v_LightCoord = _vert_tex_light_coord;
    v_MipFactor = _material_use_mips(_material_params) ? 1.0 : 0.0;
    v_TexCoord = (_vert_tex_diffuse_coord_bias * u_TexCoordShrink) + _vert_tex_diffuse_coord;
}
