#version 150 core
// Minimal program used when a shader fails to compile. Draws meshes in flat magenta so broken
// materials are obvious without stopping the frame.
in vec3 a_Position;
in vec4 i_Row0;
in vec4 i_Row1;
in vec4 i_Row2;
uniform mat4 u_ViewProj;
uniform int u_Instanced;

void main() {
	vec3 p = a_Position;
	if (u_Instanced == 1) {
		vec4 h = vec4(a_Position, 1.0);
		p = vec3(dot(i_Row0, h), dot(i_Row1, h), dot(i_Row2, h));
	}
	gl_Position = u_ViewProj * vec4(p, 1.0);
}
