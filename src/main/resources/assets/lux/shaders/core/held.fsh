#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D ItemSampler;

layout(std140) uniform Chams {
    vec4 Tint;
    vec4 Controls; // texture opacity, pattern index, outline, elapsed seconds
};

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

float hash(vec2 p) {
    vec3 q = fract(p.xyx * vec3(0.1031, 0.1030, 0.0973));
    q += dot(q, q.yzx + 33.33);
    return fract((q.x + q.y) * q.z);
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

float pattern(vec2 uv, float t, int mode) {
    vec2 p = uv * 7.0;
    if (mode == 0) {
        float swirl = clouds(p + vec2(0.17 * t, -0.23 * t));
        float mist = clouds(p * 2.2 + swirl * 4.0 - vec2(t * 0.3, 0.0));
        vec2 stars = uv * 125.0 + vec2(t * 1.6, t * 0.6);
        float seed = hash(floor(stars));
        float sparkle = smoothstep(0.957, 1.0, seed) * (1.0 - smoothstep(0.02, 0.23, length(fract(stars) - 0.5)));
        return 0.09 + smoothstep(0.24, 0.91, mist) * 0.78 + sparkle * (0.9 + 0.3 * sin(t * 4.0 + seed * 300.0));
    }
    if (mode == 1) {
        float fold = clouds(p * vec2(2.1, 1.1) - vec2(0.1 * t, 0.48 * t));
        float silk = clouds(vec2(p.x * 3.5 + fold * 3.7, p.y * 0.86 - 0.55 * t));
        return 0.14 + 0.63 * pow(silk, 2.0) + 0.32 * smoothstep(0.56, 0.85, fold);
    }
    if (mode == 2) {
        float z = clouds(p * 0.82 + vec2(0.12 * t, -0.16 * t)) * 8.0 + 0.19 * t;
        float contour = abs(fract(z) - 0.5);
        return 0.08 + 0.19 * fract(z) + 0.73 * (1.0 - smoothstep(0.019, 0.065, contour));
    }
    if (mode == 3) {
        float pulse = sin(p.x * 3.8 + p.y * 5.2 - t * 3.0 + sin(p.x * 2.0 + t));
        vec2 dots = fract(uv * 110.0 + vec2(0.0, t * 1.5)) - 0.5;
        return 0.15 + 0.18 * (pulse + 1.0) + 0.56 * (1.0 - smoothstep(0.09, 0.24, length(dots)));
    }
    vec2 grid = uv * 23.0 + vec2(0.32 * t, -0.68 * t);
    vec2 d = abs(fract(grid + 0.5) - 0.5);
    float line = min(d.x, d.y);
    return 0.065 + 0.15 * exp(-line * 12.0) + 0.78 * (1.0 - smoothstep(0.008, 0.045, line))
        + 0.12 * exp(-dot(d, d) * 65.0);
}

void main() {
    vec4 source = texture(ItemSampler, texCoord);
    if (source.a < 0.004) discard;

    vec2 size = vec2(textureSize(ItemSampler, 0));
    vec2 uv = texCoord * size / size.y;
    float power = pattern(uv, Controls.w, int(Controls.y + 0.5));
    float edge = 0.0;
    if (Controls.z > 0.5) {
        vec2 d = vec2(max(1.0, round(size.y / 520.0))) / size;
        float coverage = 1.0;
        for (int i = -1; i <= 1; i++) {
            for (int j = -1; j <= 1; j++) {
                coverage = min(coverage, texture(ItemSampler, texCoord + vec2(i, j) * d).a);
            }
        }
        edge = 1.0 - smoothstep(0.01, 0.65, coverage);
    }

    vec3 light = Tint.rgb * power + vec3(max(0.0, power - 0.84) * 0.7);
    float effect = Tint.a * (0.46 + 0.54 * min(1.0, power));
    float base = Controls.x * (1.0 - effect);
    float total = base + effect;
    vec3 material = source.rgb;
    if (Controls.y == 1.0) {
        material = mix(source.rgb, Tint.rgb * dot(source.rgb, vec3(0.299, 0.587, 0.114)), Tint.a * 0.86);
    }
    vec3 rgb = (material * base + light * effect) / max(0.001, total);
    fragColor = vec4(mix(rgb, min(vec3(1.0), Tint.rgb * 1.18 + 0.08), edge), source.a * mix(total, 1.0, edge));
}
