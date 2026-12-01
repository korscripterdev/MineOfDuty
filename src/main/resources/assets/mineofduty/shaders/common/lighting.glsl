// Dynamic lights and cascaded sun shadows.
#include "pbr.glsl"

#define MAX_LIGHTS 32

layout(std140) uniform Lights {
	vec4 u_LightPosRange[MAX_LIGHTS];    // xyz position, w range
	vec4 u_LightColor[MAX_LIGHTS];       // rgb color * intensity, w type (0 point, 1 spot)
	vec4 u_LightDirCone[MAX_LIGHTS];     // xyz spot direction, w cos(outer)
	vec4 u_LightCount;                   // x count, y cos inner falloff width
};

layout(std140) uniform Shadows {
	mat4 u_ShadowMatrix[3];
	vec4 u_CascadeSplits;   // view-space far distance of each cascade, w = enabled
	vec4 u_ShadowParams;    // x texel size, y bias, z softness, w cascade count
};

uniform sampler2DShadow u_ShadowMap0;
uniform sampler2DShadow u_ShadowMap1;
uniform sampler2DShadow u_ShadowMap2;

float sampleCascade(int c, vec3 uvz) {
	if (c == 0) return texture(u_ShadowMap0, uvz);
	if (c == 1) return texture(u_ShadowMap1, uvz);
	return texture(u_ShadowMap2, uvz);
}

float pcf(int c, vec3 uvz, float radius) {
	float texel = u_ShadowParams.x * radius;
	float sum = 0.0;
	// 12-tap rotated disc
	float ang = hash12(gl_FragCoord.xy) * 6.2831;
	mat2 rot = mat2(cos(ang), -sin(ang), sin(ang), cos(ang));
	const vec2 disc[12] = vec2[12](vec2(-0.326, -0.406), vec2(-0.840, -0.074), vec2(-0.696, 0.457), vec2(-0.203, 0.621),
		vec2(0.962, -0.195), vec2(0.473, -0.480), vec2(0.519, 0.767), vec2(0.185, -0.893),
		vec2(0.507, 0.064), vec2(0.896, 0.412), vec2(-0.322, -0.933), vec2(-0.792, -0.598));
	for (int i = 0; i < 12; i++) {
		sum += sampleCascade(c, vec3(uvz.xy + rot * disc[i] * texel, uvz.z));
	}
	return sum / 12.0;
}

float sunShadow(vec3 worldPos, vec3 n, float viewDist) {
	if (u_CascadeSplits.w < 0.5) return 1.0;
	int c = viewDist < u_CascadeSplits.x ? 0 : (viewDist < u_CascadeSplits.y ? 1 : (viewDist < u_CascadeSplits.z ? 2 : 3));
	if (c > 2) return 1.0;
	float nl = clamp(dot(n, normalize(u_SunDir.xyz)), 0.0, 1.0);
	vec3 offsetPos = worldPos + n * (0.04 + 0.08 * float(c)) * (1.0 - nl * 0.5);
	vec4 sp = u_ShadowMatrix[c] * vec4(offsetPos, 1.0);
	vec3 uvz = sp.xyz / sp.w * 0.5 + 0.5;
	if (uvz.x <= 0.0 || uvz.x >= 1.0 || uvz.y <= 0.0 || uvz.y >= 1.0 || uvz.z >= 1.0) return 1.0;
	uvz.z -= u_ShadowParams.y * (1.0 + float(c));
	float s = pcf(c, uvz, u_ShadowParams.z * (c == 0 ? 1.0 : 0.6));
	// fade the last cascade out
	if (c == 2) s = mix(s, 1.0, smoothstep(u_CascadeSplits.z * 0.85, u_CascadeSplits.z, viewDist));
	return s;
}

// Sum of point/spot light contributions.
vec3 dynamicLights(vec3 p, vec3 n, vec3 v, vec3 albedo, float metallic, float rough) {
	vec3 total = vec3(0.0);
	int count = int(u_LightCount.x);
	for (int i = 0; i < MAX_LIGHTS; i++) {
		if (i >= count) break;
		vec3 lp = u_LightPosRange[i].xyz;
		float range = u_LightPosRange[i].w;
		vec3 dl = lp - p;
		float dist = length(dl);
		if (dist > range) continue;
		vec3 l = dl / max(dist, 1e-4);
		float att = distanceAttenuation(dist, range);
		if (u_LightColor[i].w > 0.5) {
			float cd = dot(-l, normalize(u_LightDirCone[i].xyz));
			float outer = u_LightDirCone[i].w;
			att *= smoothstep(outer, outer + max(u_LightCount.y, 0.01), cd);
		}
		vec3 spec;
		vec3 diff = brdf(n, v, l, albedo, metallic, rough, spec);
		total += (diff + spec) * u_LightColor[i].rgb * att;
	}
	return total;
}
