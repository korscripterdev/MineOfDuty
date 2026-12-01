// Material table (uniform buffer binding 2). Index comes from the per-instance parameter vector.
#define MAX_MATERIALS 64

layout(std140) uniform Materials {
	vec4 u_MatAlbedo[MAX_MATERIALS];   // rgb tint, w texture layer
	vec4 u_MatProps[MAX_MATERIALS];    // x roughness, y metallic, z normal strength, w uv scale
	vec4 u_MatEmissive[MAX_MATERIALS]; // rgb emissive color, w flags (1 puddles, 2 foliage, 4 water-tight interior, 8 glass)
};

uniform sampler2DArray u_Albedo;
uniform sampler2DArray u_Detail;   // rg normal, b roughness modulation, a ambient occlusion

bool matFlag(int id, float bit) {
	return mod(floor(u_MatEmissive[id].w / bit), 2.0) > 0.5;
}

// Builds a tangent frame from screen-space derivatives (no stored tangents needed).
mat3 cotangentFrame(vec3 n, vec3 p, vec2 uv) {
	vec3 dp1 = dFdx(p);
	vec3 dp2 = dFdy(p);
	vec2 duv1 = dFdx(uv);
	vec2 duv2 = dFdy(uv);
	vec3 dp2perp = cross(dp2, n);
	vec3 dp1perp = cross(n, dp1);
	vec3 t = dp2perp * duv1.x + dp1perp * duv2.x;
	vec3 b = dp2perp * duv1.y + dp1perp * duv2.y;
	float invmax = inversesqrt(max(dot(t, t), dot(b, b)) + 1e-12);
	return mat3(t * invmax, b * invmax, n);
}
