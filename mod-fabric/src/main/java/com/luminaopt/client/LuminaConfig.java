package com.luminaopt.client;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * 100% Standalone LuminaOpt Configuration (Zero External Dependencies).
 */
public final class LuminaConfig {
    public enum HardwareProfile {
        IGPU_TURBO("Sin GPU Dedicada (iGPU 144 FPS)"),
        BALANCED("Equilibrado (Calidad + FPS)"),
        ULTRA_RT("Ultra Pseudo-RT (GPU Dedicada)");

        private final String label;
        HardwareProfile(String label) { this.label = label; }
        public String getLabel() { return label; }
        public HardwareProfile next() {
            HardwareProfile[] vals = values();
            return vals[(ordinal() + 1) % vals.length];
        }
    }

    public enum GraphicsBackend {
        OPENGL("OpenGL (LuminaGL)"),
        VULKAN("Vulkan (Experimental)");

        private final String label;
        GraphicsBackend(String label) { this.label = label; }
        public String getLabel() { return label; }
        public GraphicsBackend next() {
            return this == OPENGL ? VULKAN : OPENGL;
        }
    }

    public HardwareProfile profile = HardwareProfile.IGPU_TURBO;
    public GraphicsBackend backend = GraphicsBackend.OPENGL;

    // Core Optimizations (100% custom)
    public boolean fastMath = true;
    public boolean occlusionCulling = true;
    public boolean particleCulling = true;
    public boolean dynamicFps = true;
    public int lodChunkDistance = 200; // Up to 200 chunks via LuminaLodManager

    // Water Physics (100% client-side, works on servers & Realms)
    public boolean waterSplashEffects = true;

    // Built-in Native GLSL Shader Engine Options
    public boolean shadersEnabled = true;
    public String activeShaderPack = "LuminaShader (Integrado)";
    public boolean shorelineFoam = true;
    public boolean waterWaves = true;
    public boolean waterReflections = true;
    public boolean fakeGlobalIllumination = true;
    public boolean sunBloom = true;

    private final Path configFile;
    private final Path shaderPacksDir;

    public LuminaConfig(Path gameDir) {
        this.configFile = gameDir.resolve("config").resolve("luminaopt.properties");
        this.shaderPacksDir = gameDir.resolve("shaderpacks");
    }

    public Path getShaderPacksDir() {
        return shaderPacksDir;
    }

    public void load() {
        try {
            Files.createDirectories(shaderPacksDir);
        } catch (IOException ignored) {}

        if (!Files.exists(configFile)) {
            applyProfileDefaults();
            save();
            return;
        }
        Properties props = new Properties();
        try (InputStream in = Files.newInputStream(configFile)) {
            props.load(in);
            try { profile = HardwareProfile.valueOf(props.getProperty("profile", "IGPU_TURBO")); } catch (Exception ignored) {}
            try { backend = GraphicsBackend.valueOf(props.getProperty("backend", "OPENGL")); } catch (Exception ignored) {}
            fastMath = Boolean.parseBoolean(props.getProperty("fastMath", "true"));
            occlusionCulling = Boolean.parseBoolean(props.getProperty("occlusionCulling", "true"));
            particleCulling = Boolean.parseBoolean(props.getProperty("particleCulling", "true"));
            dynamicFps = Boolean.parseBoolean(props.getProperty("dynamicFps", "true"));
            lodChunkDistance = Math.max(16, Math.min(200, Integer.parseInt(props.getProperty("lodChunkDistance", "200"))));
            waterSplashEffects = Boolean.parseBoolean(props.getProperty("waterSplashEffects", "true"));
            shadersEnabled = Boolean.parseBoolean(props.getProperty("shadersEnabled", "true"));
            activeShaderPack = props.getProperty("activeShaderPack", "LuminaShader (Integrado)");
            shorelineFoam = Boolean.parseBoolean(props.getProperty("shorelineFoam", "true"));
            waterWaves = Boolean.parseBoolean(props.getProperty("waterWaves", "true"));
            waterReflections = Boolean.parseBoolean(props.getProperty("waterReflections", "true"));
            fakeGlobalIllumination = Boolean.parseBoolean(props.getProperty("fakeGlobalIllumination", "true"));
            sunBloom = Boolean.parseBoolean(props.getProperty("sunBloom", "true"));
        } catch (Exception ignored) {}
    }

    public void applyProfileDefaults() {
        switch (profile) {
            case IGPU_TURBO -> {
                fastMath = true;
                occlusionCulling = true;
                particleCulling = true;
                dynamicFps = true;
                lodChunkDistance = 200;
                shorelineFoam = true;
                waterWaves = true;
                waterReflections = false;
                fakeGlobalIllumination = false;
                sunBloom = true;
            }
            case BALANCED -> {
                fastMath = true;
                occlusionCulling = true;
                particleCulling = true;
                lodChunkDistance = 200;
                shorelineFoam = true;
                waterWaves = true;
                waterReflections = true;
                fakeGlobalIllumination = true;
                sunBloom = true;
            }
            case ULTRA_RT -> {
                fastMath = true;
                occlusionCulling = true;
                particleCulling = false;
                lodChunkDistance = 200;
                shorelineFoam = true;
                waterWaves = true;
                waterReflections = true;
                fakeGlobalIllumination = true;
                sunBloom = true;
            }
        }
    }

    public int cycleLodDistance() {
        int[] steps = {32, 64, 96, 128, 160, 200};
        for (int s : steps) {
            if (s > lodChunkDistance) {
                lodChunkDistance = s;
                return lodChunkDistance;
            }
        }
        lodChunkDistance = steps[0];
        return lodChunkDistance;
    }

    public void save() {
        Properties props = new Properties();
        props.setProperty("profile", profile.name());
        props.setProperty("backend", backend.name());
        props.setProperty("fastMath", Boolean.toString(fastMath));
        props.setProperty("occlusionCulling", Boolean.toString(occlusionCulling));
        props.setProperty("particleCulling", Boolean.toString(particleCulling));
        props.setProperty("dynamicFps", Boolean.toString(dynamicFps));
        props.setProperty("lodChunkDistance", Integer.toString(lodChunkDistance));
        props.setProperty("waterSplashEffects", Boolean.toString(waterSplashEffects));
        props.setProperty("shadersEnabled", Boolean.toString(shadersEnabled));
        props.setProperty("activeShaderPack", activeShaderPack);
        props.setProperty("shorelineFoam", Boolean.toString(shorelineFoam));
        props.setProperty("waterWaves", Boolean.toString(waterWaves));
        props.setProperty("waterReflections", Boolean.toString(waterReflections));
        props.setProperty("fakeGlobalIllumination", Boolean.toString(fakeGlobalIllumination));
        props.setProperty("sunBloom", Boolean.toString(sunBloom));

        try {
            Files.createDirectories(configFile.getParent());
            try (OutputStream out = Files.newOutputStream(configFile)) {
                props.store(out, "LuminaOpt 2.0 Standalone Configuration");
            }
        } catch (IOException ignored) {}
    }
}
