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
 * LuminaOpt 2.0 Standalone Installation Engine (ZERO third-party mods!):
 * - Auto-detects .minecraft across Windows/macOS/Linux
 * - Validates vanilla version installation (OptiFine-style requirement)
 * - Creates a standalone launcher profile preserving Realms & official auth
 * - Installs ONLY LuminaOpt's 100% custom standalone engine (.jar) & built-in LuminaShader.zip
 * - Zero Modrinth downloads, zero external modpack dependencies!
 */
public final class InstallEngine {
    public static final String APP_VERSION = "2.0.0";
    public static final String USER_AGENT = "LuminaOpt-Installer/" + APP_VERSION + " (https://github.com/TRYN28/LuminaOpt)";
    public static final String FABRIC_LOADER_VERSION = "0.20.1";

    public record InstallOptions(
            Path minecraftDir,
            String mcVersion,
            String loader,          // "fabric", "neoforge", "forge"
            String backend,         // "OPENGL" or "VULKAN"
            String hardwarePreset,  // "IGPU_TURBO", "BALANCED", "ULTRA_RT"
            int lodChunkDistance,   // up to 200 chunks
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
        progress.accept(10, "Verificando carpeta .minecraft: " + opts.minecraftDir());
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

        String profileId = "LuminaOpt-" + opts.mcVersion();
        Path profileGameDir;
        Path modsDir;
        Path shaderDir;
        Path configDir;

        if ("fabric".equalsIgnoreCase(opts.loader())) {
            profileGameDir = opts.minecraftDir().resolve("luminaopt-profiles").resolve(profileId);
            modsDir = profileGameDir.resolve("mods");
            shaderDir = profileGameDir.resolve("shaderpacks");
            configDir = profileGameDir.resolve("config");
            Files.createDirectories(modsDir);
            Files.createDirectories(shaderDir);
            Files.createDirectories(configDir);

            progress.accept(30, "Creando perfil directo LuminaOpt-" + opts.mcVersion() + " (Realms compatible)...");
            installStandaloneProfile(opts.minecraftDir(), profileId, profileGameDir, opts.mcVersion());
        } else {
            modsDir = opts.minecraftDir().resolve("mods");
            shaderDir = opts.minecraftDir().resolve("shaderpacks");
            configDir = opts.minecraftDir().resolve("config");
            Files.createDirectories(modsDir);
            Files.createDirectories(shaderDir);
            Files.createDirectories(configDir);
            progress.accept(30, "Preparando instalacion directa para " + opts.loader().toUpperCase() + "...");
        }

        // Extract ONLY our 100% custom standalone LuminaOpt engine jar (ZERO third-party mods!)
        progress.accept(55, "Instalando motor propio LuminaOpt 2.0 (100% desde cero, cero mods de terceros)...");
        extractResource("/assets/luminaopt-standalone.jar", modsDir.resolve("luminaopt-" + APP_VERSION + "+" + opts.mcVersion() + ".jar"));

        // Extract built-in LuminaShader.zip into shaderpacks/
        progress.accept(75, "Instalando shaderpack propio LuminaShader.zip (agua realista + espuma en orillas)...");
        extractResource("/assets/LuminaShader.zip", shaderDir.resolve("LuminaShader.zip"));
        Path rootShaderDir = opts.minecraftDir().resolve("shaderpacks");
        Files.createDirectories(rootShaderDir);
        if (!shaderDir.equals(rootShaderDir)) {
            extractResource("/assets/LuminaShader.zip", rootShaderDir.resolve("LuminaShader.zip"));
        }

        // Write LuminaOpt standalone configuration
        progress.accept(90, "Guardando configuracion LuminaOpt (" + opts.hardwarePreset() + ", " + opts.lodChunkDistance() + " Chunks LOD)...");
        writeLuminaConfig(configDir, opts);

        progress.accept(100, "Instalacion 100% standalone completada! Sin mods de terceros. Abre tu Minecraft Launcher y elige '" + profileId + "'.");
    }

    public void extractOnly(Path targetDir, BiConsumer<Integer, String> progress) throws IOException {
        Files.createDirectories(targetDir);
        progress.accept(40, "Extrayendo luminaopt-" + APP_VERSION + "+26.4.1.jar...");
        extractResource("/assets/luminaopt-standalone.jar", targetDir.resolve("luminaopt-" + APP_VERSION + "+26.4.1.jar"));
        progress.accept(80, "Extrayendo LuminaShader.zip...");
        extractResource("/assets/LuminaShader.zip", targetDir.resolve("LuminaShader.zip"));
        progress.accept(100, "Archivos propios de LuminaOpt extraidos en: " + targetDir);
    }

    @SuppressWarnings("unchecked")
    private void installStandaloneProfile(Path mcDir, String profileId, Path profileGameDir, String mcVersion) throws Exception {
        String url = "https://meta.fabricmc.net/v2/versions/loader/" +
                URLEncoder.encode(mcVersion, StandardCharsets.UTF_8) + "/" +
                FABRIC_LOADER_VERSION + "/profile/json";
        HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                .header("User-Agent", USER_AGENT)
                .GET().build();
        HttpResponse<String> resp = http.send(req, HttpResponse.BodyHandlers.ofString());
        if (resp.statusCode() != 200) {
            throw new IOException("No se pudo obtener el manifiesto del cargador para Minecraft " + mcVersion + " (HTTP " + resp.statusCode() + ")");
        }

        Map<String, Object> profileJson = (Map<String, Object>) MiniJson.parse(resp.body());
        profileJson.put("id", profileId);

        Path versionDir = mcDir.resolve("versions").resolve(profileId);
        Files.createDirectories(versionDir);
        Files.writeString(versionDir.resolve(profileId + ".json"), MiniJson.stringify(profileJson), StandardCharsets.UTF_8);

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

    private void writeLuminaConfig(Path configDir, InstallOptions opts) throws IOException {
        boolean isIgpu = "IGPU_TURBO".equals(opts.hardwarePreset());
        String cfg = """
                # LuminaOpt 2.0 Standalone Configuration (100%% Custom Engine)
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
                isIgpu ? "false" : "true"
        );
        Files.writeString(configDir.resolve("luminaopt.properties"), cfg, StandardCharsets.UTF_8);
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
