#version 150 compatibility
#include "/lib/settings.glsl"

uniform vec3 fogColor;
uniform vec3 skyColor;
uniform vec3 sunPosition;
uniform vec3 upPosition;
uniform float frameTimeCounter;
uniform float rainStrength;
uniform vec3 cameraPosition;
uniform mat4 gbufferModelViewInverse;

in vec4 glcolor;
in vec3 viewPos;

/* DRAWBUFFERS:0 */
layout(location = 0) out vec4 fragColor;

void main() {
    vec3 viewDir = normalize(viewPos);
    vec3 upDir = normalize(upPosition);
    vec3 sunDir = normalize(sunPosition);

    float upDot = clamp(dot(viewDir, upDir), 0.0, 1.0);
    float sunElevation = dot(sunDir, upDir);
    float dayFactor = smoothstep(-0.15, 0.25, sunElevation);
    float sunsetFactor = exp(-pow(sunElevation * 5.0, 2.0));

    vec3 dayZenith = vec3(0.14, 0.42, 0.88) * SKY_BRIGHTNESS;
    vec3 dayHorizon = vec3(0.66, 0.84, 0.98) * SKY_BRIGHTNESS;
    vec3 sunsetHorizon = vec3(1.00, 0.44, 0.18) * SKY_BRIGHTNESS;
    vec3 nightZenith = vec3(0.012, 0.022, 0.060);
    vec3 nightHorizon = vec3(0.035, 0.055, 0.115);

    vec3 zenith = mix(nightZenith, dayZenith, dayFactor);
    vec3 horizon = mix(nightHorizon, dayHorizon, dayFactor);
    horizon = mix(horizon, sunsetHorizon, sunsetFactor * 0.82);

    vec3 sky = mix(zenith, horizon, pow(1.0 - upDot, 3.0));

    // Realistic Sun Disc + Atmospheric Mie Halo
    float sunDot = max(dot(viewDir, sunDir), 0.0);
    float sunDisc = smoothstep(0.9988 - 0.0008 * SUN_SIZE, 0.9996, sunDot) * dayFactor * (1.0 - rainStrength * 0.85);
    float sunHalo = pow(sunDot, 22.0) * (0.38 + 0.50 * sunsetFactor) * dayFactor * (1.0 - rainStrength * 0.7);
    vec3 sunCol = mix(vec3(1.0, 0.95, 0.85), vec3(1.0, 0.52, 0.20), sunsetFactor);
    sky += sunCol * (sunHalo + sunDisc * 3.8);

    // Procedural Moving Volumetric-Look Clouds (real drifting FBM, NOT a static PNG!)
    #ifdef VOLUMETRIC_CLOUDS
    vec3 worldDir = normalize((gbufferModelViewInverse * vec4(viewDir, 0.0)).xyz);
    if (worldDir.y > 0.02) {
        float planeT = 180.0 / (worldDir.y + 0.05);
        vec2 cloudUv = (cameraPosition.xz + worldDir.xz * planeT) * 0.0038;
        float wind = frameTimeCounter * 0.018 * CLOUD_SPEED;
        float n1 = fbm2(cloudUv + vec2(wind, wind * 0.35));
        float n2 = fbm2(cloudUv * 2.1 - vec2(wind * 0.6, -wind * 0.45));
        float cloudMask = smoothstep(1.0 - CLOUD_DENSITY, 0.88, n1 * 0.68 + n2 * 0.32);
        cloudMask *= smoothstep(0.02, 0.22, worldDir.y);

        vec3 cloudLit = mix(vec3(0.18, 0.22, 0.32), vec3(1.0, 0.98, 0.95), dayFactor);
        cloudLit = mix(cloudLit, vec3(1.0, 0.66, 0.42), sunsetFactor * 0.75);
        vec3 cloudShadow = mix(vec3(0.06, 0.08, 0.14), vec3(0.58, 0.68, 0.82), dayFactor);
        vec3 cloudCol = mix(cloudShadow, cloudLit, clamp(n2 * 0.8 + sunDot * 0.35, 0.0, 1.0));

        sky = mix(sky, cloudCol, cloudMask * (0.85 - rainStrength * 0.25));
    }
    #endif

    float luma = dot(sky, vec3(0.299, 0.587, 0.114));
    sky = mix(sky, vec3(luma * 0.75), rainStrength * 0.68);

    fragColor = vec4(sky, 1.0);
}
