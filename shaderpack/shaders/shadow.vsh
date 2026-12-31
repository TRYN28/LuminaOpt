#version 150 compatibility

out vec2 texcoord;

void main() {
    texcoord = (gl_TextureMatrix[0] * gl_MultiTexCoord0).xy;
    gl_Position = ftransform();
    // Distort shadow map for higher detail near player
    float dist = length(gl_Position.xy);
    float distort = (1.0 - 0.85) + dist * 0.85;
    gl_Position.xy /= distort;
}
