#version 150 core
// Depth-aware separable blur for SSAO.
#include "../common/frame.glsl"

in vec2 v_UV;
uniform sampler2D u_Source;
uniform sampler2D u_Depth;
uniform vec2 u_Direction;
out vec4 o_Color;

void main() {
	float center = linearDepth(texture(u_Depth, v_UV).r);
	float sum = 0.0;
	float wsum = 0.0;
	for (int i = -4; i <= 4; i++) {
		vec2 uv = v_UV + u_Direction * u_Screen.zw * float(i) * 1.5;
		float d = linearDepth(texture(u_Depth, uv).r);
		float w = exp(-float(i * i) / 12.0) * (1.0 / (1.0 + abs(d - center) * 4.0));
		sum += texture(u_Source, uv).r * w;
		wsum += w;
	}
	o_Color = vec4(sum / max(wsum, 1e-4), 0.0, 0.0, 1.0);
}
