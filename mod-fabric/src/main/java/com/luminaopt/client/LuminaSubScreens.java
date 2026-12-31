package com.luminaopt.client;

import com.luminaopt.lod.LuminaLodManager;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Options;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.function.Supplier;

/**
 * All 6 OptiFine-style sub-screens (Detalles, Calidad, Animaciones, Rendimiento, Quick Info, Otro)
 * built with 100% native Minecraft buttons.
 */
public final class LuminaSubScreens {
    private LuminaSubScreens() {}

    private record Entry(Supplier<String> label, Runnable onPress) {}

    private static Screen grid(String title, Screen parent, LuminaConfig cfg, List<Entry> entries, Runnable enableAll, Runnable disableAll) {
        return new Screen(Component.literal(title)) {
            @Override
            protected void init() {
                int colL = this.width / 2 - 155;
                int colR = this.width / 2 + 5;
                int y = this.height / 6 - 6;
                int step = 22;

                for (int i = 0; i < entries.size(); i++) {
                    Entry e = entries.get(i);
                    int x = (i % 2 == 0) ? colL : colR;
                    int row = i / 2;
                    this.addRenderableWidget(Button.builder(
                            Component.literal(e.label.get()),
                            btn -> {
                                e.onPress.run();
                                cfg.save();
                                this.rebuildWidgets();
                            }
                    ).bounds(x, y + row * step, 150, 20).build());
                }

                int bottomY = Math.min(this.height - 28, y + ((entries.size() + 1) / 2) * step + 8);
                if (enableAll != null && disableAll != null) {
                    this.addRenderableWidget(Button.builder(Component.literal("Activar todo"), b -> {
                        enableAll.run(); cfg.save(); this.rebuildWidgets();
                    }).bounds(colL, bottomY, 72, 20).build());
                    this.addRenderableWidget(Button.builder(Component.literal("Desactivar"), b -> {
                        disableAll.run(); cfg.save(); this.rebuildWidgets();
                    }).bounds(colL + 78, bottomY, 72, 20).build());
                    this.addRenderableWidget(Button.builder(Component.literal("Aceptar"), b -> onClose())
                            .bounds(colR, bottomY, 150, 20).build());
                } else {
                    this.addRenderableWidget(Button.builder(Component.literal("Aceptar"), b -> onClose())
                            .bounds(this.width / 2 - 100, bottomY, 200, 20).build());
                }
            }

            @Override
            public void onClose() {
                cfg.save();
                if (this.minecraft != null) this.minecraft.setScreenAndShow(parent);
            }
        };
    }

    private static String yn(boolean v) { return v ? "SÍ" : "NO"; }

    public static Screen details(Screen parent, Options options, LuminaConfig cfg) {
        return grid("Configurar detalles.", parent, cfg, List.of(
                new Entry(() -> "Nubes: " + options.getCloudStatus().name(), () -> {
                    CloudStatus[] vals = CloudStatus.values();
                    CloudStatus cur = options.getCloudStatus();
                    options.cloudStatus().set(vals[(cur.ordinal() + 1) % vals.length]);
                }),
                new Entry(() -> "Árboles: " + cfg.treesQuality.label, () -> cfg.treesQuality = cfg.treesQuality.next()),
                new Entry(() -> "Cielo: " + yn(cfg.skyEnabled), () -> cfg.skyEnabled = !cfg.skyEnabled),
                new Entry(() -> "Estrellas: " + yn(cfg.starsEnabled), () -> cfg.starsEnabled = !cfg.starsEnabled),
                new Entry(() -> "Sol y luna: " + yn(cfg.sunMoonEnabled), () -> cfg.sunMoonEnabled = !cfg.sunMoonEnabled),
                new Entry(() -> "Neblina: " + cfg.fogQuality.label, () -> cfg.fogQuality = cfg.fogQuality.next()),
                new Entry(() -> "Mostrar capas: " + yn(cfg.showCapes), () -> cfg.showCapes = !cfg.showCapes),
                new Entry(() -> "Mostrar viñeta: " + yn(cfg.vignetteEnabled), () -> cfg.vignetteEnabled = !cfg.vignetteEnabled),
                new Entry(() -> "Chapuzón agua: " + yn(cfg.waterSplashEffects), () -> cfg.waterSplashEffects = !cfg.waterSplashEffects),
                new Entry(() -> "Espuma orillas: " + yn(cfg.shorelineFoam), () -> cfg.shorelineFoam = !cfg.shorelineFoam)
        ), null, null);
    }

    public static Screen quality(Screen parent, LuminaConfig cfg) {
        return grid("Configurar calidad.", parent, cfg, List.of(
                new Entry(() -> "Emissive Textures: " + yn(cfg.emissiveTextures), () -> cfg.emissiveTextures = !cfg.emissiveTextures),
                new Entry(() -> "Mobs aleatorios: " + yn(cfg.randomMobs), () -> cfg.randomMobs = !cfg.randomMobs),
                new Entry(() -> "Pasto bonito: " + yn(cfg.betterGrass), () -> cfg.betterGrass = !cfg.betterGrass),
                new Entry(() -> "Mejora de nieve: " + yn(cfg.betterSnow), () -> cfg.betterSnow = !cfg.betterSnow),
                new Entry(() -> "Fuentes pers.: " + yn(cfg.customFonts), () -> cfg.customFonts = !cfg.customFonts),
                new Entry(() -> "Colores pers.: " + yn(cfg.customColors), () -> cfg.customColors = !cfg.customColors),
                new Entry(() -> "Texturas conect.: " + yn(cfg.connectedTextures), () -> cfg.connectedTextures = !cfg.connectedTextures),
                new Entry(() -> "Cielo pers.: " + yn(cfg.customSky), () -> cfg.customSky = !cfg.customSky),
                new Entry(() -> "Objetos pers.: " + yn(cfg.customItems), () -> cfg.customItems = !cfg.customItems),
                new Entry(() -> "Custom Entity Mod: " + yn(cfg.customEntityModels), () -> cfg.customEntityModels = !cfg.customEntityModels)
        ), null, null);
    }

    public static Screen animations(Screen parent, LuminaConfig cfg) {
        return grid("Configuraciones de animaciones.", parent, cfg, List.of(
                new Entry(() -> "Animación agua: " + yn(cfg.animWater), () -> cfg.animWater = !cfg.animWater),
                new Entry(() -> "Animación lava: " + yn(cfg.animLava), () -> cfg.animLava = !cfg.animLava),
                new Entry(() -> "Animación fuego: " + yn(cfg.animFire), () -> cfg.animFire = !cfg.animFire),
                new Entry(() -> "Animación portal: " + yn(cfg.animPortal), () -> cfg.animPortal = !cfg.animPortal),
                new Entry(() -> "Anim. redstone: " + yn(cfg.animRedstone), () -> cfg.animRedstone = !cfg.animRedstone),
                new Entry(() -> "Anim. explosiones: " + yn(cfg.animExplosion), () -> cfg.animExplosion = !cfg.animExplosion),
                new Entry(() -> "Animación humo: " + yn(cfg.animSmoke), () -> cfg.animSmoke = !cfg.animSmoke),
                new Entry(() -> "Partículas agua: " + yn(cfg.animWaterParticles), () -> cfg.animWaterParticles = !cfg.animWaterParticles)
        ), () -> cfg.setAllAnimations(true), () -> cfg.setAllAnimations(false));
    }

    public static Screen performance(Screen parent, LuminaConfig cfg) {
        return grid("Configuración del rendimiento.", parent, cfg, List.of(
                new Entry(() -> "Render Regions: " + yn(cfg.renderRegions), () -> cfg.renderRegions = !cfg.renderRegions),
                new Entry(() -> "Renderizado rápido: " + yn(cfg.fastRender), () -> cfg.fastRender = !cfg.fastRender),
                new Entry(() -> "Smart Animations: " + yn(cfg.smartAnimations), () -> cfg.smartAnimations = !cfg.smartAnimations),
                new Entry(() -> "Matemática avanz.: " + yn(cfg.fastMath), () -> cfg.fastMath = !cfg.fastMath),
                new Entry(() -> "Estabilizar FPS: " + yn(cfg.smoothFps), () -> cfg.smoothFps = !cfg.smoothFps),
                new Entry(() -> "Occlusion Cull 3D: " + yn(cfg.occlusionCulling), () -> cfg.occlusionCulling = !cfg.occlusionCulling),
                new Entry(() -> "Culling Partículas: " + yn(cfg.particleCulling), () -> cfg.particleCulling = !cfg.particleCulling),
                new Entry(() -> "LOD Cache: " + cfg.lodChunkDistance + " (" + LuminaLodManager.getCachedCount() + ")", () -> {
                    cfg.lodChunkDistance = (cfg.lodChunkDistance >= 200) ? 32 : Math.min(200, cfg.lodChunkDistance + 32);
                })
        ), null, null);
    }

    public static Screen quickInfo(Screen parent, LuminaConfig cfg) {
        return grid("Quick Info Settings", parent, cfg, List.of(
                new Entry(() -> "Quick Info: " + yn(cfg.quickInfoEnabled), () -> cfg.quickInfoEnabled = !cfg.quickInfoEnabled),
                new Entry(() -> "Framerate: " + yn(cfg.qiFramerate), () -> cfg.qiFramerate = !cfg.qiFramerate),
                new Entry(() -> "Rendered Chunks: " + yn(cfg.qiChunks), () -> cfg.qiChunks = !cfg.qiChunks),
                new Entry(() -> "Rendered Entities: " + yn(cfg.qiEntities), () -> cfg.qiEntities = !cfg.qiEntities),
                new Entry(() -> "Position: " + yn(cfg.qiPosition), () -> cfg.qiPosition = !cfg.qiPosition),
                new Entry(() -> "Memory: " + yn(cfg.qiMemory), () -> cfg.qiMemory = !cfg.qiMemory)
        ), () -> cfg.setAllQuickInfo(true), () -> cfg.setAllQuickInfo(false));
    }

    public static Screen other(Screen parent, LuminaConfig cfg) {
        return grid("Otras configuraciones", parent, cfg, List.of(
                new Entry(() -> "Medidor de lag: " + yn(cfg.lagometer), () -> cfg.lagometer = !cfg.lagometer),
                new Entry(() -> "Clima: " + yn(cfg.weatherEnabled), () -> cfg.weatherEnabled = !cfg.weatherEnabled),
                new Entry(() -> "Reducir FPS ausente: " + yn(cfg.dynamicFps), () -> cfg.dynamicFps = !cfg.dynamicFps),
                new Entry(() -> "Reiniciar config.", cfg::resetDefaults)
        ), null, null);
    }
}
