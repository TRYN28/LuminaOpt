#version 150 compatibility
#include "/lib/settings.glsl"

uniform vec3 fogColor;
uniform vec3 skyColor;
uniform vec3 sunPosition;
uniform vec3 upPosition;
uniform float rainStrength;
uniform int worldTime;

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

    // Realistic atmospheric gradient (Rayleigh-inspired)
    vec3 dayZenith = vec3(0.16, 0.44, 0.88) * SKY_BRIGHTNESS;
    vec3 dayHorizon = vec3(0.68, 0.84, 0.98) * SKY_BRIGHTNESS;
    vec3 sunsetHorizon = vec3(1.00, 0.46, 0.20) * SKY_BRIGHTNESS;
    vec3 nightZenith = vec3(0.015, 0.025, 0.065);
    vec3 nightHorizon = vec3(0.04, 0.06, 0.12);

    vec3 zenith = mix(nightZenith, dayZenith, dayFactor);
    vec3 horizon = mix(nightHorizon, dayHorizon, dayFactor);
    horizon = mix(horizon, sunsetHorizon, sunsetFactor * 0.78);

    float horizonCurve = pow(1.0 - upDot, 3.2);
    vec3 sky = mix(zenith, horizon, horizonCurve);

    // Rain desaturation
    float luma = dot(sky, vec3(0.299, 0.587, 0.114));
    sky = mix(sky, vec3(luma * 0.78), rainStrength * 0.7);

    // Realistic Sun Disc & Mie atmospheric halo
    float sunDot = max(dot(viewDir, sunDir), 0.0);
    float sunDisc = smoothstep(0.9988 - 0.0008 * SUN_SIZE, 0.9996, sunDot) * dayFactor * (1.0 - rainStrength * 0.85);
    float sunHalo = pow(sunDot, 24.0) * (0.35 + 0.45 * sunsetFactor) * dayFactor * (1.0 - rainStrength * 0.7);
    vec3 sunCol = mix(vec3(1.0, 0.95, 0.85), vec3(1.0, 0.55, 0.22), sunsetFactor);

    sky += sunCol * (sunHalo + sunDisc * 3.5);

    fragColor = vec4(sky, 1.0);
}
