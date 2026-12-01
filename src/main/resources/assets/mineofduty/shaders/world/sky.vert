#version 150 core
// Sky dome as a full-screen triangle at the far plane; the view ray is reconstructed per pixel.
#include "../common/frame.glsl"

out vec3 v_Ray;
uniform mat4 u_FaceInvViewProj;
uniform float u_CubeFace;

void main() {
	vec2 p = vec2(float((gl_VertexID << 1) & 2), float(gl_VertexID & 2)) * 2.0 - 1.0;
	mat4 inv = u_CubeFace > 0.5 ? u_FaceInvViewProj : u_InvViewProj;
	vec4 w = inv * vec4(p, 1.0, 1.0);
	v_Ray = w.xyz / w.w - (u_CubeFace > 0.5 ? vec3(0.0) : u_CameraPos.xyz);
	gl_Position = vec4(p, 1.0, 1.0);
}
