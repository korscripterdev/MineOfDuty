#version 150 core
// Screen-space reflections. Rays are marched in view space against the depth buffer for pixels the
// surface shaders marked as reflective (puddles, wet roads, water, glass). Misses fall back to the
// environment cubemap, which the caller has already applied, so this pass outputs the reflection
// color and its confidence for blending.
#include "../common/frame.glsl"

in vec2 v_UV;
uniform sampler2D u_Color;
uniform sampler2D u_Depth;
uniform sampler2D u_Normal;
uniform sampler2D u_Extra;
uniform int u_Steps;
uniform float u_MaxDistance;
out vec4 o_Color;

void main() {
	vec4 extra = texture(u_Extra, v_UV);
	float reflectivity = extra.g;
	vec4 nr = texture(u_Normal, v_UV);
	float d = texture(u_Depth, v_UV).r;
	if (reflectivity < 0.05 || d >= 1.0 || nr.w > 0.55) {
		o_Color = vec4(0.0);
		return;
	}
	vec3 vp = viewFromDepth(v_UV, d);
	vec3 vn = normalize((u_View * vec4(nr.xyz, 0.0)).xyz);
	vec3 vd = normalize(vp);
	vec3 rd = normalize(reflect(vd, vn));
	if (rd.z > 0.2) {
		// reflecting towards the camera rarely hits anything visible
		o_Color = vec4(0.0);
		return;
	}
	float jitter = ign(gl_FragCoord.xy);
	float stepLen = u_MaxDistance / float(u_Steps);
	vec3 pos = vp + vn * 0.05 + rd * stepLen * jitter;
	vec2 hitUV = vec2(-1.0);
	float thickness = 0.6;
	for (int i = 0; i < 96; i++) {
		if (i >= u_Steps) break;
		pos += rd * stepLen;
		stepLen *= 1.035;
		vec4 clip = u_Proj * vec4(pos, 1.0);
		if (clip.w <= 0.0) break;
		vec2 uv = clip.xy / clip.w * 0.5 + 0.5;
		if (uv.x < 0.0 || uv.x > 1.0 || uv.y < 0.0 || uv.y > 1.0) break;
		float sceneZ = viewFromDepth(uv, texture(u_Depth, uv).r).z;
		float diff = sceneZ - pos.z;
		if (diff > 0.0 && diff < thickness + stepLen) {
			// binary refinement
			vec3 a = pos - rd * stepLen, b = pos;
			for (int j = 0; j < 5; j++) {
				vec3 m = (a + b) * 0.5;
				vec4 mc = u_Proj * vec4(m, 1.0);
				vec2 muv = mc.xy / mc.w * 0.5 + 0.5;
				float mz = viewFromDepth(muv, texture(u_Depth, muv).r).z;
				if (mz - m.z > 0.0) b = m;
				else a = m;
			}
			vec4 bc = u_Proj * vec4(b, 1.0);
			hitUV = bc.xy / bc.w * 0.5 + 0.5;
			break;
		}
	}
	if (hitUV.x < 0.0) {
		o_Color = vec4(0.0);
		return;
	}
	vec2 edge = smoothstep(vec2(0.0), vec2(0.08), hitUV) * smoothstep(vec2(1.0), vec2(0.92), hitUV);
	float confidence = edge.x * edge.y * (1.0 - smoothstep(0.25, 0.55, nr.w));
	vec3 col = texture(u_Color, hitUV).rgb;
	float NoV = max(dot(vn, -vd), 0.0);
	float fresnel = 0.04 + 0.96 * pow(1.0 - NoV, 5.0);
	float weight = clamp(reflectivity * mix(0.35, 1.0, fresnel), 0.0, 1.0) * confidence;
	o_Color = vec4(col, weight);
}
