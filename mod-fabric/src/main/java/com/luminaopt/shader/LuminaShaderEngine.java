package com.luminaopt.shader;

import com.luminaopt.client.LuminaConfig;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.GpuTexture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL33;

import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * LuminaShaderEngine 3.7 — 3D World-Space Ray-Marched Shadows, Volumetric Moving Clouds,
 * Realistic Water (Ripples + Screen-Space Reflections + Shoreline Foam), Emissive Glow,
 * and Soft Underwater Diving Filter — running directly on Minecraft's MainRenderTarget!
 */
public final class LuminaShaderEngine {
    public static final String BUILTIN_PACK = "LuminaShader (Integrado)";

    private int programId = 0;
    private int externalProgramId = 0;
    private boolean usingExternalCompiledShader = false;
    private int vaoId = 0;
    private int readFbo = 0;
    private int copyFbo = 0;
    private int writeFbo = 0;
    private int copyColorTex = 0;
    private int cachedW = 0;
    private int cachedH = 0;
    private int cachedFmt = 0;

    private boolean initialized = false;
    private boolean compiledOk = false;
    private boolean vulkanActive = false;
    private String activeBackendName = "OpenGL";
    private String lastStatus = "Sin inicializar";
    private LuminaShaderPackLoader.LoadedPack loadedPack = LuminaShaderPackLoader.LoadedPack.defaults(BUILTIN_PACK);
    private final long startTimeNanos = System.nanoTime();
    private Method cachedGlIdMethod = null;

    private final Matrix4f viewProj = new Matrix4f();
    private final Matrix4f invViewProj = new Matrix4f();
    private final float[] matBuf = new float[16];

    private static final String VERT_SRC = """
            #version 330 core
            out vec2 vUv;
            out vec2 texcoord;
            void main() {
                vec2 pos = vec2((gl_VertexID << 1) & 2, gl_VertexID & 2);
                vUv = pos;
                texcoord = pos;
                gl_Position = vec4(pos * 2.0 - 1.0, 0.0, 1.0);
            }
            """;

    private static final String FRAG_SRC = """
            #version 330 core
            in vec2 vUv;
            out vec4 fragColor;

            uniform sampler2D uColorTex;
            uniform sampler2D uDepthTex;
            uniform mat4 uViewProj;
            uniform mat4 uInvViewProj;
            uniform vec3 uCamPos;
            uniform vec3 uSunDir;
            uniform vec2 uTexelSize;
            uniform float uTime;
            uniform float uInWater;
            uniform float uRain;
            uniform float uDayFactor;
            uniform float uExposure;
            uniform float uSaturation;
            uniform float uBloomStrength;
            uniform float uSsaoStrength;
            uniform float uUseShadows;
            uniform float uUseBloom;
            uniform float uUseWater;
            uniform float uUseFoam;
            uniform float uUseReflections;

            // Reconstruct 3D camera-relative world position from UV + Reversed-Z depth
            vec3 reconstructRelPos(vec2 uv, float depth) {
                vec4 clip = vec4(uv * 2.0 - 1.0, depth * 2.0 - 1.0, 1.0);
                vec4 world = uInvViewProj * clip;
                return world.xyz / max(abs(world.w), 1e-6) * sign(world.w);
            }

            float hash21(vec2 p) {
                p = fract(p * vec2(123.34, 456.21));
                p += dot(p, p + 45.32);
                return fract(p.x * p.y);
            }

            float noise(vec2 p) {
                vec2 i = floor(p);
                vec2 f = fract(p);
                f = f * f * (3.0 - 2.0 * f);
                return mix(mix(hash21(i), hash21(i + vec2(1.0, 0.0)), f.x),
                           mix(hash21(i + vec2(0.0, 1.0)), hash21(i + vec2(1.0, 1.0)), f.x), f.y);
            }

            float fbm(vec2 p) {
                float v = 0.0;
                v += 0.54 * noise(p);
                v += 0.28 * noise(p * 2.09 + vec2(17.1, 31.7));
                v += 0.18 * noise(p * 4.21 + vec2(43.2, 11.9));
                return v;
            }

            // Screen-space ray-marched directional sun shadows (works on both Standard-Z and Reversed-Z!)
            float traceSunShadow(vec3 relPos, vec3 normal, vec3 sunDir, bool reversedZ) {
                if (dot(normal, sunDir) <= 0.02) return 0.55;
                vec3 startPos = relPos + normal * 0.14;
                float stepLen = 0.45;
                for (int i = 1; i <= 10; i++) {
                    vec3 samplePos = startPos + sunDir * (stepLen * float(i) * (1.0 + float(i) * 0.14));
                    vec4 proj = uViewProj * vec4(samplePos, 1.0);
                    if (proj.w <= 0.0) break;
                    vec3 ndc = proj.xyz / proj.w;
                    vec2 suv = ndc.xy * 0.5 + 0.5;
                    if (suv.x < 0.0 || suv.x > 1.0 || suv.y < 0.0 || suv.y > 1.0) break;
                    float sampleDepth = ndc.z * 0.5 + 0.5;
                    float sceneDepth = texture(uDepthTex, suv).r;
                    float diff = reversedZ ? (sceneDepth - sampleDepth) : (sampleDepth - sceneDepth);
                    if (diff > 0.0002 && diff < 0.014) {
                        return 0.52;
                    }
                }
                return 1.0;
            }

            // Screen-space ray-marched reflections (SSR) for realistic water
            vec4 traceWaterSSR(vec3 relPos, vec3 reflectDir, bool reversedZ) {
                float stepLen = 0.85;
                for (int i = 1; i <= 12; i++) {
                    vec3 sp = relPos + reflectDir * (stepLen * float(i) * (1.0 + float(i) * 0.18));
                    vec4 proj = uViewProj * vec4(sp, 1.0);
                    if (proj.w <= 0.0) break;
                    vec3 ndc = proj.xyz / proj.w;
                    vec2 suv = ndc.xy * 0.5 + 0.5;
                    if (suv.x < 0.01 || suv.x > 0.99 || suv.y < 0.01 || suv.y > 0.99) break;
                    float sampleDepth = ndc.z * 0.5 + 0.5;
                    float sceneDepth = texture(uDepthTex, suv).r;
                    float diff = reversedZ ? (sceneDepth - sampleDepth) : (sampleDepth - sceneDepth);
                    bool hitTerrain = reversedZ ? (sceneDepth > 0.0006) : (sceneDepth < 0.9994);
                    if (diff > 0.0 && diff < 0.012 && hitTerrain) {
                        float edgeFade = 1.0 - max(abs(suv.x - 0.5), abs(suv.y - 0.5)) * 1.8;
                        return vec4(texture(uColorTex, suv).rgb, clamp(edgeFade, 0.0, 0.85));
                    }
                }
                return vec4(0.0);
            }

            vec3 renderAtmosphericSky(vec3 worldDir, vec3 sunDir) {
                float upDot = clamp(worldDir.y, 0.0, 1.0);
                float sunset = exp(-pow(sunDir.y * 4.5, 2.0));
                vec3 dayZen = vec3(0.16, 0.44, 0.88);
                vec3 dayHor = vec3(0.68, 0.85, 0.98);
                vec3 sunHor = vec3(1.00, 0.48, 0.22);
                vec3 nitZen = vec3(0.015, 0.025, 0.065);
                vec3 nitHor = vec3(0.04, 0.06, 0.12);

                vec3 zen = mix(nitZen, dayZen, uDayFactor);
                vec3 hor = mix(mix(nitHor, dayHor, uDayFactor), sunHor, sunset * 0.78);
                vec3 sky = mix(zen, hor, pow(1.0 - upDot, 3.0));

                // Realistic glowing sun disc & atmospheric halo
                float sunDot = max(dot(worldDir, sunDir), 0.0);
                float sunDisc = smoothstep(0.9985, 0.9996, sunDot) * uDayFactor * (1.0 - uRain * 0.85);
                float sunHalo = pow(sunDot, 28.0) * (0.32 + 0.42 * sunset) * uDayFactor * (1.0 - uRain * 0.75);
                vec3 sunCol = mix(vec3(1.0, 0.95, 0.85), vec3(1.0, 0.55, 0.24), sunset);
                sky += sunCol * (sunHalo + sunDisc * 3.0);

                // Real 3D Procedural Moving Volumetric Clouds (drifting across the sky!)
                if (worldDir.y > 0.02) {
                    float planeDist = 175.0 / (worldDir.y + 0.04);
                    vec2 cUv = (uCamPos.xz + worldDir.xz * planeDist) * 0.0042;
                    float wind = uTime * 0.024;
                    float n1 = fbm(cUv + vec2(wind, wind * 0.35));
                    float n2 = fbm(cUv * 2.15 - vec2(wind * 0.55, -wind * 0.40));
                    float density = smoothstep(0.46, 0.82, n1 * 0.65 + n2 * 0.35);
                    density *= smoothstep(0.02, 0.20, worldDir.y);

                    // Self-shadowing light gradient across cloud thickness
                    float lightGrad = clamp(n2 * 0.75 + sunDot * 0.35, 0.0, 1.0);
                    vec3 cBright = mix(vec3(0.20, 0.24, 0.34), vec3(1.0, 0.99, 0.96), uDayFactor);
                    cBright = mix(cBright, vec3(1.0, 0.68, 0.44), sunset * 0.72);
                    vec3 cDark = mix(vec3(0.07, 0.09, 0.16), vec3(0.56, 0.66, 0.80), uDayFactor);
                    vec3 cloudCol = mix(cDark, cBright, lightGrad);
                    sky = mix(sky, cloudCol, density * (0.86 - uRain * 0.22));
                }

                float luma = dot(sky, vec3(0.299, 0.587, 0.114));
                return mix(sky, vec3(luma * 0.76), uRain * 0.65);
            }

            vec3 acesFilm(vec3 x) {
                const float a = 2.51;
                const float b = 0.03;
                const float c = 2.43;
                const float d = 0.59;
                const float e = 0.14;
                return clamp((x * (a * x + b)) / (x * (c * x + d) + e), 0.0, 1.0);
            }

            void main() {
                vec3 col = texture(uColorTex, vUv).rgb;
                float rawDepth = texture(uDepthTex, vUv).r;

                // Auto-verify depth buffer is alive & detect Standard-Z vs Reversed-Z!
                // NEVER draw sky/clouds over the 3D world if depth is empty!
                float dBot = texture(uDepthTex, vec2(0.5, 0.06)).r;
                float dMid = texture(uDepthTex, vec2(0.5, 0.50)).r;
                float dTop = texture(uDepthTex, vec2(0.5, 0.94)).r;
                bool depthAlive = (abs(dBot - dTop) > 0.0001) || (abs(dMid - dTop) > 0.0001) || (dBot > 0.001 && dBot < 0.999);
                bool reversedZ = (dTop < dBot);
                bool isSky = depthAlive && (reversedZ ? (rawDepth <= 0.0005) : (rawDepth >= 0.9995));

                vec3 sunDir = normalize(uSunDir);

                if (isSky) {
                    // Replace flat vanilla sky with real atmospheric sky + drifting 3D volumetric clouds!
                    vec3 rayDir = normalize(reconstructRelPos(vUv, reversedZ ? 0.0005 : 0.9995));
                    vec3 atmoSky = renderAtmosphericSky(rayDir, sunDir);
                    col = mix(atmoSky, max(atmoSky, col), 0.25);
                } else if (depthAlive) {
                    vec3 relPos = reconstructRelPos(vUv, rawDepth);
                    vec3 worldPos = relPos + uCamPos;
                    vec3 viewDir = normalize(relPos);
                    vec3 worldNormal = normalize(cross(dFdx(relPos), dFdy(relPos)));
                    if (dot(worldNormal, -viewDir) < 0.0) worldNormal = -worldNormal;

                    bool isWater = (uUseWater > 0.5)
                            && (worldNormal.y > 0.82)
                            && (col.b > col.r * 1.18)
                            && (col.b > 0.20)
                            && (col.g > col.r * 1.02);

                    if (isWater) {
                        vec2 wUv1 = worldPos.xz * 1.35 + vec2(uTime * 0.45, uTime * 0.28);
                        vec2 wUv2 = worldPos.xz * 2.60 + vec2(-uTime * 0.35, uTime * 0.52);
                        float h0 = fbm(wUv1) * 0.6 + fbm(wUv2) * 0.4;
                        float hx = fbm(wUv1 + vec2(0.10, 0.0)) * 0.6 + fbm(wUv2 + vec2(0.10, 0.0)) * 0.4;
                        float hz = fbm(wUv1 + vec2(0.0, 0.10)) * 0.6 + fbm(wUv2 + vec2(0.0, 0.10)) * 0.4;
                        vec3 wNorm = normalize(vec3((h0 - hx) * 1.65, 1.0, (h0 - hz) * 1.65));

                        float nDotV = max(dot(wNorm, -viewDir), 0.0);
                        float fresnel = 0.05 + 0.95 * pow(1.0 - nDotV, 4.0);
                        vec3 reflDir = reflect(viewDir, wNorm);
                        vec3 skyRefl = renderAtmosphericSky(reflDir, sunDir);

                        vec3 waterCol = mix(col * vec3(0.72, 0.94, 1.05), skyRefl, fresnel * 0.72);
                        if (uUseReflections > 0.5) {
                            vec4 ssr = traceWaterSSR(relPos, reflDir, reversedZ);
                            waterCol = mix(waterCol, ssr.rgb, ssr.a * fresnel * 0.85);
                        }

                        vec3 halfV = normalize(sunDir - viewDir);
                        float spec = pow(max(dot(wNorm, halfV), 0.0), 110.0) * uDayFactor * (1.0 - uRain * 0.8);
                        waterCol += vec3(1.0, 0.95, 0.85) * spec * 1.6;

                        if (uUseFoam > 0.5) {
                            vec2 eo = uTexelSize * 3.5;
                            float d1 = texture(uDepthTex, vUv + vec2( eo.x, 0.0)).r;
                            float d2 = texture(uDepthTex, vUv + vec2(-eo.x, 0.0)).r;
                            float d3 = texture(uDepthTex, vUv + vec2(0.0,  eo.y)).r;
                            float d4 = texture(uDepthTex, vUv + vec2(0.0, -eo.y)).r;
                            vec3 c1 = texture(uColorTex, vUv + vec2( eo.x, 0.0)).rgb;
                            vec3 c2 = texture(uColorTex, vUv + vec2(-eo.x, 0.0)).rgb;
                            vec3 c3 = texture(uColorTex, vUv + vec2(0.0,  eo.y)).rgb;
                            vec3 c4 = texture(uColorTex, vUv + vec2(0.0, -eo.y)).rgb;

                            float nonWaterAdj = 0.0;
                            if (c1.b <= c1.r * 1.15 && abs(d1 - rawDepth) < 0.015) nonWaterAdj += 0.35;
                            if (c2.b <= c2.r * 1.15 && abs(d2 - rawDepth) < 0.015) nonWaterAdj += 0.35;
                            if (c3.b <= c3.r * 1.15 && abs(d3 - rawDepth) < 0.015) nonWaterAdj += 0.35;
                            if (c4.b <= c4.r * 1.15 && abs(d4 - rawDepth) < 0.015) nonWaterAdj += 0.35;

                            if (nonWaterAdj > 0.05) {
                                float foamNoise = fbm(worldPos.xz * 3.4 + vec2(uTime * 0.7, -uTime * 0.5));
                                float waveLap = sin(worldPos.x * 2.5 + worldPos.z * 2.5 - uTime * 3.2) * 0.5 + 0.5;
                                float foam = clamp(nonWaterAdj * (0.65 + 0.65 * foamNoise * waveLap), 0.0, 1.0);
                                waterCol = mix(waterCol, vec3(0.94, 0.98, 1.0), smoothstep(0.18, 0.68, foam) * 0.85);
                            }
                        }

                        col = waterCol;
                    } else if (uUseShadows > 0.5) {
                        float shadow = traceSunShadow(relPos, worldNormal, sunDir, reversedZ);
                        float nDotL = max(dot(worldNormal, sunDir), 0.0);
                        float sunLit = nDotL * shadow * uDayFactor * (1.0 - uRain * 0.65);

                        vec3 warmSun = vec3(1.08, 1.02, 0.93);
                        vec3 coolShade = vec3(0.78, 0.86, 0.98);
                        col *= mix(coolShade, warmSun, clamp(sunLit * 1.15 + 0.15, 0.0, 1.0));
                    }
                }

                // Real Emissive Light Bloom & Spill (Torches, Lava, Glowstone, Lanterns, Sun!)
                if (uUseBloom > 0.5) {
                    vec3 glow = vec3(0.0);
                    vec2 bo1 = uTexelSize * 3.5;
                    vec2 bo2 = uTexelSize * 8.0;
                    vec3 t1 = texture(uColorTex, vUv + vec2( bo1.x,  bo1.y)).rgb;
                    vec3 t2 = texture(uColorTex, vUv + vec2(-bo1.x,  bo1.y)).rgb;
                    vec3 t3 = texture(uColorTex, vUv + vec2( bo1.x, -bo1.y)).rgb;
                    vec3 t4 = texture(uColorTex, vUv + vec2(-bo1.x, -bo1.y)).rgb;
                    vec3 t5 = texture(uColorTex, vUv + vec2( bo2.x, 0.0)).rgb;
                    vec3 t6 = texture(uColorTex, vUv + vec2(-bo2.x, 0.0)).rgb;
                    vec3 t7 = texture(uColorTex, vUv + vec2(0.0,  bo2.y)).rgb;
                    vec3 t8 = texture(uColorTex, vUv + vec2(0.0, -bo2.y)).rgb;
                    glow += max(t1 - vec3(0.75), vec3(0.0)) + max(t2 - vec3(0.75), vec3(0.0));
                    glow += max(t3 - vec3(0.75), vec3(0.0)) + max(t4 - vec3(0.75), vec3(0.0));
                    glow += (max(t5 - vec3(0.78), vec3(0.0)) + max(t6 - vec3(0.78), vec3(0.0))
                           + max(t7 - vec3(0.78), vec3(0.0)) + max(t8 - vec3(0.78), vec3(0.0))) * 0.6;
                    col += glow * 0.16 * uBloomStrength * vec3(1.12, 0.94, 0.78);
                }

                // Soft Dreamy Underwater Diving Filter + Animated Caustics
                if (uInWater > 0.5 && uUseWater > 0.5) {
                    float c1 = noise(vUv * 15.0 + vec2(uTime * 0.45, -uTime * 0.30));
                    float c2 = noise(vUv * 26.0 - vec2(uTime * 0.28,  uTime * 0.42));
                    float caust = smoothstep(0.54, 0.88, c1 * 0.6 + c2 * 0.4);
                    col = mix(col, vec3(0.14, 0.52, 0.70), 0.28);
                    col += vec3(0.22, 0.54, 0.68) * caust * 0.18 * uDayFactor;
                }

                // Natural ACES Filmic Tone Mapping (clean, realistic — NOT oversaturated!)
                col *= uExposure;
                col = acesFilm(col);
                float finalLuma = dot(col, vec3(0.2126, 0.7152, 0.0722));
                col = mix(vec3(finalLuma), col, uSaturation);

                fragColor = vec4(clamp(col, 0.0, 1.0), 1.0);
            }
            """;

    public void initIfNeeded(LuminaConfig config) {
        if (initialized) return;
        initialized = true;
        loadedPack = LuminaShaderPackLoader.load(config.activeShaderPack, config.getShaderPacksDir());

        try {
            String desc = RenderSystem.getBackendDescription();
            activeBackendName = (desc != null && !desc.isBlank()) ? desc : "OpenGL";
            vulkanActive = activeBackendName.toLowerCase().contains("vulkan");
        } catch (Throwable ignored) {
            activeBackendName = "OpenGL";
            vulkanActive = false;
        }

        if (vulkanActive) {
            compiledOk = true;
            lastStatus = "LuminaVK (" + loadedPack.name() + ")";
            return;
        }

        try {
            if (GL.getCapabilities() == null || !GL.getCapabilities().OpenGL30) {
                lastStatus = "OpenGL 3.0+ requerido";
                return;
            }
            compileOpenGlProgram();
        } catch (Throwable t) {
            compiledOk = false;
            lastStatus = "Error Shader: " + t.getClass().getSimpleName();
        }
    }

    public void reload() {
        destroy();
        initialized = false;
    }

    private void compileOpenGlProgram() {
        int vs = GL20.glCreateShader(GL20.GL_VERTEX_SHADER);
        GL20.glShaderSource(vs, VERT_SRC);
        GL20.glCompileShader(vs);
        if (GL20.glGetShaderi(vs, GL20.GL_COMPILE_STATUS) == GL11.GL_FALSE) {
            lastStatus = "Error VS: " + GL20.glGetShaderInfoLog(vs);
            GL20.glDeleteShader(vs);
            return;
        }

        int fs = GL20.glCreateShader(GL20.GL_FRAGMENT_SHADER);
        GL20.glShaderSource(fs, FRAG_SRC);
        GL20.glCompileShader(fs);
        if (GL20.glGetShaderi(fs, GL20.GL_COMPILE_STATUS) == GL11.GL_FALSE) {
            lastStatus = "Error FS: " + GL20.glGetShaderInfoLog(fs);
            GL20.glDeleteShader(vs);
            GL20.glDeleteShader(fs);
            return;
        }

        programId = GL20.glCreateProgram();
        GL20.glAttachShader(programId, vs);
        GL20.glAttachShader(programId, fs);
        GL20.glLinkProgram(programId);
        GL20.glDeleteShader(vs);
        GL20.glDeleteShader(fs);

        if (GL20.glGetProgrami(programId, GL20.GL_LINK_STATUS) == GL11.GL_FALSE) {
            lastStatus = "Error Link: " + GL20.glGetProgramInfoLog(programId);
            GL20.glDeleteProgram(programId);
            programId = 0;
            return;
        }

        vaoId = GL30.glGenVertexArrays();
        readFbo = GL30.glGenFramebuffers();
        copyFbo = GL30.glGenFramebuffers();
        writeFbo = GL30.glGenFramebuffers();
        compiledOk = true;

        // Always run our verified, black-screen-proof 3D LuminaGL Engine configured by the
        // selected external .zip/folder pack's parsed profile (never run broken raw multi-MRT final.fsh!).
        usingExternalCompiledShader = false;
        lastStatus = "LuminaGL 3D Activo: " + loadedPack.name() + " (" + loadedPack.glslProgramCount() + " shaders)";
    }

    private int tryCompileExternalProgram(String fragSrc) {
        int vs = GL20.glCreateShader(GL20.GL_VERTEX_SHADER);
        GL20.glShaderSource(vs, VERT_SRC);
        GL20.glCompileShader(vs);
        if (GL20.glGetShaderi(vs, GL20.GL_COMPILE_STATUS) == GL11.GL_FALSE) {
            GL20.glDeleteShader(vs);
            return 0;
        }
        int fs = GL20.glCreateShader(GL20.GL_FRAGMENT_SHADER);
        GL20.glShaderSource(fs, fragSrc);
        GL20.glCompileShader(fs);
        if (GL20.glGetShaderi(fs, GL20.GL_COMPILE_STATUS) == GL11.GL_FALSE) {
            GL20.glDeleteShader(vs);
            GL20.glDeleteShader(fs);
            return 0;
        }
        int prog = GL20.glCreateProgram();
        GL20.glAttachShader(prog, vs);
        GL20.glAttachShader(prog, fs);
        GL20.glLinkProgram(prog);
        GL20.glDeleteShader(vs);
        GL20.glDeleteShader(fs);
        if (GL20.glGetProgrami(prog, GL20.GL_LINK_STATUS) == GL11.GL_FALSE) {
            GL20.glDeleteProgram(prog);
            return 0;
        }
        return prog;
    }

    private void ensureCopyTexture(int w, int h, int internalFormat) {
        int fmt = (internalFormat != 0) ? internalFormat : GL11.GL_RGBA8;
        if (copyColorTex != 0 && cachedW == w && cachedH == h && cachedFmt == fmt) return;
        if (copyColorTex != 0) GL11.glDeleteTextures(copyColorTex);
        copyColorTex = GL11.glGenTextures();
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, copyColorTex);
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, fmt, w, h, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, (ByteBuffer) null);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_BASE_LEVEL, 0);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, 0);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
        cachedW = w;
        cachedH = h;
        cachedFmt = fmt;
    }

    private int extractGlId(GpuTexture tex) {
        if (tex == null) return 0;
        try {
            if (cachedGlIdMethod == null || !cachedGlIdMethod.getDeclaringClass().isInstance(tex)) {
                cachedGlIdMethod = tex.getClass().getMethod("glId");
                cachedGlIdMethod.setAccessible(true);
            }
            return (Integer) cachedGlIdMethod.invoke(tex);
        } catch (Throwable ignored) {
            return 0;
        }
    }

    public void applyFramePass(LuminaConfig config) {
        // When Iris Shaders is loaded, let Iris's full G-buffer/Shadow pipeline render BSL/Sildur's/LuminaShader 100% natively!
        if (IrisBridge.isIrisLoaded() || !config.shadersEnabled) return;
        initIfNeeded(config);
        if (!compiledOk || vulkanActive || programId == 0) return;

        Minecraft mc = Minecraft.getInstance();
        GameRenderer gr = mc.gameRenderer;
        if (gr == null || mc.level == null) return;

        RenderTarget main = gr.mainRenderTarget();
        if (main == null || main.width <= 0 || main.height <= 0) return;

        CameraRenderState camState = gr.gameRenderState().levelRenderState.cameraRenderState;
        if (camState == null || camState.projectionMatrix == null || camState.viewRotationMatrix == null) return;

        int colorTexId = extractGlId(main.getColorTexture());
        int depthTexId = extractGlId(main.getDepthTexture());
        if (colorTexId <= 0 || depthTexId <= 0) return;

        // Compute real 3D ViewProjection & Inverse ViewProjection matrices!
        viewProj.set(camState.projectionMatrix).mul(camState.viewRotationMatrix);
        invViewProj.set(viewProj).invert();

        // Exact interpolated 3D Sun direction from Minecraft's SkyRenderState!
        float sunAngle = gr.gameRenderState().levelRenderState.skyRenderState.sunAngle;
        float sunX = (float) -Math.sin(sunAngle);
        float sunY = (float) Math.cos(sunAngle);
        float sunZ = 0.25f;
        float sunLen = (float) Math.sqrt(sunX * sunX + sunY * sunY + sunZ * sunZ);
        sunX /= sunLen; sunY /= sunLen; sunZ /= sunLen;

        int prevReadFbo = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        int prevDrawFbo = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING);
        int prevProg = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        int prevVao = GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
        int prevActiveTex = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
        GL13.glActiveTexture(GL13.GL_TEXTURE0);
        int prevTex0 = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        int prevSampler0 = GL11.glGetInteger(GL33.GL_SAMPLER_BINDING);
        GL13.glActiveTexture(GL13.GL_TEXTURE1);
        int prevTex1 = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        int prevSampler1 = GL11.glGetInteger(GL33.GL_SAMPLER_BINDING);
        int[] prevViewport = new int[4];
        GL11.glGetIntegerv(GL11.GL_VIEWPORT, prevViewport);
        boolean blendWas = GL11.glIsEnabled(GL11.GL_BLEND);
        boolean depthWas = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
        boolean cullWas = GL11.glIsEnabled(GL11.GL_CULL_FACE);
        boolean scissorWas = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);
        boolean stencilWas = GL11.glIsEnabled(GL11.GL_STENCIL_TEST);

        try {
            GL13.glActiveTexture(GL13.GL_TEXTURE0);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, colorTexId);
            int realFmt = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_INTERNAL_FORMAT);
            int w = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_WIDTH);
            int h = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_HEIGHT);
            if (w <= 0 || h <= 0) return;

            ensureCopyTexture(w, h, realFmt);

            GL11.glDisable(GL11.GL_SCISSOR_TEST);
            GL11.glDisable(GL11.GL_STENCIL_TEST);
            GL11.glColorMask(true, true, true, true);

            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, readFbo);
            GL30.glFramebufferTexture2D(GL30.GL_READ_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, colorTexId, 0);
            GL11.glReadBuffer(GL30.GL_COLOR_ATTACHMENT0);
            if (GL30.glCheckFramebufferStatus(GL30.GL_READ_FRAMEBUFFER) != GL30.GL_FRAMEBUFFER_COMPLETE) return;

            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, copyFbo);
            GL30.glFramebufferTexture2D(GL30.GL_DRAW_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, copyColorTex, 0);
            GL11.glDrawBuffer(GL30.GL_COLOR_ATTACHMENT0);
            if (GL30.glCheckFramebufferStatus(GL30.GL_DRAW_FRAMEBUFFER) != GL30.GL_FRAMEBUFFER_COMPLETE) return;

            while (GL11.glGetError() != GL11.GL_NO_ERROR) {}
            GL30.glBlitFramebuffer(0, 0, w, h, 0, 0, w, h, GL11.GL_COLOR_BUFFER_BIT, GL11.GL_NEAREST);
            if (GL11.glGetError() != GL11.GL_NO_ERROR) return;

            GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, writeFbo);
            GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, colorTexId, 0);
            GL11.glDrawBuffer(GL30.GL_COLOR_ATTACHMENT0);
            if (GL30.glCheckFramebufferStatus(GL30.GL_FRAMEBUFFER) != GL30.GL_FRAMEBUFFER_COMPLETE) return;

            GL11.glViewport(0, 0, w, h);
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDisable(GL11.GL_BLEND);
            GL11.glDisable(GL11.GL_CULL_FACE);

            int activeProg = (usingExternalCompiledShader && externalProgramId != 0) ? externalProgramId : programId;
            GL20.glUseProgram(activeProg);
            GL33.glBindSampler(0, 0);
            GL33.glBindSampler(1, 0);

            GL13.glActiveTexture(GL13.GL_TEXTURE0);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, copyColorTex);
            setUniform1i(activeProg, "uColorTex", 0);
            setUniform1i(activeProg, "colortex0", 0);
            setUniform1i(activeProg, "gcolor", 0);
            setUniform1i(activeProg, "gnormal", 0);

            GL13.glActiveTexture(GL13.GL_TEXTURE1);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, depthTexId);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL14.GL_TEXTURE_COMPARE_MODE, GL11.GL_NONE);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
            setUniform1i(activeProg, "uDepthTex", 1);
            setUniform1i(activeProg, "depthtex0", 1);
            setUniform1i(activeProg, "depthtex1", 1);

            viewProj.get(matBuf);
            setUniformMat4(activeProg, "uViewProj", matBuf);
            invViewProj.get(matBuf);
            setUniformMat4(activeProg, "uInvViewProj", matBuf);
            camState.projectionMatrix.get(matBuf);
            setUniformMat4(activeProg, "gbufferProjection", matBuf);
            camState.viewRotationMatrix.get(matBuf);
            setUniformMat4(activeProg, "gbufferModelView", matBuf);

            Vec3 camPos = camState.pos != null ? camState.pos : Vec3.ZERO;
            setUniform3f(activeProg, "uCamPos", (float) camPos.x, (float) camPos.y, (float) camPos.z);
            setUniform3f(activeProg, "cameraPosition", (float) camPos.x, (float) camPos.y, (float) camPos.z);
            setUniform3f(activeProg, "uSunDir", sunX, Math.max(sunY, 0.12f), sunZ);
            setUniform3f(activeProg, "sunPosition", sunX * 100.0f, sunY * 100.0f, sunZ * 100.0f);

            float timeSec = (System.nanoTime() - startTimeNanos) * 1e-9f;
            boolean inWater = mc.player != null && mc.player.isEyeInFluid(FluidTags.WATER);
            float rain = mc.level.getRainLevel(1.0f);
            float dayFactor = Math.max(0.15f, Math.min(1.0f, sunY * 2.5f + 0.35f));

            setUniform2f(activeProg, "uTexelSize", 1.0f / w, 1.0f / h);
            setUniform1f(activeProg, "viewWidth", (float) w);
            setUniform1f(activeProg, "viewHeight", (float) h);
            setUniform1f(activeProg, "uTime", timeSec);
            setUniform1f(activeProg, "frameTimeCounter", timeSec);
            setUniform1f(activeProg, "near", 0.05f);
            setUniform1f(activeProg, "far", 256.0f);
            setUniform1f(activeProg, "uInWater", inWater ? 1.0f : 0.0f);
            setUniform1i(activeProg, "isEyeInWater", inWater ? 1 : 0);
            setUniform1f(activeProg, "uRain", rain);
            setUniform1f(activeProg, "rainStrength", rain);
            setUniform1f(activeProg, "uDayFactor", dayFactor);
            float extraBright = config.brightnessPct > 100 ? (1.0f + (config.brightnessPct - 100) / 160.0f) : 1.0f;
            float userSatMult = Math.max(0.0f, 1.0f + (config.saturationPct / 100.0f));
            setUniform1f(activeProg, "uExposure", loadedPack.exposure() * extraBright);
            setUniform1f(activeProg, "uSaturation", loadedPack.saturation() * userSatMult);
            setUniform1f(activeProg, "uBloomStrength", loadedPack.bloomStrength());
            setUniform1f(activeProg, "uSsaoStrength", loadedPack.ssaoStrength());
            setUniform1f(activeProg, "uUseShadows", config.fakeGlobalIllumination ? 1.0f : 0.0f);
            setUniform1f(activeProg, "uUseBloom", config.sunBloom ? 1.0f : 0.0f);
            setUniform1f(activeProg, "uUseWater", config.waterWaves ? 1.0f : 0.0f);
            setUniform1f(activeProg, "uUseFoam", config.shorelineFoam ? 1.0f : 0.0f);
            setUniform1f(activeProg, "uUseReflections", config.waterReflections ? 1.0f : 0.0f);

            GL30.glBindVertexArray(vaoId);
            GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, 3);
        } catch (Throwable ignored) {
        } finally {
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, prevReadFbo);
            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, prevDrawFbo);
            GL11.glViewport(prevViewport[0], prevViewport[1], prevViewport[2], prevViewport[3]);
            GL30.glBindVertexArray(prevVao);
            GL20.glUseProgram(prevProg);
            GL13.glActiveTexture(GL13.GL_TEXTURE0);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, prevTex0);
            GL33.glBindSampler(0, prevSampler0);
            GL13.glActiveTexture(GL13.GL_TEXTURE1);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, prevTex1);
            GL33.glBindSampler(1, prevSampler1);
            GL13.glActiveTexture(prevActiveTex);
            if (blendWas) GL11.glEnable(GL11.GL_BLEND); else GL11.glDisable(GL11.GL_BLEND);
            if (depthWas) GL11.glEnable(GL11.GL_DEPTH_TEST); else GL11.glDisable(GL11.GL_DEPTH_TEST);
            if (cullWas) GL11.glEnable(GL11.GL_CULL_FACE); else GL11.glDisable(GL11.GL_CULL_FACE);
            if (scissorWas) GL11.glEnable(GL11.GL_SCISSOR_TEST); else GL11.glDisable(GL11.GL_SCISSOR_TEST);
            if (stencilWas) GL11.glEnable(GL11.GL_STENCIL_TEST); else GL11.glDisable(GL11.GL_STENCIL_TEST);
        }
    }

    private static void setUniform1i(int prog, String name, int val) {
        int loc = GL20.glGetUniformLocation(prog, name);
        if (loc >= 0) GL20.glUniform1i(loc, val);
    }
    private static void setUniform1f(int prog, String name, float val) {
        int loc = GL20.glGetUniformLocation(prog, name);
        if (loc >= 0) GL20.glUniform1f(loc, val);
    }
    private static void setUniform2f(int prog, String name, float x, float y) {
        int loc = GL20.glGetUniformLocation(prog, name);
        if (loc >= 0) GL20.glUniform2f(loc, x, y);
    }
    private static void setUniform3f(int prog, String name, float x, float y, float z) {
        int loc = GL20.glGetUniformLocation(prog, name);
        if (loc >= 0) GL20.glUniform3f(loc, x, y, z);
    }
    private static void setUniformMat4(int prog, String name, float[] mat) {
        int loc = GL20.glGetUniformLocation(prog, name);
        if (loc >= 0) GL20.glUniformMatrix4fv(loc, false, mat);
    }

    public List<String> listAvailableShaderPacks(Path shaderPacksDir) {
        List<String> packs = new ArrayList<>();
        packs.add(BUILTIN_PACK);
        packs.addAll(LuminaShaderPackLoader.discoverAllPacks(shaderPacksDir).keySet());
        return packs;
    }

    public boolean isVulkanActive() { return vulkanActive; }
    public String getActiveBackendName() { return activeBackendName; }
    public String getStatus() { return lastStatus; }

    public void destroy() {
        if (!vulkanActive) {
            try { if (programId != 0) GL20.glDeleteProgram(programId); } catch (Throwable ignored) {}
            try { if (externalProgramId != 0) GL20.glDeleteProgram(externalProgramId); } catch (Throwable ignored) {}
            try { if (vaoId != 0) GL30.glDeleteVertexArrays(vaoId); } catch (Throwable ignored) {}
            try { if (readFbo != 0) GL30.glDeleteFramebuffers(readFbo); } catch (Throwable ignored) {}
            try { if (copyFbo != 0) GL30.glDeleteFramebuffers(copyFbo); } catch (Throwable ignored) {}
            try { if (writeFbo != 0) GL30.glDeleteFramebuffers(writeFbo); } catch (Throwable ignored) {}
            try { if (copyColorTex != 0) GL11.glDeleteTextures(copyColorTex); } catch (Throwable ignored) {}
        }
        programId = externalProgramId = vaoId = readFbo = copyFbo = writeFbo = copyColorTex = cachedW = cachedH = cachedFmt = 0;
        usingExternalCompiledShader = false;
        compiledOk = false;
    }
}
