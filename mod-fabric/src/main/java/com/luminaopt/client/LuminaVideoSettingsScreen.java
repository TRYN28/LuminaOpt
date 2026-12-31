package com.luminaopt.client;

import net.minecraft.client.Options;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.VideoSettingsScreen;
import net.minecraft.network.chat.Component;

/**
 * Exact OptiFine-style "Opciones de gráficos" screen replacing Minecraft's VideoSettingsScreen.
 * Uses native Minecraft sliders (AbstractSliderButton) for Plantilla, Renderizado (2-200 chunks),
 * Simulación, Suavizado de iluminación (0-100%), FPS máximos, and Brillo — matching OptiFine 1:1!
 */
public final class LuminaVideoSettingsScreen extends Screen {
    public static boolean bypassRedirectOnce = false;

    private final Screen parent;
    private final Options options;
    private final LuminaConfig cfg;

    public LuminaVideoSettingsScreen(Screen parent, Options options) {
        super(Component.literal("Opciones de gráficos"));
        this.parent = parent;
        this.options = options;
        this.cfg = LuminaOptClient.getConfig();
    }

    @Override
    protected void init() {
        int colL = this.width / 2 - 155;
        int colR = this.width / 2 + 5;
        int y = this.height / 6 - 10;
        int step = 22;

        // Row 1: Plantilla (Slider) | Renderizado 2..200 chunks (Slider)
        LuminaConfig.Preset[] presets = LuminaConfig.Preset.values();
        this.addRenderableWidget(new LuminaSlider(
                colL, y, 150, 20,
                LuminaSlider.fromInt(cfg.preset.ordinal(), 0, presets.length - 1),
                v -> "Plantilla: " + presets[LuminaSlider.toInt(v, 0, presets.length - 1)].label,
                v -> {
                    cfg.preset = presets[LuminaSlider.toInt(v, 0, presets.length - 1)];
                    if (cfg.preset == LuminaConfig.Preset.FAST) {
                        cfg.treesQuality = LuminaConfig.QualityLevel.FAST;
                        cfg.fogQuality = LuminaConfig.QualityLevel.FAST;
                        cfg.dynamicLights = LuminaConfig.DynamicLightsMode.FAST;
                        cfg.particleCulling = true;
                        options.ambientOcclusion().set(false);
                    } else if (cfg.preset == LuminaConfig.Preset.FANCY) {
                        cfg.treesQuality = LuminaConfig.QualityLevel.FANCY;
                        cfg.fogQuality = LuminaConfig.QualityLevel.FANCY;
                        cfg.dynamicLights = LuminaConfig.DynamicLightsMode.FANCY;
                        cfg.particleCulling = false;
                        options.ambientOcclusion().set(true);
                    }
                    cfg.save();
                }
        ));

        this.addRenderableWidget(new LuminaSlider(
                colR, y, 150, 20,
                LuminaSlider.fromInt(cfg.lodChunkDistance, 2, 200),
                v -> "Renderizado: " + LuminaSlider.toInt(v, 2, 200) + " chunks",
                v -> {
                    int chunks = LuminaSlider.toInt(v, 2, 200);
                    cfg.lodChunkDistance = chunks;
                    options.renderDistance().set(Math.min(32, chunks));
                    cfg.save();
                }
        ));

        // Row 2: Iluminación suave (Toggle) | Simulación 5..32 chunks (Slider)
        boolean ao = Boolean.TRUE.equals(options.ambientOcclusion().get());
        this.addRenderableWidget(Button.builder(
                Component.literal("Iluminación suave: " + (ao ? "SÍ" : "NO")),
                b -> {
                    boolean nv = !Boolean.TRUE.equals(options.ambientOcclusion().get());
                    options.ambientOcclusion().set(nv);
                    b.setMessage(Component.literal("Iluminación suave: " + (nv ? "SÍ" : "NO")));
                }
        ).bounds(colL, y + step, 150, 20).build());

        this.addRenderableWidget(new LuminaSlider(
                colR, y + step, 150, 20,
                LuminaSlider.fromInt(options.simulationDistance().get(), 5, 32),
                v -> "Simulación: " + LuminaSlider.toInt(v, 5, 32) + " chunks",
                v -> options.simulationDistance().set(LuminaSlider.toInt(v, 5, 32))
        ));

        // Row 3: Suavizado de iluminación 0..100% (Slider) | FPS máximos 10..260 (Slider)
        this.addRenderableWidget(new LuminaSlider(
                colL, y + step * 2, 150, 20,
                LuminaSlider.fromInt(cfg.smoothLightingLevel, 0, 100),
                v -> "Suavizado de iluminación: " + LuminaSlider.toInt(v, 0, 100) + "%",
                v -> {
                    cfg.smoothLightingLevel = LuminaSlider.toInt(v, 0, 100);
                    cfg.save();
                }
        ));

        int curFps = options.framerateLimit().get();
        this.addRenderableWidget(new LuminaSlider(
                colR, y + step * 2, 150, 20,
                LuminaSlider.fromInt(curFps / 10, 1, 26),
                v -> {
                    int fpsVal = LuminaSlider.toInt(v, 1, 26) * 10;
                    return "FPS máximos: " + (fpsVal >= 260 ? "Sin límite" : fpsVal);
                },
                v -> options.framerateLimit().set(LuminaSlider.toInt(v, 1, 26) * 10)
        ));

        // Row 4: Tamaño de interfaz (Toggle) | Sombras de entidades (Toggle)
        int guiScale = options.guiScale().get();
        this.addRenderableWidget(Button.builder(
                Component.literal("Tamaño de interfaz: " + (guiScale == 0 ? "Auto" : guiScale)),
                b -> {
                    int next = (options.guiScale().get() + 1) % 5;
                    options.guiScale().set(next);
                    if (this.minecraft != null) this.minecraft.resizeGui();
                    this.rebuildWidgets();
                }
        ).bounds(colL, y + step * 3, 150, 20).build());

        boolean es = Boolean.TRUE.equals(options.entityShadows().get());
        this.addRenderableWidget(Button.builder(
                Component.literal("Sombras de entidades: " + (es ? "SÍ" : "NO")),
                b -> {
                    boolean nv = !Boolean.TRUE.equals(options.entityShadows().get());
                    options.entityShadows().set(nv);
                    b.setMessage(Component.literal("Sombras de entidades: " + (nv ? "SÍ" : "NO")));
                }
        ).bounds(colR, y + step * 3, 150, 20).build());

        // Row 5: Brillo (Slider) | Dynamic Lights (Toggle)
        this.addRenderableWidget(new LuminaSlider(
                colL, y + step * 4, 150, 20,
                options.gamma().get(),
                v -> {
                    int pct = (int) Math.round(v * 100.0);
                    if (pct <= 0) return "Brillo: Oscuro";
                    if (pct >= 100) return "Brillo: Claro";
                    return "Brillo: +" + pct + "%";
                },
                v -> options.gamma().set(v)
        ));

        this.addRenderableWidget(Button.builder(
                Component.literal("Dynamic Lights: " + cfg.dynamicLights.label),
                b -> {
                    cfg.dynamicLights = cfg.dynamicLights.next();
                    cfg.save();
                    b.setMessage(Component.literal("Dynamic Lights: " + cfg.dynamicLights.label));
                }
        ).bounds(colR, y + step * 4, 150, 20).build());

        // Row 6: Shaders... | Quick Info...
        this.addRenderableWidget(Button.builder(
                Component.literal("Shaders..."),
                b -> open(new LuminaShadersScreen(this, cfg))
        ).bounds(colL, y + step * 5, 150, 20).build());

        this.addRenderableWidget(Button.builder(
                Component.literal("Quick Info..."),
                b -> open(LuminaSubScreens.quickInfo(this, cfg))
        ).bounds(colR, y + step * 5, 150, 20).build());

        // Row 7: Detalles... | Calidad...
        this.addRenderableWidget(Button.builder(
                Component.literal("Detalles..."),
                b -> open(LuminaSubScreens.details(this, options, cfg))
        ).bounds(colL, y + step * 6, 150, 20).build());

        this.addRenderableWidget(Button.builder(
                Component.literal("Calidad..."),
                b -> open(LuminaSubScreens.quality(this, cfg))
        ).bounds(colR, y + step * 6, 150, 20).build());

        // Row 8: Animaciones... | Rendimiento...
        this.addRenderableWidget(Button.builder(
                Component.literal("Animaciones..."),
                b -> open(LuminaSubScreens.animations(this, cfg))
        ).bounds(colL, y + step * 7, 150, 20).build());

        this.addRenderableWidget(Button.builder(
                Component.literal("Rendimiento..."),
                b -> open(LuminaSubScreens.performance(this, cfg))
        ).bounds(colR, y + step * 7, 150, 20).build());

        // Row 9: Vanilla... (includes OpenGL/Vulkan API!) | Otro...
        this.addRenderableWidget(Button.builder(
                Component.literal("Vanilla..."),
                b -> {
                    if (this.minecraft != null) {
                        bypassRedirectOnce = true;
                        this.minecraft.gui.setScreen(new VideoSettingsScreen(this, this.minecraft, this.options));
                    }
                }
        ).bounds(colL, y + step * 8, 150, 20).build());

        this.addRenderableWidget(Button.builder(
                Component.literal("Otro..."),
                b -> open(LuminaSubScreens.other(this, cfg))
        ).bounds(colR, y + step * 8, 150, 20).build());

        // Bottom: Aceptar
        this.addRenderableWidget(Button.builder(
                Component.literal("Aceptar"),
                b -> onClose()
        ).bounds(this.width / 2 - 100, Math.min(this.height - 26, y + step * 9 + 4), 200, 20).build());
    }

    private void open(Screen screen) {
        if (this.minecraft != null) this.minecraft.gui.setScreen(screen);
    }

    @Override
    public void onClose() {
        cfg.save();
        options.save();
        if (this.minecraft != null) this.minecraft.gui.setScreen(parent);
    }
}
