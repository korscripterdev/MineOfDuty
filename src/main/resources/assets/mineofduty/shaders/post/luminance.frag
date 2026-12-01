#version 150 core
// Log luminance of the HDR image, center-weighted, written to a mipmapped texture for auto exposure.
in vec2 v_UV;
uniform sampler2D u_Source;
out vec4 o_Color;

void main() {
	vec3 c = texture(u_Source, v_UV).rgb;
	float l = dot(c, vec3(0.2126, 0.7152, 0.0722));
	vec2 dc = v_UV - 0.5;
	float weight = 1.0 - smoothstep(0.1, 0.75, length(dc));
	o_Color = vec4(log2(max(l, 1e-4)) * (0.25 + weight * 0.75), 0.25 + weight * 0.75, 0.0, 1.0);
}
