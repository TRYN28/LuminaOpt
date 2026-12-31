// LuminaShader Shared Settings & Helpers
// Every option below is automatically exposed in Minecraft's Shaders menu!

#define WATER_FOAM           // Animated shoreline foam where water touches sand/dirt/blocks
#define FOAM_INTENSITY 1.0   // [0.4 0.7 1.0 1.25 1.6]
#define WATER_WAVES          // Realistic animated surface ripples & current
#define WAVE_SPEED 1.0       // [0.5 0.75 1.0 1.5 2.0]
#define WATER_REFLECTIONS    // Sky & sun Fresnel reflections on water
#define WATER_CLARITY 0.85   // [0.4 0.65 0.85 1.0]

#define FAKE_GI              // Lightweight pseudo-ray-traced global illumination
#define GI_STRENGTH 1.0      // [0.5 0.75 1.0 1.35 1.7]
#define SUN_BLOOM            // Soft atmospheric solar glow
#define EXPOSURE 1.08        // [0.8 0.95 1.08 1.2 1.35]
#define SATURATION 1.12      // [0.85 1.0 1.12 1.25 1.4]

#define VOLUMETRIC_FOG       // Atmospheric distance haze (blends smoothly with 200-chunk LOD)
#define SKY_BRIGHTNESS 1.05  // [0.8 0.95 1.05 1.2]
#define SUN_SIZE 1.0         // [0.7 1.0 1.4 1.8]

#define WAVING_FOLIAGE       // Gentle wind sway on foliage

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
    v += 0.60 * smoothNoise(p);
    v += 0.40 * smoothNoise(p * 2.13 + vec2(17.1, 31.7));
    return v;
}
