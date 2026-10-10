uniform vec4 u_Globals[13];

#define u_ProjectionMatrix mat4(u_Globals[0], u_Globals[1], u_Globals[2], u_Globals[3])
#define u_ModelViewMatrix mat4(u_Globals[4], u_Globals[5], u_Globals[6], u_Globals[7])

#define u_FogColor u_Globals[8]
#define u_EnvironmentFog u_Globals[9].xy
#define u_RenderFog u_Globals[9].zw

#define u_TexelSize u_Globals[10].xy
#define u_TexCoordShrink u_Globals[10].zw

#define u_FadePeriodInv u_Globals[11].x
#define u_UseRGSS (u_Globals[11].y > 0.5)
#define u_FogMode int(u_Globals[11].z + 0.5)
#define u_FogDensity u_Globals[11].w

#define u_ScreenTexelSize u_Globals[12].xy
