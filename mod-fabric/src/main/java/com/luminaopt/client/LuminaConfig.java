package com.luminaopt.client;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Stores LuminaOpt settings and syncs directly with LuminaShader.zip.txt
 * so in-game native Minecraft buttons control shader optimization options.
 */
public final class LuminaConfig {
    public enum HardwareProfile {
        IGPU_TURBO("iGPU Turbo (144 FPS)"),
        BALANCED("Equilibrado"),
        ULTRA_RT("Ultra Pseudo-RT");

        private final String label;
        HardwareProfile(String label) { this.label = label; }
        public String getLabel() { return label; }
        public HardwareProfile next() {
            HardwareProfile[] vals = values();
            return vals[(ordinal() + 1) % vals.length];
        }
    }

    public HardwareProfile profile = HardwareProfile.IGPU_TURBO;
    public boolean waterSplashEffects = true;
    public boolean shorelineFoam = true;
    public boolean waterWaves = true;
    public boolean fakeGlobalIllumination = false;
    public boolean dynamicFps = true;

    private final Path configFile;
    private final Path shaderConfigFile;

    public LuminaConfig(Path gameDir) {
        this.configFile = gameDir.resolve("config").resolve("luminaopt.properties");
        this.shaderConfigFile = gameDir.resolve("shaderpacks").resolve("LuminaShader.zip.txt");
    }

    public void load() {
        if (!Files.exists(configFile)) {
            save();
            return;
        }
        Properties props = new Properties();
        try (InputStream in = Files.newInputStream(configFile)) {
            props.load(in);
            try {
                profile = HardwareProfile.valueOf(props.getProperty("profile", "IGPU_TURBO"));
            } catch (IllegalArgumentException ignored) {
                profile = HardwareProfile.IGPU_TURBO;
            }
            waterSplashEffects = Boolean.parseBoolean(props.getProperty("waterSplashEffects", "true"));
            shorelineFoam = Boolean.parseBoolean(props.getProperty("shorelineFoam", "true"));
            waterWaves = Boolean.parseBoolean(props.getProperty("waterWaves", "true"));
            fakeGlobalIllumination = Boolean.parseBoolean(props.getProperty("fakeGlobalIllumination", "false"));
            dynamicFps = Boolean.parseBoolean(props.getProperty("dynamicFps", "true"));
        } catch (IOException ignored) {
        }
    }

    public void applyProfileDefaults() {
        switch (profile) {
            case IGPU_TURBO -> {
                shorelineFoam = true;
                waterWaves = true;
                fakeGlobalIllumination = false;
            }
            case BALANCED -> {
                shorelineFoam = true;
                waterWaves = true;
                fakeGlobalIllumination = true;
            }
            case ULTRA_RT -> {
                shorelineFoam = true;
                waterWaves = true;
                fakeGlobalIllumination = true;
            }
        }
    }

    public void save() {
        Properties props = new Properties();
        props.setProperty("profile", profile.name());
        props.setProperty("waterSplashEffects", Boolean.toString(waterSplashEffects));
        props.setProperty("shorelineFoam", Boolean.toString(shorelineFoam));
        props.setProperty("waterWaves", Boolean.toString(waterWaves));
        props.setProperty("fakeGlobalIllumination", Boolean.toString(fakeGlobalIllumination));
        props.setProperty("dynamicFps", Boolean.toString(dynamicFps));

        try {
            Files.createDirectories(configFile.getParent());
            try (OutputStream out = Files.newOutputStream(configFile)) {
                props.store(out, "LuminaOpt Client Configuration");
            }
        } catch (IOException ignored) {
        }

        // Sync directly to LuminaShader.zip.txt (Iris / OptiFine shader options format)
        Properties shaderProps = new Properties();
        shaderProps.setProperty("WATER_FOAM", Boolean.toString(shorelineFoam));
        shaderProps.setProperty("WATER_WAVES", Boolean.toString(waterWaves));
        shaderProps.setProperty("FAKE_GI", Boolean.toString(fakeGlobalIllumination));
        shaderProps.setProperty("WATER_REFLECTIONS", Boolean.toString(profile != HardwareProfile.IGPU_TURBO));
        shaderProps.setProperty("VOLUMETRIC_FOG", Boolean.toString(profile != HardwareProfile.IGPU_TURBO));
        shaderProps.setProperty("WAVING_FOLIAGE", Boolean.toString(profile != HardwareProfile.IGPU_TURBO));
        shaderProps.setProperty("GI_STRENGTH", profile == HardwareProfile.ULTRA_RT ? "1.35" : "1.0");
        shaderProps.setProperty("FOAM_INTENSITY", profile == HardwareProfile.ULTRA_RT ? "1.25" : "1.0");

        try {
            Files.createDirectories(shaderConfigFile.getParent());
            try (OutputStream out = Files.newOutputStream(shaderConfigFile)) {
                shaderProps.store(out, "LuminaShader Auto-Synced Options");
            }
        } catch (IOException ignored) {
        }
    }
}
