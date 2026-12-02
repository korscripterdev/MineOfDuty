#version 150 core
// Main surface shader: PBR lighting with cascaded sun shadows, dynamic lights, image based ambient,
// SSAO, contact shadows, rain wetness, puddles with ripples, snow cover and the restoration wave.
#include "../common/frame.glsl"
#include "../common/materials.glsl"

in vec3 v_WorldPos;
in vec3 v_Normal;
in vec2 v_UV;
in vec4 v_Color;
flat in vec4 v_Params;

#ifdef DEPTH_ONLY

void main() {
#ifdef FOLIAGE
	int id = int(v_Params.x + 0.5);
	vec2 uv = v_UV * u_MatProps[id].w;
	if (texture(u_Albedo, vec3(uv, u_MatAlbedo[id].w)).a < 0.45) discard;
#endif
}

#else

#include "../common/lighting.glsl"
#include "../common/weather.glsl"

uniform samplerCube u_EnvMap;
uniform sampler2D u_SSAO;
uniform sampler2D u_DepthPre;
uniform float u_SsaoEnabled;
uniform float u_ContactShadows;
#ifdef TERRAIN
uniform vec4 u_TerrainMats; // material ids for grass, rock, dirt, road
#endif

out vec4 o_Color;
out vec4 o_Normal;
out vec4 o_Extra;

struct Surface {
	vec3 albedo;
	vec3 normal;
	float rough;
	float metal;
	float ao;
	vec3 emissive;
	float alpha;
};

vec4 sampleLayer(int id, vec2 uv, out vec4 detail) {
	float layer = u_MatAlbedo[id].w;
	vec2 suv = uv * u_MatProps[id].w;
	detail = texture(u_Detail, vec3(suv, layer));
	return texture(u_Albedo, vec3(suv, layer));
}

#ifdef TERRAIN
vec4 triplanarLayer(int id, vec3 p, vec3 n, out vec4 detail) {
	vec3 w = pow(abs(n), vec3(4.0));
	w /= (w.x + w.y + w.z);
	vec4 dx, dy, dz;
	vec4 ax = sampleLayer(id, p.zy, dx);
	vec4 ay = sampleLayer(id, p.xz, dy);
	vec4 az = sampleLayer(id, p.xy, dz);
	detail = dx * w.x + dy * w.y + dz * w.z;
	return ax * w.x + ay * w.y + az * w.z;
}
#endif

float contactShadow(vec3 worldPos, vec3 l) {
	if (u_ContactShadows < 0.5) return 1.0;
	vec3 vp = (u_View * vec4(worldPos, 1.0)).xyz;
	vec3 vl = (u_View * vec4(l, 0.0)).xyz;
	float stepLen = 0.06;
	float jitter = ign(gl_FragCoord.xy);
	for (int i = 1; i <= 8; i++) {
		vec3 sp = vp + vl * stepLen * (float(i) + jitter);
		vec4 clip = u_Proj * vec4(sp, 1.0);
		vec2 uv = clip.xy / clip.w * 0.5 + 0.5;
		if (uv.x < 0.0 || uv.x > 1.0 || uv.y < 0.0 || uv.y > 1.0) break;
		float sceneZ = -linearDepth(texture(u_DepthPre, uv).r);
		float diff = sceneZ - sp.z;
		if (diff > 0.02 && diff < 0.35) return 0.25;
	}
	return 1.0;
}

void main() {
	int id = int(v_Params.x + 0.5);
	vec3 n = normalize(v_Normal);
	if (!gl_FrontFacing) n = -n;
	Surface s;
	vec4 detail;
#ifdef TERRAIN
	vec4 splat = v_Color;
	splat /= max(splat.r + splat.g + splat.b + splat.a, 1e-3);
	vec4 dg, dr, dd, da;
	int gm = int(u_TerrainMats.x + 0.5), rm = int(u_TerrainMats.y + 0.5), dm = int(u_TerrainMats.z + 0.5), am = int(u_TerrainMats.w + 0.5);
	vec4 cg = sampleLayer(gm, v_WorldPos.xz, dg);
	vec4 cr = triplanarLayer(rm, v_WorldPos, n, dr);
	vec4 cd = sampleLayer(dm, v_WorldPos.xz, dd);
	vec4 ca = sampleLayer(am, v_WorldPos.xz, da);
	// height-based blending keeps transitions crisp instead of muddy
	vec4 hts = vec4(dg.a, dr.a, dd.a, da.a) + splat * 1.5;
	float hmax = max(max(hts.x, hts.y), max(hts.z, hts.w)) - 0.35;
	vec4 bw = max(hts - hmax, 0.0) * step(0.001, splat);
	bw /= max(bw.x + bw.y + bw.z + bw.w, 1e-4);
	s.albedo = cg.rgb * u_MatAlbedo[gm].rgb * bw.x + cr.rgb * u_MatAlbedo[rm].rgb * bw.y + cd.rgb * u_MatAlbedo[dm].rgb * bw.z + ca.rgb * u_MatAlbedo[am].rgb * bw.w;
	detail = dg * bw.x + dr * bw.y + dd * bw.z + da * bw.w;
	s.rough = dot(bw, vec4(u_MatProps[gm].x, u_MatProps[rm].x, u_MatProps[dm].x, u_MatProps[am].x));
	s.metal = 0.0;
	s.alpha = 1.0;
	s.emissive = vec3(0.0);
	float normalStrength = 0.9;
	vec2 baseUV = v_WorldPos.xz;
	bool allowPuddles = bw.w > 0.3 || bw.z > 0.4;
#else
	vec4 c = sampleLayer(id, v_UV, detail);
	s.albedo = c.rgb * u_MatAlbedo[id].rgb * v_Color.rgb;
	s.alpha = c.a;
#ifdef FOLIAGE
	if (s.alpha < 0.45) discard;
#endif
	s.rough = u_MatProps[id].x;
	s.metal = u_MatProps[id].y;
	s.emissive = u_MatEmissive[id].rgb * v_Params.z;
	float normalStrength = u_MatProps[id].z;
	vec2 baseUV = v_UV * u_MatProps[id].w;
	bool allowPuddles = matFlag(id, 1.0);
#endif
	// per-instance color: values >= 16 carry a packed RGB565 tint (characters' clothing, skin, hair),
	// smaller values are a random variation that keeps repeated props from looking identical
	if (v_Params.y >= 16.0) {
		float code = v_Params.y - 16.0;
		vec3 tint = vec3(floor(code / 2048.0) / 31.0, floor(mod(code, 2048.0) / 32.0) / 63.0, mod(code, 32.0) / 31.0);
		s.albedo *= tint * 1.25;
	} else {
		s.albedo *= 0.9 + 0.2 * fract(v_Params.y * 7.31);
	}
	s.ao = detail.a;
	vec3 tn = vec3((detail.rg * 2.0 - 1.0) * normalStrength, 1.0);
	s.rough = clamp(s.rough * (0.6 + detail.b * 0.8), 0.03, 1.0);

	// ---- weather: wetness, puddles, ripples, snow
	float exposure = v_Params.w;
	float up = clamp(n.y, 0.0, 1.0);
	float wet = u_Weather.x * exposure * mix(0.55, 1.0, up);
	float puddle = allowPuddles ? puddleMask(v_WorldPos, n) * exposure : 0.0;
	float porosity = clamp(s.rough, 0.2, 1.0);
	s.albedo *= mix(1.0, 0.45 + 0.4 * (1.0 - porosity), wet);
	s.rough = mix(s.rough, 0.12, wet * 0.75);
	if (puddle > 0.001) {
		vec2 rip = rainRipples(v_WorldPos.xz, u_Weather.y);
		tn = mix(tn, vec3(rip * 0.9, 1.0), puddle);
		s.rough = mix(s.rough, 0.015, puddle);
		s.albedo = mix(s.albedo, s.albedo * 0.35, puddle);
		s.metal = mix(s.metal, 0.0, puddle);
		s.ao = mix(s.ao, 1.0, puddle);
	} else if (wet > 0.3 && u_Weather.y > 0.01 && up > 0.6) {
		tn.xy += rainRipples(v_WorldPos.xz, u_Weather.y) * 0.25 * wet;
	}
	float snow = u_Weather.w * smoothstep(0.55, 0.85, n.y) * exposure;
	s.albedo = mix(s.albedo, vec3(0.86, 0.88, 0.92), snow);
	s.rough = mix(s.rough, 0.6, snow);

	mat3 tbn = cotangentFrame(n, v_WorldPos, baseUV);
	vec3 N = normalize(tbn * normalize(tn));

	// ---- restoration wave from the tower during the ending
	float waveR = u_SkyHorizon.w;
	vec3 waveGlow = vec3(0.0);
	if (waveR >= 0.0) {
		float d = distance(v_WorldPos.xz, u_TowerPos.xz);
		float inside = smoothstep(waveR, waveR - 30.0, d);
		float lum = dot(s.albedo, vec3(0.3, 0.59, 0.11));
		s.albedo = mix(s.albedo, s.albedo * vec3(0.92, 1.08, 1.0) + lum * 0.05, inside);
		waveGlow = vec3(0.35, 0.85, 1.0) * smoothstep(12.0, 0.0, abs(d - waveR)) * 3.0;
	}

	// ---- lighting
	vec3 V = normalize(u_CameraPos.xyz - v_WorldPos);
	float viewDist = length(u_CameraPos.xyz - v_WorldPos);
	vec3 L = normalize(u_SunDir.xyz);
	float shadow = sunShadow(v_WorldPos, n, viewDist);
	if (shadow > 0.01 && viewDist < 40.0) shadow *= contactShadow(v_WorldPos, L);
	// cloud shadows drifting over the landscape
	float clouds = 1.0 - u_GroundAmbient.w * smoothstep(0.35, 0.75, fbm2(v_WorldPos.xz * 0.004 + u_Wind.xz * timeSeconds() * 0.002));
	vec3 spec;
	vec3 diff = brdf(N, V, L, s.albedo, s.metal, s.rough, spec);
#ifdef FOLIAGE
	// thin leaves transmit light from behind
	diff += s.albedo * max(dot(-n, L), 0.0) * 0.35 / PI;
#endif
	vec3 sun = (diff + spec) * u_SunColor.rgb * u_SunDir.w * shadow * clouds;
	vec3 local = dynamicLights(v_WorldPos, N, V, s.albedo, s.metal, s.rough);

	float ssao = u_SsaoEnabled > 0.5 ? texture(u_SSAO, gl_FragCoord.xy * u_Screen.zw).r : 1.0;
	float ao = min(s.ao, ssao);
	float NoV = max(dot(N, V), 1e-4);
	vec3 f0 = mix(vec3(0.04), s.albedo, s.metal);
	vec3 F = F_SchlickRoughness(f0, NoV, s.rough);
	vec3 kd = (1.0 - F) * (1.0 - s.metal);
	float maxLod = u_Misc.w;
	vec3 irradiance = textureLod(u_EnvMap, N, maxLod).rgb;
	irradiance = mix(irradiance, mix(u_GroundAmbient.rgb, u_SkyZenith.rgb, N.y * 0.5 + 0.5), 0.35);
	vec3 R = reflect(-V, N);
	vec3 prefiltered = textureLod(u_EnvMap, R, s.rough * maxLod).rgb;
	// horizon occlusion: reflections below the surface are not visible
	prefiltered *= clamp(1.0 + dot(R, n), 0.0, 1.0);
	vec2 brdfLut = envBRDF(NoV, s.rough);
	vec3 ambient = (kd * s.albedo * irradiance + prefiltered * (F * brdfLut.x + brdfLut.y)) * ao;

	vec3 color = sun + local + ambient + s.emissive + waveGlow;
	o_Color = vec4(color, 1.0);
	o_Normal = vec4(N, s.rough);
	// metallic, reflectivity for SSR (puddles and wet surfaces reflect strongly), emissive mask
	float reflectivity = clamp(max(puddle, wet * 0.35) + (1.0 - s.rough) * 0.25, 0.0, 1.0);
	o_Extra = vec4(s.metal, reflectivity, clamp(dot(s.emissive, vec3(0.333)), 0.0, 1.0), 1.0);
}

#endif
