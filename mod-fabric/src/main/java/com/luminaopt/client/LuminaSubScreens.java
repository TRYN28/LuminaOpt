package com.luminaopt.client;

import com.luminaopt.lod.LuminaLodManager;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Options;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.function.BiFunction;
import java.util.function.Supplier;

/**
 * All 6 OptiFine-style sub-screens with real native Minecraft sliders (AbstractSliderButton)
 * matching OptiFine's Detalles, Calidad, Animaciones, Rendimiento, Quick Info, and Otro menus!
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

    private static WidgetFactory slider(double init, java.util.function.DoubleFunction<String> label,
                                        java.util.function.DoubleConsumer onApply) {
        return (x, y, rebuild) -> new LuminaSlider(x, y, 150, 20, init, label, onApply);
    }

    private static Screen grid(String title, Screen parent, LuminaConfig cfg, List<WidgetFactory> items,
                               Runnable enableAll, Runnable disableAll) {
        return new Screen(Component.literal(title)) {
            @Override
            protected void init() {
                int colL = this.width / 2 - 155;
                int colR = this.width / 2 + 5;
                int y = this.height / 6 - 10;
                int step = 22;

                Runnable rebuild = () -> { cfg.save(); this.rebuildWidgets(); };

                for (int i = 0; i < items.size(); i++) {
                    int x = (i % 2 == 0) ? colL : colR;
                    int row = i / 2;
                    this.addRenderableWidget(items.get(i).create(x, y + row * step, rebuild));
                }

                int bottomY = Math.min(this.height - 26, y + ((items.size() + 1) / 2) * step + 6);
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
                        v -> "Distancia de nubes: " + LuminaSlider.toInt(v, 2, 128) + " chunks",
                        v -> { cfg.cloudDistance = LuminaSlider.toInt(v, 2, 128); cfg.save(); }),
                toggle(() -> "Cielo: " + yn(cfg.skyEnabled), () -> cfg.skyEnabled = !cfg.skyEnabled),
                toggle(() -> "Estrellas: " + yn(cfg.starsEnabled), () -> cfg.starsEnabled = !cfg.starsEnabled),
                toggle(() -> "Sol y luna: " + yn(cfg.sunMoonEnabled), () -> cfg.sunMoonEnabled = !cfg.sunMoonEnabled),
                slider(LuminaSlider.fromInt(cfg.weatherRadius, 3, 10),
                        v -> "Radio del clima: " + LuminaSlider.toInt(v, 3, 10),
                        v -> { cfg.weatherRadius = LuminaSlider.toInt(v, 3, 10); cfg.save(); }),
                toggle(() -> "Neblina: " + cfg.fogQuality.label, () -> cfg.fogQuality = cfg.fogQuality.next()),
                toggle(() -> "Chapuzón agua: " + yn(cfg.waterSplashEffects), () -> cfg.waterSplashEffects = !cfg.waterSplashEffects),
                toggle(() -> "Mostrar capas: " + yn(cfg.showCapes), () -> cfg.showCapes = !cfg.showCapes),
                toggle(() -> "Espuma orillas: " + yn(cfg.shorelineFoam), () -> cfg.shorelineFoam = !cfg.shorelineFoam),
                slider(LuminaSlider.fromInt(cfg.chunkFadeMs / 250, 0, 8),
                        v -> { int q = LuminaSlider.toInt(v, 0, 8); return "Difuminado chunks: " + (q == 0 ? "NO" : String.format("%.2fs", q * 0.25)); },
                        v -> { cfg.chunkFadeMs = LuminaSlider.toInt(v, 0, 8) * 250; cfg.save(); }),
                toggle(() -> "Mostrar viñeta: " + yn(cfg.vignetteEnabled), () -> cfg.vignetteEnabled = !cfg.vignetteEnabled),
                slider(LuminaSlider.fromInt(cfg.entityDistancePct, 50, 500),
                        v -> "Distancia entidades: " + LuminaSlider.toInt(v, 50, 500) + " %",
                        v -> { cfg.entityDistancePct = LuminaSlider.toInt(v, 50, 500); cfg.save(); }),
                slider(LuminaSlider.fromInt(cfg.biomeBlend, 0, 7),
                        v -> { int b = LuminaSlider.toInt(v, 0, 7); int sz = b * 2 + 1; return "Transición biomas: " + (b == 0 ? "NO" : sz + "x" + sz); },
                        v -> { cfg.biomeBlend = LuminaSlider.toInt(v, 0, 7); cfg.save(); })
        ), null, null);
    }

    public static Screen quality(Screen parent, LuminaConfig cfg) {
        int[] afSteps = {0, 2, 4, 8, 16};
        int[] aaSteps = {0, 2, 4, 6, 8, 12, 16};
        int afIdx = 0; for (int i = 0; i < afSteps.length; i++) if (afSteps[i] == cfg.anisotropicFilter) afIdx = i;
        int aaIdx = 0; for (int i = 0; i < aaSteps.length; i++) if (aaSteps[i] == cfg.antiAliasing) aaIdx = i;

        return grid("Configurar calidad.", parent, cfg, List.of(
                slider(LuminaSlider.fromInt(cfg.mipmapLevel, 0, 4),
                        v -> { int m = LuminaSlider.toInt(v, 0, 4); return "Suavizado mipmap: " + (m == 0 ? "NO" : (m == 4 ? "Maximum" : m)); },
                        v -> { cfg.mipmapLevel = LuminaSlider.toInt(v, 0, 4); cfg.save(); }),
                toggle(() -> "Emissive Textures: " + yn(cfg.emissiveTextures), () -> cfg.emissiveTextures = !cfg.emissiveTextures),
                slider(LuminaSlider.fromInt(afIdx, 0, afSteps.length - 1),
                        v -> { int a = afSteps[LuminaSlider.toInt(v, 0, afSteps.length - 1)]; return "Filtro anisotrópico: " + (a == 0 ? "NO" : "x" + a); },
                        v -> { cfg.anisotropicFilter = afSteps[LuminaSlider.toInt(v, 0, afSteps.length - 1)]; cfg.save(); }),
                slider(LuminaSlider.fromInt(aaIdx, 0, aaSteps.length - 1),
                        v -> { int a = aaSteps[LuminaSlider.toInt(v, 0, aaSteps.length - 1)]; return "Anti-aliasing: " + (a == 0 ? "NO" : a); },
                        v -> { cfg.antiAliasing = aaSteps[LuminaSlider.toInt(v, 0, aaSteps.length - 1)]; cfg.save(); }),
                toggle(() -> "Mobs aleatorios: " + yn(cfg.randomMobs), () -> cfg.randomMobs = !cfg.randomMobs),
                toggle(() -> "Pasto bonito: " + yn(cfg.betterGrass), () -> cfg.betterGrass = !cfg.betterGrass),
                toggle(() -> "Mejora de nieve: " + yn(cfg.betterSnow), () -> cfg.betterSnow = !cfg.betterSnow),
                toggle(() -> "Fuentes pers.: " + yn(cfg.customFonts), () -> cfg.customFonts = !cfg.customFonts),
                toggle(() -> "Colores pers.: " + yn(cfg.customColors), () -> cfg.customColors = !cfg.customColors),
                toggle(() -> "Texturas conect.: " + yn(cfg.connectedTextures), () -> cfg.connectedTextures = !cfg.connectedTextures),
                toggle(() -> "Cielo pers.: " + yn(cfg.customSky), () -> cfg.customSky = !cfg.customSky),
                toggle(() -> "Objetos pers.: " + yn(cfg.customItems), () -> cfg.customItems = !cfg.customItems),
                slider(LuminaSlider.fromInt(cfg.distortionPct, 0, 100),
                        v -> "Efectos distorsión: " + LuminaSlider.toInt(v, 0, 100) + " %",
                        v -> { cfg.distortionPct = LuminaSlider.toInt(v, 0, 100); cfg.save(); }),
                slider(LuminaSlider.fromInt(cfg.fovEffectPct, 0, 100),
                        v -> "Efectos de FOV: " + LuminaSlider.toInt(v, 0, 100) + " %",
                        v -> { cfg.fovEffectPct = LuminaSlider.toInt(v, 0, 100); cfg.save(); })
        ), null, null);
    }

    public static Screen animations(Screen parent, LuminaConfig cfg) {
        return grid("Configuraciones de animaciones.", parent, cfg, List.of(
                toggle(() -> "Animación agua: " + yn(cfg.animWater), () -> cfg.animWater = !cfg.animWater),
                toggle(() -> "Animación lava: " + yn(cfg.animLava), () -> cfg.animLava = !cfg.animLava),
                toggle(() -> "Animación fuego: " + yn(cfg.animFire), () -> cfg.animFire = !cfg.animFire),
                toggle(() -> "Animación portal: " + yn(cfg.animPortal), () -> cfg.animPortal = !cfg.animPortal),
                toggle(() -> "Anim. redstone: " + yn(cfg.animRedstone), () -> cfg.animRedstone = !cfg.animRedstone),
                toggle(() -> "Anim. explosiones: " + yn(cfg.animExplosion), () -> cfg.animExplosion = !cfg.animExplosion),
                toggle(() -> "Animación humo: " + yn(cfg.animSmoke), () -> cfg.animSmoke = !cfg.animSmoke),
                toggle(() -> "Partículas agua: " + yn(cfg.animWaterParticles), () -> cfg.animWaterParticles = !cfg.animWaterParticles)
        ), () -> cfg.setAllAnimations(true), () -> cfg.setAllAnimations(false));
    }

    public static Screen performance(Screen parent, LuminaConfig cfg) {
        return grid("Configuración del rendimiento.", parent, cfg, List.of(
                toggle(() -> "Render Regions: " + yn(cfg.renderRegions), () -> cfg.renderRegions = !cfg.renderRegions),
                toggle(() -> "Renderizado rápido: " + yn(cfg.fastRender), () -> cfg.fastRender = !cfg.fastRender),
                toggle(() -> "Smart Animations: " + yn(cfg.smartAnimations), () -> cfg.smartAnimations = !cfg.smartAnimations),
                toggle(() -> "Matemática avanz.: " + yn(cfg.fastMath), () -> cfg.fastMath = !cfg.fastMath),
                toggle(() -> "Estabilizar FPS: " + yn(cfg.smoothFps), () -> cfg.smoothFps = !cfg.smoothFps),
                toggle(() -> "Occlusion Cull 3D: " + yn(cfg.occlusionCulling), () -> cfg.occlusionCulling = !cfg.occlusionCulling),
                toggle(() -> "Culling Partículas: " + yn(cfg.particleCulling), () -> cfg.particleCulling = !cfg.particleCulling),
                slider(LuminaSlider.fromInt(cfg.lodChunkDistance, 16, 200),
                        v -> "LOD Cache: " + LuminaSlider.toInt(v, 16, 200) + " (" + LuminaLodManager.getCachedCount() + ")",
                        v -> { cfg.lodChunkDistance = LuminaSlider.toInt(v, 16, 200); cfg.save(); })
        ), null, null);
    }

    public static Screen quickInfo(Screen parent, LuminaConfig cfg) {
        return grid("Quick Info Settings", parent, cfg, List.of(
                toggle(() -> "Quick Info: " + yn(cfg.quickInfoEnabled), () -> cfg.quickInfoEnabled = !cfg.quickInfoEnabled),
                toggle(() -> "Framerate: " + yn(cfg.qiFramerate), () -> cfg.qiFramerate = !cfg.qiFramerate),
                toggle(() -> "Rendered Chunks: " + yn(cfg.qiChunks), () -> cfg.qiChunks = !cfg.qiChunks),
                toggle(() -> "Rendered Entities: " + yn(cfg.qiEntities), () -> cfg.qiEntities = !cfg.qiEntities),
                toggle(() -> "Position: " + yn(cfg.qiPosition), () -> cfg.qiPosition = !cfg.qiPosition),
                toggle(() -> "Memory: " + yn(cfg.qiMemory), () -> cfg.qiMemory = !cfg.qiMemory)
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
