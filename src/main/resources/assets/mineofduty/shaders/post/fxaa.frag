#version 150 core
// FXAA 3.11 (quality preset 12-ish) operating on gamma-space color with luma in alpha. Also performs
// the final upscale from the internal render resolution to the window.
in vec2 v_UV;
uniform sampler2D u_Source;
uniform vec2 u_SourceTexel;
uniform float u_Enabled;
out vec4 o_Color;

float luma(vec2 uv) {
	return texture(u_Source, uv).a;
}

void main() {
	vec4 center = texture(u_Source, v_UV);
	if (u_Enabled < 0.5) {
		o_Color = vec4(center.rgb, 1.0);
		return;
	}
	vec2 t = u_SourceTexel;
	float lM = center.a;
	float lN = luma(v_UV + vec2(0.0, t.y));
	float lS = luma(v_UV - vec2(0.0, t.y));
	float lE = luma(v_UV + vec2(t.x, 0.0));
	float lW = luma(v_UV - vec2(t.x, 0.0));
	float lMin = min(lM, min(min(lN, lS), min(lE, lW)));
	float lMax = max(lM, max(max(lN, lS), max(lE, lW)));
	float range = lMax - lMin;
	if (range < max(0.0312, lMax * 0.125)) {
		o_Color = vec4(center.rgb, 1.0);
		return;
	}
	float lNW = luma(v_UV + vec2(-t.x, t.y));
	float lNE = luma(v_UV + vec2(t.x, t.y));
	float lSW = luma(v_UV + vec2(-t.x, -t.y));
	float lSE = luma(v_UV + vec2(t.x, -t.y));
	float edgeH = abs(lNW + lNE - 2.0 * lN) + 2.0 * abs(lW + lE - 2.0 * lM) + abs(lSW + lSE - 2.0 * lS);
	float edgeV = abs(lNW + lSW - 2.0 * lW) + 2.0 * abs(lN + lS - 2.0 * lM) + abs(lNE + lSE - 2.0 * lE);
	bool horizontal = edgeH >= edgeV;
	float stepLen = horizontal ? t.y : t.x;
	float l1 = horizontal ? lS : lW;
	float l2 = horizontal ? lN : lE;
	float g1 = abs(l1 - lM), g2 = abs(l2 - lM);
	bool steeper1 = g1 >= g2;
	float gScaled = 0.25 * max(g1, g2);
	if (steeper1) stepLen = -stepLen;
	float lLocalAvg = 0.5 * ((steeper1 ? l1 : l2) + lM);
	vec2 uv = v_UV;
	if (horizontal) uv.y += stepLen * 0.5;
	else uv.x += stepLen * 0.5;
	vec2 off = horizontal ? vec2(t.x, 0.0) : vec2(0.0, t.y);
	vec2 uv1 = uv - off, uv2 = uv + off;
	float e1 = luma(uv1) - lLocalAvg, e2 = luma(uv2) - lLocalAvg;
	bool r1 = abs(e1) >= gScaled, r2 = abs(e2) >= gScaled;
	const float QUALITY[10] = float[10](1.0, 1.0, 1.0, 1.5, 2.0, 2.0, 2.0, 2.0, 4.0, 8.0);
	for (int i = 0; i < 10; i++) {
		if (r1 && r2) break;
		if (!r1) {
			uv1 -= off * QUALITY[i];
			e1 = luma(uv1) - lLocalAvg;
			r1 = abs(e1) >= gScaled;
		}
		if (!r2) {
			uv2 += off * QUALITY[i];
			e2 = luma(uv2) - lLocalAvg;
			r2 = abs(e2) >= gScaled;
		}
	}
	float d1 = horizontal ? v_UV.x - uv1.x : v_UV.y - uv1.y;
	float d2 = horizontal ? uv2.x - v_UV.x : uv2.y - v_UV.y;
	bool dir1 = d1 < d2;
	float dist = min(d1, d2);
	float edgeLen = d1 + d2;
	float pixelOffset = -dist / edgeLen + 0.5;
	bool centerSmaller = lM < lLocalAvg;
	bool correct = ((dir1 ? e1 : e2) < 0.0) != centerSmaller;
	float finalOffset = correct ? pixelOffset : 0.0;
	float lAvg = (1.0 / 12.0) * (2.0 * (lN + lS + lE + lW) + lNW + lNE + lSW + lSE);
	float sub = clamp(abs(lAvg - lM) / range, 0.0, 1.0);
	float sub2 = (-2.0 * sub + 3.0) * sub * sub;
	finalOffset = max(finalOffset, sub2 * sub2 * 0.75);
	vec2 fuv = v_UV;
	if (horizontal) fuv.y += finalOffset * stepLen;
	else fuv.x += finalOffset * stepLen;
	o_Color = vec4(texture(u_Source, fuv).rgb, 1.0);
}
