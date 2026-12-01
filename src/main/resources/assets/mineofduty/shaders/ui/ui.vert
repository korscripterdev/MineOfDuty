#version 150 core
in vec2 a_Position;
in vec2 a_UV;
in vec4 a_Color;
in vec4 a_Data;
in vec4 a_Extra;

uniform vec2 u_Screen;

out vec2 v_UV;
out vec4 v_Color;
out vec4 v_Data;
out vec4 v_Extra;

void main() {
	v_UV = a_UV;
	v_Color = a_Color;
	v_Data = a_Data;
	v_Extra = a_Extra;
	vec2 ndc = a_Position / u_Screen * 2.0 - 1.0;
	gl_Position = vec4(ndc.x, -ndc.y, 0.0, 1.0);
}
