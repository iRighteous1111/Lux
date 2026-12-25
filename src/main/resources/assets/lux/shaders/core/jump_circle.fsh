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

float sdRing(vec2 p, float r) {
    return abs(length(p) - r);
}

float sdSegment(vec2 p, vec2 a, vec2 b) {
    vec2 pa = p - a;
    vec2 ba = b - a;
    float h = clamp(dot(pa, ba) / dot(ba, ba), 0.0, 1.0);
    return length(pa - ba * h);
}

float sdStarOutline(vec2 p, float r, float points, float innerRatio) {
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

float sdPolygon(vec2 p, float r, float sides) {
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

// Interlaced Schlafli star polygon {n/k} connecting vertex i to (i + k) mod n.
float sdSchlafli(vec2 p, float r, int n, int k, float rot) {
    float stepAngle = 2.0 * PI / float(n);
    float d = 1e6;
    for (int i = 0; i < n; i++) {
        float a0 = rot + float(i) * stepAngle;
        float a1 = rot + float(i + k) * stepAngle;
        vec2 v0 = r * vec2(cos(a0), sin(a0));
        vec2 v1 = r * vec2(cos(a1), sin(a1));
        d = min(d, sdSegment(p, v0, v1));
    }
    return d;
}

float sdPolarCurve(vec2 p, float baseR, float amp, float freq, float phase) {
    float len = length(p);
    float a = atan(p.y, p.x);
    float target = baseR + amp * cos(freq * a + phase);
    float slope = -amp * freq * sin(freq * a + phase) / max(len, 0.025);
    float grad = sqrt(1.0 + slope * slope);
    return abs(len - target) / grad;
}

// Angular-folded radial ticks between radii r0 and r1.
float sdSpokes(vec2 p, float r0, float r1, float count, float rot) {
    float sector = PI / count;
    float a = atan(p.y, p.x) - rot;
    float folded = abs(mod(a + sector, 2.0 * sector) - sector);
    vec2 q = length(p) * vec2(cos(folded), sin(folded));
    return sdSegment(q, vec2(r0, 0.0), vec2(r1, 0.0));
}

// Add new shapes by appending a JumpShape enum entry and matching its ordinal here.
float shapeDistance(vec2 p, float r, int mode) {
    float len = length(p);

    if (mode == 1) {
        // Double Ring
        return min(sdRing(p, r), sdRing(p, r * 0.74) * 1.1);
    }
    if (mode == 2) {
        // Triple Ring
        return min(sdRing(p, r), min(sdRing(p, r * 0.76), sdRing(p, r * 0.52)));
    }
    if (mode == 3) {
        // Diamond
        return min(abs(sdPolygon(p, r, 4.0)), abs(sdPolygon(p, r * 0.62, 4.0)));
    }
    if (mode == 4) {
        // Sparkle (4-pointed sharp star)
        return abs(sdStarOutline(p, r, 4.0, 0.34));
    }
    if (mode == 5) {
        // Star (5-pointed outline)
        return abs(sdStarOutline(p, r, 5.0, 0.40));
    }
    if (mode == 6) {
        // Starburst (8-pointed outline)
        return abs(sdStarOutline(p, r, 8.0, 0.48));
    }
    if (mode == 7) {
        // Hexagon
        return abs(sdPolygon(p, r * 0.95, 6.0));
    }
    if (mode == 8) {
        // Octagon
        return abs(sdPolygon(p, r * 0.96, 8.0));
    }
    if (mode == 9) {
        // Pentagram {5/2}
        return min(sdRing(p, r), sdSchlafli(p, r * 0.96, 5, 2, PI * 0.5));
    }
    if (mode == 10) {
        // Hexagram {6/2}
        return min(min(sdRing(p, r), sdRing(p, r * 0.88)), sdSchlafli(p, r * 0.86, 6, 2, PI * 0.5));
    }
    if (mode == 11) {
        // Heptagram {7/3} acute
        return min(sdRing(p, r), sdSchlafli(p, r * 0.96, 7, 3, PI * 0.5));
    }
    if (mode == 12) {
        // Heptagram Wide {7/2}
        return min(min(sdRing(p, r), sdRing(p, r * 0.88)), sdSchlafli(p, r * 0.87, 7, 2, PI * 0.5));
    }
    if (mode == 13) {
        // Octagram {8/3}
        return min(sdRing(p, r), min(sdRing(p, r * 0.40), sdSchlafli(p, r * 0.96, 8, 3, 0.0)));
    }
    if (mode == 14) {
        // Nonagram {9/4}
        return min(sdRing(p, r), sdSchlafli(p, r * 0.96, 9, 4, PI * 0.5));
    }
    if (mode == 15) {
        // Dodecagram {12/5}
        return min(sdRing(p, r), sdSchlafli(p, r * 0.96, 12, 5, 0.0));
    }
    if (mode == 16) {
        // Flower (6-petal polar rose)
        return min(sdPolarCurve(p, r * 0.76, r * 0.24, 6.0, 0.0), sdRing(p, r * 0.24));
    }
    if (mode == 17) {
        // Lotus (dual layered 8-petal rose)
        return min(sdRing(p, r), min(sdPolarCurve(p, r * 0.76, r * 0.20, 8.0, 0.0), sdPolarCurve(p, r * 0.56, r * 0.16, 8.0, PI)));
    }
    if (mode == 18) {
        // Spiral (twin Archimedean arms + outer ring)
        float spacing = max(r * 0.45, 0.05);
        float a = atan(p.y, p.x);
        float wrap = fract(len / spacing - a / PI) - 0.5;
        float slope = spacing / (PI * max(len, 0.04));
        float spiral = abs(wrap) * spacing / sqrt(1.0 + slope * slope);
        float clippedSpiral = max(spiral, len - r * 0.96);
        return min(sdRing(p, r), clippedSpiral);
    }
    if (mode == 19) {
        // Crosshair
        float rings = min(sdRing(p, r), sdRing(p, r * 0.52));
        return min(rings, sdSpokes(p, r * 0.34, r * 1.06, 4.0, 0.0));
    }
    if (mode == 20) {
        // Wave Ring (12-lobe harmonic ring)
        return sdPolarCurve(p, r * 0.86, r * 0.14, 12.0, 0.0);
    }
    if (mode == 21) {
        // Sun Wheel
        float rings = min(sdRing(p, r), sdRing(p, r * 0.58));
        float inner = min(sdSpokes(p, r * 0.58, r * 1.04, 12.0, 0.0), sdSchlafli(p, r * 0.56, 6, 2, 0.0));
        return min(rings, inner);
    }
    if (mode == 22) {
        // Magic Circle
        float outer = min(sdRing(p, r), sdRing(p, r * 0.88));
        float ticks = sdSpokes(p, r * 0.88, r, 12.0, 0.0);
        float hex = sdSchlafli(p, r * 0.86, 6, 2, PI * 0.5);
        float inner = min(sdRing(p, r * 0.43), abs(sdPolygon(p, r * 0.42, 3.0)));
        return min(min(outer, ticks), min(hex, inner));
    }
    if (mode == 23) {
        // Sacred Seal (interlaced {7/3} + {7/2} heptagrams)
        float outer = min(sdRing(p, r), sdRing(p, r * 0.90));
        float ticks = sdSpokes(p, r * 0.90, r, 14.0, 0.0);
        float hepts = min(sdSchlafli(p, r * 0.88, 7, 3, PI * 0.5), sdSchlafli(p, r * 0.88, 7, 2, PI * 0.5 + PI / 7.0));
        return min(min(outer, ticks), min(hepts, sdRing(p, r * 0.26)));
    }

    // Circle (mode == 0)
    return sdRing(p, r);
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
