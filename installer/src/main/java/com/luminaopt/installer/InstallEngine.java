package com.luminaopt.installer;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;

/**
 * LuminaOpt 2.1 Standalone Installation Engine (ZERO third-party optimization
 * mods!):
 * - Auto-detects .minecraft across Windows/macOS/Linux
 * - Detects if Official Minecraft Launcher is currently running (prevents
 * launcher_profiles.json overwrite!)
 * - Validates vanilla version installation (OptiFine-style requirement)
 * - Installs the chosen Mod Loader automatically:
 * * Fabric -> Official Fabric Meta profile JSON (LuminaOpt-<mc>-fabric)
 * * NeoForge -> Downloads & runs official NeoForge installer silently,
 * registers LuminaOpt profile
 * * Forge -> Downloads & runs official Forge installer silently, registers
 * LuminaOpt profile
 * - Preserves Minecraft Realms & official launcher profile format (version 6)
 * - Installs ONLY LuminaOpt's 100% custom standalone engine (.jar) & built-in
 * LuminaShader.zip!
 */
public final class InstallEngine {
    public static final String APP_VERSION = "4.4.1";
    public static final String[] SUPPORTED_VERSIONS = {
            "26.4.1", "26.4", "26.3", "26.2", "26.1.2", "26.1.1", "26.1"
    };
    public static final String USER_AGENT = "LuminaOpt-Installer/" + APP_VERSION
            + " (https://github.com/TRYN28/LuminaOpt)";
    public static final String FABRIC_LOADER_VERSION = "0.20.1";

    public record InstallOptions(
            Path minecraftDir,
            String mcVersion,
            String loader, // "fabric", "neoforge", "forge"
            String backend, // "OPENGL" or "VULKAN"
            String hardwarePreset, // "IGPU_TURBO", "BALANCED", "ULTRA_RT"
            int lodChunkDistance, // up to 200 chunks
            boolean requireVanillaInstalled) {
    }

    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(20))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    public static Path detectMinecraftDir() {
        String os = System.getProperty("os.name", "").toLowerCase();
        String home = System.getProperty("user.home", ".");
        if (os.contains("win")) {
            String appData = System.getenv("APPDATA");
            if (appData != null && !appData.isBlank()) {
                return Path.of(appData, ".minecraft");
            }
            return Path.of(home, "AppData", "Roaming", ".minecraft");
        } else if (os.contains("mac")) {
            return Path.of(home, "Library", "Application Support", "minecraft");
        } else {
            return Path.of(home, ".minecraft");
        }
    }

    public static boolean isOfficialLauncherRunning() {
        try {
            return ProcessHandle.allProcesses().anyMatch(ph -> {
                String cmd = ph.info().command().orElse("").toLowerCase();
                return cmd.endsWith("minecraft.exe") || cmd.endsWith("minecraftlauncher.exe");
            });
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static boolean isVanillaInstalled(Path mcDir, String mcVersion) {
        Path vDir = mcDir.resolve("versions").resolve(mcVersion);
        return Files.exists(vDir.resolve(mcVersion + ".jar"))
                && Files.exists(vDir.resolve(mcVersion + ".json"));
    }

    public static List<String> detectInstalledVanillaVersions(Path mcDir) {
        List<String> found = new ArrayList<>();
        Path versionsDir = mcDir.resolve("versions");
        if (!Files.isDirectory(versionsDir))
            return found;
        try (var stream = Files.list(versionsDir)) {
            stream.filter(Files::isDirectory).forEach(p -> {
                String name = p.getFileName().toString();
                if (!name.toLowerCase().contains("luminaopt")
                        && Files.exists(p.resolve(name + ".jar"))
                        && Files.exists(p.resolve(name + ".json"))) {
                    found.add(name);
                }
            });
        } catch (IOException ignored) {
        }
        return found;
    }

    public void install(InstallOptions opts, BiConsumer<Integer, String> progress) throws Exception {
        progress.accept(5, "Verificando carpeta .minecraft: " + opts.minecraftDir());
        if (!Files.isDirectory(opts.minecraftDir())) {
            throw new IllegalStateException("No se encontro la carpeta .minecraft en: " + opts.minecraftDir());
        }

        if (opts.requireVanillaInstalled() && !isVanillaInstalled(opts.minecraftDir(), opts.mcVersion())) {
            throw new IllegalStateException(
                    "Minecraft " + opts.mcVersion() + " original no esta instalado.\n" +
                            "Abre el Minecraft Launcher oficial, inicia la version " + opts.mcVersion() +
                            " una vez para descargar los archivos base, y vuelve a ejecutar LuminaOpt.");
        }

        String loaderLower = opts.loader().toLowerCase();
        String profileKey = "LuminaOpt-" + opts.mcVersion() + "-" + loaderLower;
        String profileDisplayName = "LuminaOpt " + opts.mcVersion() + " (" + opts.loader().toUpperCase() + ")";
        Path profileGameDir = opts.minecraftDir().resolve("luminaopt-profiles").resolve(profileKey);
        Path modsDir = profileGameDir.resolve("mods");
        Path shaderDir = profileGameDir.resolve("shaderpacks");
        Path configDir = profileGameDir.resolve("config");
        Files.createDirectories(modsDir);
        Files.createDirectories(shaderDir);
        Files.createDirectories(configDir);

        String targetVersionId;
        switch (loaderLower) {
            case "neoforge" -> {
                progress.accept(20, "Instalando NeoForge oficial para Minecraft " + opts.mcVersion() + "...");
                targetVersionId = installNeoForgeLoader(opts.minecraftDir(), opts.mcVersion(), progress);
            }
            case "forge" -> {
                progress.accept(20, "Instalando Forge oficial para Minecraft " + opts.mcVersion() + "...");
                targetVersionId = installForgeLoader(opts.minecraftDir(), opts.mcVersion(), progress);
            }
            default -> {
                progress.accept(20,
                        "Creando version directa LuminaOpt-" + opts.mcVersion() + "-fabric (Realms compatible)...");
                targetVersionId = installFabricVersionJson(opts.minecraftDir(), profileKey, opts.mcVersion());
            }
        }

        progress.accept(55, "Registrando perfil '" + profileDisplayName + "' en launcher_profiles.json...");
        registerLauncherProfile(opts.minecraftDir(), profileKey, profileDisplayName, targetVersionId, profileGameDir);

        // Clean any older LuminaOpt / Sodium / Iris jars in this profile's mods/ folder
        // so upgrades never conflict
        try (var stream = Files.list(modsDir)) {
            stream.filter(p -> {
                String n = p.getFileName().toString().toLowerCase();
                return n.endsWith(".jar") && (n.startsWith("luminaopt-") || n.startsWith("sodium-")
                        || n.startsWith("iris-") || n.startsWith("fabric-api-"));
            }).forEach(p -> {
                try {
                    Files.deleteIfExists(p);
                } catch (IOException ignored) {
                }
            });
        }

        // Extract the EXACT native mod jar for the chosen loader (Fabric / NeoForge /
        // Forge)!
        String assetJar = switch (loaderLower) {
            case "neoforge" -> "/assets/luminaopt-neoforge.jar";
            case "forge" -> "/assets/luminaopt-forge.jar";
            default -> "/assets/luminaopt-fabric.jar";
        };
        String modFileName = "luminaopt-" + loaderLower + "-" + APP_VERSION + "+" + opts.mcVersion() + ".jar";
        progress.accept(62, "Instalando LuminaOpt " + APP_VERSION + " (" + loaderLower.toUpperCase() + ")...");
        extractResource(assetJar, modsDir.resolve(modFileName));

        // Automatically install native Sodium + Iris (+ Fabric API on Fabric) so
        // external shaders (BSL, Sildur's, LuminaShader) render 100% natively!
        if ("fabric".equals(loaderLower) || "neoforge".equals(loaderLower)) {
            List<String> coreEngines = new ArrayList<>();
            if ("fabric".equals(loaderLower))
                coreEngines.add("fabric-api");
            coreEngines.add("sodium");
            coreEngines.add("iris");
            int pct = 68;
            for (String slug : coreEngines) {
                progress.accept(pct,
                        "Instalando motor de render/shaders (" + slug + " para " + opts.mcVersion() + ")...");
                downloadFromModrinth(slug, opts.mcVersion(), loaderLower, modsDir);
                pct += 6;
            }
        }

        // Link profile shaderpacks/ directly to global .minecraft/shaderpacks (so BSL,
        // Sildur's & all user packs appear automatically!)
        progress.accept(86, "Vinculando .minecraft/shaderpacks e instalando LuminaShader.zip...");
        Path rootShaderDir = opts.minecraftDir().resolve("shaderpacks");
        Files.createDirectories(rootShaderDir);
        extractResource("/assets/LuminaShader.zip", rootShaderDir.resolve("LuminaShader.zip"));
        linkOrSyncShaderPacks(rootShaderDir, shaderDir);

        // Write LuminaOpt + Iris configuration
        progress.accept(94, "Guardando configuracion LuminaOpt " + APP_VERSION + "...");
        writeLuminaConfig(configDir, opts);
        if (!Files.exists(configDir.resolve("iris.properties"))) {
            Files.writeString(configDir.resolve("iris.properties"),
                    "shaderPack=LuminaShader.zip\nenableShaders=true\nallowUnknownShaders=true\n",
                    StandardCharsets.UTF_8);
        }

        progress.accept(100, "Instalacion completada! Abre tu Minecraft Launcher y elige '" + profileDisplayName
                + "' (version: " + targetVersionId + ").");
    }

    public void extractOnly(Path targetDir, BiConsumer<Integer, String> progress) throws IOException {
        Files.createDirectories(targetDir);
        progress.accept(25, "Extrayendo luminaopt-fabric-" + APP_VERSION + ".jar...");
        extractResource("/assets/luminaopt-fabric.jar", targetDir.resolve("luminaopt-fabric-" + APP_VERSION + ".jar"));
        progress.accept(50, "Extrayendo luminaopt-neoforge-" + APP_VERSION + ".jar...");
        extractResource("/assets/luminaopt-neoforge.jar",
                targetDir.resolve("luminaopt-neoforge-" + APP_VERSION + ".jar"));
        progress.accept(75, "Extrayendo luminaopt-forge-" + APP_VERSION + ".jar...");
        extractResource("/assets/luminaopt-forge.jar", targetDir.resolve("luminaopt-forge-" + APP_VERSION + ".jar"));
        progress.accept(90, "Extrayendo LuminaShader.zip...");
        extractResource("/assets/LuminaShader.zip", targetDir.resolve("LuminaShader.zip"));
        progress.accept(100, "Los 3 mods (Fabric, NeoForge, Forge) y LuminaShader extraidos en: " + targetDir);
    }

    @SuppressWarnings("unchecked")
    private String installFabricVersionJson(Path mcDir, String versionId, String mcVersion) throws Exception {
        String url = "https://meta.fabricmc.net/v2/versions/loader/" +
                URLEncoder.encode(mcVersion, StandardCharsets.UTF_8) + "/" +
                FABRIC_LOADER_VERSION + "/profile/json";
        HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                .header("User-Agent", USER_AGENT)
                .GET().build();
        HttpResponse<String> resp = http.send(req, HttpResponse.BodyHandlers.ofString());
        if (resp.statusCode() != 200) {
            throw new IOException("No se pudo obtener el perfil base para Minecraft " + mcVersion + " (HTTP "
                    + resp.statusCode() + ")");
        }

        Map<String, Object> profileJson = (Map<String, Object>) MiniJson.parse(resp.body());
        profileJson.put("id", versionId);

        Path versionDir = mcDir.resolve("versions").resolve(versionId);
        Files.createDirectories(versionDir);
        Files.writeString(versionDir.resolve(versionId + ".json"), MiniJson.stringify(profileJson),
                StandardCharsets.UTF_8);
        return versionId;
    }

    @SuppressWarnings("unchecked")
    private String installNeoForgeLoader(Path mcDir, String mcVersion, BiConsumer<Integer, String> progress)
            throws Exception {
        // Resolve latest NeoForge version matching mcVersion (e.g. 26.4.1 -> 26.4.1.x)
        HttpRequest req = HttpRequest
                .newBuilder(
                        URI.create("https://maven.neoforged.net/api/maven/versions/releases/net/neoforged/neoforge"))
                .header("User-Agent", USER_AGENT).GET().build();
        HttpResponse<String> resp = http.send(req, HttpResponse.BodyHandlers.ofString());
        if (resp.statusCode() != 200) {
            throw new IOException("No se pudo consultar NeoForge Maven (HTTP " + resp.statusCode() + ")");
        }
        Map<String, Object> data = (Map<String, Object>) MiniJson.parse(resp.body());
        List<Object> versions = (List<Object>) data.get("versions");
        String prefix = mcVersion.startsWith("1.") ? mcVersion.substring(2) + "." : mcVersion + ".";
        String latestNf = null;
        for (Object v : versions) {
            String s = String.valueOf(v);
            if (s.startsWith(prefix))
                latestNf = s;
        }
        if (latestNf == null) {
            throw new IllegalStateException("NeoForge aun no tiene version publicada para Minecraft " + mcVersion);
        }

        String versionId = "neoforge-" + latestNf;
        if (Files.exists(mcDir.resolve("versions").resolve(versionId).resolve(versionId + ".json"))) {
            progress.accept(45, "NeoForge " + latestNf + " ya estaba instalado, reutilizando...");
            return versionId;
        }

        String dlUrl = "https://maven.neoforged.net/releases/net/neoforged/neoforge/" + latestNf + "/neoforge-"
                + latestNf + "-installer.jar";
        Path tempInstaller = Files.createTempFile("lumina-neoforge-", ".jar");
        try {
            progress.accept(30, "Descargando instalador oficial NeoForge " + latestNf + "...");
            HttpResponse<Path> dl = http.send(
                    HttpRequest.newBuilder(URI.create(dlUrl)).header("User-Agent", USER_AGENT).GET().build(),
                    HttpResponse.BodyHandlers.ofFile(tempInstaller));
            if (dl.statusCode() != 200)
                throw new IOException("Error descargando NeoForge (HTTP " + dl.statusCode() + ")");

            progress.accept(42, "Ejecutando instalador NeoForge en segundo plano...");
            runLoaderInstaller(tempInstaller, mcDir);
        } finally {
            Files.deleteIfExists(tempInstaller);
        }
        return versionId;
    }

    @SuppressWarnings("unchecked")
    private String installForgeLoader(Path mcDir, String mcVersion, BiConsumer<Integer, String> progress)
            throws Exception {
        HttpRequest req = HttpRequest
                .newBuilder(
                        URI.create("https://files.minecraftforge.net/net/minecraftforge/forge/promotions_slim.json"))
                .header("User-Agent", USER_AGENT).GET().build();
        HttpResponse<String> resp = http.send(req, HttpResponse.BodyHandlers.ofString());
        if (resp.statusCode() != 200) {
            throw new IOException("No se pudo consultar Forge promotions (HTTP " + resp.statusCode() + ")");
        }
        Map<String, Object> data = (Map<String, Object>) MiniJson.parse(resp.body());
        Map<String, Object> promos = (Map<String, Object>) data.get("promos");
        Object fv = promos.get(mcVersion + "-recommended");
        if (fv == null)
            fv = promos.get(mcVersion + "-latest");
        if (fv == null) {
            throw new IllegalStateException("Forge aun no tiene version publicada para Minecraft " + mcVersion);
        }

        String forgeVer = String.valueOf(fv);
        String versionId = mcVersion + "-forge-" + forgeVer;
        if (Files.exists(mcDir.resolve("versions").resolve(versionId).resolve(versionId + ".json"))) {
            progress.accept(45, "Forge " + forgeVer + " ya estaba instalado, reutilizando...");
            return versionId;
        }

        String dlUrl = "https://maven.minecraftforge.net/net/minecraftforge/forge/" + mcVersion + "-" + forgeVer
                + "/forge-" + mcVersion + "-" + forgeVer + "-installer.jar";
        Path tempInstaller = Files.createTempFile("lumina-forge-", ".jar");
        try {
            progress.accept(30, "Descargando instalador oficial Forge " + forgeVer + "...");
            HttpResponse<Path> dl = http.send(
                    HttpRequest.newBuilder(URI.create(dlUrl)).header("User-Agent", USER_AGENT).GET().build(),
                    HttpResponse.BodyHandlers.ofFile(tempInstaller));
            if (dl.statusCode() != 200)
                throw new IOException("Error descargando Forge (HTTP " + dl.statusCode() + ")");

            progress.accept(42, "Ejecutando instalador Forge en segundo plano...");
            runLoaderInstaller(tempInstaller, mcDir);
        } finally {
            Files.deleteIfExists(tempInstaller);
        }
        return versionId;
    }

    private void runLoaderInstaller(Path installerJar, Path mcDir) throws Exception {
        String javaBin = Path.of(System.getProperty("java.home"), "bin", "java").toString();
        ProcessBuilder pb = new ProcessBuilder(javaBin, "-jar", installerJar.toAbsolutePath().toString(),
                "--installClient", mcDir.toAbsolutePath().toString());
        pb.redirectErrorStream(true);
        Process p = pb.start();
        String output = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        int code = p.waitFor();
        if (code != 0) {
            throw new IOException("El instalador del loader devolvio codigo " + code + ":\n" + output);
        }
    }

    @SuppressWarnings("unchecked")
    private void registerLauncherProfile(Path mcDir, String profileKey, String displayName, String versionId,
            Path profileGameDir) throws IOException {
        Path launcherProfiles = mcDir.resolve("launcher_profiles.json");
        Map<String, Object> root;
        if (Files.exists(launcherProfiles)) {
            Files.copy(launcherProfiles, mcDir.resolve("launcher_profiles.json.luminaopt.bak"),
                    StandardCopyOption.REPLACE_EXISTING);
            Object parsed = MiniJson.parse(Files.readString(launcherProfiles, StandardCharsets.UTF_8));
            root = (parsed instanceof Map<?, ?> m) ? (Map<String, Object>) m : new LinkedHashMap<>();
        } else {
            root = new LinkedHashMap<>();
            root.put("version", 6);
        }

        Map<String, Object> profiles = (Map<String, Object>) root.computeIfAbsent("profiles",
                k -> new LinkedHashMap<String, Object>());
        String nowIso = Instant.now().truncatedTo(ChronoUnit.MILLIS).toString();
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("created", nowIso);
        entry.put("gameDir", profileGameDir.toAbsolutePath().toString());
        entry.put("icon", "Emerald_Block");
        entry.put("lastUsed", nowIso);
        entry.put("lastVersionId", versionId);
        entry.put("name", displayName);
        entry.put("type", "custom");
        profiles.put(profileKey, entry);

        Files.writeString(launcherProfiles, MiniJson.stringify(root), StandardCharsets.UTF_8);
    }

    private void writeLuminaConfig(Path configDir, InstallOptions opts) throws IOException {
        boolean isIgpu = "IGPU_TURBO".equals(opts.hardwarePreset());
        String cfg = """
                # LuminaOpt 2.1 Standalone Configuration (100%% Custom Engine - OpenGL + Vulkan)
                profile=%s
                backend=%s
                fastMath=true
                occlusionCulling=true
                particleCulling=%s
                dynamicFps=true
                lodChunkDistance=%d
                waterSplashEffects=true
                shadersEnabled=true
                activeShaderPack=LuminaShader (Integrado)
                shorelineFoam=true
                waterWaves=true
                waterReflections=%s
                fakeGlobalIllumination=%s
                sunBloom=true
                """.formatted(
                opts.hardwarePreset(),
                opts.backend(),
                isIgpu ? "true" : "false",
                opts.lodChunkDistance(),
                isIgpu ? "false" : "true",
                isIgpu ? "false" : "true");
        Files.writeString(configDir.resolve("luminaopt.properties"), cfg, StandardCharsets.UTF_8);
    }

    @SuppressWarnings("unchecked")
    private boolean downloadFromModrinth(String slug, String mcVersion, String loader, Path modsDir) {
        try {
            String loadersParam = URLEncoder.encode("[\"" + loader.toLowerCase() + "\"]", StandardCharsets.UTF_8);
            String versionsParam = URLEncoder.encode("[\"" + mcVersion + "\"]", StandardCharsets.UTF_8);
            String url = "https://api.modrinth.com/v2/project/" + slug + "/version?loaders=" + loadersParam
                    + "&game_versions=" + versionsParam;
            HttpResponse<String> resp = http.send(
                    HttpRequest.newBuilder(URI.create(url)).header("User-Agent", USER_AGENT).GET().build(),
                    HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() != 200)
                return false;
            List<Object> versions = (List<Object>) MiniJson.parse(resp.body());
            if (versions == null || versions.isEmpty())
                return false;
            Map<String, Object> latest = (Map<String, Object>) versions.get(0);
            List<Object> files = (List<Object>) latest.get("files");
            if (files == null || files.isEmpty())
                return false;
            Map<String, Object> primary = (Map<String, Object>) files.get(0);
            for (Object fo : files) {
                Map<String, Object> f = (Map<String, Object>) fo;
                if (Boolean.TRUE.equals(f.get("primary"))) {
                    primary = f;
                    break;
                }
            }
            String fileUrl = String.valueOf(primary.get("url"));
            String fileName = String.valueOf(primary.get("filename"));
            Path dest = modsDir.resolve(fileName);
            HttpResponse<Path> dl = http.send(
                    HttpRequest.newBuilder(URI.create(fileUrl)).header("User-Agent", USER_AGENT).GET().build(),
                    HttpResponse.BodyHandlers.ofFile(dest));
            return dl.statusCode() == 200 && Files.size(dest) > 1024;
        } catch (Exception ignored) {
            return false;
        }
    }

    private void linkOrSyncShaderPacks(Path globalShaderDir, Path profileShaderDir) {
        if (globalShaderDir.toAbsolutePath().equals(profileShaderDir.toAbsolutePath()))
            return;
        try {
            String os = System.getProperty("os.name", "").toLowerCase();
            if (os.contains("win")) {
                // If profileShaderDir is an empty normal folder, replace with a live NTFS
                // Junction to .minecraft\shaderpacks!
                if (Files.isDirectory(profileShaderDir) && !Files.isSymbolicLink(profileShaderDir)) {
                    try (var s = Files.list(profileShaderDir)) {
                        if (s.findAny().isEmpty()) {
                            Files.deleteIfExists(profileShaderDir);
                            Process p = new ProcessBuilder("cmd", "/c", "mklink", "/J",
                                    profileShaderDir.toAbsolutePath().toString(),
                                    globalShaderDir.toAbsolutePath().toString()).start();
                            if (p.waitFor() == 0 && Files.isDirectory(profileShaderDir)) {
                                return;
                            }
                        }
                    }
                }
            }
        } catch (Exception ignored) {
        }

        // Fallback: copy all shaderpacks (.zip) from global .minecraft/shaderpacks into
        // profile/shaderpacks
        try {
            Files.createDirectories(profileShaderDir);
            try (var s = Files.list(globalShaderDir)) {
                s.filter(Files::isRegularFile).forEach(src -> {
                    try {
                        Files.copy(src, profileShaderDir.resolve(src.getFileName()),
                                StandardCopyOption.REPLACE_EXISTING);
                    } catch (IOException ignored) {
                    }
                });
            }
        } catch (IOException ignored) {
        }
    }

    private void extractResource(String resourcePath, Path destination) throws IOException {
        try (InputStream in = InstallEngine.class.getResourceAsStream(resourcePath)) {
            if (in == null) {
                throw new IOException("Recurso interno no encontrado en el .jar: " + resourcePath);
            }
            Files.copy(in, destination, StandardCopyOption.REPLACE_EXISTING);
        }
    }
}
