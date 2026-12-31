#version 150 compatibility

uniform sampler2D gtexture;
in vec2 texcoord;

void main() {
    vec4 col = texture(gtexture, texcoord);
    if (col.a < 0.1) discard;
    gl_FragData[0] = col;
}
