// Per-frame data shared by every world shader (uniform buffer binding 0, std140).
layout(std140) uniform Frame {
	mat4 u_View;
	mat4 u_Proj;
	mat4 u_ViewProj;
	mat4 u_InvView;
	mat4 u_InvProj;
	mat4 u_InvViewProj;
	mat4 u_PrevViewProj;
	vec4 u_CameraPos;      // xyz camera position, w = time in seconds
	vec4 u_SunDir;         // xyz direction towards the sun (or moon at night), w = direct light intensity
	vec4 u_SunColor;       // rgb light color, w = night factor (0 day .. 1 night)
	vec4 u_SkyZenith;      // rgb, w = infection level (0..1)
	vec4 u_SkyHorizon;     // rgb, w = restoration wave radius (meters, <0 inactive)
	vec4 u_GroundAmbient;  // rgb, w = cloud shadow strength
	vec4 u_FogColor;       // rgb, w = density
	vec4 u_FogParams;      // x height falloff, y base height, z sun scatter, w volumetric strength
	vec4 u_Weather;        // x wetness, y rain intensity, z puddle level, w snow cover
	vec4 u_Wind;           // xyz direction * strength, w gust (0..1)
	vec4 u_Screen;         // xy render size, zw 1/size
	vec4 u_Clip;           // x near, y far, z tan(fov/2), w aspect
	vec4 u_Misc;           // x lightning flash, y cloud cover, z frame index, w env max lod
	vec4 u_TowerPos;       // xyz tower top (orb), w orb corruption (1 infected .. 0 restored)
};

float timeSeconds() { return u_CameraPos.w; }

float linearDepth(float d) {
	float z = d * 2.0 - 1.0;
	return 2.0 * u_Clip.x * u_Clip.y / (u_Clip.y + u_Clip.x - z * (u_Clip.y - u_Clip.x));
}

vec3 worldFromDepth(vec2 uv, float depth) {
	vec4 clip = vec4(uv * 2.0 - 1.0, depth * 2.0 - 1.0, 1.0);
	vec4 w = u_InvViewProj * clip;
	return w.xyz / w.w;
}

vec3 viewFromDepth(vec2 uv, float depth) {
	vec4 clip = vec4(uv * 2.0 - 1.0, depth * 2.0 - 1.0, 1.0);
	vec4 v = u_InvProj * clip;
	return v.xyz / v.w;
}

float hash12(vec2 p) {
	vec3 p3 = fract(vec3(p.xyx) * 0.1031);
	p3 += dot(p3, p3.yzx + 33.33);
	return fract((p3.x + p3.y) * p3.z);
}

vec2 hash22(vec2 p) {
	vec3 p3 = fract(vec3(p.xyx) * vec3(0.1031, 0.1030, 0.0973));
	p3 += dot(p3, p3.yzx + 33.33);
	return fract((p3.xx + p3.yz) * p3.zy);
}

float valueNoise(vec2 p) {
	vec2 i = floor(p);
	vec2 f = fract(p);
	vec2 u = f * f * (3.0 - 2.0 * f);
	return mix(mix(hash12(i), hash12(i + vec2(1, 0)), u.x), mix(hash12(i + vec2(0, 1)), hash12(i + vec2(1, 1)), u.x), u.y);
}

float fbm2(vec2 p) {
	float s = 0.0, a = 0.5;
	for (int i = 0; i < 5; i++) {
		s += valueNoise(p) * a;
		p = p * 2.03 + vec2(17.1, 9.7);
		a *= 0.5;
	}
	return s;
}

// Interleaved gradient noise for dithering ray marches.
float ign(vec2 pixel) {
	return fract(52.9829189 * fract(dot(pixel, vec2(0.06711056, 0.00583715)) + u_Misc.z * 0.618));
}
