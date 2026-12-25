#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D ItemSampler;

layout(std140) uniform Chams {
    vec4 PrimaryColor;    // rgb = primary, a = effect strength
    vec4 SecondaryColor;  // rgb = background, a = texture blend
    vec4 OutlineColor;    // rgb = outline, a = outline enabled
    vec4 Controls;        // x = opacity, y = mode, z = seconds, w = unused
    vec4 Motion;          // xy = damped screen-space parallax offset
};

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

float hash(vec2 p) {
    vec3 q = fract(p.xyx * vec3(0.1031, 0.1030, 0.0973));
    q += dot(q, q.yzx + 33.33);
    return fract((q.x + q.y) * q.z);
}

vec2 hash2(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * vec3(0.1031, 0.1030, 0.0973));
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.xx + p3.yz) * p3.zy);
}

float noise(vec2 p) {
    vec2 i = floor(p);
    vec2 u = fract(p);
    u = u * u * (3.0 - 2.0 * u);
    return mix(
        mix(hash(i), hash(i + vec2(1.0, 0.0)), u.x),
        mix(hash(i + vec2(0.0, 1.0)), hash(i + vec2(1.0)), u.x),
        u.y
    );
}

float clouds(vec2 p) {
    mat2 m = mat2(1.7, -1.2, 1.2, 1.7);
    return 0.55 * noise(p) + 0.28 * noise(m * p) + 0.17 * noise(m * m * p);
}

float hexDist(vec2 p) {
    p = abs(p);
    return max(dot(p, normalize(vec2(1.0, 1.7320508))), p.x);
}

vec4 hexCoords(vec2 uv) {
    vec2 r = vec2(1.0, 1.7320508);
    vec2 h = r * 0.5;
    vec2 a = mod(uv, r) - h;
    vec2 b = mod(uv - h, r) - h;
    vec2 gv = dot(a, a) < dot(b, b) ? a : b;
    vec2 id = uv - gv;
    return vec4(gv.x, gv.y, id.x, id.y);
}

float pattern(vec2 uv, float t, int mode) {
    vec2 p = uv * 7.0;

    if (mode == 0) {
        // Nebula
        float swirl = clouds(p + vec2(0.17 * t, -0.23 * t));
        float mist = clouds(p * 2.2 + swirl * 4.0 - vec2(t * 0.3, 0.0));
        vec2 stars = uv * 125.0 + vec2(t * 1.6, t * 0.6);
        float seed = hash(floor(stars));
        float sparkle = smoothstep(0.957, 1.0, seed) * (1.0 - smoothstep(0.02, 0.23, length(fract(stars) - 0.5)));
        return 0.09 + smoothstep(0.24, 0.91, mist) * 0.78 + sparkle * (0.9 + 0.3 * sin(t * 4.0 + seed * 300.0));
    }

    if (mode == 1) {
        // Shadowy Cloaked
        float fold = clouds(p * vec2(2.1, 1.1) - vec2(0.1 * t, 0.48 * t));
        float silk = clouds(vec2(p.x * 3.5 + fold * 3.7, p.y * 0.86 - 0.55 * t));
        return 0.14 + 0.63 * pow(silk, 2.0) + 0.32 * smoothstep(0.56, 0.85, fold);
    }

    if (mode == 2) {
        // Topo
        float z = clouds(p * 0.82 + vec2(0.12 * t, -0.16 * t)) * 8.0 + 0.19 * t;
        float contour = abs(fract(z) - 0.5);
        return 0.08 + 0.19 * fract(z) + 0.73 * (1.0 - smoothstep(0.019, 0.065, contour));
    }

    if (mode == 3) {
        // Sample
        float pulse = sin(p.x * 3.8 + p.y * 5.2 - t * 3.0 + sin(p.x * 2.0 + t));
        vec2 dots = fract(uv * 110.0 + vec2(0.0, t * 1.5)) - 0.5;
        return 0.15 + 0.18 * (pulse + 1.0) + 0.56 * (1.0 - smoothstep(0.09, 0.24, length(dots)));
    }

    if (mode == 4) {
        // Retrowave Grid
        vec2 grid = uv * 23.0 + vec2(0.32 * t, -0.68 * t);
        vec2 d = abs(fract(grid + 0.5) - 0.5);
        float line = min(d.x, d.y);
        float aa = max(length(fwidth(grid)) * 0.75, 0.012);
        return 0.065 + 0.15 * exp(-line * 12.0) + 0.78 * (1.0 - smoothstep(0.008, 0.025 + aa, line))
            + 0.12 * exp(-dot(d, d) * 65.0);
    }

    if (mode == 5) {
        // Plasma
        float v = sin(p.x * 1.8 + t * 1.4) + sin(p.y * 2.1 - t * 1.1);
        v += sin((p.x + p.y) * 1.5 + t * 0.9) + sin(length(p) * 2.2 - t * 1.7);
        return 0.12 + 0.82 * (0.5 + 0.5 * sin(v * 1.1));
    }

    if (mode == 6) {
        // Voronoi
        vec2 gp = uv * 11.0 + vec2(0.15 * t, -0.1 * t);
        vec2 ip = floor(gp);
        vec2 fp = fract(gp);
        float f1 = 8.0;
        float f2 = 8.0;
        for (int j = -1; j <= 1; j++) {
            for (int i = -1; i <= 1; i++) {
                vec2 g = vec2(float(i), float(j));
                vec2 o = hash2(ip + g);
                o = 0.5 + 0.42 * sin(t * 1.4 + 6.2831 * o);
                vec2 r = g + o - fp;
                float d = dot(r, r);
                if (d < f1) {
                    f2 = f1;
                    f1 = d;
                } else if (d < f2) {
                    f2 = d;
                }
            }
        }
        float edgeDist = sqrt(f2) - sqrt(f1);
        float web = 1.0 - smoothstep(0.02, 0.09, edgeDist);
        return 0.08 + 0.78 * web + 0.22 * (1.0 - smoothstep(0.0, 0.65, sqrt(f1)));
    }

    if (mode == 7) {
        // Aurora
        float wave = sin(uv.x * 9.0 + t * 0.9 + clouds(p * 0.7) * 3.0);
        float ribbon = exp(-abs(uv.y * 3.5 + wave * 0.55 - 0.15) * 4.2);
        float rays = 0.5 + 0.5 * noise(vec2(uv.x * 28.0 + t * 0.6, uv.y * 4.0 - t * 1.2));
        return 0.06 + ribbon * (0.35 + 0.65 * rays);
    }

    if (mode == 8) {
        // Hexgrid
        vec4 hc = hexCoords(uv * 14.0 + vec2(0.2 * t, -0.15 * t));
        float d = 0.5 - hexDist(hc.xy);
        float cellPulse = 0.5 + 0.5 * sin(t * 2.5 + hash(hc.zw) * 6.2831);
        float border = 1.0 - smoothstep(0.02, 0.06, d);
        return 0.08 + 0.72 * border + 0.25 * cellPulse * smoothstep(0.05, 0.25, d);
    }

    if (mode == 9) {
        // Galaxy
        vec2 c = uv * 2.4;
        float r = length(c);
        float a = atan(c.y, c.x);
        float arms = sin(3.0 * a + 6.5 * log(max(r, 0.04)) - t * 1.4);
        float spiral = smoothstep(-0.2, 0.9, arms) * exp(-r * 0.85);
        float core = exp(-r * r * 3.2);
        float dust = clouds(p * 1.6 + vec2(t * 0.2, -t * 0.15));
        return 0.06 + 0.68 * spiral * (0.5 + 0.5 * dust) + 0.55 * core;
    }

    if (mode == 10) {
        // Circuit
        vec2 cu = uv * 16.0 + vec2(0.15 * t, 0.0);
        vec2 cid = floor(cu);
        vec2 cf = fract(cu) - 0.5;
        float r = hash(cid);
        float trace = (r > 0.5)
            ? min(abs(cf.x), abs(cf.y))
            : abs(abs(cf.x) - abs(cf.y));
        float line = 1.0 - smoothstep(0.04, 0.09, trace);
        float node = (1.0 - smoothstep(0.10, 0.17, length(cf))) * step(0.65, r);
        float pulse = 0.5 + 0.5 * sin(t * 3.5 + r * 20.0);
        return 0.06 + 0.65 * line * (0.45 + 0.55 * pulse) + 0.75 * node;
    }

    // Liquid Marble (mode == 11)
    vec2 q = vec2(clouds(p + vec2(0.12 * t, 0.08 * t)), clouds(p + vec2(5.2, 1.3) - vec2(0.1 * t, 0.14 * t)));
    float f = clouds(p + 3.2 * q);
    float vein = 1.0 - abs(sin((f * 6.0 + q.x * 2.0) * 1.5));
    return 0.10 + 0.82 * pow(vein, 3.0);
}

float sampleMaskAlpha(vec2 uv, vec2 px) {
    float a = texture(ItemSampler, uv).a;
    if (a >= 0.004) return a;
    float l = texture(ItemSampler, uv + vec2(-px.x, 0.0)).a;
    float r = texture(ItemSampler, uv + vec2(px.x, 0.0)).a;
    float u = texture(ItemSampler, uv + vec2(0.0, px.y)).a;
    float d = texture(ItemSampler, uv + vec2(0.0, -px.y)).a;
    return max(a, max(min(l, r), min(u, d)));
}

void main() {
    vec2 size = vec2(textureSize(ItemSampler, 0));
    vec2 px = 1.0 / size;
    vec4 source = texture(ItemSampler, texCoord);
    if (source.a < 0.004) {
        // Close 1px T-junction rasterization pinholes inside extruded item meshes.
        vec4 l = texture(ItemSampler, texCoord + vec2(-px.x, 0.0));
        vec4 r = texture(ItemSampler, texCoord + vec2(px.x, 0.0));
        vec4 u = texture(ItemSampler, texCoord + vec2(0.0, px.y));
        vec4 d = texture(ItemSampler, texCoord + vec2(0.0, -px.y));
        float bridge = max(min(l.a, r.a), min(u.a, d.a));
        if (bridge < 0.5) discard;
        float weightSum = max(l.a + r.a + u.a + d.a, 0.001);
        source = vec4((l.rgb * l.a + r.rgb * r.a + u.rgb * u.a + d.rgb * d.a) / weightSum, bridge);
    }

    vec2 uv = (texCoord - 0.5) * vec2(size.x / size.y, 1.0) + Motion.xy;
    float power = pattern(uv, Controls.z, int(Controls.y + 0.5));

    float edge = 0.0;
    if (OutlineColor.a > 0.5) {
        vec2 d = vec2(max(1.0, round(size.y / 520.0))) * px;
        float coverage = 1.0;
        for (int i = -1; i <= 1; i++) {
            for (int j = -1; j <= 1; j++) {
                if (i == 0 && j == 0) continue;
                coverage = min(coverage, sampleMaskAlpha(texCoord + vec2(i, j) * d, px));
            }
        }
        edge = 1.0 - smoothstep(0.01, 0.65, coverage);
    }

    vec3 patternRgb = mix(SecondaryColor.rgb, PrimaryColor.rgb, clamp(power, 0.0, 1.0))
        + vec3(max(0.0, power - 0.82) * 0.75);
    vec3 chamsRgb = mix(SecondaryColor.rgb, patternRgb, PrimaryColor.a);
    vec3 blendedRgb = mix(chamsRgb, source.rgb, SecondaryColor.a);
    vec3 finalRgb = mix(blendedRgb, OutlineColor.rgb, edge);

    fragColor = vec4(finalRgb, source.a * Controls.x);
}
