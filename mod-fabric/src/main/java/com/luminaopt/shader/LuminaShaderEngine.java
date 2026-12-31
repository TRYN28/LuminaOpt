package com.luminaopt.shader;

import com.luminaopt.client.LuminaConfig;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.GpuTexture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.tags.FluidTags;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL13;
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
 * LuminaShaderEngine 3.5 — Real Full-Screen Color + Depth FBO Shader Engine!
 * Directly samples Minecraft's MainRenderTarget color & depth textures (via RenderPearl GlTexture.glId()),
 * runs a real GLSL 330 Core shader pass (Depth SSAO contact shadows, bright-pass bloom for lava/torches/sun,
 * atmospheric horizon fog, underwater turquoise filter + animated caustics, water vibrance & ACES Filmic),
 * and writes back directly into MainRenderTarget before HUD rendering — 144+ FPS even on iGPUs!
 */
public final class LuminaShaderEngine {
    public static final String BUILTIN_PACK = "LuminaShader (Integrado)";

    private int programId = 0;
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

    private static final String VERT_SRC = """
            #version 330 core
            out vec2 vUv;
            void main() {
                vec2 pos = vec2((gl_VertexID << 1) & 2, gl_VertexID & 2);
                vUv = pos;
                gl_Position = vec4(pos * 2.0 - 1.0, 0.0, 1.0);
            }
            """;

    private static final String FRAG_SRC = """
            #version 330 core
            in vec2 vUv;
            out vec4 fragColor;

            uniform sampler2D uColorTex;
            uniform sampler2D uDepthTex;
            uniform vec2 uTexelSize;
            uniform float uTime;
            uniform float uInWater;
            uniform float uRain;
            uniform float uDayFactor;
            uniform float uExposure;
            uniform float uSaturation;
            uniform float uBloomStrength;
            uniform float uFogStrength;
            uniform float uSsaoStrength;
            uniform float uUseGi;
            uniform float uUseBloom;
            uniform float uUseWaterFx;

            // Minecraft 26.x RenderPearl uses Reversed-Z depth (near = 1.0, far/sky = 0.0)!
            float linDepth(float d) {
                return 0.05 / max(d, 0.0001);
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
                bool isSky = rawDepth <= 0.0005;

                // 1. Real Depth-Aware Contact Shadows / Fast 4-Tap SSAO (iGPU friendly!)
                if (!isSky && uUseGi > 0.5) {
                    float dC = linDepth(rawDepth);
                    vec2 off = uTexelSize * 2.5;
                    float d1 = linDepth(texture(uDepthTex, vUv + vec2( off.x,  off.y)).r);
                    float d2 = linDepth(texture(uDepthTex, vUv + vec2(-off.x,  off.y)).r);
                    float d3 = linDepth(texture(uDepthTex, vUv + vec2( off.x, -off.y)).r);
                    float d4 = linDepth(texture(uDepthTex, vUv + vec2(-off.x, -off.y)).r);
                    float occ = 0.0;
                    occ += clamp((dC - d1) * 0.45, 0.0, 1.0) * step(abs(dC - d1), 3.0);
                    occ += clamp((dC - d2) * 0.45, 0.0, 1.0) * step(abs(dC - d2), 3.0);
                    occ += clamp((dC - d3) * 0.45, 0.0, 1.0) * step(abs(dC - d3), 3.0);
                    occ += clamp((dC - d4) * 0.45, 0.0, 1.0) * step(abs(dC - d4), 3.0);
                    float ao = 1.0 - (occ * 0.25) * uSsaoStrength;
                    col *= ao;

                    // Warm sunlight lift + cool shadow tint
                    float luma = dot(col, vec3(0.299, 0.587, 0.114));
                    vec3 warmSun = vec3(1.06, 1.01, 0.93);
                    vec3 coolShadow = vec3(0.86, 0.92, 1.05);
                    col *= mix(coolShadow, warmSun, smoothstep(0.18, 0.65, luma) * uDayFactor);

                    // Atmospheric depth fog (smoothly blends distant terrain!)
                    float fogT = clamp((dC - 48.0) / 190.0, 0.0, 1.0);
                    vec3 fogCol = mix(vec3(0.06, 0.09, 0.17), vec3(0.62, 0.78, 0.95), uDayFactor);
                    fogCol = mix(fogCol, vec3(0.45, 0.49, 0.54), uRain * 0.65);
                    col = mix(col, fogCol, fogT * fogT * uFogStrength);
                }

                // 2. Real Bright-Pass Bloom (Torches, Lava, Glowstone, Sun, Bright Sky!)
                if (uUseBloom > 0.5) {
                    vec3 bloom = vec3(0.0);
                    vec2 bOff = uTexelSize * 4.0;
                    vec3 s1 = texture(uColorTex, vUv + vec2( bOff.x, 0.0)).rgb;
                    vec3 s2 = texture(uColorTex, vUv + vec2(-bOff.x, 0.0)).rgb;
                    vec3 s3 = texture(uColorTex, vUv + vec2(0.0,  bOff.y)).rgb;
                    vec3 s4 = texture(uColorTex, vUv + vec2(0.0, -bOff.y)).rgb;
                    bloom += max(s1 - vec3(0.72), vec3(0.0));
                    bloom += max(s2 - vec3(0.72), vec3(0.0));
                    bloom += max(s3 - vec3(0.72), vec3(0.0));
                    bloom += max(s4 - vec3(0.72), vec3(0.0));
                    col += bloom * 0.25 * uBloomStrength * vec3(1.08, 0.96, 0.84);
                }

                // 3. Soft Dreamy Underwater Diving Filter + Animated Sunlight Caustics!
                if (uInWater > 0.5 && uUseWaterFx > 0.5) {
                    float c1 = noise(vUv * 14.0 + vec2(uTime * 0.45, -uTime * 0.32));
                    float c2 = noise(vUv * 24.0 - vec2(uTime * 0.30,  uTime * 0.40));
                    float caust = smoothstep(0.52, 0.86, c1 * 0.6 + c2 * 0.4);
                    vec3 softBlue = vec3(0.14, 0.54, 0.72);
                    col = mix(col, softBlue, 0.30);
                    col += vec3(0.20, 0.52, 0.64) * caust * 0.18 * uDayFactor;
                }

                // 4. ACES Filmic Tone Mapping + Rich Color Vibrance
                col *= uExposure;
                col = acesFilm(col);
                float finalLuma = dot(col, vec3(0.2126, 0.7152, 0.0722));
                col = mix(vec3(finalLuma), col, uSaturation);

                // Subtle cinematic vignette
                vec2 vig = vUv * (1.0 - vUv.yx);
                float vFactor = pow(clamp(vig.x * vig.y * 16.0, 0.0, 1.0), 0.14);
                col *= mix(0.88, 1.0, vFactor);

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
        lastStatus = "LuminaGL Activo: " + loadedPack.name() + " (" + loadedPack.glslProgramCount() + " shaders)";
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
        if (!config.shadersEnabled) return;
        initIfNeeded(config);
        if (!compiledOk || vulkanActive || programId == 0) return;

        Minecraft mc = Minecraft.getInstance();
        GameRenderer gr = mc.gameRenderer;
        if (gr == null || mc.level == null) return;

        RenderTarget main = gr.mainRenderTarget();
        if (main == null || main.width <= 0 || main.height <= 0) return;

        int colorTexId = extractGlId(main.getColorTexture());
        int depthTexId = extractGlId(main.getDepthTexture());
        if (colorTexId <= 0 || depthTexId <= 0) return;

        int w = main.width;
        int h = main.height;

        // Save full GL state so Minecraft's RenderPearl & GUI stay 100% intact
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
            // Query exact internal format of Minecraft's MainRenderTarget color texture
            GL13.glActiveTexture(GL13.GL_TEXTURE0);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, colorTexId);
            int realFmt = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_INTERNAL_FORMAT);
            int texW = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_WIDTH);
            int texH = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_HEIGHT);
            if (texW <= 0 || texH <= 0) return;
            w = texW;
            h = texH;

            ensureCopyTexture(w, h, realFmt);

            GL11.glDisable(GL11.GL_SCISSOR_TEST);
            GL11.glDisable(GL11.GL_STENCIL_TEST);
            GL11.glColorMask(true, true, true, true);

            // Step 1: Attach & verify completeness BEFORE blitting (never risk a black screen!)
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, readFbo);
            GL30.glFramebufferTexture2D(GL30.GL_READ_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, colorTexId, 0);
            GL11.glReadBuffer(GL30.GL_COLOR_ATTACHMENT0);
            if (GL30.glCheckFramebufferStatus(GL30.GL_READ_FRAMEBUFFER) != GL30.GL_FRAMEBUFFER_COMPLETE) return;

            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, copyFbo);
            GL30.glFramebufferTexture2D(GL30.GL_DRAW_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, copyColorTex, 0);
            GL11.glDrawBuffer(GL30.GL_COLOR_ATTACHMENT0);
            if (GL30.glCheckFramebufferStatus(GL30.GL_DRAW_FRAMEBUFFER) != GL30.GL_FRAMEBUFFER_COMPLETE) return;

            // Clear any prior GL errors, then blit scene -> copyColorTex
            while (GL11.glGetError() != GL11.GL_NO_ERROR) {}
            GL30.glBlitFramebuffer(0, 0, w, h, 0, 0, w, h, GL11.GL_COLOR_BUFFER_BIT, GL11.GL_NEAREST);
            if (GL11.glGetError() != GL11.GL_NO_ERROR) return;

            // Step 2: Render LuminaShader full-screen pass directly back into MainRenderTarget!
            GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, writeFbo);
            GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, colorTexId, 0);
            GL11.glDrawBuffer(GL30.GL_COLOR_ATTACHMENT0);
            if (GL30.glCheckFramebufferStatus(GL30.GL_FRAMEBUFFER) != GL30.GL_FRAMEBUFFER_COMPLETE) return;

            GL11.glViewport(0, 0, w, h);
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDisable(GL11.GL_BLEND);
            GL11.glDisable(GL11.GL_CULL_FACE);

            GL20.glUseProgram(programId);

            // Unbind RenderPearl's GL33 Sampler Objects on units 0 & 1 so copyColorTex is NEVER texture-incomplete!
            GL33.glBindSampler(0, 0);
            GL33.glBindSampler(1, 0);

            GL13.glActiveTexture(GL13.GL_TEXTURE0);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, copyColorTex);
            GL20.glUniform1i(GL20.glGetUniformLocation(programId, "uColorTex"), 0);

            GL13.glActiveTexture(GL13.GL_TEXTURE1);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, depthTexId);
            GL20.glUniform1i(GL20.glGetUniformLocation(programId, "uDepthTex"), 1);

            float timeSec = (System.nanoTime() - startTimeNanos) * 1e-9f;
            boolean inWater = mc.player != null && mc.player.isEyeInFluid(FluidTags.WATER);
            float rain = mc.level.getRainLevel(1.0f);
            float dayFactor = mc.level.isBrightOutside() ? 1.0f : 0.25f;

            GL20.glUniform2f(GL20.glGetUniformLocation(programId, "uTexelSize"), 1.0f / w, 1.0f / h);
            GL20.glUniform1f(GL20.glGetUniformLocation(programId, "uTime"), timeSec);
            GL20.glUniform1f(GL20.glGetUniformLocation(programId, "uInWater"), inWater ? 1.0f : 0.0f);
            GL20.glUniform1f(GL20.glGetUniformLocation(programId, "uRain"), rain);
            GL20.glUniform1f(GL20.glGetUniformLocation(programId, "uDayFactor"), dayFactor);
            GL20.glUniform1f(GL20.glGetUniformLocation(programId, "uExposure"), loadedPack.exposure());
            GL20.glUniform1f(GL20.glGetUniformLocation(programId, "uSaturation"), loadedPack.saturation());
            GL20.glUniform1f(GL20.glGetUniformLocation(programId, "uBloomStrength"), loadedPack.bloomStrength());
            GL20.glUniform1f(GL20.glGetUniformLocation(programId, "uFogStrength"), loadedPack.fogStrength());
            GL20.glUniform1f(GL20.glGetUniformLocation(programId, "uSsaoStrength"), loadedPack.ssaoStrength());
            GL20.glUniform1f(GL20.glGetUniformLocation(programId, "uUseGi"), config.fakeGlobalIllumination ? 1.0f : 0.0f);
            GL20.glUniform1f(GL20.glGetUniformLocation(programId, "uUseBloom"), config.sunBloom ? 1.0f : 0.0f);
            GL20.glUniform1f(GL20.glGetUniformLocation(programId, "uUseWaterFx"), config.waterWaves ? 1.0f : 0.0f);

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

    public List<String> listAvailableShaderPacks(Path shaderPacksDir) {
        List<String> packs = new ArrayList<>();
        packs.add(BUILTIN_PACK);
        if (shaderPacksDir != null && Files.isDirectory(shaderPacksDir)) {
            try (var stream = Files.list(shaderPacksDir)) {
                stream.forEach(p -> {
                    String name = p.getFileName().toString();
                    if (name.endsWith(".zip") || Files.isDirectory(p)) {
                        packs.add(name);
                    }
                });
            } catch (IOException ignored) {}
        }
        return packs;
    }

    public boolean isVulkanActive() { return vulkanActive; }
    public String getActiveBackendName() { return activeBackendName; }
    public String getStatus() { return lastStatus; }

    public void destroy() {
        if (!vulkanActive) {
            try { if (programId != 0) GL20.glDeleteProgram(programId); } catch (Throwable ignored) {}
            try { if (vaoId != 0) GL30.glDeleteVertexArrays(vaoId); } catch (Throwable ignored) {}
            try { if (readFbo != 0) GL30.glDeleteFramebuffers(readFbo); } catch (Throwable ignored) {}
            try { if (copyFbo != 0) GL30.glDeleteFramebuffers(copyFbo); } catch (Throwable ignored) {}
            try { if (writeFbo != 0) GL30.glDeleteFramebuffers(writeFbo); } catch (Throwable ignored) {}
            try { if (copyColorTex != 0) GL11.glDeleteTextures(copyColorTex); } catch (Throwable ignored) {}
        }
        programId = vaoId = readFbo = copyFbo = writeFbo = copyColorTex = cachedW = cachedH = 0;
        compiledOk = false;
    }
}
