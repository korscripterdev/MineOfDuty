#version 150 core
#include "../common/sky.glsl"

in vec3 v_Ray;
uniform float u_CubeFace;
out vec4 o_Color;
out vec4 o_Normal;
out vec4 o_Extra;

void main() {
	vec3 dir = normalize(v_Ray);
	vec3 col = skyColor(dir, u_CubeFace < 0.5);
	o_Color = vec4(col, 1.0);
	o_Normal = vec4(0.0, 0.0, 0.0, 1.0);
	o_Extra = vec4(0.0);
}
