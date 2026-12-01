#version 150 core
#include "../common/frame.glsl"

in vec2 v_Local;
in vec4 v_Color;
in float v_Emissive;
in float v_Soft;
uniform sampler2D u_SceneDepth;
out vec4 o_Color;

void main() {
	float r = length(v_Local);
	float a = smoothstep(1.0, 0.2, r) * v_Color.a;
	float scene = linearDepth(texture(u_SceneDepth, gl_FragCoord.xy * u_Screen.zw).r);
	float self = linearDepth(gl_FragCoord.z);
	a *= clamp((scene - self) / max(v_Soft, 0.01), 0.0, 1.0);
	if (a < 0.003) discard;
	vec3 lit = v_Color.rgb * (u_GroundAmbient.rgb * 2.0 + u_SunColor.rgb * u_SunDir.w * 0.4);
	vec3 col = mix(lit, v_Color.rgb * 4.0, v_Emissive);
	o_Color = vec4(col, a);
}
