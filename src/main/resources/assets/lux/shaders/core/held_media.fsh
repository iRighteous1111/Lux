#version 330
#extension GL_ARB_separate_shader_objects : require

uniform sampler2D ItemSampler;
uniform sampler2D MediaSampler;

layout(std140) uniform Chams {
    vec4 PrimaryColor;    // rgb = primary, a = effect strength
    vec4 SecondaryColor;  // rgb = background, a = texture blend
    vec4 OutlineColor;    // rgb = outline, a = outline enabled
    vec4 Controls;        // x = opacity, y = mode, z = seconds, w = media aspect
    vec4 Motion;          // xy = damped screen-space parallax offset
};

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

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

    float screenAspect = size.x / size.y;
    float mediaAspect = max(Controls.w, 0.01);
    vec2 uv = (texCoord - 0.5) * vec2(screenAspect / mediaAspect, 1.0) + Motion.xy;
    vec2 mediaUv = vec2(uv.x + 0.5, 0.5 - uv.y);
    vec3 mediaRgb = texture(MediaSampler, mediaUv).rgb;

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

    vec3 chamsRgb = mix(SecondaryColor.rgb, mediaRgb, PrimaryColor.a);
    vec3 blendedRgb = mix(chamsRgb, source.rgb, SecondaryColor.a);
    vec3 finalRgb = mix(blendedRgb, OutlineColor.rgb, edge);

    fragColor = vec4(finalRgb, source.a * Controls.x);
}
