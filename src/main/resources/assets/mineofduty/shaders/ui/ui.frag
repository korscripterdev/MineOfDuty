#version 150 core
// UI primitive shader.
// v_Data.x selects the primitive: 0 rounded box (also circles, lines, shadows), 1 SDF glyph,
// 2 textured image, 3 blurred backdrop panel. For shapes v_UV holds coordinates relative to the
// shape center, v_Data.y the corner radius and v_Data.zw the half size; v_Extra.x is the border
// width (0 = filled) and v_Extra.y the edge softness in pixels.
in vec2 v_UV;
in vec4 v_Color;
in vec4 v_Data;
in vec4 v_Extra;

uniform sampler2D u_Atlas;
uniform sampler2D u_Blur;
uniform sampler2D u_Image;
uniform vec2 u_Screen;
uniform float u_Saturation;

out vec4 o_Color;

float sdRoundBox(vec2 p, vec2 halfSize, float r) {
	r = min(r, min(halfSize.x, halfSize.y));
	vec2 q = abs(p) - halfSize + r;
	return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
}

float shapeAlpha(vec2 local) {
	float d = sdRoundBox(local, v_Data.zw, v_Data.y);
	float soft = max(v_Extra.y, 0.75);
	if (v_Extra.x > 0.0) {
		d = abs(d + v_Extra.x * 0.5) - v_Extra.x * 0.5;
	}
	return 1.0 - smoothstep(-soft, soft, d);
}

void main() {
	int type = int(v_Data.x + 0.5);
	vec4 c;
	if (type == 1) {
		float d = texture(u_Atlas, v_UV).r;
		float w = max(fwidth(d) * 0.7, 1e-4);
		float bias = v_Extra.z;
		float a = smoothstep(0.5 - bias - w, 0.5 - bias + w, d);
		c = vec4(v_Color.rgb, v_Color.a * a);
	} else if (type == 2) {
		c = texture(u_Image, v_UV) * v_Color;
	} else if (type == 3) {
		vec2 suv = gl_FragCoord.xy / u_Screen;
		vec3 b = texture(u_Blur, suv).rgb;
		float l = dot(b, vec3(0.2126, 0.7152, 0.0722));
		b = mix(vec3(l), b, u_Saturation);
		vec3 tinted = mix(b, v_Color.rgb, v_Color.a);
		c = vec4(tinted, shapeAlpha(v_UV));
	} else {
		c = vec4(v_Color.rgb, v_Color.a * shapeAlpha(v_UV));
	}
	if (c.a <= 0.002) discard;
	o_Color = c;
}
