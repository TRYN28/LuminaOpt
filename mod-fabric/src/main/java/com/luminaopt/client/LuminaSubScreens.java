package com.luminaopt.client;

import com.luminaopt.lod.LuminaLodManager;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.PrioritizeChunkUpdates;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ParticleStatus;
import net.minecraft.world.entity.player.PlayerModelPart;

import java.util.List;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleFunction;
import java.util.function.Supplier;

/**
 * Complete OptiFine sub-screens (Detalles, Animaciones, Calidad, Rendimiento, Quick Info, Otro)
 * with EVERY option wired directly to real Minecraft 26.x Options, GLFW Window, and LuminaOpt Mixins!
 */
public final class LuminaSubScreens {
    private static final int[][] RESOLUTIONS = {
            {0, 0}, {1280, 720}, {1366, 768}, {1600, 900}, {1920, 1080}, {2560, 1440}
    };
    private static int resIdx = 0;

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
                Minecraft mc = Minecraft.getInstance();
                if (mc != null) {
                    mc.options.save();
                    mc.gui.setScreen(parent);
                }
            }
        };
    }

    private static String yn(boolean v) { return v ? "SÍ" : "NO"; }

    // ALL 18 options in "Configurar detalles." wired to real Minecraft 26.x Options & Mixins!
    public static Screen details(Screen parent, Options options, LuminaConfig cfg) {
        return grid("Configurar detalles.", parent, cfg, List.of(
                toggle(() -> "Nubes: " + options.getCloudStatus().name(), () -> {
                    CloudStatus[] vals = CloudStatus.values();
                    options.cloudStatus().set(vals[(options.getCloudStatus().ordinal() + 1) % vals.length]);
                }),
                slider(LuminaSlider.fromInt(cfg.cloudHeightPct, 0, 100),
                        v -> { int n = LuminaSlider.toInt(v, 0, 100); return "Altitud de nube: " + (n == 0 ? "NO" : n + "%"); },
                        v -> { cfg.cloudHeightPct = LuminaSlider.toInt(v, 0, 100); cfg.save(); }),
                // REAL Fast (opaque black background) vs Fancy (transparent cutout) leaves!
                toggle(() -> "Árboles: " + (Boolean.TRUE.equals(options.cutoutLeaves().get()) ? "Detallados" : "Rápidos"), () -> {
                    boolean fancy = !Boolean.TRUE.equals(options.cutoutLeaves().get());
                    options.cutoutLeaves().set(fancy);
                    cfg.treesQuality = fancy ? LuminaConfig.QualityLevel.FANCY : LuminaConfig.QualityLevel.FAST;
                    cfg.save();
                }),
                slider(LuminaSlider.fromInt(options.cloudRange().get(), 2, 128),
                        v -> "Distancia nubes: " + LuminaSlider.toInt(v, 2, 128) + " chunks",
                        v -> {
                            int c = LuminaSlider.toInt(v, 2, 128);
                            cfg.cloudDistance = c;
                            options.cloudRange().set(c);
                            cfg.save();
                        }),
                toggle(() -> "Cielo: " + yn(cfg.skyEnabled), () -> cfg.skyEnabled = !cfg.skyEnabled),
                toggle(() -> "Estrellas: " + yn(cfg.starsEnabled), () -> cfg.starsEnabled = !cfg.starsEnabled),
                toggle(() -> "Sol y luna: " + yn(cfg.sunMoonEnabled), () -> cfg.sunMoonEnabled = !cfg.sunMoonEnabled),
                slider(LuminaSlider.fromInt(options.weatherRadius().get(), 3, 10),
                        v -> "Radio del clima: " + LuminaSlider.toInt(v, 3, 10),
                        v -> {
                            int r = LuminaSlider.toInt(v, 3, 10);
                            cfg.weatherRadius = r;
                            options.weatherRadius().set(r);
                            cfg.save();
                        }),
                toggle(() -> "Neblina: " + cfg.fogQuality.label, () -> cfg.fogQuality = cfg.fogQuality.next()),
                slider(LuminaSlider.fromInt(cfg.fogStartTenths, 2, 8),
                        v -> "Distancia neblina: 0." + LuminaSlider.toInt(v, 2, 8),
                        v -> { cfg.fogStartTenths = LuminaSlider.toInt(v, 2, 8); cfg.save(); }),
                toggle(() -> "Mostrar capas: " + yn(cfg.showCapes), () -> {
                    cfg.showCapes = !cfg.showCapes;
                    options.setModelPart(PlayerModelPart.CAPE, cfg.showCapes);
                }),
                toggle(() -> "Item en mano: " + yn(cfg.heldItemTooltips), () -> cfg.heldItemTooltips = !cfg.heldItemTooltips),
                slider(LuminaSlider.fromInt((int) Math.round(options.chunkSectionFadeInTime().get() * 4.0), 0, 8),
                        v -> { int q = LuminaSlider.toInt(v, 0, 8); return "Difuminado chunks: " + (q == 0 ? "NO" : String.format("%.2fs", q * 0.25)); },
                        v -> {
                            int q = LuminaSlider.toInt(v, 0, 8);
                            cfg.chunkFadeMs = q * 250;
                            options.chunkSectionFadeInTime().set(q * 0.25);
                            cfg.save();
                        }),
                toggle(() -> "Colores pantanosos: " + yn(cfg.swampColors), () -> cfg.swampColors = !cfg.swampColors),
                toggle(() -> "Mostrar viñeta: " + yn(Boolean.TRUE.equals(options.vignette().get())), () -> {
                    boolean nv = !Boolean.TRUE.equals(options.vignette().get());
                    cfg.vignetteEnabled = nv;
                    options.vignette().set(nv);
                }),
                toggle(() -> "Alternate Blocks: " + yn(cfg.alternateBlocks), () -> cfg.alternateBlocks = !cfg.alternateBlocks),
                slider(LuminaSlider.fromInt((int) Math.round(options.entityDistanceScaling().get() * 100.0), 50, 500),
                        v -> "Distancia entidades: " + LuminaSlider.toInt(v, 50, 500) + " %",
                        v -> {
                            int pct = LuminaSlider.toInt(v, 50, 500);
                            cfg.entityDistancePct = pct;
                            options.entityDistanceScaling().set(pct / 100.0);
                            cfg.save();
                        }),
                slider(LuminaSlider.fromInt(options.biomeBlendRadius().get(), 0, 7),
                        v -> { int b = LuminaSlider.toInt(v, 0, 7); int sz = b * 2 + 1; return "Transición biomas: " + (b == 0 ? "NO" : sz + "x" + sz); },
                        v -> {
                            int b = LuminaSlider.toInt(v, 0, 7);
                            cfg.biomeBlend = b;
                            options.biomeBlendRadius().set(b);
                            cfg.save();
                        })
        ), null, null);
    }

    // ALL options in "Configurar calidad." wired to real Minecraft 26.x Options!
    public static Screen quality(Screen parent, Options options, LuminaConfig cfg) {
        int[] afSteps = {0, 2, 4, 8, 16};
        int[] aaSteps = {0, 2, 4, 6, 8, 12, 16};
        String[] mipTypes = {"Más cercano", "Lineal", "Bilineal", "Trilineal"};
        int curAfBit = Math.max(0, Math.min(4, options.maxAnisotropyBit().get()));
        int aaIdx = 0; for (int i = 0; i < aaSteps.length; i++) if (aaSteps[i] == cfg.antiAliasing) aaIdx = i;

        return grid("Configurar calidad.", parent, cfg, List.of(
                slider(LuminaSlider.fromInt(options.mipmapLevels().get(), 0, 4),
                        v -> { int m = LuminaSlider.toInt(v, 0, 4); return "Suavizado mipmap: " + (m == 0 ? "NO" : (m == 4 ? "Maximum" : m)); },
                        v -> {
                            int m = LuminaSlider.toInt(v, 0, 4);
                            cfg.mipmapLevel = m;
                            options.mipmapLevels().set(m);
                            cfg.save();
                        }),
                toggle(() -> "Tipo mipmap: " + mipTypes[cfg.mipmapType % mipTypes.length],
                        () -> cfg.mipmapType = (cfg.mipmapType + 1) % mipTypes.length),
                slider(LuminaSlider.fromInt(curAfBit, 0, 4),
                        v -> { int bit = LuminaSlider.toInt(v, 0, 4); int a = afSteps[bit]; return "Filtro anisotrópico: " + (a == 0 ? "NO" : "x" + a); },
                        v -> {
                            int bit = LuminaSlider.toInt(v, 0, 4);
                            cfg.anisotropicFilter = afSteps[bit];
                            options.maxAnisotropyBit().set(bit);
                            cfg.save();
                        }),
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
                slider(LuminaSlider.fromInt((int) Math.round(options.screenEffectScale().get() * 100.0), 0, 100),
                        v -> "Efectos distorsión: " + LuminaSlider.toInt(v, 0, 100) + " %",
                        v -> {
                            int pct = LuminaSlider.toInt(v, 0, 100);
                            cfg.distortionPct = pct;
                            options.screenEffectScale().set(pct / 100.0);
                            cfg.save();
                        }),
                slider(LuminaSlider.fromInt((int) Math.round(options.fovEffectScale().get() * 100.0), 0, 100),
                        v -> "Efectos de FOV: " + LuminaSlider.toInt(v, 0, 100) + " %",
                        v -> {
                            int pct = LuminaSlider.toInt(v, 0, 100);
                            cfg.fovEffectPct = pct;
                            options.fovEffectScale().set(pct / 100.0);
                            cfg.save();
                        })
        ), null, null);
    }

    // ALL 18 options in "Configuraciones de animaciones." wired to AnimationsParticleMixin + TextureAnimMixin + options.particles()!
    public static Screen animations(Screen parent, Options options, LuminaConfig cfg) {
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
                toggle(() -> "Partículas: " + pModes[options.particles().get().ordinal() % pModes.length], () -> {
                    ParticleStatus[] ps = ParticleStatus.values();
                    ParticleStatus next = ps[(options.particles().get().ordinal() + 1) % ps.length];
                    options.particles().set(next);
                    cfg.particlesMode = next.ordinal();
                })
        ), () -> {
            cfg.setAllAnimations(true);
            options.particles().set(ParticleStatus.ALL);
        }, () -> {
            cfg.setAllAnimations(false);
            options.particles().set(ParticleStatus.MINIMAL);
        });
    }

    // ALL 12 options in "Configuración del rendimiento." wired to real engines + PrioritizeChunkUpdates!
    public static Screen performance(Screen parent, Options options, LuminaConfig cfg) {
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
                toggle(() -> "Generar chunks: " + options.prioritizeChunkUpdates().get().name(), () -> {
                    PrioritizeChunkUpdates[] vals = PrioritizeChunkUpdates.values();
                    PrioritizeChunkUpdates next = vals[(options.prioritizeChunkUpdates().get().ordinal() + 1) % vals.length];
                    options.prioritizeChunkUpdates().set(next);
                    cfg.chunkBuilderAlways = (next == PrioritizeChunkUpdates.NEARBY);
                }),
                toggle(() -> "Occlusion Cull 3D: " + yn(cfg.occlusionCulling), () -> cfg.occlusionCulling = !cfg.occlusionCulling),
                slider(LuminaSlider.fromInt(cfg.lodChunkDistance, 16, 200),
                        v -> "LOD Cache: " + LuminaSlider.toInt(v, 16, 200) + " (" + LuminaLodManager.getCachedCount() + ")",
                        v -> { cfg.lodChunkDistance = LuminaSlider.toInt(v, 16, 200); cfg.save(); })
        ), null, null);
    }

    // ALL 18 options in "Quick Info Settings" wired to real QuickInfoHudMixin HUD!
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

    // "Otras configuraciones" with real Fullscreen, VSync, Window Resolution, Zoom, Weather, Lagometer!
    public static Screen other(Screen parent, Options options, LuminaConfig cfg) {
        return grid("Otras configuraciones", parent, cfg, List.of(
                toggle(() -> "Zoom (Tecla C): " + yn(cfg.zoomEnabled), () -> cfg.zoomEnabled = !cfg.zoomEnabled),
                toggle(() -> "Pantalla comp.: " + yn(Boolean.TRUE.equals(options.fullscreen().get())), () -> {
                    boolean nv = !Boolean.TRUE.equals(options.fullscreen().get());
                    options.fullscreen().set(nv);
                    Minecraft mc = Minecraft.getInstance();
                    if (mc != null && mc.getWindow() != null) {
                        mc.getWindow().setFullscreen(nv);
                        mc.getWindow().updateFullscreenIfChanged();
                    }
                }),
                toggle(() -> "VSync: " + yn(Boolean.TRUE.equals(options.enableVsync().get())), () -> {
                    boolean nv = !Boolean.TRUE.equals(options.enableVsync().get());
                    options.enableVsync().set(nv);
                }),
                toggle(() -> {
                    int[] r = RESOLUTIONS[resIdx % RESOLUTIONS.length];
                    return "Resolución: " + (r[0] == 0 ? "Actual" : (r[0] + "x" + r[1]));
                }, () -> {
                    resIdx = (resIdx + 1) % RESOLUTIONS.length;
                    int[] r = RESOLUTIONS[resIdx];
                    Minecraft mc = Minecraft.getInstance();
                    if (r[0] > 0 && mc != null && mc.getWindow() != null) {
                        mc.getWindow().setWidth(r[0]);
                        mc.getWindow().setHeight(r[1]);
                        mc.resizeGui();
                    }
                }),
                toggle(() -> "Clima: " + yn(cfg.weatherEnabled), () -> cfg.weatherEnabled = !cfg.weatherEnabled),
                toggle(() -> "Medidor de lag: " + yn(cfg.lagometer), () -> cfg.lagometer = !cfg.lagometer),
                toggle(() -> "Reducir FPS ausente: " + yn(cfg.dynamicFps), () -> cfg.dynamicFps = !cfg.dynamicFps),
                toggle(() -> "Reiniciar config.", () -> {
                    cfg.resetDefaults();
                    options.cutoutLeaves().set(true);
                    options.ambientOcclusion().set(true);
                    options.vignette().set(true);
                    options.particles().set(ParticleStatus.ALL);
                    options.mipmapLevels().set(4);
                    options.save();
                })
        ), null, null);
    }
}
