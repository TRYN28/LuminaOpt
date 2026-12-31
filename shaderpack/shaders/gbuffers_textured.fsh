#version 150 compatibility

uniform sampler2D lightmap;
uniform sampler2D gtexture;
uniform float alphaTestRef;

in vec2 lmcoord;
in vec2 texcoord;
in vec4 glcolor;

/* DRAWBUFFERS:0 */
layout(location = 0) out vec4 fragColor;

void main() {
    vec4 color = texture(gtexture, texcoord) * glcolor;
    color.rgb *= texture(lightmap, lmcoord).rgb;
    if (color.a < alphaTestRef) {
        discard;
    }
    fragColor = color;
}
