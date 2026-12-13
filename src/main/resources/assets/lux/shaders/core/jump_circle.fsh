#version 330
#extension GL_ARB_separate_shader_objects : require

layout(std140) uniform DynamicTransforms {
    mat4 ModelViewMat;
    mat4 TextureMat;
    vec4 ColorModulator;
    vec3 ModelOffset;
};

layout(location = 0) in vec2 localPos;
layout(location = 1) in vec2 ringParams;
layout(location = 2) in vec4 vertexColor;

layout(location = 0) out vec4 fragColor;

float sdStar8(vec2 p, float r, float innerRatio) {
    const float sector = 3.14159265359 / 8.0;
    float a = atan(p.y, p.x);
    float folded = abs(mod(a + sector, 2.0 * sector) - sector);
    vec2 q = length(p) * vec2(cos(folded), sin(folded));
    vec2 p0 = vec2(r, 0.0);
    vec2 p1 = r * innerRatio * vec2(cos(sector), sin(sector));
    vec2 e = p1 - p0;
    vec2 w = q - p0;
    vec2 proj = w - e * clamp(dot(w, e) / dot(e, e), 0.0, 1.0);
    float s = sign(w.x * e.y - w.y * e.x);
    return length(proj) * s;
}

float shapeDistance(vec2 p, float radius) {
#if LUX_SHAPE == 1
    float r = length(p);
    return min(abs(r - radius), abs(r - radius * 0.72) * 1.15);
#elif LUX_SHAPE == 2
    return abs(sdStar8(p, radius, 0.52));
#else
    return abs(length(p) - radius);
#endif
}

void main() {
    float radius = ringParams.x;
    float glowStrength = ringParams.y;
    float d = shapeDistance(localPos, radius);

    // Constant world-space stroke width with screen-space derivative anti-aliasing.
    float halfStroke = 0.014;
    float aa = max(fwidth(d), 0.0015);
    float line = 1.0 - smoothstep(halfStroke - aa, halfStroke + aa, d);
    float glow = exp(-150.0 * d * d) * 0.65 * glowStrength;

    float alpha = clamp(line + glow, 0.0, 1.0) * vertexColor.a;
    if (alpha < 0.004) discard;

    vec3 rgb = mix(vertexColor.rgb, vec3(1.0), line * 0.72);
    fragColor = vec4(rgb, alpha) * ColorModulator;
}
