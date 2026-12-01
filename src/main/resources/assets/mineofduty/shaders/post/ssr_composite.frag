#version 150 core
// Blends blurred SSR results over the scene color.
in vec2 v_UV;
uniform sampler2D u_Color;
uniform sampler2D u_Reflection;
uniform vec2 u_ReflTexel;
out vec4 o_Color;

void main() {
	vec3 base = texture(u_Color, v_UV).rgb;
	vec4 r = vec4(0.0);
	float wsum = 0.0;
	for (int x = -1; x <= 1; x++) {
		for (int y = -1; y <= 1; y++) {
			vec4 s = texture(u_Reflection, v_UV + vec2(x, y) * u_ReflTexel);
			float w = (x == 0 && y == 0) ? 2.0 : 1.0;
			r += s * w;
			wsum += w;
		}
	}
	r /= wsum;
	o_Color = vec4(mix(base, r.rgb, clamp(r.a, 0.0, 1.0)), 1.0);
}
