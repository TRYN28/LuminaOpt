package com.luminaopt.client;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Complete OptiFine-style configuration for LuminaOpt 3.0 (100% Standalone).
 */
public final class LuminaConfig {
    public enum Preset {
        FAST("Rápido"),
        FANCY("Detallado"),
        CUSTOM("Personalizado");
        public final String label;
        Preset(String label) { this.label = label; }
        public Preset next() { return values()[(ordinal() + 1) % values().length]; }
    }

    public enum DynamicLightsMode {
        OFF("NO"),
        FAST("Rápidos"),
        FANCY("Detallados");
        public final String label;
        DynamicLightsMode(String label) { this.label = label; }
        public DynamicLightsMode next() { return values()[(ordinal() + 1) % values().length]; }
    }

    public enum QualityLevel {
        DEFAULT("Por defecto"),
        FAST("Rápidos"),
        FANCY("Detallados");
        public final String label;
        QualityLevel(String label) { this.label = label; }
        public QualityLevel next() { return values()[(ordinal() + 1) % values().length]; }
    }

    // Main Video Settings
    public Preset preset = Preset.CUSTOM;
    public int smoothLightingLevel = 100; // 0..100%
    public int lodChunkDistance = 200;    // Up to 200 chunks
    public DynamicLightsMode dynamicLights = DynamicLightsMode.FANCY;

    // Shaders
    public boolean shadersEnabled = true;
    public String activeShaderPack = "LuminaShader (Integrado)";
    public boolean shorelineFoam = true;
    public boolean waterWaves = true;
    public boolean waterReflections = true;
    public boolean fakeGlobalIllumination = true;
    public boolean sunBloom = true;

    // Details
    public QualityLevel treesQuality = QualityLevel.FANCY;
    public int cloudHeightPct = 0;        // 0 = NO, 1..100%
    public int cloudDistance = 64;        // 2..128 chunks
    public int weatherRadius = 10;        // 3..10
    public int chunkFadeMs = 750;         // 0..2000 ms (0.75s)
    public int entityDistancePct = 100;   // 50..500%
    public int biomeBlend = 0;            // 0 = NO, 1..7 (3x3..15x15)
    public boolean skyEnabled = true;
    public boolean sunMoonEnabled = true;
    public boolean starsEnabled = true;
    public QualityLevel fogQuality = QualityLevel.FANCY;
    public boolean showCapes = true;
    public boolean vignetteEnabled = true;
    public boolean waterSplashEffects = true;

    // Quality
    public int mipmapLevel = 4;           // 0..4 (Maximum)
    public int anisotropicFilter = 0;     // 0, 2, 4, 8, 16
    public int antiAliasing = 0;          // 0, 2, 4, 6, 8, 12, 16
    public int distortionPct = 100;       // 0..100%
    public int fovEffectPct = 100;        // 0..100%
    public boolean emissiveTextures = true;
    public boolean randomMobs = true;
    public boolean betterGrass = false;
    public boolean betterSnow = false;
    public boolean customFonts = true;
    public boolean customColors = true;
    public boolean connectedTextures = true;
    public boolean customSky = true;
    public boolean customItems = true;
    public boolean customEntityModels = true;

    // Animations
    public boolean animWater = true;
    public boolean animLava = true;
    public boolean animFire = true;
    public boolean animPortal = true;
    public boolean animRedstone = true;
    public boolean animExplosion = true;
    public boolean animSmoke = true;
    public boolean animWaterParticles = true;

    // Performance
    public boolean renderRegions = true;
    public boolean fastRender = true;
    public boolean smartAnimations = true;
    public boolean fastMath = true;
    public boolean smoothFps = false;
    public boolean occlusionCulling = true;
    public boolean particleCulling = true;

    // Quick Info HUD
    public boolean quickInfoEnabled = false;
    public boolean qiFramerate = true;
    public boolean qiChunks = true;
    public boolean qiEntities = true;
    public boolean qiPosition = true;
    public boolean qiMemory = false;

    // Other
    public boolean zoomEnabled = true;
    public boolean lagometer = false;
    public boolean weatherEnabled = true;
    public boolean dynamicFps = true;

    private final Path configFile;
    private final Path shaderPacksDir;

    public LuminaConfig(Path gameDir) {
        this.configFile = gameDir.resolve("config").resolve("luminaopt.properties");
        this.shaderPacksDir = gameDir.resolve("shaderpacks");
    }

    public Path getShaderPacksDir() { return shaderPacksDir; }

    public void setAllAnimations(boolean enabled) {
        animWater = animLava = animFire = animPortal = animRedstone = animExplosion = animSmoke = animWaterParticles = enabled;
    }

    public void setAllQuickInfo(boolean enabled) {
        qiFramerate = qiChunks = qiEntities = qiPosition = qiMemory = enabled;
    }

    public void resetDefaults() {
        preset = Preset.CUSTOM;
        smoothLightingLevel = 100;
        lodChunkDistance = 200;
        dynamicLights = DynamicLightsMode.FANCY;
        shadersEnabled = true;
        activeShaderPack = "LuminaShader (Integrado)";
        shorelineFoam = waterWaves = waterReflections = fakeGlobalIllumination = sunBloom = true;
        treesQuality = fogQuality = QualityLevel.FANCY;
        skyEnabled = sunMoonEnabled = starsEnabled = showCapes = vignetteEnabled = waterSplashEffects = true;
        emissiveTextures = randomMobs = customFonts = customColors = connectedTextures = customSky = customItems = customEntityModels = true;
        betterGrass = betterSnow = false;
        setAllAnimations(true);
        renderRegions = fastRender = smartAnimations = fastMath = occlusionCulling = particleCulling = true;
        smoothFps = false;
        quickInfoEnabled = false;
        weatherEnabled = dynamicFps = zoomEnabled = true;
        save();
    }

    public void load() {
        try { Files.createDirectories(shaderPacksDir); } catch (IOException ignored) {}
        if (!Files.exists(configFile)) {
            save();
            return;
        }
        Properties p = new Properties();
        try (InputStream in = Files.newInputStream(configFile)) {
            p.load(in);
            try { preset = Preset.valueOf(p.getProperty("preset", "CUSTOM")); } catch (Exception ignored) {}
            try { dynamicLights = DynamicLightsMode.valueOf(p.getProperty("dynamicLights", "FANCY")); } catch (Exception ignored) {}
            try { treesQuality = QualityLevel.valueOf(p.getProperty("treesQuality", "FANCY")); } catch (Exception ignored) {}
            try { fogQuality = QualityLevel.valueOf(p.getProperty("fogQuality", "FANCY")); } catch (Exception ignored) {}
            smoothLightingLevel = Integer.parseInt(p.getProperty("smoothLightingLevel", "100"));
            lodChunkDistance = Math.max(2, Math.min(200, Integer.parseInt(p.getProperty("lodChunkDistance", "200"))));
            shadersEnabled = Boolean.parseBoolean(p.getProperty("shadersEnabled", "true"));
            activeShaderPack = p.getProperty("activeShaderPack", "LuminaShader (Integrado)");
            shorelineFoam = Boolean.parseBoolean(p.getProperty("shorelineFoam", "true"));
            waterWaves = Boolean.parseBoolean(p.getProperty("waterWaves", "true"));
            waterReflections = Boolean.parseBoolean(p.getProperty("waterReflections", "true"));
            fakeGlobalIllumination = Boolean.parseBoolean(p.getProperty("fakeGlobalIllumination", "true"));
            sunBloom = Boolean.parseBoolean(p.getProperty("sunBloom", "true"));
            waterSplashEffects = Boolean.parseBoolean(p.getProperty("waterSplashEffects", "true"));
            fastMath = Boolean.parseBoolean(p.getProperty("fastMath", "true"));
            occlusionCulling = Boolean.parseBoolean(p.getProperty("occlusionCulling", "true"));
            particleCulling = Boolean.parseBoolean(p.getProperty("particleCulling", "true"));
            dynamicFps = Boolean.parseBoolean(p.getProperty("dynamicFps", "true"));
            zoomEnabled = Boolean.parseBoolean(p.getProperty("zoomEnabled", "true"));
            quickInfoEnabled = Boolean.parseBoolean(p.getProperty("quickInfoEnabled", "false"));
        } catch (Exception ignored) {}
    }

    public void save() {
        Properties p = new Properties();
        p.setProperty("preset", preset.name());
        p.setProperty("dynamicLights", dynamicLights.name());
        p.setProperty("treesQuality", treesQuality.name());
        p.setProperty("fogQuality", fogQuality.name());
        p.setProperty("smoothLightingLevel", Integer.toString(smoothLightingLevel));
        p.setProperty("lodChunkDistance", Integer.toString(lodChunkDistance));
        p.setProperty("shadersEnabled", Boolean.toString(shadersEnabled));
        p.setProperty("activeShaderPack", activeShaderPack);
        p.setProperty("shorelineFoam", Boolean.toString(shorelineFoam));
        p.setProperty("waterWaves", Boolean.toString(waterWaves));
        p.setProperty("waterReflections", Boolean.toString(waterReflections));
        p.setProperty("fakeGlobalIllumination", Boolean.toString(fakeGlobalIllumination));
        p.setProperty("sunBloom", Boolean.toString(sunBloom));
        p.setProperty("waterSplashEffects", Boolean.toString(waterSplashEffects));
        p.setProperty("fastMath", Boolean.toString(fastMath));
        p.setProperty("occlusionCulling", Boolean.toString(occlusionCulling));
        p.setProperty("particleCulling", Boolean.toString(particleCulling));
        p.setProperty("dynamicFps", Boolean.toString(dynamicFps));
        p.setProperty("zoomEnabled", Boolean.toString(zoomEnabled));
        p.setProperty("quickInfoEnabled", Boolean.toString(quickInfoEnabled));
        try {
            Files.createDirectories(configFile.getParent());
            try (OutputStream out = Files.newOutputStream(configFile)) {
                p.store(out, "LuminaOpt 3.0 Configuration");
            }
        } catch (IOException ignored) {}
    }
}
