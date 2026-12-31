#version 150 compatibility
#include "/lib/settings.glsl"

uniform sampler2D lightmap;
uniform sampler2D gtexture;
uniform sampler2D depthtex1;
uniform float frameTimeCounter;
uniform float near;
uniform float far;
uniform float viewWidth;
uniform float viewHeight;
uniform vec3 sunPosition;
uniform vec3 cameraPosition;
uniform mat4 gbufferModelViewInverse;
uniform float rainStrength;

in vec2 lmcoord;
in vec2 texcoord;
in vec4 glcolor;
in vec3 worldPos;
in vec3 worldNormal;
in vec3 viewPos;

/* DRAWBUFFERS:01 */
layout(location = 0) out vec4 fragColor;
layout(location = 1) out vec4 fragNormalData;

void main() {
    vec4 texCol = texture(gtexture, texcoord) * glcolor;
    vec3 light = texture(lightmap, lmcoord).rgb;

    // Check if this translucent surface is mostly water (top-facing or bluish)
    bool isWaterSurface = (worldNormal.y > 0.35) && (texCol.b >= texCol.r * 0.85);

    if (!isWaterSurface) {
        // Stained glass, ice, etc. - keep clean translucent look
        fragColor = vec4(texCol.rgb * light, texCol.a);
        fragNormalData = vec4(normalize(worldNormal) * 0.5 + 0.5, lmcoord.y);
        return;
    }

    vec3 viewDirWorld = normalize((gbufferModelViewInverse * vec4(viewPos, 1.0)).xyz);
    vec3 sunWorld = normalize(mat3(gbufferModelViewInverse) * sunPosition);
    float dayFactor = smoothstep(-0.15, 0.20, sunWorld.y);

    // 1. Animated Water Ripples & Current Normals
    vec3 waterNormal = normalize(worldNormal);
    float t = frameTimeCounter * WAVE_SPEED;
    #ifdef WATER_WAVES
    vec2 uv1 = worldPos.xz * 0.65 + vec2(t * 0.35, t * 0.22);
    vec2 uv2 = worldPos.xz * 1.35 + vec2(-t * 0.28, t * 0.41);
    float h0 = fbm2(uv1) * 0.6 + fbm2(uv2) * 0.4;
    float hx = fbm2(uv1 + vec2(0.08, 0.0)) * 0.6 + fbm2(uv2 + vec2(0.08, 0.0)) * 0.4;
    float hz = fbm2(uv1 + vec2(0.0, 0.08)) * 0.6 + fbm2(uv2 + vec2(0.0, 0.08)) * 0.4;
    waterNormal = normalize(vec3((h0 - hx) * 1.4, 1.0, (h0 - hz) * 1.4));
    #endif

    // 2. Water Depth via depth buffer (opaque terrain behind water vs water surface)
    vec2 screenUV = gl_FragCoord.xy / vec2(viewWidth, viewHeight);
    float terrainDepth = linearizeDepth(texture(depthtex1, screenUV).r, near, far);
    float waterDepth = linearizeDepth(gl_FragCoord.z, near, far);
    float depthDiff = max(terrainDepth - waterDepth, 0.0);

    // Shallow turquoise near beaches/banks -> Deep rich ocean blue
    vec3 shallowColor = vec3(0.14, 0.62, 0.66) * light;
    vec3 deepColor    = vec3(0.03, 0.16, 0.32) * light;
    float depthMix = clamp(depthDiff / (6.5 * WATER_CLARITY), 0.0, 1.0);
    vec3 waterColor = mix(shallowColor, deepColor, depthMix);

    // 3. Fresnel Sky & Sun Reflections
    float nDotV = max(dot(waterNormal, -viewDirWorld), 0.0);
    float fresnel = 0.04 + 0.96 * pow(1.0 - nDotV, 4.0);

    #ifdef WATER_REFLECTIONS
    vec3 skyReflect = mix(vec3(0.06, 0.10, 0.20), vec3(0.48, 0.72, 0.96), dayFactor);
    skyReflect = mix(skyReflect, vec3(0.45, 0.48, 0.52), rainStrength * 0.7);
    waterColor = mix(waterColor, skyReflect, fresnel * 0.72);
    #endif

    // Crisp sun specular sparkle on ripples
    vec3 halfVec = normalize(sunWorld - viewDirWorld);
    float spec = pow(max(dot(waterNormal, halfVec), 0.0), 96.0) * dayFactor * (1.0 - rainStrength * 0.8);
    waterColor += vec3(1.0, 0.95, 0.85) * spec * 1.45;

    // 4. SHORELINE FOAM ("Espumita" lapping against sand, dirt, and shoreline blocks!)
    float alpha = mix(0.42, 0.86, clamp(depthDiff * 0.45 + fresnel * 0.5, 0.0, 1.0));
    #ifdef WATER_FOAM
    // Detect shallow contact edge (0.0 to ~1.1 blocks depth)
    float shoreMask = 1.0 - smoothstep(0.05, 1.15, depthDiff);
    if (shoreMask > 0.01) {
        // Animated lapping foam lines moving gently onto the shore
        float foamNoise = fbm2(worldPos.xz * 2.6 + vec2(t * 0.55, -t * 0.40));
        float lappingWave = sin(depthDiff * 11.0 - t * 3.2 + foamNoise * 3.5) * 0.5 + 0.5;
        float edgeContact = 1.0 - smoothstep(0.0, 0.28, depthDiff);

        float foam = clamp((edgeContact * 0.95 + shoreMask * lappingWave * foamNoise * 1.15) * FOAM_INTENSITY, 0.0, 1.0);
        foam = smoothstep(0.28, 0.75, foam);

        vec3 foamColor = vec3(0.94, 0.97, 1.0) * max(light, vec3(0.25));
        waterColor = mix(waterColor, foamColor, foam * 0.88);
        alpha = max(alpha, foam * 0.92);
    }
    #endif

    fragColor = vec4(waterColor, clamp(alpha, 0.35, 0.96));
    fragNormalData = vec4(waterNormal * 0.5 + 0.5, lmcoord.y);
}
