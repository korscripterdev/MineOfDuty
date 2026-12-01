#version 150 core
#include "../common/frame.glsl"

in vec3 a_Position;
in vec3 a_Normal;
in vec2 a_UV;
in vec4 a_Color;
in vec4 i_Row0;
in vec4 i_Row1;
in vec4 i_Row2;
in vec4 i_Params;

out vec3 v_WorldPos;
flat out vec4 v_Params;

void main() {
	vec4 p = vec4(a_Position, 1.0);
	vec3 world = vec3(dot(i_Row0, p), dot(i_Row1, p), dot(i_Row2, p));
	// gentle swell for large water bodies
	float t = timeSeconds();
	float amp = i_Params.y;
	world.y += (sin(world.x * 0.08 + t * 0.9) + sin(world.z * 0.11 - t * 0.7)) * 0.08 * amp;
	v_WorldPos = world;
	v_Params = i_Params;
	gl_Position = u_ViewProj * vec4(world, 1.0);
}
