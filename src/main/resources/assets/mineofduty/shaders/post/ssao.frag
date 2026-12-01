#version 150 core
// Screen-space ambient occlusion from the depth prepass. Normals are reconstructed from depth.
#include "../common/frame.glsl"

in vec2 v_UV;
uniform sampler2D u_Depth;
uniform float u_Radius;
uniform float u_Intensity;
out vec4 o_Color;

vec3 viewPos(vec2 uv) {
	return viewFromDepth(uv, texture(u_Depth, uv).r);
}

void main() {
	float d = texture(u_Depth, v_UV).r;
	if (d >= 1.0) {
		o_Color = vec4(1.0);
		return;
	}
	vec3 p = viewFromDepth(v_UV, d);
	vec2 px = u_Screen.zw * 2.0;
	vec3 pr = viewPos(v_UV + vec2(px.x, 0.0));
	vec3 pl = viewPos(v_UV - vec2(px.x, 0.0));
	vec3 pu = viewPos(v_UV + vec2(0.0, px.y));
	vec3 pd = viewPos(v_UV - vec2(0.0, px.y));
	vec3 dx = abs(pr.z - p.z) < abs(p.z - pl.z) ? pr - p : p - pl;
	vec3 dy = abs(pu.z - p.z) < abs(p.z - pd.z) ? pu - p : p - pd;
	vec3 n = normalize(cross(dx, dy));

	float rnd = ign(gl_FragCoord.xy) * 6.2831;
	float radius = u_Radius;
	float occlusion = 0.0;
	const int SAMPLES = 12;
	for (int i = 0; i < SAMPLES; i++) {
		float fi = float(i) + 0.5;
		float ang = rnd + fi * 2.39996;
		float r = sqrt(fi / float(SAMPLES));
		vec3 offset = vec3(cos(ang) * r, sin(ang) * r, 0.0);
		// orient the disc on the surface hemisphere
		vec3 t = normalize(cross(n, abs(n.y) < 0.99 ? vec3(0, 1, 0) : vec3(1, 0, 0)));
		vec3 b = cross(n, t);
		vec3 h = t * offset.x + b * offset.y + n * (0.3 + 0.7 * (1.0 - r));
		vec3 s = p + h * radius;
		vec4 clip = u_Proj * vec4(s, 1.0);
		vec2 suv = clip.xy / clip.w * 0.5 + 0.5;
		if (suv.x < 0.0 || suv.x > 1.0 || suv.y < 0.0 || suv.y > 1.0) continue;
		float sz = viewPos(suv).z;
		float range = smoothstep(0.0, 1.0, radius / max(abs(p.z - sz), 1e-3));
		occlusion += (sz >= s.z + 0.03 ? 1.0 : 0.0) * range;
	}
	float ao = 1.0 - occlusion / float(SAMPLES) * u_Intensity;
	o_Color = vec4(clamp(ao, 0.0, 1.0), 0.0, 0.0, 1.0);
}
