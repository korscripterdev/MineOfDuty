// Rain-driven surface effects: wetness darkening, puddle masks and animated rain ripples.

// Puddles collect in low, flat areas: a large-scale noise mask thresholded by the current puddle level.
float puddleMask(vec3 worldPos, vec3 n) {
	float level = u_Weather.z;
	if (level <= 0.001) return 0.0;
	float flatness = smoothstep(0.92, 0.985, n.y);
	float noise = fbm2(worldPos.xz * 0.11) * 0.75 + valueNoise(worldPos.xz * 0.9) * 0.25;
	float threshold = 1.0 - level * 0.75;
	return smoothstep(threshold, threshold + 0.06, noise) * flatness;
}

// One ring per cell, re-seeded every cycle so drops land at random places.
vec2 rippleCell(vec2 uv, float t, vec2 offset) {
	vec2 cell = floor(uv + offset);
	vec2 h = hash22(cell);
	float phase = fract(t * (0.9 + h.x * 0.6) + h.y);
	vec2 center = cell + 0.2 + 0.6 * hash22(cell + floor(t * (0.9 + h.x * 0.6) + h.y));
	vec2 d = (uv + offset) - center;
	float r = length(d);
	float ring = phase * 0.55;
	float w = smoothstep(0.08, 0.0, abs(r - ring)) * (1.0 - phase) * (1.0 - phase);
	return r > 1e-4 ? d / r * w * sin((r - ring) * 60.0) : vec2(0.0);
}

// Tangent-space XY normal perturbation from rain ripples.
vec2 rainRipples(vec2 worldXZ, float intensity) {
	if (intensity <= 0.001) return vec2(0.0);
	float t = timeSeconds();
	vec2 uv = worldXZ * 2.2;
	vec2 r = rippleCell(uv, t, vec2(0.0)) + rippleCell(uv, t + 0.37, vec2(0.5, 0.5));
	r += rippleCell(uv * 1.7, t * 1.3 + 0.61, vec2(0.25, 0.75)) * 0.6;
	return r * intensity;
}
