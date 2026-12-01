#version 150 core
// Shared vertex stage for opaque objects, terrain, foliage, depth prepass and shadow maps.
#include "../common/frame.glsl"

in vec3 a_Position;
in vec3 a_Normal;
in vec2 a_UV;
in vec4 a_Color;
in vec4 i_Row0;
in vec4 i_Row1;
in vec4 i_Row2;
in vec4 i_Params;

#ifdef SHADOW
uniform mat4 u_LightViewProj;
#endif

out vec3 v_WorldPos;
out vec3 v_Normal;
out vec2 v_UV;
out vec4 v_Color;
flat out vec4 v_Params;

void main() {
	vec4 p = vec4(a_Position, 1.0);
	vec3 world = vec3(dot(i_Row0, p), dot(i_Row1, p), dot(i_Row2, p));
	vec3 n = vec3(dot(i_Row0.xyz, a_Normal), dot(i_Row1.xyz, a_Normal), dot(i_Row2.xyz, a_Normal));
#ifdef FOLIAGE
	// wind sway weighted by vertex alpha (0 at the trunk/root, 1 at the tips)
	float sway = a_Color.a;
	float t = timeSeconds();
	float phase = dot(world.xz, vec2(0.21, 0.17)) + i_Params.y * 6.2831;
	float strength = length(u_Wind.xyz);
	vec3 dir = strength > 0.001 ? u_Wind.xyz / strength : vec3(1.0, 0.0, 0.0);
	float wave = sin(t * 1.7 + phase) * 0.6 + sin(t * 3.9 + phase * 1.7) * 0.25 + u_Wind.w * sin(t * 0.7 + phase * 0.3);
	world += dir * wave * sway * (0.05 + strength * 0.12);
	world.y -= abs(wave) * sway * strength * 0.02;
#endif
	v_WorldPos = world;
	v_Normal = normalize(n);
	v_UV = a_UV;
	v_Color = a_Color;
	v_Params = i_Params;
#ifdef SHADOW
	gl_Position = u_LightViewProj * vec4(world, 1.0);
#else
	gl_Position = u_ViewProj * vec4(world, 1.0);
#endif
}
