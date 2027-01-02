package com.luminaopt.skin;

import net.minecraft.client.Minecraft;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * LuminaSkinService:
 * - Searches & downloads skins from:
 *     1. Mojang Player Lookup (any Minecraft username -> official texture PNG)
 *     2. Nova Skin (public gallery search)
 *     3. Skindex (public search)
 *     4. Saved Local Skins (.minecraft/luminaopt-skins/)
 * - Applies skins directly to Premium accounts via official Mojang Services API
 *   (POST https://api.minecraftservices.com/minecraft/profile/skins) using the live session token.
 * - Syncs saved skins with custom names directly into .minecraft/launcher_custom_skins.json
 *   so they show up inside the Official Minecraft Launcher!
 * - Also persists local active_skin.png for non-premium / offline launchers.
 */
public final class LuminaSkinService {
    public enum Provider {
        SAVED("Mis Skins Guardadas"),
        MOJANG("Jugador (Mojang)"),
        NOVASKIN("Nova Skin"),
        SKINDEX("Skindex");

        public final String label;
        Provider(String label) { this.label = label; }
        public Provider next() { return values()[(ordinal() + 1) % values().length]; }
    }

    public record SkinEntry(String name, String provider, String downloadUrl, Path localFile) {}

    private static final String UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) LuminaOpt/4.3";
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(12))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    private LuminaSkinService() {}

    public static Path getGlobalMinecraftDir() {
        String os = System.getProperty("os.name", "").toLowerCase();
        String home = System.getProperty("user.home", ".");
        if (os.contains("win")) {
            String appData = System.getenv("APPDATA");
            return (appData != null && !appData.isBlank()) ? Path.of(appData, ".minecraft") : Path.of(home, "AppData", "Roaming", ".minecraft");
        } else if (os.contains("mac")) {
            return Path.of(home, "Library", "Application Support", "minecraft");
        }
        return Path.of(home, ".minecraft");
    }

    public static Path getSavedSkinsDir() {
        Path dir = getGlobalMinecraftDir().resolve("luminaopt-skins");
        try { Files.createDirectories(dir); } catch (IOException ignored) {}
        return dir;
    }

    public static List<SkinEntry> search(Provider provider, String query) {
        String q = (query == null) ? "" : query.trim();
        return switch (provider) {
            case SAVED -> listSavedSkins(q);
            case MOJANG -> searchMojangPlayer(q);
            case NOVASKIN -> searchNovaSkin(q);
            case SKINDEX -> searchSkindex(q);
        };
    }

    public static List<SkinEntry> listSavedSkins(String filter) {
        List<SkinEntry> list = new ArrayList<>();
        Path dir = getSavedSkinsDir();
        String f = filter.toLowerCase();
        try (var s = Files.list(dir)) {
            s.filter(p -> Files.isRegularFile(p) && p.getFileName().toString().toLowerCase().endsWith(".png"))
             .forEach(p -> {
                 String fn = p.getFileName().toString();
                 String name = fn.substring(0, fn.length() - 4);
                 if (f.isEmpty() || name.toLowerCase().contains(f)) {
                     list.add(new SkinEntry(name, "Guardada", null, p));
                 }
             });
        } catch (IOException ignored) {}
        return list;
    }

    private static List<SkinEntry> searchMojangPlayer(String username) {
        List<SkinEntry> list = new ArrayList<>();
        if (username.isEmpty()) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.getUser() != null) username = mc.getUser().getName();
        }
        if (username.isEmpty()) return list;

        try {
            String url = "https://api.mojang.com/users/profiles/minecraft/" + URLEncoder.encode(username, StandardCharsets.UTF_8);
            HttpResponse<String> r1 = HTTP.send(HttpRequest.newBuilder(URI.create(url)).header("User-Agent", UA).GET().build(), HttpResponse.BodyHandlers.ofString());
            if (r1.statusCode() != 200) return list;

            Matcher idM = Pattern.compile("\"id\"\\s*:\\s*\"([0-9a-fA-F]+)\"").matcher(r1.body());
            if (!idM.find()) return list;
            String uuid = idM.group(1);

            String profUrl = "https://sessionserver.mojang.com/session/minecraft/profile/" + uuid;
            HttpResponse<String> r2 = HTTP.send(HttpRequest.newBuilder(URI.create(profUrl)).header("User-Agent", UA).GET().build(), HttpResponse.BodyHandlers.ofString());
            if (r2.statusCode() != 200) return list;

            Matcher valM = Pattern.compile("\"value\"\\s*:\\s*\"([A-Za-z0-9+/=]+)\"").matcher(r2.body());
            if (!valM.find()) return list;
            String decoded = new String(Base64.getDecoder().decode(valM.group(1)), StandardCharsets.UTF_8);

            Matcher skinM = Pattern.compile("\"SKIN\"\\s*:\\s*\\{\\s*\"url\"\\s*:\\s*\"([^\"]+)\"").matcher(decoded);
            if (skinM.find()) {
                list.add(new SkinEntry(username + " (Mojang)", "Mojang", skinM.group(1), null));
            }
        } catch (Exception ignored) {}
        return list;
    }

    private static List<SkinEntry> searchNovaSkin(String query) {
        List<SkinEntry> list = new ArrayList<>();
        String q = query.isEmpty() ? "popular" : query;
        try {
            String url = "https://minecraft.novaskin.me/gallery/tag/" + URLEncoder.encode(q, StandardCharsets.UTF_8);
            HttpResponse<String> resp = HTTP.send(HttpRequest.newBuilder(URI.create(url)).header("User-Agent", UA).GET().build(), HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() != 200) return list;

            Set<String> seenIds = new LinkedHashSet<>();
            Matcher m = Pattern.compile("/skin/(\\d+)").matcher(resp.body());
            while (m.find() && seenIds.size() < 12) {
                seenIds.add(m.group(1));
            }
            int idx = 1;
            for (String id : seenIds) {
                list.add(new SkinEntry("NovaSkin " + q + " #" + (idx++), "Nova Skin", "https://minecraft.novaskin.me/skin/" + id + "/download", null));
            }
        } catch (Exception ignored) {}
        return list;
    }

    private static List<SkinEntry> searchSkindex(String query) {
        List<SkinEntry> list = new ArrayList<>();
        String q = query.isEmpty() ? "popular" : query;
        try {
            String url = "https://www.minecraftskins.com/search/skin/" + URLEncoder.encode(q, StandardCharsets.UTF_8) + "/1/";
            HttpResponse<String> resp = HTTP.send(HttpRequest.newBuilder(URI.create(url)).header("User-Agent", UA).GET().build(), HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() != 200) return list;

            Set<String> seenIds = new LinkedHashSet<>();
            Matcher m = Pattern.compile("/skin/(\\d+)/").matcher(resp.body());
            while (m.find() && seenIds.size() < 12) {
                seenIds.add(m.group(1));
            }
            int idx = 1;
            for (String id : seenIds) {
                list.add(new SkinEntry("Skindex " + q + " #" + (idx++), "Skindex", "https://www.minecraftskins.com/skin/download/" + id, null));
            }
        } catch (Exception ignored) {}
        return list;
    }

    public static BufferedImage loadSkinImage(SkinEntry entry) throws IOException, InterruptedException {
        if (entry.localFile() != null && Files.isRegularFile(entry.localFile())) {
            return LuminaSkinCompositor.fromFile(entry.localFile());
        }
        if (entry.downloadUrl() == null || entry.downloadUrl().isBlank()) {
            throw new IOException("URL de skin vacia");
        }
        HttpResponse<byte[]> resp = HTTP.send(
                HttpRequest.newBuilder(URI.create(entry.downloadUrl())).header("User-Agent", UA).GET().build(),
                HttpResponse.BodyHandlers.ofByteArray()
        );
        if (resp.statusCode() != 200 || resp.body().length < 100) {
            throw new IOException("No se pudo descargar skin (HTTP " + resp.statusCode() + ")");
        }
        return LuminaSkinCompositor.fromBytes(resp.body());
    }

    public static Path saveSkinLocally(String customName, BufferedImage img, boolean slim) throws IOException {
        String safe = (customName == null || customName.isBlank()) ? ("skin_" + System.currentTimeMillis())
                : customName.replaceAll("[^a-zA-Z0-9_\\- ]", "").trim();
        if (safe.isEmpty()) safe = "lumina_skin";
        byte[] png = LuminaSkinCompositor.toPngBytes(img);
        Path dest = getSavedSkinsDir().resolve(safe + ".png");
        Files.write(dest, png);
        Files.write(getSavedSkinsDir().resolve("active_skin.png"), png);
        // Also register in official Minecraft Launcher's launcher_custom_skins.json!
        registerInOfficialLauncher(safe, png, slim);
        return dest;
    }

    /**
     * Uploads skin to Mojang Services API (Premium accounts) + syncs to Official Launcher + saves locally for Non-Premium!
     * Returns a clear status message in Spanish.
     */
    public static String applySkin(String customName, BufferedImage img, boolean slim) {
        try {
            byte[] png = LuminaSkinCompositor.toPngBytes(img);
            saveSkinLocally(customName, img, slim);

            Minecraft mc = Minecraft.getInstance();
            String token = (mc.getUser() != null) ? mc.getUser().getAccessToken() : null;
            if (token == null || token.isBlank() || token.equals("0") || token.length() < 20) {
                return "Guardada en Launcher y local (Modo No-Premium / Offline).";
            }

            // Multipart upload to official Mojang Services API
            String boundary = "----LuminaOptSkin" + UUID.randomUUID().toString().replace("-", "");
            ByteArrayOutputStream body = new ByteArrayOutputStream();
            String variant = slim ? "slim" : "classic";

            body.write(("--" + boundary + "\r\n").getBytes(StandardCharsets.UTF_8));
            body.write("Content-Disposition: form-data; name=\"variant\"\r\n\r\n".getBytes(StandardCharsets.UTF_8));
            body.write((variant + "\r\n").getBytes(StandardCharsets.UTF_8));

            body.write(("--" + boundary + "\r\n").getBytes(StandardCharsets.UTF_8));
            body.write("Content-Disposition: form-data; name=\"file\"; filename=\"skin.png\"\r\n".getBytes(StandardCharsets.UTF_8));
            body.write("Content-Type: image/png\r\n\r\n".getBytes(StandardCharsets.UTF_8));
            body.write(png);
            body.write(("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8));

            HttpRequest req = HttpRequest.newBuilder(URI.create("https://api.minecraftservices.com/minecraft/profile/skins"))
                    .header("Authorization", "Bearer " + token)
                    .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                    .header("User-Agent", UA)
                    .POST(HttpRequest.BodyPublishers.ofByteArray(body.toByteArray()))
                    .build();

            HttpResponse<String> resp = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() == 200 || resp.statusCode() == 204) {
                return "Skin aplicada a tu cuenta Premium y guardada en el Launcher!";
            }
            return "Guardada en Launcher (Mojang API HTTP " + resp.statusCode() + ").";
        } catch (Exception e) {
            return "Error aplicando skin: " + e.getMessage();
        }
    }

    /**
     * Adds/updates the skin entry in %APPDATA%\.minecraft\launcher_custom_skins.json
     * so it appears directly in the Official Minecraft Launcher with the user's custom name!
     */
    private static void registerInOfficialLauncher(String customName, byte[] pngBytes, boolean slim) {
        try {
            Path file = getGlobalMinecraftDir().resolve("launcher_custom_skins.json");
            String b64 = "data:image/png;base64," + Base64.getEncoder().encodeToString(pngBytes);
            String now = Instant.now().truncatedTo(ChronoUnit.MILLIS).toString();
            String id = "lumina_" + customName.toLowerCase().replaceAll("[^a-z0-9]", "_");
            String safeName = customName.replace("\"", "'");

            String newEntry = """
                        "%s" : {
                          "created" : "%s",
                          "id" : "%s",
                          "name" : "%s",
                          "skinImage" : "%s",
                          "slim" : %s,
                          "updated" : "%s"
                        }""".formatted(id, now, id, safeName, b64, slim, now);

            if (!Files.exists(file)) {
                String fresh = "{\n  \"customSkins\" : {\n" + newEntry + "\n  },\n  \"version\" : 1\n}\n";
                Files.writeString(file, fresh, StandardCharsets.UTF_8);
                return;
            }

            String existing = Files.readString(file, StandardCharsets.UTF_8);
            int csIdx = existing.indexOf("\"customSkins\"");
            int openBrace = (csIdx >= 0) ? existing.indexOf('{', csIdx) : -1;
            if (openBrace < 0) return;

            // Avoid duplicating exact same ID if already present
            if (existing.contains("\"" + id + "\"")) return;

            String after = existing.substring(openBrace + 1).trim();
            boolean hasExistingEntries = !after.startsWith("}");
            String insertion = "\n" + newEntry + (hasExistingEntries ? "," : "");
            String updated = existing.substring(0, openBrace + 1) + insertion + existing.substring(openBrace + 1);
            Files.writeString(file, updated, StandardCharsets.UTF_8);
        } catch (Exception ignored) {}
    }
}
