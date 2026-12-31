#version 150 compatibility
#include "/lib/settings.glsl"

uniform sampler2D lightmap;
uniform sampler2D gtexture;
uniform vec3 sunPosition;
uniform vec3 upPosition;
uniform mat4 gbufferModelViewInverse;
uniform float alphaTestRef;
uniform float rainStrength;

in vec2 lmcoord;
in vec2 texcoord;
in vec4 glcolor;
in vec3 worldNormal;
in vec3 viewPos;

/* DRAWBUFFERS:01 */
layout(location = 0) out vec4 fragColor;
layout(location = 1) out vec4 fragNormalData;

void main() {
    vec4 color = texture(gtexture, texcoord) * glcolor;
    if (color.a < alphaTestRef) {
        discard;
    }

    vec3 light = texture(lightmap, lmcoord).rgb;

    // Directional Sunlight + Sky Ambient Bounce (Pseudo-RT foundation)
    vec3 sunWorld = normalize(mat3(gbufferModelViewInverse) * sunPosition);
    vec3 upWorld = vec3(0.0, 1.0, 0.0);
    float sunElev = dot(sunWorld, upWorld);
    float dayFactor = smoothstep(-0.12, 0.20, sunElev);
    float sunsetFactor = exp(-pow(sunElev * 5.0, 2.0));

    float nDotL = max(dot(normalize(worldNormal), sunWorld), 0.0);
    float skyLight = lmcoord.y;

    vec3 sunTint = mix(vec3(1.04, 0.99, 0.92), vec3(1.12, 0.72, 0.45), sunsetFactor);
    vec3 shadowTint = mix(vec3(0.72, 0.80, 0.95), vec3(0.85, 0.85, 0.90), rainStrength);

    float directFactor = nDotL * dayFactor * skyLight * (1.0 - rainStrength * 0.65);
    vec3 lighting = light * mix(shadowTint, sunTint * 1.18, directFactor);

    // Subtle warm torchlight boost
    float blockLight = lmcoord.x;
    lighting += vec3(1.0, 0.62, 0.28) * pow(blockLight, 3.0) * 0.32;

    color.rgb *= lighting;

    fragColor = color;
    // Pack world normal & skylight for composite Pseudo-RT pass
    fragNormalData = vec4(normalize(worldNormal) * 0.5 + 0.5, skyLight);
}
