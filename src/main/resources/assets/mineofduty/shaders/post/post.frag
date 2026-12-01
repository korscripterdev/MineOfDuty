#version 150 core
// Final HDR → LDR composite: bloom, lens flare, depth of field, camera motion blur, exposure,
// ACES tone mapping, color grading (including infection grading), chromatic aberration, vignette,
// film grain and color-vision-deficiency compensation.
#include "../common/frame.glsl"

in vec2 v_UV;
uniform sampler2D u_Color;
uniform sampler2D u_Bloom;
uniform sampler2D u_Depth;
uniform sampler2D u_Exposure;
uniform float u_BloomStrength;
uniform float u_Vignette;
uniform float u_Grain;
uniform float u_Chromatic;
uniform float u_MotionBlur;
uniform float u_LensFlare;
uniform vec4 u_Dof;          // x enabled, y focus distance, z focus range, w max blur (pixels)
uniform vec4 u_Grade;        // x saturation, y contrast, z warmth, w fade-to-black
uniform vec3 u_Lift;
uniform vec3 u_Gain;
uniform vec3 u_SunScreen;    // xy sun position in uv, z visibility
uniform int u_ColorBlind;    // 0 none, 1 protanopia, 2 deuteranopia, 3 tritanopia
uniform float u_Flash;       // damage / lightning screen flash
out vec4 o_Color;

vec3 aces(vec3 x) {
	const mat3 inM = mat3(0.59719, 0.07600, 0.02840, 0.35458, 0.90834, 0.13383, 0.04823, 0.01566, 0.83777);
	const mat3 outM = mat3(1.60475, -0.10208, -0.00327, -0.53108, 1.10813, -0.07276, -0.07367, -0.00605, 1.07602);
	vec3 v = inM * x;
	vec3 a = v * (v + 0.0245786) - 0.000090537;
	vec3 b = v * (0.983729 * v + 0.4329510) + 0.238081;
	return clamp(outM * (a / b), 0.0, 1.0);
}

vec3 sampleScene(vec2 uv) {
	if (u_Chromatic <= 0.0) return texture(u_Color, uv).rgb;
	vec2 dir = (uv - 0.5) * u_Chromatic * 0.006;
	return vec3(texture(u_Color, uv + dir).r, texture(u_Color, uv).g, texture(u_Color, uv - dir).b);
}

vec3 daltonize(vec3 c, int mode) {
	mat3 sim;
	if (mode == 1) sim = mat3(0.0, 0.0, 0.0, 2.02344, 1.0, 0.0, -2.52581, 0.0, 1.0);
	else if (mode == 2) sim = mat3(1.0, 0.494207, 0.0, 0.0, 0.0, 0.0, 0.0, 1.24827, 1.0);
	else sim = mat3(1.0, 0.0, -0.395913, 0.0, 1.0, 0.801109, 0.0, 0.0, 0.0);
	const mat3 rgb2lms = mat3(17.8824, 3.45565, 0.0299566, 43.5161, 27.1554, 0.184309, 4.11935, 3.86714, 1.46709);
	const mat3 lms2rgb = mat3(0.0809444479, -0.0102485335, -0.000365296938, -0.130504409, 0.0540193266, -0.00412161469, 0.116721066, -0.113614708, 0.693511405);
	vec3 simulated = lms2rgb * (sim * (rgb2lms * c));
	vec3 err = c - simulated;
	vec3 shift = vec3(0.0, err.r * 0.7 + err.g, err.r * 0.7 + err.b);
	return clamp(c + shift, 0.0, 1.0);
}

void main() {
	vec2 uv = v_UV;
	vec3 col = sampleScene(uv);
	float depth = texture(u_Depth, uv).r;

	// camera motion blur by reprojecting the depth buffer
	if (u_MotionBlur > 0.0) {
		vec3 wp = worldFromDepth(uv, depth >= 1.0 ? 0.9999 : depth);
		vec4 prev = u_PrevViewProj * vec4(wp, 1.0);
		vec2 prevUV = prev.xy / prev.w * 0.5 + 0.5;
		vec2 vel = (uv - prevUV) * u_MotionBlur;
		float len = length(vel * u_Screen.xy);
		if (len > 1.0) {
			vel *= min(1.0, 40.0 / len);
			vec3 acc = col;
			for (int i = 1; i < 8; i++) acc += texture(u_Color, uv - vel * (float(i) / 8.0)).rgb;
			col = acc / 8.0;
		}
	}

	// depth of field (used for cinematics and menus)
	if (u_Dof.x > 0.5) {
		float lin = linearDepth(depth);
		float coc = clamp(abs(lin - u_Dof.y) / max(u_Dof.z, 0.01) - 0.25, 0.0, 1.0) * u_Dof.w;
		if (coc > 0.5) {
			vec3 acc = col;
			float wsum = 1.0;
			for (int i = 0; i < 16; i++) {
				float a = float(i) * 2.39996;
				float r = sqrt(float(i) / 16.0) * coc;
				vec2 o = vec2(cos(a), sin(a)) * r * u_Screen.zw;
				vec3 s = texture(u_Color, uv + o).rgb;
				float w = 1.0 + dot(s, vec3(0.3)) * 0.4;
				acc += s * w;
				wsum += w;
			}
			col = acc / wsum;
		}
	}

	col += texture(u_Bloom, uv).rgb * u_BloomStrength;

	// lens flare ghosts along the line through the sun's screen position
	if (u_LensFlare > 0.0 && u_SunScreen.z > 0.01) {
		vec2 sunUV = u_SunScreen.xy;
		vec2 axis = vec2(0.5) - sunUV;
		vec3 flare = vec3(0.0);
		for (int i = 1; i <= 4; i++) {
			vec2 gp = sunUV + axis * (float(i) * 0.45);
			float dd = length((uv - gp) * vec2(u_Clip.w, 1.0));
			float size = 0.02 + float(i) * 0.015;
			flare += vec3(1.0, 0.75, 0.5) * smoothstep(size, size * 0.4, dd) * 0.06 / float(i);
		}
		float halo = length((uv - sunUV) * vec2(u_Clip.w, 1.0));
		flare += vec3(1.0, 0.85, 0.6) * smoothstep(0.35, 0.0, halo) * 0.05;
		col += flare * u_SunScreen.z * u_LensFlare;
	}

	float exposure = texture(u_Exposure, vec2(0.5)).r;
	col *= exposure;
	col += u_Flash * vec3(0.9, 0.95, 1.0);
	col = aces(col);

	// grading
	float l = dot(col, vec3(0.2126, 0.7152, 0.0722));
	col = mix(vec3(l), col, u_Grade.x);
	col = (col - 0.5) * u_Grade.y + 0.5;
	col *= mix(vec3(1.0), vec3(1.06, 1.0, 0.92), u_Grade.z) * mix(vec3(1.0), vec3(0.94, 1.0, 1.08), -min(u_Grade.z, 0.0));
	col = col * u_Gain + u_Lift * (1.0 - col);
	col = clamp(col, 0.0, 1.0);

	if (u_Vignette > 0.0) {
		vec2 d = (uv - 0.5) * vec2(u_Clip.w, 1.0);
		col *= 1.0 - smoothstep(0.45, 1.2, length(d)) * u_Vignette;
	}
	if (u_Grain > 0.0) {
		float g = hash12(uv * u_Screen.xy + fract(timeSeconds() * 13.7) * 100.0) - 0.5;
		col += g * u_Grain * (1.0 - l * 0.6);
	}
	col *= 1.0 - u_Grade.w;
	if (u_ColorBlind > 0) col = daltonize(col, u_ColorBlind);
	// output in gamma space for FXAA (luma in alpha)
	col = pow(max(col, 0.0), vec3(1.0 / 2.2));
	o_Color = vec4(col, dot(col, vec3(0.299, 0.587, 0.114)));
}
