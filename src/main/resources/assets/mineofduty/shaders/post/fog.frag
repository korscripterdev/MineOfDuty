#version 150 core
// Atmospheric pass: exponential height fog with sun in-scattering plus volumetric light shafts
// ray-marched through the sun's shadow cascade, and the infection haze that disappears when the
// world is restored.
#include "../common/sky.glsl"

in vec2 v_UV;
uniform sampler2D u_Color;
uniform sampler2D u_Depth;
uniform sampler2DShadow u_ShadowMap;
uniform mat4 u_ShadowMatrix;
uniform int u_VolumetricSteps;
out vec4 o_Color;

float heightFogIntegral(vec3 ro, vec3 rd, float dist) {
	float density = u_FogColor.w;
	float falloff = max(u_FogParams.x, 1e-4);
	float h0 = ro.y - u_FogParams.y;
	float fogAmount = density * exp(-h0 * falloff);
	if (abs(rd.y) > 1e-4) fogAmount *= (1.0 - exp(-dist * rd.y * falloff)) / (rd.y * falloff);
	else fogAmount *= dist;
	return 1.0 - exp(-fogAmount);
}

void main() {
	vec3 col = texture(u_Color, v_UV).rgb;
	float d = texture(u_Depth, v_UV).r;
	vec3 ro = u_CameraPos.xyz;
	vec3 wp = worldFromDepth(v_UV, d);
	vec3 rd = wp - ro;
	float dist = length(rd);
	rd /= max(dist, 1e-4);
	bool sky = d >= 1.0;
	if (sky) dist = 1500.0;

	vec3 sd = normalize(u_SunDir.xyz);
	float cosT = dot(rd, sd);
	vec3 fogCol = u_FogColor.rgb + u_SunColor.rgb * u_SunDir.w * miePhase(cosT, 0.6) * u_FogParams.z;
	float fog = heightFogIntegral(ro, rd, dist);
	if (sky) fog *= 0.35;
	col = mix(col, fogCol, fog);

	// volumetric shafts
	if (u_VolumetricSteps > 0 && u_FogParams.w > 0.001 && u_SunDir.w > 0.01) {
		float maxDist = min(dist, 120.0);
		int steps = u_VolumetricSteps;
		float stepLen = maxDist / float(steps);
		float jitter = ign(gl_FragCoord.xy);
		float accum = 0.0;
		for (int i = 0; i < 48; i++) {
			if (i >= steps) break;
			vec3 p = ro + rd * stepLen * (float(i) + jitter);
			vec4 sp = u_ShadowMatrix * vec4(p, 1.0);
			vec3 uvz = sp.xyz / sp.w * 0.5 + 0.5;
			float lit = 1.0;
			if (uvz.x > 0.0 && uvz.x < 1.0 && uvz.y > 0.0 && uvz.y < 1.0 && uvz.z < 1.0) lit = texture(u_ShadowMap, uvz);
			float heightD = exp(-max(p.y - u_FogParams.y, 0.0) * u_FogParams.x * 0.5);
			accum += lit * heightD;
		}
		accum = accum / float(steps) * (maxDist / 120.0);
		float phase = miePhase(cosT, 0.72) * 4.0 + 0.15;
		col += u_SunColor.rgb * u_SunDir.w * accum * phase * u_FogParams.w * (0.25 + u_FogColor.w * 20.0);
	}

	// infection haze tints distant geometry with a sickly violet-green
	float inf = u_SkyZenith.w;
	if (inf > 0.001) {
		float haze = (1.0 - exp(-dist * 0.0025)) * inf * 0.45;
		col = mix(col, vec3(0.22, 0.2, 0.26) * (u_GroundAmbient.rgb * 2.0 + 0.15), haze);
	}
	o_Color = vec4(col, 1.0);
}
