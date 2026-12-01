#version 150 core
#include "../common/frame.glsl"

in vec2 v_Local;
in float v_Alpha;
uniform float u_Intensity;
uniform float u_Snow;
uniform sampler2D u_SceneDepth;
out vec4 o_Color;

void main() {
	float shape = u_Snow > 0.5 ? smoothstep(1.0, 0.3, length(v_Local)) : (1.0 - abs(v_Local.x)) * smoothstep(1.0, 0.6, abs(v_Local.y));
	// drops behind opaque geometry are hidden by the depth test; additionally fade near surfaces
	float scene = linearDepth(texture(u_SceneDepth, gl_FragCoord.xy * u_Screen.zw).r);
	float self = linearDepth(gl_FragCoord.z);
	float soft = clamp((scene - self) * 2.0, 0.0, 1.0);
	vec3 light = u_GroundAmbient.rgb * 1.6 + u_SunColor.rgb * u_SunDir.w * 0.25 + vec3(u_Misc.x * 3.0);
	float a = shape * v_Alpha * u_Intensity * soft * (u_Snow > 0.5 ? 0.9 : 0.35);
	o_Color = vec4(light * (u_Snow > 0.5 ? 1.2 : 0.9), a);
}
