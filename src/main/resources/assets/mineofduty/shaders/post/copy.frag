#version 150 core
in vec2 v_UV;
uniform sampler2D u_Source;
uniform vec4 u_Tint;
out vec4 o_Color;

void main() {
	o_Color = texture(u_Source, v_UV) * u_Tint;
}
