#version 150 core
// Item preview: a single mesh lit by a fixed studio rig, rendered into an offscreen target for the UI.
in vec3 a_Position;
in vec3 a_Normal;
in vec4 a_Color;
uniform mat4 u_Model;
uniform mat4 u_ViewProj;
out vec3 v_Normal;
out vec3 v_Pos;
out vec4 v_Color;

void main() {
	vec4 w = u_Model * vec4(a_Position, 1.0);
	v_Pos = w.xyz;
	v_Normal = normalize(mat3(u_Model) * a_Normal);
	v_Color = a_Color;
	gl_Position = u_ViewProj * w;
}
