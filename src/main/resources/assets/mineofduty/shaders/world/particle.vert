#version 150 core
// Camera-facing particles. Per-instance: i_Row0 = position.xyz + size, i_Row1 = color rgba,
// i_Row2 = x rotation, y emissive, z soft fade distance.
#include "../common/frame.glsl"

in vec3 a_Position;
in vec4 i_Row0;
in vec4 i_Row1;
in vec4 i_Row2;

out vec2 v_Local;
out vec4 v_Color;
out float v_Emissive;
out float v_Soft;

void main() {
	vec3 right = vec3(u_View[0][0], u_View[1][0], u_View[2][0]);
	vec3 up = vec3(u_View[0][1], u_View[1][1], u_View[2][1]);
	float c = cos(i_Row2.x), s = sin(i_Row2.x);
	vec2 corner = vec2(a_Position.x * c - a_Position.y * s, a_Position.x * s + a_Position.y * c);
	vec3 world = i_Row0.xyz + (right * corner.x + up * corner.y) * i_Row0.w;
	v_Local = a_Position.xy;
	v_Color = i_Row1;
	v_Emissive = i_Row2.y;
	v_Soft = i_Row2.z;
	gl_Position = u_ViewProj * vec4(world, 1.0);
}
