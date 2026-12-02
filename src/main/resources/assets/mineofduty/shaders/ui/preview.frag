#version 150 core
in vec3 v_Normal;
in vec3 v_Pos;
in vec4 v_Color;
uniform vec3 u_Tint;
uniform vec3 u_Emissive;
out vec4 o_Color;

void main() {
	vec3 n = normalize(v_Normal);
	vec3 key = normalize(vec3(0.5, 0.8, 0.6));
	vec3 fill = normalize(vec3(-0.7, 0.2, 0.4));
	vec3 v = normalize(vec3(0.0, 0.3, 1.0));
	vec3 albedo = u_Tint * v_Color.rgb;
	float diff = max(dot(n, key), 0.0) * 0.9 + max(dot(n, fill), 0.0) * 0.3 + 0.18;
	float spec = pow(max(dot(reflect(-key, n), v), 0.0), 32.0) * 0.4;
	float rim = pow(1.0 - max(dot(n, v), 0.0), 3.0) * 0.5;
	vec3 c = albedo * diff + vec3(spec) + vec3(0.6, 0.75, 0.8) * rim + u_Emissive;
	o_Color = vec4(pow(c, vec3(1.0 / 2.2)), 1.0);
}
