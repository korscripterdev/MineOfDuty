#version 150 core
// 3x3 tent upsample, additively blended onto the next larger mip.
in vec2 v_UV;
uniform sampler2D u_Source;
uniform vec2 u_SourceTexel;
uniform float u_Radius;
uniform float u_Strength;
out vec4 o_Color;

void main() {
	vec2 t = u_SourceTexel * u_Radius;
	vec3 s = texture(u_Source, v_UV + vec2(-t.x, -t.y)).rgb;
	s += texture(u_Source, v_UV + vec2(0.0, -t.y)).rgb * 2.0;
	s += texture(u_Source, v_UV + vec2(t.x, -t.y)).rgb;
	s += texture(u_Source, v_UV + vec2(-t.x, 0.0)).rgb * 2.0;
	s += texture(u_Source, v_UV).rgb * 4.0;
	s += texture(u_Source, v_UV + vec2(t.x, 0.0)).rgb * 2.0;
	s += texture(u_Source, v_UV + vec2(-t.x, t.y)).rgb;
	s += texture(u_Source, v_UV + vec2(0.0, t.y)).rgb * 2.0;
	s += texture(u_Source, v_UV + vec2(t.x, t.y)).rgb;
	o_Color = vec4(s / 16.0 * u_Strength, 1.0);
}
