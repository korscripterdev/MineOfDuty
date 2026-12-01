#version 150 core
// Temporal eye adaptation: reads the averaged log luminance and moves the stored exposure towards
// the target with separate speeds for brightening and darkening.
uniform sampler2D u_Luminance;
uniform sampler2D u_Previous;
uniform float u_MaxLod;
uniform float u_Dt;
uniform float u_Bias;
uniform float u_Enabled;
out vec4 o_Color;

void main() {
	vec2 lw = textureLod(u_Luminance, vec2(0.5), u_MaxLod).rg;
	float avgLog = lw.x / max(lw.y, 1e-4);
	float avgLum = exp2(avgLog);
	float target = 0.18 / clamp(avgLum, 0.02, 12.0);
	target = clamp(target, 0.25, 6.0) * exp2(u_Bias);
	if (u_Enabled < 0.5) target = exp2(u_Bias);
	float prev = texture(u_Previous, vec2(0.5)).r;
	if (prev <= 0.0 || prev != prev) prev = target;
	float speed = target > prev ? 1.1 : 2.6;
	float exposure = prev + (target - prev) * (1.0 - exp(-speed * u_Dt));
	o_Color = vec4(exposure, 0.0, 0.0, 1.0);
}
