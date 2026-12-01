#version 150 core
// Instanced rain streaks (or snowflakes) placed procedurally in a box around the camera. Each instance
// derives its position from gl_InstanceID and time, so no per-drop data is uploaded.
#include "../common/frame.glsl"

uniform float u_Radius;
uniform float u_Height;
uniform float u_Snow;
out vec2 v_Local;
out float v_Alpha;

void main() {
	int id = gl_InstanceID;
	vec2 h = hash22(vec2(float(id) * 0.731, float(id) * 1.913));
	float h3 = hash12(vec2(float(id) * 3.17, 0.5));
	float t = timeSeconds();
	float speed = u_Snow > 0.5 ? 1.6 + h3 * 0.8 : 11.0 + h3 * 4.0;
	vec3 cam = u_CameraPos.xyz;
	// wrap drops in a box that follows the camera in fixed world cells (no swimming when turning)
	vec2 cellSize = vec2(u_Radius * 2.0);
	vec2 base = h * cellSize;
	vec2 rel = mod(base - cam.xz + u_Radius, cellSize) - u_Radius;
	float fall = mod(h3 * u_Height - t * speed, u_Height);
	vec3 drop = vec3(cam.x + rel.x, cam.y - u_Height * 0.35 + fall, cam.z + rel.y);
	vec3 wind = u_Wind.xyz * (u_Snow > 0.5 ? 0.9 : 0.35);
	if (u_Snow > 0.5) drop.xz += vec2(sin(t * 0.9 + h.x * 20.0), cos(t * 0.7 + h.y * 20.0)) * 0.4;
	vec3 velocity = normalize(vec3(wind.x, -speed, wind.z));
	float len = u_Snow > 0.5 ? 0.035 : 0.45 + h3 * 0.25;
	float width = u_Snow > 0.5 ? 0.035 : 0.012;
	const vec2 CORNERS[6] = vec2[6](vec2(-1.0, -1.0), vec2(1.0, -1.0), vec2(-1.0, 1.0), vec2(-1.0, 1.0), vec2(1.0, -1.0), vec2(1.0, 1.0));
	vec2 corner = CORNERS[gl_VertexID];
	vec3 toCam = normalize(cam - drop);
	vec3 side = normalize(cross(velocity, toCam)) * width;
	vec3 along = u_Snow > 0.5 ? normalize(cross(side, toCam)) * width : velocity * len * 0.5;
	vec3 world = drop + side * corner.x + along * corner.y;
	v_Local = corner;
	float dist = length(rel);
	v_Alpha = smoothstep(u_Radius, u_Radius * 0.6, dist) * smoothstep(0.3, 1.5, distance(drop, cam));
	gl_Position = u_ViewProj * vec4(world, 1.0);
}
