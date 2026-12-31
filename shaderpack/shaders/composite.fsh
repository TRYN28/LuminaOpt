#version 150 compatibility
#include "/lib/settings.glsl"

uniform sampler2D colortex0;
uniform sampler2D colortex1;
uniform sampler2D depthtex0;
uniform vec3 sunPosition;
uniform vec3 fogColor;
uniform mat4 gbufferProjection;
uniform float frameTimeCounter;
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

    if (depth < 0.9999) {
        vec4 normData = texture(colortex1, texcoord);
        vec3 worldNormal = normalize(normData.rgb * 2.0 - 1.0);
        float skyLight = normData.a;

        // Atmospheric Distance Haze
        #ifdef VOLUMETRIC_FOG
        float linDepth = linearizeDepth(depth, near, far);
        float fogFactor = 1.0 - exp(-pow(linDepth / (far * 0.88), 2.1));
        fogFactor = clamp(fogFactor * (0.38 + rainStrength * 0.45), 0.0, 0.82);
        color = mix(color, fogColor * 1.06, fogFactor);
        #endif

        // Subtle sky-bounce GI
        float upBounce = clamp(worldNormal.y * 0.5 + 0.5, 0.0, 1.0);
        color += color * (vec3(0.42, 0.66, 1.0) * upBounce * skyLight * 0.12);
    }

    // Soft Atmospheric Sun Bloom
    #ifdef SUN_BLOOM
    vec4 sunClip = gbufferProjection * vec4(sunPosition, 1.0);
    if (sunClip.w > 0.0) {
        vec2 sunScreen = (sunClip.xy / sunClip.w) * 0.5 + 0.5;
        float distToSun = length(texcoord - sunScreen);
        float bloom = exp(-distToSun * 5.2) * 0.20 * (1.0 - rainStrength * 0.85);
        color += vec3(1.0, 0.86, 0.64) * bloom;
    }
    #endif

    // Soft Dreamy Underwater Diving Filter + Gentle Caustics
    #ifdef UNDERWATER_FILTER
    if (isEyeInWater == 1) {
        float caust = fbm2(texcoord * 9.0 + vec2(frameTimeCounter * 0.35, -frameTimeCounter * 0.28));
        vec3 softAqua = vec3(0.14, 0.52, 0.68);
        color = mix(color, softAqua, 0.34);
        color += vec3(0.18, 0.45, 0.55) * smoothstep(0.55, 0.85, caust) * 0.16;
    }
    #endif

    fragColor = vec4(color, 1.0);
}
