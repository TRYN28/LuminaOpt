#version 150 compatibility
#include "/lib/settings.glsl"

uniform float frameTimeCounter;
uniform vec3 cameraPosition;
uniform mat4 gbufferModelViewInverse;

out vec2 lmcoord;
out vec2 texcoord;
out vec4 glcolor;
out vec3 worldPos;
out vec3 worldNormal;
out vec3 viewPos;

void main() {
    texcoord = (gl_TextureMatrix[0] * gl_MultiTexCoord0).xy;
    lmcoord  = (gl_TextureMatrix[1] * gl_MultiTexCoord1).xy;
    glcolor  = gl_Color;

    vec4 mvPos = gl_ModelViewMatrix * gl_Vertex;
    vec3 wp = (gbufferModelViewInverse * mvPos).xyz + cameraPosition;
    worldPos = wp;

    // Gentle flat-horizon micro-ripple (keeps beaches flush, no tall rising waves!)
    #ifdef WATER_WAVES
    float ripple = sin(wp.x * 2.2 + frameTimeCounter * 1.8 * WAVE_SPEED) *
                   cos(wp.z * 2.0 - frameTimeCounter * 1.5 * WAVE_SPEED) * 0.015;
    mvPos.y += ripple;
    #endif

    viewPos = mvPos.xyz;
    worldNormal = normalize(mat3(gbufferModelViewInverse) * (gl_NormalMatrix * gl_Normal));
    gl_Position = gl_ProjectionMatrix * mvPos;
}
