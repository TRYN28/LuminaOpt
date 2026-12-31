// LuminaShader Ultimate Shared Settings & Noise/Shadow Helpers

#define SHADOWS_ENABLED
const int shadowMapResolution = 1024; // [512 1024 2048 4096]
const float shadowDistance = 128.0;   // [64.0 96.0 128.0 192.0 256.0]
#define SHADOW_SOFTNESS 2             // [1 2 3 4]

#define WATER_FOAM
#define FOAM_INTENSITY 1.15           // [0.5 0.8 1.15 1.5]
#define WATER_WAVES
#define WAVE_SPEED 1.0                // [0.5 0.75 1.0 1.5 2.0]
#define WATER_SSR
#define WATER_CLARITY 0.85            // [0.4 0.65 0.85 1.0]
#define UNDERWATER_FILTER
#define LAVA_GLOW

#define VOLUMETRIC_CLOUDS
#define CLOUD_SPEED 1.0               // [0.4 0.7 1.0 1.5 2.2]
#define CLOUD_DENSITY 0.52            // [0.30 0.42 0.52 0.68]
#define VOLUMETRIC_FOG
#define SKY_BRIGHTNESS 1.05           // [0.8 0.95 1.05 1.2]
#define SUN_SIZE 1.0                  // [0.7 1.0 1.4 1.8]

#define DYNAMIC_HAND_LIGHT
#define BLOCKLIGHT_WARMTH 1.15        // [0.7 1.0 1.15 1.4]
#define SUN_BLOOM
#define EXPOSURE 1.08                 // [0.85 1.0 1.08 1.2]
#define SATURATION 1.12               // [0.9 1.0 1.12 1.25]
#define WAVING_FOLIAGE

float linearizeDepth(float depth, float nearPlane, float farPlane) {
    return (2.0 * nearPlane * farPlane) / (farPlane + nearPlane - (depth * 2.0 - 1.0) * (farPlane - nearPlane));
}

float hash21(vec2 p) {
    p = fract(p * vec2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

float smoothNoise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    float a = hash21(i);
    float b = hash21(i + vec2(1.0, 0.0));
    float c = hash21(i + vec2(0.0, 1.0));
    float d = hash21(i + vec2(1.0, 1.0));
    return mix(mix(a, b, f.x), mix(c, d, f.x), f.y);
}

float fbm2(vec2 p) {
    float v = 0.0;
    v += 0.58 * smoothNoise(p);
    v += 0.28 * smoothNoise(p * 2.07 + vec2(17.1, 31.7));
    v += 0.14 * smoothNoise(p * 4.19 + vec2(43.2, 11.9));
    return v;
}
