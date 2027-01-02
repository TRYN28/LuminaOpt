#version 150 compatibility
#include "/lib/settings.glsl"

uniform float frameTimeCounter;
uniform vec3 cameraPosition;
uniform mat4 gbufferModelViewInverse;

attribute vec4 mc_Entity;

out vec2 lmcoord;
out vec2 texcoord;
out vec4 glcolor;
out vec3 worldNormal;
out vec3 viewPos;
out float blockIdOut;

void main() {
    texcoord = (gl_TextureMatrix[0] * gl_MultiTexCoord0).xy;
    lmcoord  = (gl_TextureMatrix[1] * gl_MultiTexCoord1).xy;
    glcolor  = gl_Color;

    vec4 position = gl_ModelViewMatrix * gl_Vertex;

    #ifdef WAVING_FOLIAGE
    float blockId = mc_Entity.x;
    if (blockId == 10001.0 || blockId == 10002.0) {
        vec3 wp = (gbufferModelViewInverse * position).xyz + cameraPosition;
        float sway = sin(frameTimeCounter * 2.2 + wp.x * 0.8 + wp.z * 0.6) * 0.045;
        position.x += sway;
    }
    #endif

    viewPos = position.xyz;
    blockIdOut = mc_Entity.x;
    worldNormal = normalize(mat3(gbufferModelViewInverse) * (gl_NormalMatrix * gl_Normal));
    gl_Position = gl_ProjectionMatrix * position;
}
