#version 150 compatibility
#include "/lib/settings.glsl"

uniform sampler2D colortex0;

in vec2 texcoord;

/* DRAWBUFFERS:0 */
layout(location = 0) out vec4 fragColor;

// Fast ACES Filmic Tone Mapping (zero branching, iGPU friendly)
vec3 acesFilm(vec3 x) {
    const float a = 2.51;
    const float b = 0.03;
    const float c = 2.43;
    const float d = 0.59;
    const float e = 0.14;
    return clamp((x * (a * x + b)) / (x * (c * x + d) + e), 0.0, 1.0);
}

void main() {
    vec3 color = texture(colortex0, texcoord).rgb;

    // Exposure & ACES Filmic Tone Map
    color *= EXPOSURE;
    color = acesFilm(color);

    // Subtle vibrance / saturation
    float luma = dot(color, vec3(0.2126, 0.7152, 0.0722));
    color = mix(vec3(luma), color, SATURATION);

    fragColor = vec4(clamp(color, 0.0, 1.0), 1.0);
}
