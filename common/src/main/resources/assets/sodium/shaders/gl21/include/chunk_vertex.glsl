vec3 _vert_position;

vec2 _vert_tex_diffuse_coord;
vec2 _vert_tex_diffuse_coord_bias;

vec2 _vert_tex_light_coord;

vec4 _vert_color;

float _draw_id;

float _material_params;

const float POSITION_MAX_COORD = 65536.0;
const float TEXTURE_MAX_COORD = 32768.0;

const float VERTEX_SCALE = 32.0 / POSITION_MAX_COORD;
const float VERTEX_OFFSET = -8.0;

attribute vec3 a_Position;
attribute vec2 a_DrawParams;
attribute vec4 a_Color;
attribute vec2 a_TexCoord;
attribute vec2 a_LightCoord;

void _vert_init() {
    _vert_position = (a_Position * VERTEX_SCALE) + VERTEX_OFFSET;
    _vert_color = a_Color;

    vec2 biasBits = floor(a_TexCoord / TEXTURE_MAX_COORD);
    _vert_tex_diffuse_coord = (a_TexCoord - biasBits * TEXTURE_MAX_COORD) / TEXTURE_MAX_COORD;
    _vert_tex_diffuse_coord_bias = mix(vec2(-1.0), vec2(1.0), biasBits);

    _vert_tex_light_coord = a_LightCoord / vec2(256.0);

    _draw_id = a_DrawParams.x;
    _material_params = a_DrawParams.y;
}
