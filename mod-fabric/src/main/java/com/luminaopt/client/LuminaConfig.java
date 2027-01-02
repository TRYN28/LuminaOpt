package com.luminaopt.client;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Complete OptiFine-style configuration for LuminaOpt 3.9 (100% Standalone).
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
        FAST("Rápidos"),
        FANCY("Detallados"),
        DEFAULT("Por defecto");
        public final String label;
        QualityLevel(String label) { this.label = label; }
        public QualityLevel next() { return values()[(ordinal() + 1) % values().length]; }
    }

    // Main Video Settings
    public Preset preset = Preset.CUSTOM;
    public int smoothLightingLevel = 100; // 0..100%
    public int brightnessPct = 100;       // 0..150% (extra bright support!)
    public int saturationPct = 0;         // -100%..+200% (0% = Default!)
    public int lodChunkDistance = 200;    // 2..200 chunks
    public DynamicLightsMode dynamicLights = DynamicLightsMode.FANCY;

    // Shaders
    public boolean shadersEnabled = true;
    public String activeShaderPack = "LuminaShader (Integrado)";
    public boolean shorelineFoam = true;
    public boolean waterWaves = true;
    public boolean waterReflections = true;
    public boolean fakeGlobalIllumination = true;
    public boolean sunBloom = true;

    // Details (all 18 OptiFine options)
    public QualityLevel treesQuality = QualityLevel.FANCY;
    public int cloudHeightPct = 0;        // 0 = NO, 1..100%
    public int cloudDistance = 64;        // 2..128 chunks
    public int weatherRadius = 10;        // 3..10
    public int fogStartTenths = 8;        // 2..8 (0.2..0.8)
    public int chunkFadeMs = 750;         // 0..2000 ms
    public int entityDistancePct = 100;   // 50..500%
    public int biomeBlend = 0;            // 0 = NO, 1..7 (3x3..15x15)
    public boolean skyEnabled = true;
    public boolean sunMoonEnabled = true;
    public boolean starsEnabled = true;
    public QualityLevel fogQuality = QualityLevel.FANCY;
    public boolean showCapes = true;
    public boolean heldItemTooltips = true;
    public boolean swampColors = true;
    public boolean vignetteEnabled = true;
    public boolean alternateBlocks = true;
    public boolean waterSplashEffects = true;

    // Quality (all 18 OptiFine options)
    public int mipmapLevel = 4;           // 0..4
    public int mipmapType = 0;            // 0=Más cercano, 1=Lineal, 2=Bilineal, 3=Trilineal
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
    public boolean naturalTextures = false;
    public boolean customSky = true;
    public boolean customItems = true;
    public boolean customEntityModels = true;
    public boolean customGuis = true;
    public boolean coloredLights = true;

    // Animations (all 18 OptiFine options)
    public boolean animWater = true;
    public boolean animLava = true;
    public boolean animFire = true;
    public boolean animPortal = true;
    public boolean animRedstone = true;
    public boolean animExplosion = true;
    public boolean animFlame = true;
    public boolean animSmoke = true;
    public boolean animVoidParticles = true;
    public boolean animWaterParticles = true;
    public boolean animRainSplash = true;
    public boolean animPortalParticles = true;
    public boolean animPotionParticles = true;
    public boolean animDripping = true;
    public boolean animTerrain = true;
    public boolean animTextures = true;
    public boolean animFirework = true;
    public int particlesMode = 0; // 0=Todas, 1=Reducidas, 2=Mínimas

    // Performance (all 12 OptiFine + LuminaOpt options)
    public boolean renderRegions = false;
    public boolean fastRender = false;
    public boolean smartAnimations = false;
    public boolean fastMath = true;
    public boolean smoothFps = false;
    public boolean smoothWorld = true;
    public int chunkUpdates = 1; // 1..5
    public boolean dynamicUpdates = false;
    public boolean lazyChunkLoading = true;
    public boolean chunkBuilderAlways = true;
    public boolean occlusionCulling = true;
    public boolean particleCulling = true;

    // Quick Info HUD (all 18 OptiFine options)
    public boolean quickInfoEnabled = false;
    public boolean qiFramerate = true;
    public boolean qiChunks = true;
    public boolean qiEntities = true;
    public boolean qiParticles = false;
    public boolean qiChunkUpdates = true;
    public boolean qiGpuLoad = false;
    public boolean qiPosition = true;
    public boolean qiBiome = false;
    public boolean qiFacing = false;
    public boolean qiLight = false;
    public boolean qiMemory = false;
    public boolean qiNativeMemory = false;
    public boolean qiTargetBlock = false;
    public boolean qiTargetFluid = false;
    public boolean qiTargetEntity = false;
    public boolean qiBackground = false;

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
        animWater = animLava = animFire = animPortal = animRedstone = animExplosion = animFlame = animSmoke =
        animVoidParticles = animWaterParticles = animRainSplash = animPortalParticles = animPotionParticles =
        animDripping = animTerrain = animTextures = animFirework = enabled;
        particlesMode = enabled ? 0 : 2;
    }

    public void setAllQuickInfo(boolean enabled) {
        qiFramerate = qiChunks = qiEntities = qiParticles = qiChunkUpdates = qiGpuLoad = qiPosition =
        qiBiome = qiFacing = qiLight = qiMemory = qiNativeMemory = qiTargetBlock = qiTargetFluid =
        qiTargetEntity = qiBackground = enabled;
    }

    public void resetDefaults() {
        preset = Preset.CUSTOM;
        smoothLightingLevel = 100;
        brightnessPct = 100;
        saturationPct = 0;
        lodChunkDistance = 200;
        dynamicLights = DynamicLightsMode.FANCY;
        shadersEnabled = true;
        activeShaderPack = "LuminaShader (Integrado)";
        shorelineFoam = waterWaves = waterReflections = fakeGlobalIllumination = sunBloom = true;
        treesQuality = fogQuality = QualityLevel.FANCY;
        skyEnabled = sunMoonEnabled = starsEnabled = showCapes = heldItemTooltips = swampColors = vignetteEnabled = alternateBlocks = waterSplashEffects = true;
        emissiveTextures = randomMobs = customFonts = customColors = connectedTextures = customSky = customItems = customEntityModels = customGuis = coloredLights = true;
        betterGrass = betterSnow = naturalTextures = false;
        setAllAnimations(true);
        fastMath = smoothWorld = lazyChunkLoading = chunkBuilderAlways = occlusionCulling = particleCulling = true;
        renderRegions = fastRender = smartAnimations = smoothFps = dynamicUpdates = false;
        chunkUpdates = 1;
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
            brightnessPct = Math.max(0, Math.min(150, Integer.parseInt(p.getProperty("brightnessPct", "100"))));
            saturationPct = Math.max(-100, Math.min(200, Integer.parseInt(p.getProperty("saturationPct", "0"))));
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
            coloredLights = Boolean.parseBoolean(p.getProperty("coloredLights", "true"));
            skyEnabled = Boolean.parseBoolean(p.getProperty("skyEnabled", "true"));
            sunMoonEnabled = Boolean.parseBoolean(p.getProperty("sunMoonEnabled", "true"));
            starsEnabled = Boolean.parseBoolean(p.getProperty("starsEnabled", "true"));
            weatherEnabled = Boolean.parseBoolean(p.getProperty("weatherEnabled", "true"));
            lagometer = Boolean.parseBoolean(p.getProperty("lagometer", "false"));
            animWater = Boolean.parseBoolean(p.getProperty("animWater", "true"));
            animLava = Boolean.parseBoolean(p.getProperty("animLava", "true"));
            animFire = Boolean.parseBoolean(p.getProperty("animFire", "true"));
            animPortal = Boolean.parseBoolean(p.getProperty("animPortal", "true"));
            animRedstone = Boolean.parseBoolean(p.getProperty("animRedstone", "true"));
            animExplosion = Boolean.parseBoolean(p.getProperty("animExplosion", "true"));
            animFlame = Boolean.parseBoolean(p.getProperty("animFlame", "true"));
            animSmoke = Boolean.parseBoolean(p.getProperty("animSmoke", "true"));
            animVoidParticles = Boolean.parseBoolean(p.getProperty("animVoidParticles", "true"));
            animWaterParticles = Boolean.parseBoolean(p.getProperty("animWaterParticles", "true"));
            animRainSplash = Boolean.parseBoolean(p.getProperty("animRainSplash", "true"));
            animPortalParticles = Boolean.parseBoolean(p.getProperty("animPortalParticles", "true"));
            animPotionParticles = Boolean.parseBoolean(p.getProperty("animPotionParticles", "true"));
            animDripping = Boolean.parseBoolean(p.getProperty("animDripping", "true"));
            animTerrain = Boolean.parseBoolean(p.getProperty("animTerrain", "true"));
            animTextures = Boolean.parseBoolean(p.getProperty("animTextures", "true"));
            animFirework = Boolean.parseBoolean(p.getProperty("animFirework", "true"));
            qiFramerate = Boolean.parseBoolean(p.getProperty("qiFramerate", "true"));
            qiChunks = Boolean.parseBoolean(p.getProperty("qiChunks", "true"));
            qiEntities = Boolean.parseBoolean(p.getProperty("qiEntities", "true"));
            qiPosition = Boolean.parseBoolean(p.getProperty("qiPosition", "true"));
            qiBiome = Boolean.parseBoolean(p.getProperty("qiBiome", "false"));
            qiFacing = Boolean.parseBoolean(p.getProperty("qiFacing", "false"));
            qiLight = Boolean.parseBoolean(p.getProperty("qiLight", "false"));
            qiMemory = Boolean.parseBoolean(p.getProperty("qiMemory", "false"));
            qiTargetBlock = Boolean.parseBoolean(p.getProperty("qiTargetBlock", "false"));
            qiTargetEntity = Boolean.parseBoolean(p.getProperty("qiTargetEntity", "false"));
            qiBackground = Boolean.parseBoolean(p.getProperty("qiBackground", "false"));
        } catch (Exception ignored) {}
    }

    public void save() {
        Properties p = new Properties();
        p.setProperty("preset", preset.name());
        p.setProperty("dynamicLights", dynamicLights.name());
        p.setProperty("treesQuality", treesQuality.name());
        p.setProperty("fogQuality", fogQuality.name());
        p.setProperty("smoothLightingLevel", Integer.toString(smoothLightingLevel));
        p.setProperty("brightnessPct", Integer.toString(brightnessPct));
        p.setProperty("saturationPct", Integer.toString(saturationPct));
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
        p.setProperty("coloredLights", Boolean.toString(coloredLights));
        p.setProperty("skyEnabled", Boolean.toString(skyEnabled));
        p.setProperty("sunMoonEnabled", Boolean.toString(sunMoonEnabled));
        p.setProperty("starsEnabled", Boolean.toString(starsEnabled));
        p.setProperty("weatherEnabled", Boolean.toString(weatherEnabled));
        p.setProperty("lagometer", Boolean.toString(lagometer));
        p.setProperty("animWater", Boolean.toString(animWater));
        p.setProperty("animLava", Boolean.toString(animLava));
        p.setProperty("animFire", Boolean.toString(animFire));
        p.setProperty("animPortal", Boolean.toString(animPortal));
        p.setProperty("animRedstone", Boolean.toString(animRedstone));
        p.setProperty("animExplosion", Boolean.toString(animExplosion));
        p.setProperty("animFlame", Boolean.toString(animFlame));
        p.setProperty("animSmoke", Boolean.toString(animSmoke));
        p.setProperty("animVoidParticles", Boolean.toString(animVoidParticles));
        p.setProperty("animWaterParticles", Boolean.toString(animWaterParticles));
        p.setProperty("animRainSplash", Boolean.toString(animRainSplash));
        p.setProperty("animPortalParticles", Boolean.toString(animPortalParticles));
        p.setProperty("animPotionParticles", Boolean.toString(animPotionParticles));
        p.setProperty("animDripping", Boolean.toString(animDripping));
        p.setProperty("animTerrain", Boolean.toString(animTerrain));
        p.setProperty("animTextures", Boolean.toString(animTextures));
        p.setProperty("animFirework", Boolean.toString(animFirework));
        p.setProperty("qiFramerate", Boolean.toString(qiFramerate));
        p.setProperty("qiChunks", Boolean.toString(qiChunks));
        p.setProperty("qiEntities", Boolean.toString(qiEntities));
        p.setProperty("qiPosition", Boolean.toString(qiPosition));
        p.setProperty("qiBiome", Boolean.toString(qiBiome));
        p.setProperty("qiFacing", Boolean.toString(qiFacing));
        p.setProperty("qiLight", Boolean.toString(qiLight));
        p.setProperty("qiMemory", Boolean.toString(qiMemory));
        p.setProperty("qiTargetBlock", Boolean.toString(qiTargetBlock));
        p.setProperty("qiTargetEntity", Boolean.toString(qiTargetEntity));
        p.setProperty("qiBackground", Boolean.toString(qiBackground));
        try {
            Files.createDirectories(configFile.getParent());
            try (OutputStream out = Files.newOutputStream(configFile)) {
                p.store(out, "LuminaOpt 3.9 Configuration");
            }
        } catch (IOException ignored) {}
    }
}
