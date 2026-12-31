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
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;

/**
 * Core installation engine for LuminaOpt:
 * - Auto-detects .minecraft across Windows/macOS/Linux
 * - Validates vanilla version installation (OptiFine-style requirement)
 * - Creates a standalone launcher profile preserving Realms & official auth
 * - Downloads exact compatible optimization engines from Modrinth API
 * - Extracts bundled LuminaOpt client mod & LuminaShader.zip
 * - Pre-configures 200-chunk LOD (Distant Horizons) & shader hardware preset
 */
public final class InstallEngine {
    public static final String APP_VERSION = "1.0.0";
    public static final String USER_AGENT = "LuminaOpt-Installer/" + APP_VERSION + " (https://github.com/TRYN28/LuminaOpt)";
    public static final String DEFAULT_FABRIC_LOADER = "0.20.1";

    public record InstallOptions(
            Path minecraftDir,
            String mcVersion,
            String loader,          // "fabric", "neoforge", "forge"
            String backend,         // "opengl" or "vulkan"
            String hardwarePreset,  // "IGPU_TURBO", "BALANCED", "ULTRA_RT"
            boolean enable200ChunksLod,
            boolean requireVanillaInstalled
    ) {}

    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(15))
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

    public static boolean isVanillaInstalled(Path mcDir, String mcVersion) {
        Path vDir = mcDir.resolve("versions").resolve(mcVersion);
        return Files.exists(vDir.resolve(mcVersion + ".jar"))
                && Files.exists(vDir.resolve(mcVersion + ".json"));
    }

    public static List<String> detectInstalledVanillaVersions(Path mcDir) {
        List<String> found = new ArrayList<>();
        Path versionsDir = mcDir.resolve("versions");
        if (!Files.isDirectory(versionsDir)) return found;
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
                    " una vez para descargar los archivos base, y vuelve a ejecutar LuminaOpt."
            );
        }

        // Dedicated profile gameDir keeps mods isolated per version & keeps Realms clean!
        String profileId = "LuminaOpt-" + opts.mcVersion() + "-" + opts.loader();
        Path profileGameDir = opts.minecraftDir().resolve("luminaopt-profiles").resolve(profileId);
        Path modsDir = profileGameDir.resolve("mods");
        Path shaderDir = profileGameDir.resolve("shaderpacks");
        Path configDir = profileGameDir.resolve("config");
        Files.createDirectories(modsDir);
        Files.createDirectories(shaderDir);
        Files.createDirectories(configDir);

        // Also copy LuminaShader.zip to root .minecraft/shaderpacks so it's always visible
        Path rootShaderDir = opts.minecraftDir().resolve("shaderpacks");
        Files.createDirectories(rootShaderDir);

        // Step 1: Create standalone version profile (Fabric Meta direct profile -> Realms compatible!)
        if ("fabric".equalsIgnoreCase(opts.loader())) {
            progress.accept(15, "Descargando perfil oficial Fabric Loader (" + DEFAULT_FABRIC_LOADER + ") para " + opts.mcVersion() + "...");
            installFabricProfile(opts.minecraftDir(), profileId, profileGameDir, opts.mcVersion());
        } else {
            progress.accept(15, "Preparando instalacion de mods y shaders para " + opts.loader().toUpperCase() + " en .minecraft/mods...");
            // For Forge/NeoForge, also install into root mods/config so user's existing Forge/NeoForge profile picks it up immediately
            modsDir = opts.minecraftDir().resolve("mods");
            shaderDir = rootShaderDir;
            configDir = opts.minecraftDir().resolve("config");
            Files.createDirectories(modsDir);
            Files.createDirectories(configDir);
        }

        // Step 2: Extract bundled LuminaOpt Client Mod (for Fabric 26.4.1 / compatible)
        progress.accept(25, "Extrayendo mod cliente LuminaOpt...");
        if ("fabric".equalsIgnoreCase(opts.loader()) && opts.mcVersion().startsWith("26.")) {
            extractResource("/assets/luminaopt-fabric.jar", modsDir.resolve("luminaopt-fabric-1.0.0+" + opts.mcVersion() + ".jar"));
        }

        // Step 3: Extract built-in LuminaShader.zip
        progress.accept(32, "Instalando shaderpack propio LuminaShader.zip (agua realista + espuma en orillas)...");
        extractResource("/assets/LuminaShader.zip", shaderDir.resolve("LuminaShader.zip"));
        if (!shaderDir.equals(rootShaderDir)) {
            extractResource("/assets/LuminaShader.zip", rootShaderDir.resolve("LuminaShader.zip"));
        }

        // Step 4: Auto-download required optimization backends from Modrinth API
        List<String> slugs = buildModSlugs(opts);
        int basePct = 38;
        int stepPct = Math.max(5, 45 / Math.max(1, slugs.size()));
        int downloaded = 0;

        for (String slug : slugs) {
            progress.accept(basePct, "Buscando " + slug + " (" + opts.mcVersion() + " / " + opts.loader() + ") en Modrinth...");
            boolean ok = downloadFromModrinth(slug, opts.mcVersion(), opts.loader(), modsDir, progress);
            if (ok) {
                downloaded++;
            } else {
                progress.accept(basePct, "Aviso: " + slug + " aun no tiene build para " + opts.mcVersion() + " (" + opts.loader() + "), omitiendo...");
            }
            basePct = Math.min(86, basePct + stepPct);
        }

        // Step 5: Write pre-tuned configs (200 Chunks LOD + Iris + LuminaShader + LuminaOpt)
        progress.accept(90, "Aplicando configuracion optima (" + opts.hardwarePreset() + ", 200 Chunks LOD)...");
        writeConfigs(configDir, shaderDir, opts);

        progress.accept(100, "Instalacion completada! (" + downloaded + " modulos descargados + LuminaOpt + LuminaShader). Abre tu Minecraft Launcher y elige el perfil " + profileId + ".");
    }

    public void extractOnly(Path targetDir, BiConsumer<Integer, String> progress) throws IOException {
        Files.createDirectories(targetDir);
        progress.accept(30, "Extrayendo luminaopt-fabric.jar...");
        extractResource("/assets/luminaopt-fabric.jar", targetDir.resolve("luminaopt-fabric-1.0.0+26.4.1.jar"));
        progress.accept(70, "Extrayendo LuminaShader.zip...");
        extractResource("/assets/LuminaShader.zip", targetDir.resolve("LuminaShader.zip"));
        progress.accept(100, "Archivos extraidos en: " + targetDir);
    }

    private List<String> buildModSlugs(InstallOptions opts) {
        List<String> slugs = new ArrayList<>();
        if ("fabric".equalsIgnoreCase(opts.loader())) {
            slugs.add("fabric-api");
        }
        if ("vulkan".equalsIgnoreCase(opts.backend())) {
            slugs.add("vulkanmod");
        } else {
            slugs.add("sodium");
            slugs.add("iris");
            if (opts.enable200ChunksLod()) {
                slugs.add("distanthorizons");
            }
        }
        slugs.add("lithium");
        slugs.add("ferrite-core");
        slugs.add("entityculling");
        return slugs;
    }

    @SuppressWarnings("unchecked")
    private void installFabricProfile(Path mcDir, String profileId, Path profileGameDir, String mcVersion) throws Exception {
        String url = "https://meta.fabricmc.net/v2/versions/loader/" +
                URLEncoder.encode(mcVersion, StandardCharsets.UTF_8) + "/" +
                DEFAULT_FABRIC_LOADER + "/profile/json";
        HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                .header("User-Agent", USER_AGENT)
                .GET().build();
        HttpResponse<String> resp = http.send(req, HttpResponse.BodyHandlers.ofString());
        if (resp.statusCode() != 200) {
            throw new IOException("Fabric Meta API devolvio HTTP " + resp.statusCode() + " para Minecraft " + mcVersion);
        }

        Map<String, Object> profileJson = (Map<String, Object>) MiniJson.parse(resp.body());
        // Preserve inheritsFrom = mcVersion so official Launcher keeps Realms enabled!
        profileJson.put("id", profileId);

        Path versionDir = mcDir.resolve("versions").resolve(profileId);
        Files.createDirectories(versionDir);
        Files.writeString(versionDir.resolve(profileId + ".json"), MiniJson.stringify(profileJson), StandardCharsets.UTF_8);

        // Register profile in launcher_profiles.json cleanly (with backup)
        Path launcherProfiles = mcDir.resolve("launcher_profiles.json");
        Map<String, Object> root;
        if (Files.exists(launcherProfiles)) {
            Files.copy(launcherProfiles, mcDir.resolve("launcher_profiles.json.luminaopt.bak"), StandardCopyOption.REPLACE_EXISTING);
            Object parsed = MiniJson.parse(Files.readString(launcherProfiles, StandardCharsets.UTF_8));
            root = (parsed instanceof Map<?, ?> m) ? (Map<String, Object>) m : new LinkedHashMap<>();
        } else {
            root = new LinkedHashMap<>();
            root.put("version", 3);
        }

        Map<String, Object> profiles = (Map<String, Object>) root.computeIfAbsent("profiles", k -> new LinkedHashMap<String, Object>());
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("name", "LuminaOpt " + mcVersion);
        entry.put("type", "custom");
        entry.put("created", Instant.now().toString());
        entry.put("lastUsed", Instant.now().toString());
        entry.put("lastVersionId", profileId);
        entry.put("gameDir", profileGameDir.toAbsolutePath().toString());
        entry.put("icon", "Emerald_Block");
        profiles.put(profileId, entry);

        Files.writeString(launcherProfiles, MiniJson.stringify(root), StandardCharsets.UTF_8);
    }

    @SuppressWarnings("unchecked")
    private boolean downloadFromModrinth(String slug, String mcVersion, String loader, Path modsDir, BiConsumer<Integer, String> progress) {
        try {
            String loadersParam = URLEncoder.encode("[\"" + loader.toLowerCase() + "\"]", StandardCharsets.UTF_8);
            String versionsParam = URLEncoder.encode("[\"" + mcVersion + "\"]", StandardCharsets.UTF_8);
            String url = "https://api.modrinth.com/v2/project/" + slug + "/version?loaders=" + loadersParam + "&game_versions=" + versionsParam;

            HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                    .header("User-Agent", USER_AGENT)
                    .GET().build();
            HttpResponse<String> resp = http.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() != 200) return false;

            List<Object> versions = (List<Object>) MiniJson.parse(resp.body());
            if (versions == null || versions.isEmpty()) return false;

            Map<String, Object> latest = (Map<String, Object>) versions.get(0);
            List<Object> files = (List<Object>) latest.get("files");
            if (files == null || files.isEmpty()) return false;

            Map<String, Object> primaryFile = (Map<String, Object>) files.get(0);
            for (Object fObj : files) {
                Map<String, Object> f = (Map<String, Object>) fObj;
                if (Boolean.TRUE.equals(f.get("primary"))) {
                    primaryFile = f;
                    break;
                }
            }

            String fileUrl = String.valueOf(primaryFile.get("url"));
            String fileName = String.valueOf(primaryFile.get("filename"));

            HttpRequest dlReq = HttpRequest.newBuilder(URI.create(fileUrl))
                    .header("User-Agent", USER_AGENT)
                    .GET().build();
            Path dest = modsDir.resolve(fileName);
            HttpResponse<Path> dlResp = http.send(dlReq, HttpResponse.BodyHandlers.ofFile(dest));
            return dlResp.statusCode() == 200 && Files.size(dest) > 1024;
        } catch (Exception e) {
            return false;
        }
    }

    private void writeConfigs(Path configDir, Path shaderDir, InstallOptions opts) throws IOException {
        boolean isIgpu = "IGPU_TURBO".equals(opts.hardwarePreset());
        boolean isUltra = "ULTRA_RT".equals(opts.hardwarePreset());

        // 1. Iris Shaders auto-activation
        if (!"vulkan".equalsIgnoreCase(opts.backend())) {
            String irisProps = """
                    # Auto-configured by LuminaOpt Installer
                    shaderPack=LuminaShader.zip
                    enableShaders=true
                    allowUnknownShaders=true
                    """;
            Files.writeString(configDir.resolve("iris.properties"), irisProps, StandardCharsets.UTF_8);
        }

        // 2. LuminaShader.zip.txt preset tuning
        String shaderTxt = """
                # LuminaShader Auto-Configured Profile: %s
                WATER_FOAM=true
                FOAM_INTENSITY=%s
                WATER_WAVES=true
                WAVE_SPEED=1.0
                WATER_REFLECTIONS=%s
                FAKE_GI=%s
                GI_STRENGTH=%s
                SUN_BLOOM=true
                VOLUMETRIC_FOG=%s
                WAVING_FOLIAGE=%s
                """.formatted(
                opts.hardwarePreset(),
                isUltra ? "1.25" : "1.0",
                isIgpu ? "false" : "true",
                isIgpu ? "false" : "true",
                isUltra ? "1.35" : "1.0",
                isIgpu ? "false" : "true",
                isIgpu ? "false" : "true"
        );
        Files.writeString(shaderDir.resolve("LuminaShader.zip.txt"), shaderTxt, StandardCharsets.UTF_8);

        // 3. LuminaOpt Mod config
        String luminaProps = """
                # LuminaOpt Client Config
                profile=%s
                waterSplashEffects=true
                shorelineFoam=true
                waterWaves=true
                fakeGlobalIllumination=%s
                dynamicFps=true
                """.formatted(opts.hardwarePreset(), isIgpu ? "false" : "true");
        Files.writeString(configDir.resolve("luminaopt.properties"), luminaProps, StandardCharsets.UTF_8);

        // 4. Distant Horizons 200-Chunk LOD Config (optimized for iGPU vs Dedicated GPU)
        if (opts.enable200ChunksLod() && !"vulkan".equalsIgnoreCase(opts.backend())) {
            String dhConfig = """
                    # Pre-configured by LuminaOpt for 200-Chunk LOD Rendering
                    [client.advanced.graphics.quality]
                    lodChunkRenderDistanceRadius = 200
                    horizontalQuality = "%s"
                    verticalQuality = "%s"
                    maxHorizontalResolution = "BLOCK"

                    [client.advanced.threading]
                    numberOfThreads = %d
                    """.formatted(
                    isIgpu ? "LOW" : (isUltra ? "HIGH" : "MEDIUM"),
                    isIgpu ? "LOW" : (isUltra ? "HIGH" : "MEDIUM"),
                    isIgpu ? 2 : 4
            );
            Files.writeString(configDir.resolve("DistantHorizons.toml"), dhConfig, StandardCharsets.UTF_8);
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
