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
layout(location = 3) flat in int shapeMode;

layout(location = 0) out vec4 fragColor;

const float PI = 3.14159265359;

float sdSegment(vec2 p, vec2 a, vec2 b) {
    vec2 pa = p - a;
    vec2 ba = b - a;
    float h = clamp(dot(pa, ba) / dot(ba, ba), 0.0, 1.0);
    return length(pa - ba * h);
}

float sdStarN(vec2 p, float r, float points, float innerRatio) {
    float sector = PI / points;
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

float sdPolygonN(vec2 p, float r, float sides) {
    float sector = PI / sides;
    float a = atan(p.y, p.x);
    float folded = abs(mod(a + sector, 2.0 * sector) - sector);
    vec2 q = length(p) * vec2(cos(folded), sin(folded));
    vec2 p0 = vec2(r, 0.0);
    vec2 p1 = vec2(r * cos(sector * 2.0), r * sin(sector * 2.0));
    vec2 e = p1 - p0;
    vec2 w = q - p0;
    vec2 proj = w - e * clamp(dot(w, e) / dot(e, e), 0.0, 1.0);
    float s = sign(w.x * e.y - w.y * e.x);
    return length(proj) * s;
}

float sdPolarCurve(vec2 p, float baseR, float amp, float freq, float phase) {
    float len = length(p);
    float a = atan(p.y, p.x);
    float target = baseR + amp * cos(freq * a + phase);
    float slope = -amp * freq * sin(freq * a + phase) / max(len, 0.025);
    float grad = sqrt(1.0 + slope * slope);
    return abs(len - target) / grad;
}

float shapeDistance(vec2 p, float r, int mode) {
    float len = length(p);

    if (mode == 1) {
        // Ripple
        return min(abs(len - r), abs(len - r * 0.72) * 1.15);
    }
    if (mode == 2) {
        // Star (8-pointed)
        return abs(sdStarN(p, r, 8.0, 0.52));
    }
    if (mode == 3) {
        // Pentagram (5-pointed)
        return abs(sdStarN(p, r, 5.0, 0.40));
    }
    if (mode == 4) {
        // Hexagon
        return abs(sdPolygonN(p, r * 0.94, 6.0));
    }
    if (mode == 5) {
        // Octagon
        return abs(sdPolygonN(p, r * 0.96, 8.0));
    }
    if (mode == 6) {
        // Diamond (4-pointed astroid star)
        return abs(sdStarN(p, r, 4.0, 0.42));
    }
    if (mode == 7) {
        // Flower (6-petal polar rose)
        return sdPolarCurve(p, r * 0.78, r * 0.22, 6.0, 0.0);
    }
    if (mode == 8) {
        // Spiral (twin Archimedean arms + outer ring)
        float spacing = max(r * 0.45, 0.05);
        float a = atan(p.y, p.x);
        float wrap = fract(len / spacing - a / PI) - 0.5;
        float slope = spacing / (PI * max(len, 0.04));
        float spiral = abs(wrap) * spacing / sqrt(1.0 + slope * slope);
        float clippedSpiral = max(spiral, len - r * 0.96);
        return min(abs(len - r), clippedSpiral);
    }
    if (mode == 9) {
        // Crosshair
        float rings = min(abs(len - r), abs(len - r * 0.52));
        float ticks = min(sdSegment(abs(p), vec2(r * 0.34, 0.0), vec2(r * 1.08, 0.0)),
                          sdSegment(abs(p), vec2(0.0, r * 0.34), vec2(0.0, r * 1.08)));
        return min(rings, ticks);
    }
    if (mode == 10) {
        // Pulse Wave (12-lobe harmonic ring)
        return sdPolarCurve(p, r * 0.86, r * 0.14, 12.0, 0.0);
    }
    if (mode == 11) {
        // Rune (double ring + inscribed hexagram)
        float outer = min(abs(len - r), abs(len - r * 0.88));
        float hexagram = min(abs(sdPolygonN(p, r * 0.86, 3.0)), abs(sdPolygonN(-p, r * 0.86, 3.0)));
        return min(outer, hexagram);
    }

    // Circle (mode == 0)
    return abs(len - r);
}

void main() {
    float radius = ringParams.x;
    float glowStrength = ringParams.y;
    float d = shapeDistance(localPos, radius, shapeMode);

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
