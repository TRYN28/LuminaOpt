package com.luminaopt.shader;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Real ShaderPack (.zip) Loader & Parser for LuminaOpt.
 * Reads shaders/shaders.properties and shaders/lib/settings.glsl from either the built-in
 * LuminaShader or any user-selected .zip in .minecraft/shaderpacks/.
 */
public final class LuminaShaderPackLoader {
    public record LoadedPack(
            String name,
            int glslProgramCount,
            float exposure,
            float saturation,
            float bloomStrength,
            float fogStrength,
            float ssaoStrength,
            boolean hasShadowPass,
            boolean hasWaterPass,
            boolean hasUnderwaterFilter
    ) {
        public static LoadedPack defaults(String name) {
            return new LoadedPack(name, 12, 1.10f, 1.14f, 0.32f, 0.42f, 0.35f, true, true, true);
        }
    }

    private LuminaShaderPackLoader() {}

    public static LoadedPack load(String packName, Path shaderPacksDir) {
        if (packName == null || packName.equals(LuminaShaderEngine.BUILTIN_PACK)) {
            return LoadedPack.defaults(LuminaShaderEngine.BUILTIN_PACK);
        }

        Path zipPath = (shaderPacksDir != null) ? shaderPacksDir.resolve(packName) : null;
        if (zipPath == null || !Files.isRegularFile(zipPath)) {
            return LoadedPack.defaults(packName);
        }

        int programs = 0;
        boolean hasShadow = false;
        boolean hasWater = false;
        boolean hasUnderwater = true;
        Map<String, String> defines = new HashMap<>();

        try (ZipFile zip = new ZipFile(zipPath.toFile())) {
            var entries = zip.entries();
            while (entries.hasMoreElements()) {
                ZipEntry e = entries.nextElement();
                String n = e.getName().toLowerCase();
                if (n.endsWith(".fsh") || n.endsWith(".vsh")) {
                    programs++;
                    if (n.contains("shadow")) hasShadow = true;
                    if (n.contains("water")) hasWater = true;
                }
                if (n.endsWith("settings.glsl") || n.endsWith("shaders.properties")) {
                    parseDefines(zip.getInputStream(e), defines);
                }
            }
        } catch (IOException ignored) {
            return LoadedPack.defaults(packName);
        }

        float exposure = parseFloat(defines.get("EXPOSURE"), 1.10f);
        float saturation = parseFloat(defines.get("SATURATION"), 1.14f);
        float bloom = defines.containsKey("SUN_BLOOM") ? 0.35f : 0.25f;
        float fog = defines.containsKey("VOLUMETRIC_FOG") ? 0.44f : 0.30f;
        float ssao = hasShadow ? 0.38f : 0.28f;

        return new LoadedPack(packName, Math.max(programs, 1), exposure, saturation, bloom, fog, ssao, hasShadow, hasWater, hasUnderwater);
    }

    private static void parseDefines(InputStream in, Map<String, String> out) {
        try (BufferedReader br = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) {
                line = line.trim();
                if (line.startsWith("#define ")) {
                    String rest = line.substring(8).trim();
                    int comment = rest.indexOf("//");
                    if (comment >= 0) rest = rest.substring(0, comment).trim();
                    String[] parts = rest.split("\\s+", 2);
                    if (parts.length == 2) out.put(parts[0], parts[1].trim());
                    else if (parts.length == 1 && !parts[0].isEmpty()) out.put(parts[0], "1");
                }
            }
        } catch (IOException ignored) {}
    }

    private static float parseFloat(String s, float fallback) {
        if (s == null) return fallback;
        try {
            return Float.parseFloat(s.replace("f", "").trim());
        } catch (Exception e) {
            return fallback;
        }
    }
}
