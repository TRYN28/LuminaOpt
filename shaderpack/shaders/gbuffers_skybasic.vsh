#version 150 compatibility

out vec4 glcolor;
out vec3 viewPos;

void main() {
    vec4 vp = gl_ModelViewMatrix * gl_Vertex;
    viewPos = vp.xyz;
    gl_Position = gl_ProjectionMatrix * vp;
    glcolor = gl_Color;
}
