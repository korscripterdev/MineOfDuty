#version 150 core
// Water surface: animated normals, depth-based absorption, refraction of the scene behind it,
// Fresnel reflection of the environment (screen-space reflections are added later by the SSR pass),
// rain ripples and shoreline foam. v_Params: x flow speed, y wave amplitude, z murkiness, w infection tint.
#include "../common/frame.glsl"
#include "../common/pbr.glsl"
#include "../common/weather.glsl"

in vec3 v_WorldPos;
flat in vec4 v_Params;

uniform sampler2D u_SceneColor;
uniform sampler2D u_SceneDepth;
uniform samplerCube u_EnvMap;

out vec4 o_Color;
out vec4 o_Normal;
out vec4 o_Extra;

vec2 waveGrad(vec2 p, float t) {
	vec2 g = vec2(0.0);
	float e = 0.15;
	float h0 = fbm2(p * 0.35 + vec2(t * 0.05, t * 0.03));
	float hx = fbm2((p + vec2(e, 0.0)) * 0.35 + vec2(t * 0.05, t * 0.03));
	float hz = fbm2((p + vec2(0.0, e)) * 0.35 + vec2(t * 0.05, t * 0.03));
	g += vec2(hx - h0, hz - h0) / e * 0.6;
	float d0 = valueNoise(p * 1.7 - vec2(t * 0.3, t * 0.2));
	float dx = valueNoise((p + vec2(e, 0.0)) * 1.7 - vec2(t * 0.3, t * 0.2));
	float dz = valueNoise((p + vec2(0.0, e)) * 1.7 - vec2(t * 0.3, t * 0.2));
	g += vec2(dx - d0, dz - d0) / e * 0.08;
	return g;
}

void main() {
	float t = timeSeconds() * (0.6 + v_Params.x);
	vec2 grad = waveGrad(v_WorldPos.xz, t) * (0.4 + v_Params.y * 0.6);
	grad += rainRipples(v_WorldPos.xz, u_Weather.y) * 1.6;
	vec3 N = normalize(vec3(-grad.x, 1.0, -grad.y));
	vec3 V = normalize(u_CameraPos.xyz - v_WorldPos);
	vec2 screenUV = gl_FragCoord.xy * u_Screen.zw;

	float sceneDepth = texture(u_SceneDepth, screenUV).r;
	float sceneLin = linearDepth(sceneDepth);
	float waterLin = linearDepth(gl_FragCoord.z);
	float thickness = max(sceneLin - waterLin, 0.0);

	// refraction: offset lookup by the normal, but never sample things in front of the water
	vec2 refrUV = screenUV + N.xz * 0.03 * clamp(thickness, 0.0, 1.0);
	float refrDepth = linearDepth(texture(u_SceneDepth, refrUV).r);
	if (refrDepth < waterLin) refrUV = screenUV;
	vec3 refr = texture(u_SceneColor, refrUV).rgb;

	vec3 deep = mix(vec3(0.02, 0.07, 0.08), vec3(0.06, 0.05, 0.03), v_Params.z);
	deep = mix(deep, vec3(0.08, 0.03, 0.09), v_Params.w * u_SkyZenith.w);
	vec3 absorb = exp(-thickness * mix(vec3(0.45, 0.12, 0.09), vec3(0.3, 0.25, 0.2), v_Params.z) * (1.0 + v_Params.z * 2.0));
	vec3 lit = deep * (u_SunColor.rgb * u_SunDir.w * 0.15 + u_GroundAmbient.rgb);
	vec3 transmitted = mix(lit, refr, absorb);

	vec3 R = reflect(-V, N);
	vec3 env = textureLod(u_EnvMap, R, 0.5).rgb;
	float fres = 0.02 + 0.98 * pow(1.0 - max(dot(N, V), 0.0), 5.0);
	vec3 L = normalize(u_SunDir.xyz);
	vec3 H = normalize(L + V);
	float specular = pow(max(dot(N, H), 0.0), 600.0) * u_SunDir.w * 8.0;

	float foam = smoothstep(0.35, 0.0, thickness) * (0.6 + 0.4 * valueNoise(v_WorldPos.xz * 3.0 + t));
	vec3 col = mix(transmitted, env, fres * 0.85) + u_SunColor.rgb * specular;
	col = mix(col, vec3(0.8) * (u_SunColor.rgb * u_SunDir.w * 0.3 + u_GroundAmbient.rgb), foam * 0.6);
	// soften the shoreline edge
	float edge = smoothstep(0.0, 0.08, thickness);
	o_Color = vec4(mix(refr, col, edge), 1.0);
	o_Normal = vec4(N, 0.02);
	o_Extra = vec4(0.0, fres * edge, 0.0, 1.0);
}
