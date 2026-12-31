#version 150 compatibility
#include "/lib/settings.glsl"

uniform sampler2D colortex0;
uniform sampler2D colortex1;
uniform sampler2D depthtex0;
uniform vec3 sunPosition;
uniform vec3 fogColor;
uniform mat4 gbufferProjection;
uniform mat4 gbufferProjectionInverse;
uniform float near;
uniform float far;
uniform float rainStrength;
uniform int isEyeInWater;

in vec2 texcoord;

/* DRAWBUFFERS:0 */
layout(location = 0) out vec4 fragColor;

void main() {
    vec3 color = texture(colortex0, texcoord).rgb;
    float depth = texture(depthtex0, texcoord).r;

    // Skip sky pixels for terrain GI/fog
    if (depth < 0.9999) {
        vec4 normData = texture(colortex1, texcoord);
        vec3 worldNormal = normalize(normData.rgb * 2.0 - 1.0);
        float skyLight = normData.a;

        // 1. Ultra-Fast Pseudo-Ray-Traced Global Illumination (Bounce Light)
        #ifdef FAKE_GI
        float upBounce = clamp(worldNormal.y * 0.5 + 0.5, 0.0, 1.0);
        vec3 skyBounce = vec3(0.45, 0.68, 1.0) * upBounce * skyLight * 0.14 * GI_STRENGTH;
        vec3 groundBounce = vec3(0.95, 0.80, 0.62) * (1.0 - upBounce) * skyLight * 0.08 * GI_STRENGTH;
        color += color * (skyBounce + groundBounce);
        #endif

        // 2. Atmospheric Distance Haze (smooth blend for 200-chunk Distant Horizons LOD)
        #ifdef VOLUMETRIC_FOG
        float linDepth = linearizeDepth(depth, near, far);
        float fogFactor = 1.0 - exp(-pow(linDepth / (far * 0.85), 2.2));
        fogFactor = clamp(fogFactor * (0.42 + rainStrength * 0.45), 0.0, 0.85);
        color = mix(color, fogColor * 1.05, fogFactor);
        #endif
    }

    // 3. Soft Atmospheric Sun Bloom
    #ifdef SUN_BLOOM
    vec4 sunClip = gbufferProjection * vec4(sunPosition, 1.0);
    if (sunClip.w > 0.0) {
        vec2 sunScreen = (sunClip.xy / sunClip.w) * 0.5 + 0.5;
        float distToSun = length(texcoord - sunScreen);
        float bloom = exp(-distToSun * 5.5) * 0.18 * (1.0 - rainStrength * 0.85);
        color += vec3(1.0, 0.86, 0.65) * bloom;
    }
    #endif

    // 4. Underwater clarity & soft turquoise tint
    if (isEyeInWater == 1) {
        color = mix(color, vec3(0.06, 0.34, 0.46), 0.32);
    }

    fragColor = vec4(color, 1.0);
}
