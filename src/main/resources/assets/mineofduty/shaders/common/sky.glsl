// Procedural sky shared by the sky pass, the environment cubemap and fog in-scattering.
#include "frame.glsl"

vec3 skyGradient(vec3 dir) {
	float y = dir.y;
	float horizonBlend = pow(1.0 - clamp(y, 0.0, 1.0), 3.0);
	vec3 base = mix(u_SkyZenith.rgb, u_SkyHorizon.rgb, horizonBlend);
	// below horizon: fade to a darker ground haze
	vec3 ground = u_SkyHorizon.rgb * 0.45 + u_GroundAmbient.rgb * 0.25;
	base = mix(base, ground, smoothstep(0.0, -0.25, y));
	return base;
}

float miePhase(float cosTheta, float g) {
	float g2 = g * g;
	return (1.0 - g2) / (4.0 * 3.14159265 * pow(1.0 + g2 - 2.0 * g * cosTheta, 1.5));
}

vec3 sunGlow(vec3 dir) {
	vec3 sd = normalize(u_SunDir.xyz);
	float c = dot(dir, sd);
	float day = 1.0 - u_SunColor.w;
	vec3 glow = u_SunColor.rgb * (miePhase(c, 0.76) * 0.35 + miePhase(c, 0.2) * 0.08) * u_SunDir.w;
	// visible disc (sun by day, softer moon by night)
	float disc = smoothstep(day > 0.5 ? 0.99965 : 0.99985, day > 0.5 ? 0.99985 : 0.99995, c);
	glow += u_SunColor.rgb * disc * (day > 0.5 ? 40.0 : 6.0) * (1.0 - u_Misc.y * 0.85);
	return glow;
}

float cloudDensity(vec3 dir, float t) {
	if (dir.y <= 0.01) return 0.0;
	vec2 p = dir.xz / (dir.y + 0.12) * 1.6;
	p += u_Wind.xz * t * 0.004 + vec2(t * 0.003, 0.0);
	float n = fbm2(p * 1.3);
	float cover = mix(0.62, 0.18, u_Misc.y);
	float d = smoothstep(cover, cover + 0.28, n);
	return d * smoothstep(0.01, 0.12, dir.y);
}

vec3 stars(vec3 dir) {
	if (dir.y < 0.0) return vec3(0.0);
	vec2 g = floor(dir.xz / (dir.y + 0.3) * 220.0);
	float h = hash12(g);
	float s = step(0.9975, h) * (0.5 + 0.5 * sin(timeSeconds() * 2.0 + h * 50.0));
	return vec3(s) * u_SunColor.w * (1.0 - u_Misc.y);
}

// Infection aurora: sickly bands that fade as the world is restored.
vec3 infectionAurora(vec3 dir) {
	float inf = u_SkyZenith.w;
	if (inf <= 0.001 || dir.y < 0.0) return vec3(0.0);
	float t = timeSeconds() * 0.05;
	float band = sin(dir.x * 3.0 + t * 2.0 + fbm2(dir.xz * 2.0 + t) * 4.0) * 0.5 + 0.5;
	band = pow(band, 6.0) * smoothstep(0.05, 0.5, dir.y) * smoothstep(0.95, 0.4, dir.y);
	return vec3(0.55, 0.25, 0.7) * band * inf * 0.25;
}

vec3 skyColor(vec3 dir, bool withSun) {
	dir = normalize(dir);
	vec3 col = skyGradient(dir);
	col += stars(dir);
	col += infectionAurora(dir);
	if (withSun) col += sunGlow(dir);
	float cd = cloudDensity(dir, timeSeconds());
	vec3 sd = normalize(u_SunDir.xyz);
	float lit = 0.55 + 0.45 * max(dot(dir, sd), 0.0);
	vec3 cloudCol = mix(u_SkyHorizon.rgb * 0.9, u_SunColor.rgb * u_SunDir.w * 0.25 + u_SkyZenith.rgb * 0.6, lit * (1.0 - u_Misc.y * 0.6));
	cloudCol = mix(cloudCol, vec3(dot(cloudCol, vec3(0.333))) * 0.6, u_Misc.y);
	col = mix(col, cloudCol, cd * 0.92);
	col += vec3(0.75, 0.8, 1.0) * u_Misc.x * 2.5 * smoothstep(-0.1, 0.4, dir.y);
	return col;
}
