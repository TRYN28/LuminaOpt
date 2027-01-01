package com.luminaopt.shader;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * External ShaderPack Loader supporting BOTH .zip archives AND unzipped folders
 * from both <gameDir>/shaderpacks AND standard <.minecraft>/shaderpacks!
 * Features:
 * - Recursive #include preprocessor for OptiFine/Iris GLSL shaderpacks
 * - GLSL 120/150 compatibility -> GLSL 330 Core adapter for final.fsh / composite.fsh
 * - Parameter & profile parser (shaders.properties, settings.glsl)
 */
public final class LuminaShaderPackLoader {
    private static final Pattern INCLUDE_PATTERN = Pattern.compile("^\\s*#include\\s+\"([^\"]+)\"\\s*$");

    public record LoadedPack(
            String name,
            Path sourcePath,
            int glslProgramCount,
            float exposure,
            float saturation,
            float bloomStrength,
            float fogStrength,
            float ssaoStrength,
            boolean hasShadowPass,
            boolean hasWaterPass,
            boolean hasUnderwaterFilter,
            String customFinalFragGlsl // Adapted GLSL 330 Core source if external pack has a compatible final.fsh
    ) {
        public static LoadedPack defaults(String name) {
            return new LoadedPack(name, null, 14, 1.02f, 1.04f, 0.36f, 0.28f, 0.42f, true, true, true, null);
        }
    }

    private LuminaShaderPackLoader() {}

    /**
     * Resolves standard global .minecraft/shaderpacks directory across Windows/macOS/Linux.
     */
    public static Path getGlobalMinecraftShaderPacksDir() {
        String os = System.getProperty("os.name", "").toLowerCase();
        String home = System.getProperty("user.home", ".");
        Path mcDir;
        if (os.contains("win")) {
            String appData = System.getenv("APPDATA");
            mcDir = (appData != null && !appData.isBlank())
                    ? Path.of(appData, ".minecraft")
                    : Path.of(home, "AppData", "Roaming", ".minecraft");
        } else if (os.contains("mac")) {
            mcDir = Path.of(home, "Library", "Application Support", "minecraft");
        } else {
            mcDir = Path.of(home, ".minecraft");
        }
        return mcDir.resolve("shaderpacks");
    }

    /**
     * Lists all available shaderpacks (.zip files AND unzipped shader folders)
     * from BOTH <gameDir>/shaderpacks and global <.minecraft>/shaderpacks!
     */
    public static Map<String, Path> discoverAllPacks(Path profileShaderDir) {
        Map<String, Path> result = new LinkedHashMap<>();
        Path globalDir = getGlobalMinecraftShaderPacksDir();
        scanDir(globalDir, result);
        if (profileShaderDir != null && !profileShaderDir.toAbsolutePath().equals(globalDir.toAbsolutePath())) {
            scanDir(profileShaderDir, result);
        }
        return result;
    }

    private static void scanDir(Path dir, Map<String, Path> out) {
        if (dir == null || !Files.isDirectory(dir)) return;
        try (var stream = Files.list(dir)) {
            stream.forEach(p -> {
                String name = p.getFileName().toString();
                if (name.endsWith(".txt")) return;
                if (Files.isRegularFile(p) && name.toLowerCase().endsWith(".zip")) {
                    out.putIfAbsent(name, p);
                } else if (Files.isDirectory(p)) {
                    // Valid unzipped shader folder if it contains shaders/ or any .fsh/.vsh
                    if (Files.isDirectory(p.resolve("shaders")) || hasGlslFiles(p)) {
                        out.putIfAbsent(name + "/", p);
                    }
                }
            });
        } catch (IOException ignored) {}
    }

    private static boolean hasGlslFiles(Path dir) {
        try (var s = Files.list(dir)) {
            return s.anyMatch(p -> {
                String n = p.getFileName().toString().toLowerCase();
                return n.endsWith(".fsh") || n.endsWith(".vsh");
            });
        } catch (IOException e) {
            return false;
        }
    }

    public static LoadedPack load(String packName, Path profileShaderDir) {
        if (packName == null || packName.equals(LuminaShaderEngine.BUILTIN_PACK)) {
            return LoadedPack.defaults(LuminaShaderEngine.BUILTIN_PACK);
        }

        Map<String, Path> all = discoverAllPacks(profileShaderDir);
        Path target = all.get(packName);
        if (target == null) {
            // Try matching without trailing slash
            target = all.get(packName.endsWith("/") ? packName.substring(0, packName.length() - 1) : packName + "/");
        }
        if (target == null || !Files.exists(target)) {
            return LoadedPack.defaults(packName);
        }

        if (Files.isDirectory(target)) {
            return loadFromDirectory(packName, target);
        } else {
            return loadFromZip(packName, target);
        }
    }

    private static LoadedPack loadFromDirectory(String packName, Path dir) {
        Map<String, String> virtualFiles = new HashMap<>();
        int programs = 0;
        boolean hasShadow = false;
        boolean hasWater = false;
        Map<String, String> defines = new HashMap<>();

        Path shaderRoot = Files.isDirectory(dir.resolve("shaders")) ? dir.resolve("shaders") : dir;
        try (var walk = Files.walk(shaderRoot, 6)) {
            List<Path> files = walk.filter(Files::isRegularFile).toList();
            for (Path f : files) {
                String rel = shaderRoot.relativize(f).toString().replace('\\', '/');
                String lower = rel.toLowerCase();
                if (lower.endsWith(".fsh") || lower.endsWith(".vsh") || lower.endsWith(".glsl") || lower.endsWith(".properties")) {
                    if (lower.endsWith(".fsh") || lower.endsWith(".vsh")) {
                        programs++;
                        if (lower.contains("shadow")) hasShadow = true;
                        if (lower.contains("water")) hasWater = true;
                    }
                    try {
                        String content = Files.readString(f, StandardCharsets.UTF_8);
                        virtualFiles.put(rel, content);
                        virtualFiles.put("/" + rel, content);
                        if (lower.endsWith("settings.glsl") || lower.endsWith("shaders.properties") || lower.endsWith("final.fsh")) {
                            parseDefines(content, defines);
                        }
                    } catch (IOException ignored) {}
                }
            }
        } catch (IOException ignored) {
            return LoadedPack.defaults(packName);
        }

        return buildPack(packName, dir, programs, hasShadow, hasWater, defines, virtualFiles);
    }

    private static LoadedPack loadFromZip(String packName, Path zipPath) {
        Map<String, String> virtualFiles = new HashMap<>();
        int programs = 0;
        boolean hasShadow = false;
        boolean hasWater = false;
        Map<String, String> defines = new HashMap<>();

        try (ZipFile zip = new ZipFile(zipPath.toFile())) {
            var entries = zip.entries();
            while (entries.hasMoreElements()) {
                ZipEntry e = entries.nextElement();
                if (e.isDirectory()) continue;
                String rawName = e.getName().replace('\\', '/');
                String lower = rawName.toLowerCase();
                if (lower.endsWith(".fsh") || lower.endsWith(".vsh") || lower.endsWith(".glsl") || lower.endsWith(".properties")) {
                    if (lower.endsWith(".fsh") || lower.endsWith(".vsh")) {
                        programs++;
                        if (lower.contains("shadow")) hasShadow = true;
                        if (lower.contains("water")) hasWater = true;
                    }
                    String rel = stripShadersPrefix(rawName);
                    try (InputStream in = zip.getInputStream(e)) {
                        String content = new String(in.readAllBytes(), StandardCharsets.UTF_8);
                        virtualFiles.put(rel, content);
                        virtualFiles.put("/" + rel, content);
                        if (lower.endsWith("settings.glsl") || lower.endsWith("shaders.properties") || lower.endsWith("final.fsh")) {
                            parseDefines(content, defines);
                        }
                    } catch (IOException ignored) {}
                }
            }
        } catch (IOException ignored) {
            return LoadedPack.defaults(packName);
        }

        return buildPack(packName, zipPath, programs, hasShadow, hasWater, defines, virtualFiles);
    }

    private static String stripShadersPrefix(String entryName) {
        int idx = entryName.toLowerCase().indexOf("shaders/");
        if (idx >= 0) {
            return entryName.substring(idx + 8);
        }
        return entryName;
    }

    private static LoadedPack buildPack(String packName, Path sourcePath, int programs,
                                        boolean hasShadow, boolean hasWater,
                                        Map<String, String> defines, Map<String, String> virtualFiles) {
        float exposure = parseFloat(defines.get("EXPOSURE"), 1.04f);
        float saturation = parseFloat(defines.get("SATURATION"), 1.06f);
        float bloom = defines.containsKey("SUN_BLOOM") || defines.containsKey("BLOOM") ? 0.38f : 0.28f;
        float fog = defines.containsKey("VOLUMETRIC_FOG") || defines.containsKey("FOG") ? 0.35f : 0.24f;
        float ssao = hasShadow ? 0.45f : 0.32f;

        // Try to preprocess & adapt external final.fsh to GLSL 330 Core for direct execution!
        String adaptedFinal = null;
        String rawFinal = virtualFiles.get("final.fsh");
        if (rawFinal != null && !rawFinal.isBlank()) {
            String expanded = preprocessIncludes(rawFinal, virtualFiles, new HashSet<>(), 0);
            adaptedFinal = adaptOptiFineFragToCore330(expanded);
        }

        return new LoadedPack(
                packName, sourcePath, Math.max(programs, 1),
                exposure, saturation, bloom, fog, ssao,
                hasShadow, hasWater, true, adaptedFinal
        );
    }

    private static String preprocessIncludes(String src, Map<String, String> files, Set<String> visited, int depth) {
        if (depth > 8) return src;
        StringBuilder sb = new StringBuilder(src.length());
        for (String line : src.split("\\r?\\n")) {
            Matcher m = INCLUDE_PATTERN.matcher(line);
            if (m.matches()) {
                String incPath = m.group(1).trim();
                String key = incPath.startsWith("/") ? incPath.substring(1) : incPath;
                if (!visited.contains(key) && files.containsKey(key)) {
                    visited.add(key);
                    sb.append(preprocessIncludes(files.get(key), files, visited, depth + 1)).append('\n');
                }
            } else {
                sb.append(line).append('\n');
            }
        }
        return sb.toString();
    }

    /**
     * Adapts standard OptiFine/Iris final.fsh (GLSL 120/150 compatibility) into a clean
     * GLSL 330 Core fragment shader that binds directly to LuminaOpt's FBO color & depth buffers.
     */
    private static String adaptOptiFineFragToCore330(String src) {
        // Strip existing #version directive
        String body = src.replaceAll("(?m)^\\s*#version\\s+.*$", "");
        // Convert legacy GLSL 120 syntax to 330 Core
        body = body.replace("varying ", "in ");
        body = body.replace("texture2D(", "texture(");
        body = body.replace("gl_FragData[0]", "luminaOutColor");
        body = body.replace("gl_FragColor", "luminaOutColor");

        boolean hasLayoutOut = body.contains("layout(location = 0) out");
        StringBuilder header = new StringBuilder();
        header.append("#version 330 core\n");
        if (!hasLayoutOut) {
            header.append("layout(location = 0) out vec4 luminaOutColor;\n");
        }
        if (!body.contains("in vec2 texcoord")) {
            header.append("in vec2 texcoord;\n");
        }
        header.append(body);
        return header.toString();
    }

    private static void parseDefines(String content, Map<String, String> out) {
        try (BufferedReader br = new BufferedReader(new InputStreamReader(
                new java.io.ByteArrayInputStream(content.getBytes(StandardCharsets.UTF_8)), StandardCharsets.UTF_8))) {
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
