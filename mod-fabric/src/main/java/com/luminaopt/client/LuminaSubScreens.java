package com.luminaopt.client;

import com.luminaopt.lod.LuminaLodManager;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Options;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleFunction;
import java.util.function.Supplier;

/**
 * Complete OptiFine sub-screens (Detalles, Animaciones, Calidad, Rendimiento, Quick Info, Otro)
 * with ALL options from OptiFine's menus + automatic responsive layout so nothing is ever cut off!
 */
public final class LuminaSubScreens {
    private LuminaSubScreens() {}

    @FunctionalInterface
    private interface WidgetFactory {
        AbstractWidget create(int x, int y, Runnable rebuild);
    }

    private static WidgetFactory toggle(Supplier<String> label, Runnable onPress) {
        return (x, y, rebuild) -> Button.builder(Component.literal(label.get()), b -> {
            onPress.run();
            rebuild.run();
        }).bounds(x, y, 150, 20).build();
    }

    private static WidgetFactory slider(double init, DoubleFunction<String> label, DoubleConsumer onApply) {
        return (x, y, rebuild) -> new LuminaSlider(x, y, 150, 20, init, label, onApply);
    }

    private static Screen grid(String title, Screen parent, LuminaConfig cfg, List<WidgetFactory> items,
                               Runnable enableAll, Runnable disableAll) {
        return new Screen(Component.literal(title)) {
            private int page = 0;

            @Override
            protected void init() {
                int colL = this.width / 2 - 155;
                int colR = this.width / 2 + 5;
                int topY = 24;
                int step = 21;
                int bottomY = this.height - 26;

                int maxRowsPerPage = Math.max(5, (bottomY - topY - 4) / step);
                int itemsPerPage = maxRowsPerPage * 2;
                int totalPages = Math.max(1, (items.size() + itemsPerPage - 1) / itemsPerPage);
                page = Math.max(0, Math.min(page, totalPages - 1));

                Runnable rebuild = () -> { cfg.save(); this.rebuildWidgets(); };

                int start = page * itemsPerPage;
                int end = Math.min(items.size(), start + itemsPerPage);
                for (int i = start; i < end; i++) {
                    int local = i - start;
                    int x = (local % 2 == 0) ? colL : colR;
                    int row = local / 2;
                    this.addRenderableWidget(items.get(i).create(x, topY + row * step, rebuild));
                }

                if (totalPages > 1) {
                    this.addRenderableWidget(Button.builder(Component.literal("◄"), b -> {
                        if (page > 0) { page--; this.rebuildWidgets(); }
                    }).bounds(colL - 26, bottomY, 22, 20).build());
                    this.addRenderableWidget(Button.builder(Component.literal("►"), b -> {
                        if (page < totalPages - 1) { page++; this.rebuildWidgets(); }
                    }).bounds(colR + 154, bottomY, 22, 20).build());
                }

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
                if (this.minecraft != null) this.minecraft.gui.setScreen(parent);
            }
        };
    }

    private static String yn(boolean v) { return v ? "SÍ" : "NO"; }

    // ALL 18 options matching Screenshot 2 (Configurar detalles.)
    public static Screen details(Screen parent, Options options, LuminaConfig cfg) {
        return grid("Configurar detalles.", parent, cfg, List.of(
                toggle(() -> "Nubes: " + options.getCloudStatus().name(), () -> {
                    CloudStatus[] vals = CloudStatus.values();
                    options.cloudStatus().set(vals[(options.getCloudStatus().ordinal() + 1) % vals.length]);
                }),
                slider(LuminaSlider.fromInt(cfg.cloudHeightPct, 0, 100),
                        v -> { int n = LuminaSlider.toInt(v, 0, 100); return "Altitud de nube: " + (n == 0 ? "NO" : n + "%"); },
                        v -> { cfg.cloudHeightPct = LuminaSlider.toInt(v, 0, 100); cfg.save(); }),
                toggle(() -> "Árboles: " + cfg.treesQuality.label, () -> cfg.treesQuality = cfg.treesQuality.next()),
                slider(LuminaSlider.fromInt(cfg.cloudDistance, 2, 128),
                        v -> "Distancia nubes: " + LuminaSlider.toInt(v, 2, 128) + " chunks",
                        v -> { cfg.cloudDistance = LuminaSlider.toInt(v, 2, 128); cfg.save(); }),
                toggle(() -> "Cielo: " + yn(cfg.skyEnabled), () -> cfg.skyEnabled = !cfg.skyEnabled),
                toggle(() -> "Estrellas: " + yn(cfg.starsEnabled), () -> cfg.starsEnabled = !cfg.starsEnabled),
                toggle(() -> "Sol y luna: " + yn(cfg.sunMoonEnabled), () -> cfg.sunMoonEnabled = !cfg.sunMoonEnabled),
                slider(LuminaSlider.fromInt(cfg.weatherRadius, 3, 10),
                        v -> "Radio del clima: " + LuminaSlider.toInt(v, 3, 10),
                        v -> { cfg.weatherRadius = LuminaSlider.toInt(v, 3, 10); cfg.save(); }),
                toggle(() -> "Neblina: " + cfg.fogQuality.label, () -> cfg.fogQuality = cfg.fogQuality.next()),
                slider(LuminaSlider.fromInt(cfg.fogStartTenths, 2, 8),
                        v -> "Distancia neblina: 0." + LuminaSlider.toInt(v, 2, 8),
                        v -> { cfg.fogStartTenths = LuminaSlider.toInt(v, 2, 8); cfg.save(); }),
                toggle(() -> "Mostrar capas: " + yn(cfg.showCapes), () -> cfg.showCapes = !cfg.showCapes),
                toggle(() -> "Item en mano: " + yn(cfg.heldItemTooltips), () -> cfg.heldItemTooltips = !cfg.heldItemTooltips),
                slider(LuminaSlider.fromInt(cfg.chunkFadeMs / 250, 0, 8),
                        v -> { int q = LuminaSlider.toInt(v, 0, 8); return "Difuminado chunks: " + (q == 0 ? "NO" : String.format("%.2fs", q * 0.25)); },
                        v -> { cfg.chunkFadeMs = LuminaSlider.toInt(v, 0, 8) * 250; cfg.save(); }),
                toggle(() -> "Colores pantanosos: " + yn(cfg.swampColors), () -> cfg.swampColors = !cfg.swampColors),
                toggle(() -> "Mostrar viñeta: " + yn(cfg.vignetteEnabled), () -> cfg.vignetteEnabled = !cfg.vignetteEnabled),
                toggle(() -> "Alternate Blocks: " + yn(cfg.alternateBlocks), () -> cfg.alternateBlocks = !cfg.alternateBlocks),
                slider(LuminaSlider.fromInt(cfg.entityDistancePct, 50, 500),
                        v -> "Distancia entidades: " + LuminaSlider.toInt(v, 50, 500) + " %",
                        v -> { cfg.entityDistancePct = LuminaSlider.toInt(v, 50, 500); cfg.save(); }),
                slider(LuminaSlider.fromInt(cfg.biomeBlend, 0, 7),
                        v -> { int b = LuminaSlider.toInt(v, 0, 7); int sz = b * 2 + 1; return "Transición biomas: " + (b == 0 ? "NO" : sz + "x" + sz); },
                        v -> { cfg.biomeBlend = LuminaSlider.toInt(v, 0, 7); cfg.save(); })
        ), null, null);
    }

    // ALL 18 options matching Screenshot 6 (Configurar calidad.)
    public static Screen quality(Screen parent, LuminaConfig cfg) {
        int[] afSteps = {0, 2, 4, 8, 16};
        int[] aaSteps = {0, 2, 4, 6, 8, 12, 16};
        String[] mipTypes = {"Más cercano", "Lineal", "Bilineal", "Trilineal"};
        int afIdx = 0; for (int i = 0; i < afSteps.length; i++) if (afSteps[i] == cfg.anisotropicFilter) afIdx = i;
        int aaIdx = 0; for (int i = 0; i < aaSteps.length; i++) if (aaSteps[i] == cfg.antiAliasing) aaIdx = i;

        return grid("Configurar calidad.", parent, cfg, List.of(
                slider(LuminaSlider.fromInt(cfg.mipmapLevel, 0, 4),
                        v -> { int m = LuminaSlider.toInt(v, 0, 4); return "Suavizado mipmap: " + (m == 0 ? "NO" : (m == 4 ? "Maximum" : m)); },
                        v -> { cfg.mipmapLevel = LuminaSlider.toInt(v, 0, 4); cfg.save(); }),
                toggle(() -> "Tipo mipmap: " + mipTypes[cfg.mipmapType % mipTypes.length],
                        () -> cfg.mipmapType = (cfg.mipmapType + 1) % mipTypes.length),
                slider(LuminaSlider.fromInt(afIdx, 0, afSteps.length - 1),
                        v -> { int a = afSteps[LuminaSlider.toInt(v, 0, afSteps.length - 1)]; return "Filtro anisotrópico: " + (a == 0 ? "NO" : "x" + a); },
                        v -> { cfg.anisotropicFilter = afSteps[LuminaSlider.toInt(v, 0, afSteps.length - 1)]; cfg.save(); }),
                slider(LuminaSlider.fromInt(aaIdx, 0, aaSteps.length - 1),
                        v -> { int a = aaSteps[LuminaSlider.toInt(v, 0, aaSteps.length - 1)]; return "Anti-aliasing: " + (a == 0 ? "NO" : a); },
                        v -> { cfg.antiAliasing = aaSteps[LuminaSlider.toInt(v, 0, aaSteps.length - 1)]; cfg.save(); }),
                toggle(() -> "Emissive Textures: " + yn(cfg.emissiveTextures), () -> cfg.emissiveTextures = !cfg.emissiveTextures),
                toggle(() -> "Mobs aleatorios: " + yn(cfg.randomMobs), () -> cfg.randomMobs = !cfg.randomMobs),
                toggle(() -> "Pasto bonito: " + yn(cfg.betterGrass), () -> cfg.betterGrass = !cfg.betterGrass),
                toggle(() -> "Mejora de nieve: " + yn(cfg.betterSnow), () -> cfg.betterSnow = !cfg.betterSnow),
                toggle(() -> "Fuentes pers.: " + yn(cfg.customFonts), () -> cfg.customFonts = !cfg.customFonts),
                toggle(() -> "Colores pers.: " + yn(cfg.customColors), () -> cfg.customColors = !cfg.customColors),
                toggle(() -> "Texturas conect.: " + yn(cfg.connectedTextures), () -> cfg.connectedTextures = !cfg.connectedTextures),
                toggle(() -> "Texturas naturales: " + yn(cfg.naturalTextures), () -> cfg.naturalTextures = !cfg.naturalTextures),
                toggle(() -> "Cielo pers.: " + yn(cfg.customSky), () -> cfg.customSky = !cfg.customSky),
                toggle(() -> "Objetos pers.: " + yn(cfg.customItems), () -> cfg.customItems = !cfg.customItems),
                toggle(() -> "Custom Entity Mod: " + yn(cfg.customEntityModels), () -> cfg.customEntityModels = !cfg.customEntityModels),
                toggle(() -> "Custom GUIs: " + yn(cfg.customGuis), () -> cfg.customGuis = !cfg.customGuis),
                toggle(() -> "Iluminación por color: " + yn(cfg.coloredLights), () -> cfg.coloredLights = !cfg.coloredLights),
                toggle(() -> "Chapuzón agua: " + yn(cfg.waterSplashEffects), () -> cfg.waterSplashEffects = !cfg.waterSplashEffects),
                slider(LuminaSlider.fromInt(cfg.distortionPct, 0, 100),
                        v -> "Efectos distorsión: " + LuminaSlider.toInt(v, 0, 100) + " %",
                        v -> { cfg.distortionPct = LuminaSlider.toInt(v, 0, 100); cfg.save(); }),
                slider(LuminaSlider.fromInt(cfg.fovEffectPct, 0, 100),
                        v -> "Efectos de FOV: " + LuminaSlider.toInt(v, 0, 100) + " %",
                        v -> { cfg.fovEffectPct = LuminaSlider.toInt(v, 0, 100); cfg.save(); })
        ), null, null);
    }

    // ALL 18 options matching Screenshot 3 (Configuraciones de animaciones.)
    public static Screen animations(Screen parent, LuminaConfig cfg) {
        String[] pModes = {"Todas", "Reducidas", "Mínimas"};
        return grid("Configuraciones de animaciones.", parent, cfg, List.of(
                toggle(() -> "Animación de agua: " + yn(cfg.animWater), () -> cfg.animWater = !cfg.animWater),
                toggle(() -> "Animación de lava: " + yn(cfg.animLava), () -> cfg.animLava = !cfg.animLava),
                toggle(() -> "Animación de fuego: " + yn(cfg.animFire), () -> cfg.animFire = !cfg.animFire),
                toggle(() -> "Animación portal: " + yn(cfg.animPortal), () -> cfg.animPortal = !cfg.animPortal),
                toggle(() -> "Anim. redstone: " + yn(cfg.animRedstone), () -> cfg.animRedstone = !cfg.animRedstone),
                toggle(() -> "Anim. explosiones: " + yn(cfg.animExplosion), () -> cfg.animExplosion = !cfg.animExplosion),
                toggle(() -> "Animación llamas: " + yn(cfg.animFlame), () -> cfg.animFlame = !cfg.animFlame),
                toggle(() -> "Animación de humo: " + yn(cfg.animSmoke), () -> cfg.animSmoke = !cfg.animSmoke),
                toggle(() -> "Partículas del Fin: " + yn(cfg.animVoidParticles), () -> cfg.animVoidParticles = !cfg.animVoidParticles),
                toggle(() -> "Partículas de agua: " + yn(cfg.animWaterParticles), () -> cfg.animWaterParticles = !cfg.animWaterParticles),
                toggle(() -> "Salpicadura lluvia: " + yn(cfg.animRainSplash), () -> cfg.animRainSplash = !cfg.animRainSplash),
                toggle(() -> "Partículas portal: " + yn(cfg.animPortalParticles), () -> cfg.animPortalParticles = !cfg.animPortalParticles),
                toggle(() -> "Partículas pociones: " + yn(cfg.animPotionParticles), () -> cfg.animPotionParticles = !cfg.animPotionParticles),
                toggle(() -> "Goteo agua y lava: " + yn(cfg.animDripping), () -> cfg.animDripping = !cfg.animDripping),
                toggle(() -> "Anim. del terreno: " + yn(cfg.animTerrain), () -> cfg.animTerrain = !cfg.animTerrain),
                toggle(() -> "Anim. de texturas: " + yn(cfg.animTextures), () -> cfg.animTextures = !cfg.animTextures),
                toggle(() -> "Partículas cohetes: " + yn(cfg.animFirework), () -> cfg.animFirework = !cfg.animFirework),
                toggle(() -> "Partículas: " + pModes[cfg.particlesMode % pModes.length],
                        () -> cfg.particlesMode = (cfg.particlesMode + 1) % pModes.length)
        ), () -> cfg.setAllAnimations(true), () -> cfg.setAllAnimations(false));
    }

    // ALL 12 options matching Screenshot 7 (Configuración del rendimiento.)
    public static Screen performance(Screen parent, LuminaConfig cfg) {
        return grid("Configuración del rendimiento.", parent, cfg, List.of(
                toggle(() -> "Render Regions: " + yn(cfg.renderRegions), () -> cfg.renderRegions = !cfg.renderRegions),
                toggle(() -> "Renderizado rápido: " + yn(cfg.fastRender), () -> cfg.fastRender = !cfg.fastRender),
                toggle(() -> "Smart Animations: " + yn(cfg.smartAnimations), () -> cfg.smartAnimations = !cfg.smartAnimations),
                toggle(() -> "Matemática avanz.: " + yn(cfg.fastMath), () -> cfg.fastMath = !cfg.fastMath),
                toggle(() -> "Estabilizar FPS: " + yn(cfg.smoothFps), () -> cfg.smoothFps = !cfg.smoothFps),
                toggle(() -> "Carga ágil: " + yn(cfg.smoothWorld), () -> cfg.smoothWorld = !cfg.smoothWorld),
                slider(LuminaSlider.fromInt(cfg.chunkUpdates, 1, 5),
                        v -> "Actualiz. chunks: " + LuminaSlider.toInt(v, 1, 5),
                        v -> { cfg.chunkUpdates = LuminaSlider.toInt(v, 1, 5); cfg.save(); }),
                toggle(() -> "Actualiz. dinámicas: " + yn(cfg.dynamicUpdates), () -> cfg.dynamicUpdates = !cfg.dynamicUpdates),
                toggle(() -> "Carga retardada: " + yn(cfg.lazyChunkLoading), () -> cfg.lazyChunkLoading = !cfg.lazyChunkLoading),
                toggle(() -> "Generar chunks: " + (cfg.chunkBuilderAlways ? "Siempre" : "Por defecto"),
                        () -> cfg.chunkBuilderAlways = !cfg.chunkBuilderAlways),
                toggle(() -> "Occlusion Cull 3D: " + yn(cfg.occlusionCulling), () -> cfg.occlusionCulling = !cfg.occlusionCulling),
                slider(LuminaSlider.fromInt(cfg.lodChunkDistance, 16, 200),
                        v -> "LOD Cache: " + LuminaSlider.toInt(v, 16, 200) + " (" + LuminaLodManager.getCachedCount() + ")",
                        v -> { cfg.lodChunkDistance = LuminaSlider.toInt(v, 16, 200); cfg.save(); })
        ), null, null);
    }

    // ALL 18 options matching Screenshot 5 (Quick Info Settings)
    public static Screen quickInfo(Screen parent, LuminaConfig cfg) {
        return grid("Quick Info Settings", parent, cfg, List.of(
                toggle(() -> "Quick Info: " + yn(cfg.quickInfoEnabled), () -> cfg.quickInfoEnabled = !cfg.quickInfoEnabled),
                toggle(() -> "Framerate: " + yn(cfg.qiFramerate), () -> cfg.qiFramerate = !cfg.qiFramerate),
                toggle(() -> "Rendered Chunks: " + yn(cfg.qiChunks), () -> cfg.qiChunks = !cfg.qiChunks),
                toggle(() -> "Rendered Entities: " + yn(cfg.qiEntities), () -> cfg.qiEntities = !cfg.qiEntities),
                toggle(() -> "Rendered Particles: " + yn(cfg.qiParticles), () -> cfg.qiParticles = !cfg.qiParticles),
                toggle(() -> "Chunk Updates: " + yn(cfg.qiChunkUpdates), () -> cfg.qiChunkUpdates = !cfg.qiChunkUpdates),
                toggle(() -> "GPU Load: " + yn(cfg.qiGpuLoad), () -> cfg.qiGpuLoad = !cfg.qiGpuLoad),
                toggle(() -> "Position: " + yn(cfg.qiPosition), () -> cfg.qiPosition = !cfg.qiPosition),
                toggle(() -> "Biome: " + yn(cfg.qiBiome), () -> cfg.qiBiome = !cfg.qiBiome),
                toggle(() -> "Facing: " + yn(cfg.qiFacing), () -> cfg.qiFacing = !cfg.qiFacing),
                toggle(() -> "Light: " + yn(cfg.qiLight), () -> cfg.qiLight = !cfg.qiLight),
                toggle(() -> "Memory: " + yn(cfg.qiMemory), () -> cfg.qiMemory = !cfg.qiMemory),
                toggle(() -> "Native Memory: " + yn(cfg.qiNativeMemory), () -> cfg.qiNativeMemory = !cfg.qiNativeMemory),
                toggle(() -> "Target Block: " + yn(cfg.qiTargetBlock), () -> cfg.qiTargetBlock = !cfg.qiTargetBlock),
                toggle(() -> "Target Fluid: " + yn(cfg.qiTargetFluid), () -> cfg.qiTargetFluid = !cfg.qiTargetFluid),
                toggle(() -> "Target Entity: " + yn(cfg.qiTargetEntity), () -> cfg.qiTargetEntity = !cfg.qiTargetEntity),
                toggle(() -> "Background: " + yn(cfg.qiBackground), () -> cfg.qiBackground = !cfg.qiBackground),
                toggle(() -> "Chapuzón agua: " + yn(cfg.waterSplashEffects), () -> cfg.waterSplashEffects = !cfg.waterSplashEffects)
        ), () -> cfg.setAllQuickInfo(true), () -> cfg.setAllQuickInfo(false));
    }

    public static Screen other(Screen parent, LuminaConfig cfg) {
        return grid("Otras configuraciones", parent, cfg, List.of(
                toggle(() -> "Zoom (Tecla C): " + yn(cfg.zoomEnabled), () -> cfg.zoomEnabled = !cfg.zoomEnabled),
                toggle(() -> "Medidor de lag: " + yn(cfg.lagometer), () -> cfg.lagometer = !cfg.lagometer),
                toggle(() -> "Clima: " + yn(cfg.weatherEnabled), () -> cfg.weatherEnabled = !cfg.weatherEnabled),
                toggle(() -> "Reducir FPS ausente: " + yn(cfg.dynamicFps), () -> cfg.dynamicFps = !cfg.dynamicFps),
                toggle(() -> "Reiniciar config.", cfg::resetDefaults)
        ), null, null);
    }
}
