#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D ItemSampler;

layout(std140) uniform Chams {
    vec4 PrimaryColor;    // rgb = primary, a = effect strength
    vec4 SecondaryColor;  // rgb = background, a = texture blend
    vec4 OutlineColor;    // rgb = outline, a = outline enabled
    vec4 Controls;        // x = opacity, y = mode, z = seconds, w = unused
    mat4 InvViewProj;
};

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

float hash3(vec3 p) {
    p = fract(p * vec3(0.1031, 0.1030, 0.0973));
    p += dot(p, p.yxz + 33.33);
    return fract((p.x + p.y) * p.z);
}

float noise3(vec3 p) {
    vec3 i = floor(p);
    vec3 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);

    float n000 = hash3(i + vec3(0.0, 0.0, 0.0));
    float n100 = hash3(i + vec3(1.0, 0.0, 0.0));
    float n010 = hash3(i + vec3(0.0, 1.0, 0.0));
    float n110 = hash3(i + vec3(1.0, 1.0, 0.0));
    float n001 = hash3(i + vec3(0.0, 0.0, 1.0));
    float n101 = hash3(i + vec3(1.0, 0.0, 1.0));
    float n011 = hash3(i + vec3(0.0, 1.0, 1.0));
    float n111 = hash3(i + vec3(1.0, 1.0, 1.0));

    float nx00 = mix(n000, n100, f.x);
    float nx10 = mix(n010, n110, f.x);
    float nx01 = mix(n001, n101, f.x);
    float nx11 = mix(n011, n111, f.x);

    return mix(mix(nx00, nx10, f.y), mix(nx01, nx11, f.y), f.z);
}

float fbm3(vec3 p) {
    float v = 0.0;
    float a = 0.55;
    for (int i = 0; i < 3; i++) {
        v += a * noise3(p);
        p = p * 2.07 + vec3(13.1, 7.7, 5.3);
        a *= 0.5;
    }
    return v;
}

vec2 cubeUv(vec3 dir) {
    vec3 ad = abs(dir);
    if (ad.x >= ad.y && ad.x >= ad.z) {
        return vec2(dir.z * sign(dir.x), dir.y) / ad.x;
    }
    if (ad.y >= ad.x && ad.y >= ad.z) {
        return vec2(dir.x, dir.z * sign(dir.y)) / ad.y;
    }
    return vec2(dir.x * sign(dir.z), dir.y) / ad.z;
}

float pattern(vec3 dir, float t, int mode) {
    vec3 p = dir * 3.4;

    if (mode == 0) {
        float swirl = fbm3(p + vec3(0.17 * t, -0.14 * t, 0.11 * t));
        float mist = fbm3(p * 2.1 + swirl * 3.2 - vec3(t * 0.25, 0.0, t * 0.12));
        vec3 starCell = dir * 42.0 + vec3(t * 0.35, t * 0.15, -t * 0.2);
        float seed = hash3(floor(starCell));
        float sparkle = smoothstep(0.955, 1.0, seed) * (1.0 - smoothstep(0.05, 0.38, length(fract(starCell) - 0.5)));
        return 0.08 + smoothstep(0.26, 0.88, mist) * 0.78 + sparkle * (0.9 + 0.3 * sin(t * 4.0 + seed * 300.0));
    }

    if (mode == 1) {
        float fold = fbm3(p * vec3(1.8, 1.1, 1.8) - vec3(0.1 * t, 0.38 * t, 0.08 * t));
        float silk = fbm3(vec3(p.x * 2.6 + fold * 3.0, p.y * 0.9 - 0.45 * t, p.z * 2.6 - fold * 2.4));
        return 0.12 + 0.65 * pow(silk, 2.0) + 0.30 * smoothstep(0.55, 0.84, fold);
    }

    if (mode == 2) {
        float z = fbm3(p * 0.9 + vec3(0.10 * t, -0.14 * t, 0.09 * t)) * 8.0 + 0.18 * t;
        float contour = abs(fract(z) - 0.5);
        return 0.07 + 0.18 * fract(z) + 0.75 * (1.0 - smoothstep(0.018, 0.062, contour));
    }

    if (mode == 3) {
        float pulse = sin(p.x * 3.6 + p.y * 4.5 + p.z * 3.2 - t * 2.8 + sin(p.x * 2.0 + t));
        vec3 dotCell = dir * 34.0 + vec3(0.0, t * 0.65, 0.0);
        float dotDist = length(fract(dotCell) - 0.5);
        return 0.14 + 0.18 * (pulse + 1.0) + 0.56 * (1.0 - smoothstep(0.12, 0.32, dotDist));
    }

    vec2 uv = cubeUv(dir);
    float px = max(length(fwidth(dir)) * 8.0, 0.008);
    vec2 grid = uv * 8.0 + vec2(0.18 * t, -0.34 * t);
    vec2 d = abs(fract(grid + 0.5) - 0.5);
    float line = min(d.x, d.y);
    return 0.06 + 0.16 * exp(-line * 12.0) + 0.78 * (1.0 - smoothstep(0.006, 0.02 + px, line))
        + 0.12 * exp(-dot(d, d) * 65.0);
}

void main() {
    vec4 source = texture(ItemSampler, texCoord);
    if (source.a < 0.004) discard;

    // Reconstruct a world-space view ray per pixel so the pattern stays locked when the camera turns.
    vec2 ndc = texCoord * 2.0 - 1.0;
    vec4 nearWorld = InvViewProj * vec4(ndc, 0.25, 1.0);
    vec4 farWorld = InvViewProj * vec4(ndc, 0.75, 1.0);
    vec3 dir = normalize(farWorld.xyz / farWorld.w - nearWorld.xyz / nearWorld.w);

    float power = pattern(dir, Controls.z, int(Controls.y + 0.5));

    float edge = 0.0;
    if (OutlineColor.a > 0.5) {
        vec2 size = vec2(textureSize(ItemSampler, 0));
        vec2 d = vec2(max(1.0, round(size.y / 520.0))) / size;
        float coverage = 1.0;
        for (int i = -1; i <= 1; i++) {
            for (int j = -1; j <= 1; j++) {
                coverage = min(coverage, texture(ItemSampler, texCoord + vec2(i, j) * d).a);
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
