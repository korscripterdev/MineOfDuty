#version 150 core
// 13-tap downsample (Jimenez, CoD: Advanced Warfare). The first pass applies a soft threshold and
// Karis averaging to suppress fireflies. Also used without threshold for the UI backdrop blur.
in vec2 v_UV;
uniform sampler2D u_Source;
uniform vec2 u_SourceTexel;
uniform float u_Threshold;   // < 0 disables thresholding
uniform float u_Knee;
uniform float u_Karis;
out vec4 o_Color;

vec3 prefilter(vec3 c) {
	if (u_Threshold < 0.0) return c;
	float br = max(c.r, max(c.g, c.b));
	float rq = clamp(br - u_Threshold + u_Knee, 0.0, 2.0 * u_Knee);
	rq = rq * rq / (4.0 * u_Knee + 1e-5);
	float w = max(rq, br - u_Threshold) / max(br, 1e-5);
	return c * w;
}

float karis(vec3 c) {
	return 1.0 / (1.0 + max(c.r, max(c.g, c.b)));
}

void main() {
	vec2 t = u_SourceTexel;
	vec3 a = texture(u_Source, v_UV + t * vec2(-2, -2)).rgb;
	vec3 b = texture(u_Source, v_UV + t * vec2(0, -2)).rgb;
	vec3 c = texture(u_Source, v_UV + t * vec2(2, -2)).rgb;
	vec3 d = texture(u_Source, v_UV + t * vec2(-2, 0)).rgb;
	vec3 e = texture(u_Source, v_UV).rgb;
	vec3 f = texture(u_Source, v_UV + t * vec2(2, 0)).rgb;
	vec3 g = texture(u_Source, v_UV + t * vec2(-2, 2)).rgb;
	vec3 h = texture(u_Source, v_UV + t * vec2(0, 2)).rgb;
	vec3 i = texture(u_Source, v_UV + t * vec2(2, 2)).rgb;
	vec3 j = texture(u_Source, v_UV + t * vec2(-1, -1)).rgb;
	vec3 k = texture(u_Source, v_UV + t * vec2(1, -1)).rgb;
	vec3 l = texture(u_Source, v_UV + t * vec2(-1, 1)).rgb;
	vec3 m = texture(u_Source, v_UV + t * vec2(1, 1)).rgb;
	vec3 res;
	if (u_Karis > 0.5) {
		vec3 g0 = (a + b + d + e) * 0.25;
		vec3 g1 = (b + c + e + f) * 0.25;
		vec3 g2 = (d + e + g + h) * 0.25;
		vec3 g3 = (e + f + h + i) * 0.25;
		vec3 g4 = (j + k + l + m) * 0.25;
		float w0 = karis(g0), w1 = karis(g1), w2 = karis(g2), w3 = karis(g3), w4 = karis(g4);
		res = (g0 * w0 * 0.125 + g1 * w1 * 0.125 + g2 * w2 * 0.125 + g3 * w3 * 0.125 + g4 * w4 * 0.5) /
			(w0 * 0.125 + w1 * 0.125 + w2 * 0.125 + w3 * 0.125 + w4 * 0.5);
	} else {
		res = e * 0.125 + (a + c + g + i) * 0.03125 + (b + d + f + h) * 0.0625 + (j + k + l + m) * 0.125;
	}
	o_Color = vec4(prefilter(max(res, vec3(0.0))), 1.0);
}
