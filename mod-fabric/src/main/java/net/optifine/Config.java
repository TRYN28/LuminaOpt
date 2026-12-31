package net.optifine;

import com.luminaopt.client.LuminaConfig;
import com.luminaopt.client.LuminaOptClient;

/**
 * OptiFine Compatibility Bridge for resource packs, CIT/CEM packs, and client mods
 * that probe net.optifine.Config to verify OptiFine-compatible features.
 */
public final class Config {
    public static final String VERSION = "LuminaOpt_3.0.0_OF_Compat";

    private Config() {}

    public static String getVersion() { return VERSION; }
    public static boolean isShaders() { return LuminaOptClient.getConfig().shadersEnabled; }
    public static boolean isDynamicLights() { return LuminaOptClient.getConfig().dynamicLights != LuminaConfig.DynamicLightsMode.OFF; }
    public static boolean isDynamicLightsFast() { return LuminaOptClient.getConfig().dynamicLights == LuminaConfig.DynamicLightsMode.FAST; }
    public static boolean isFastMath() { return LuminaOptClient.getConfig().fastMath; }
    public static boolean isFastRender() { return LuminaOptClient.getConfig().fastRender; }
    public static boolean isTreesFancy() { return LuminaOptClient.getConfig().treesQuality == LuminaConfig.QualityLevel.FANCY; }
    public static boolean isCustomSky() { return LuminaOptClient.getConfig().customSky; }
    public static boolean isCustomItems() { return LuminaOptClient.getConfig().customItems; }
    public static boolean isEmissiveTextures() { return LuminaOptClient.getConfig().emissiveTextures; }
    public static boolean isConnectedTextures() { return LuminaOptClient.getConfig().connectedTextures; }
}
