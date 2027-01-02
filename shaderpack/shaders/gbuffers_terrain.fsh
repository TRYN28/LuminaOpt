#version 150 compatibility
#include "/lib/settings.glsl"

uniform sampler2D lightmap;
uniform sampler2D gtexture;
uniform sampler2DShadow shadowtex0;
uniform vec3 sunPosition;
uniform vec3 cameraPosition;
uniform mat4 gbufferModelViewInverse;
uniform mat4 shadowModelView;
uniform mat4 shadowProjection;
uniform float frameTimeCounter;
uniform float alphaTestRef;
uniform float rainStrength;
uniform int heldBlockLightValue;
uniform int heldBlockLightValue2;

in vec2 lmcoord;
in vec2 texcoord;
in vec4 glcolor;
in vec3 worldNormal;
in vec3 viewPos;
in float blockIdOut;

/* DRAWBUFFERS:01 */
layout(location = 0) out vec4 fragColor;
layout(location = 1) out vec4 fragNormalData;

float sampleShadowPCF(vec3 worldPosRel) {
    #ifndef SHADOWS_ENABLED
    return 1.0;
    #else
    vec4 shadowPos = shadowProjection * (shadowModelView * vec4(worldPosRel, 1.0));
    float dist = length(shadowPos.xy);
    float distort = (1.0 - 0.85) + dist * 0.85;
    shadowPos.xy /= distort;
    vec3 sc = shadowPos.xyz * 0.5 + 0.5;
    if (sc.x < 0.0 || sc.x > 1.0 || sc.y < 0.0 || sc.y > 1.0 || sc.z > 1.0) return 1.0;

    float bias = 0.0012;
    float sum = 0.0;
    float texel = 1.0 / float(shadowMapResolution);
    int r = SHADOW_SOFTNESS;
    int count = 0;
    for (int x = -1; x <= 1; x++) {
        for (int y = -1; y <= 1; y++) {
            sum += texture(shadowtex0, vec3(sc.xy + vec2(x, y) * texel * float(r), sc.z - bias));
            count++;
        }
    }
    return sum / float(count);
    #endif
}

void main() {
    vec4 color = texture(gtexture, texcoord) * glcolor;
    if (color.a < alphaTestRef) discard;

    vec3 light = texture(lightmap, lmcoord).rgb;
    vec3 worldPosRel = (gbufferModelViewInverse * vec4(viewPos, 1.0)).xyz;
    vec3 worldPos = worldPosRel + cameraPosition;

    // Realistic Animated Lava (detected by strong orange/red emissive signature or block light)
    #ifdef LAVA_GLOW
    bool isLava = (color.r > 0.65 && color.g < 0.55 && color.b < 0.25 && lmcoord.x > 0.85);
    if (isLava) {
        float flow = fbm2(worldPos.xz * 1.6 + vec2(frameTimeCounter * 0.25, -frameTimeCounter * 0.18));
        vec3 moltenHot = vec3(1.85, 0.72, 0.12);
        vec3 magmaCrust = vec3(0.45, 0.08, 0.02);
        color.rgb = mix(magmaCrust, moltenHot, smoothstep(0.28, 0.72, flow));
        fragColor = color;
        fragNormalData = vec4(normalize(worldNormal) * 0.5 + 0.5, 1.0);
        return;
    }
    #endif

    // Real Shadow-Mapped Sun Lighting
    vec3 sunWorld = normalize(mat3(gbufferModelViewInverse) * sunPosition);
    float dayFactor = smoothstep(-0.12, 0.20, sunWorld.y);
    float sunsetFactor = exp(-pow(sunWorld.y * 5.0, 2.0));
    float nDotL = max(dot(normalize(worldNormal), sunWorld), 0.0);
    float shadowVis = (nDotL > 0.01 && dayFactor > 0.01) ? sampleShadowPCF(worldPosRel) : 0.0;

    vec3 sunTint = mix(vec3(1.06, 1.00, 0.92), vec3(1.18, 0.68, 0.38), sunsetFactor);
    vec3 ambientTint = mix(vec3(0.62, 0.72, 0.92), vec3(0.80, 0.82, 0.86), rainStrength);

    float direct = nDotL * shadowVis * dayFactor * lmcoord.y * (1.0 - rainStrength * 0.65);
    vec3 lighting = light * mix(ambientTint, sunTint * 1.25, direct);

    // Colored Block Light Emission (Blue Soul/Sea, Red Redstone/Magma, Purple Amethyst/Portal, Green Froglight/Pickle, Gold Torch/Glowstone, White Beacon/EndRod!)
    float blockLight = lmcoord.x;
    vec3 emitterTint = vec3(1.0, 0.58, 0.22); // Default warm gold
    int bid = int(blockIdOut + 0.5);
    if (bid == 10010) {
        emitterTint = vec3(0.22, 0.85, 1.00); // Blue / Cyan
        color.rgb = mix(color.rgb, emitterTint * 1.45, 0.45);
    } else if (bid == 10011) {
        emitterTint = vec3(1.00, 0.20, 0.16); // Red
        color.rgb = mix(color.rgb, emitterTint * 1.45, 0.45);
    } else if (bid == 10012) {
        emitterTint = vec3(0.80, 0.34, 1.00); // Purple / Magenta
        color.rgb = mix(color.rgb, emitterTint * 1.45, 0.45);
    } else if (bid == 10013) {
        emitterTint = vec3(0.28, 1.00, 0.48); // Green / Emerald
        color.rgb = mix(color.rgb, emitterTint * 1.45, 0.45);
    } else if (bid == 10015) {
        emitterTint = vec3(0.96, 0.98, 1.00); // Pure White
        color.rgb = mix(color.rgb, emitterTint * 1.45, 0.35);
    } else if (blockLight > 0.25) {
        // Infer nearby colored block tint softly from surface hue when close to colored emitters
        if (color.b > color.r * 1.35 && color.b > 0.35) emitterTint = mix(emitterTint, vec3(0.28, 0.82, 1.0), 0.55);
        else if (color.r > color.g * 1.6 && color.r > 0.45) emitterTint = mix(emitterTint, vec3(1.0, 0.25, 0.20), 0.45);
    }
    lighting += emitterTint * pow(blockLight, 2.2) * 0.62 * BLOCKLIGHT_WARMTH;

    // Handheld Dynamic Light (Main Hand + Left/Off Hand!)
    #ifdef DYNAMIC_HAND_LIGHT
    float handLum = float(max(heldBlockLightValue, heldBlockLightValue2)) / 15.0;
    if (handLum > 0.01) {
        float camDist = length(viewPos);
        float handFalloff = clamp(1.0 - camDist / (14.0 * handLum), 0.0, 1.0);
        lighting += vec3(1.0, 0.68, 0.32) * (handFalloff * handFalloff) * handLum * 0.85;
    }
    #endif

    color.rgb *= lighting;
    fragColor = color;
    fragNormalData = vec4(normalize(worldNormal) * 0.5 + 0.5, lmcoord.y);
}
