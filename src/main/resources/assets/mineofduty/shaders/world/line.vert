#version 150 core
// Debug and editor lines (colliders, navigation, gizmos). Color in a_Color.
#include "../common/frame.glsl"

in vec3 a_Position;
in vec4 a_Color;
out vec4 v_Color;

void main() {
	v_Color = a_Color;
	gl_Position = u_ViewProj * vec4(a_Position, 1.0);
}
