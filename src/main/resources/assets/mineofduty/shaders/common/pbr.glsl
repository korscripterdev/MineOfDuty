// Physically based shading helpers (metallic/roughness workflow, GGX).
const float PI = 3.14159265359;

float D_GGX(float NoH, float a) {
	float a2 = a * a;
	float d = NoH * NoH * (a2 - 1.0) + 1.0;
	return a2 / (PI * d * d + 1e-7);
}

float V_SmithGGXCorrelated(float NoV, float NoL, float a) {
	float a2 = a * a;
	float gv = NoL * sqrt(NoV * NoV * (1.0 - a2) + a2);
	float gl = NoV * sqrt(NoL * NoL * (1.0 - a2) + a2);
	return 0.5 / (gv + gl + 1e-6);
}

vec3 F_Schlick(vec3 f0, float VoH) {
	float f = pow(1.0 - VoH, 5.0);
	return f0 + (1.0 - f0) * f;
}

vec3 F_SchlickRoughness(vec3 f0, float NoV, float rough) {
	return f0 + (max(vec3(1.0 - rough), f0) - f0) * pow(1.0 - NoV, 5.0);
}

// Analytic approximation of the split-sum environment BRDF (Karis, mobile).
vec2 envBRDF(float NoV, float rough) {
	const vec4 c0 = vec4(-1.0, -0.0275, -0.572, 0.022);
	const vec4 c1 = vec4(1.0, 0.0425, 1.04, -0.04);
	vec4 r = rough * c0 + c1;
	float a004 = min(r.x * r.x, exp2(-9.28 * NoV)) * r.x + r.y;
	return vec2(-1.04, 1.04) * a004 + r.zw;
}

// Cook-Torrance BRDF times N.L for one light.
vec3 brdf(vec3 n, vec3 v, vec3 l, vec3 albedo, float metallic, float rough, out vec3 specOut) {
	vec3 h = normalize(v + l);
	float NoL = max(dot(n, l), 0.0);
	float NoV = max(dot(n, v), 1e-4);
	float NoH = max(dot(n, h), 0.0);
	float VoH = max(dot(v, h), 0.0);
	float a = max(rough * rough, 0.002);
	vec3 f0 = mix(vec3(0.04), albedo, metallic);
	vec3 F = F_Schlick(f0, VoH);
	vec3 spec = D_GGX(NoH, a) * V_SmithGGXCorrelated(NoV, NoL, a) * F;
	vec3 kd = (1.0 - F) * (1.0 - metallic);
	specOut = spec * NoL;
	return kd * albedo / PI * NoL;
}

// Range attenuation with smooth windowing (Frostbite style).
float distanceAttenuation(float dist, float range) {
	float x = dist / max(range, 0.01);
	float w = clamp(1.0 - x * x * x * x, 0.0, 1.0);
	return w * w / (dist * dist + 1.0);
}
