package com.luminaopt.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.VideoSettingsScreen;
import net.minecraft.network.chat.Component;

/**
 * Exact OptiFine-style "Opciones de gráficos" screen replacing Minecraft's VideoSettingsScreen.
 * 2-column native Minecraft button grid matching OptiFine's exact layout + sub-menus.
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

        // Row 1: Plantilla | Renderizado (hasta 200 chunks!)
        this.addRenderableWidget(Button.builder(
                Component.literal("Plantilla: " + cfg.preset.label),
                b -> {
                    cfg.preset = cfg.preset.next();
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
                    this.rebuildWidgets();
                }
        ).bounds(colL, y, 150, 20).build());

        this.addRenderableWidget(Button.builder(
                Component.literal("Renderizado: " + cfg.lodChunkDistance + " chunks"),
                b -> {
                    int[] steps = {8, 12, 16, 24, 32, 64, 96, 128, 160, 200};
                    int next = steps[0];
                    for (int s : steps) {
                        if (s > cfg.lodChunkDistance) { next = s; break; }
                    }
                    cfg.lodChunkDistance = next;
                    options.renderDistance().set(Math.min(32, next));
                    cfg.save();
                    b.setMessage(Component.literal("Renderizado: " + cfg.lodChunkDistance + " chunks"));
                }
        ).bounds(colR, y, 150, 20).build());

        // Row 2: Iluminación suave | Simulación
        boolean ao = Boolean.TRUE.equals(options.ambientOcclusion().get());
        this.addRenderableWidget(Button.builder(
                Component.literal("Iluminación suave: " + (ao ? "SÍ" : "NO")),
                b -> {
                    boolean nv = !Boolean.TRUE.equals(options.ambientOcclusion().get());
                    options.ambientOcclusion().set(nv);
                    b.setMessage(Component.literal("Iluminación suave: " + (nv ? "SÍ" : "NO")));
                }
        ).bounds(colL, y + step, 150, 20).build());

        int sim = options.simulationDistance().get();
        this.addRenderableWidget(Button.builder(
                Component.literal("Simulación: " + sim + " chunks"),
                b -> {
                    int[] steps = {5, 8, 10, 12, 16, 24, 32};
                    int cur = options.simulationDistance().get();
                    int next = steps[0];
                    for (int s : steps) { if (s > cur) { next = s; break; } }
                    options.simulationDistance().set(next);
                    b.setMessage(Component.literal("Simulación: " + next + " chunks"));
                }
        ).bounds(colR, y + step, 150, 20).build());

        // Row 3: Suavizado de iluminación | FPS máximos
        this.addRenderableWidget(Button.builder(
                Component.literal("Suavizado luz: " + cfg.smoothLightingLevel + "%"),
                b -> {
                    cfg.smoothLightingLevel = (cfg.smoothLightingLevel >= 100) ? 0 : (cfg.smoothLightingLevel + 25);
                    cfg.save();
                    b.setMessage(Component.literal("Suavizado luz: " + cfg.smoothLightingLevel + "%"));
                }
        ).bounds(colL, y + step * 2, 150, 20).build());

        int fps = options.framerateLimit().get();
        this.addRenderableWidget(Button.builder(
                Component.literal("FPS máximos: " + (fps >= 260 ? "Sin límite" : fps)),
                b -> {
                    int[] steps = {30, 60, 120, 144, 180, 240, 260};
                    int cur = options.framerateLimit().get();
                    int next = steps[0];
                    for (int s : steps) { if (s > cur) { next = s; break; } }
                    options.framerateLimit().set(next);
                    b.setMessage(Component.literal("FPS máximos: " + (next >= 260 ? "Sin límite" : next)));
                }
        ).bounds(colR, y + step * 2, 150, 20).build());

        // Row 4: Tamaño de interfaz | Sombras de entidades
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

        // Row 5: Brillo | Dynamic Lights (NO / Rápidos / Detallados)
        double gamma = options.gamma().get();
        this.addRenderableWidget(Button.builder(
                Component.literal("Brillo: " + (gamma <= 0.1 ? "Oscuro" : (gamma >= 0.9 ? "Claro" : Math.round(gamma * 100) + "%"))),
                b -> {
                    double cur = options.gamma().get();
                    double next = (cur >= 0.95) ? 0.0 : Math.min(1.0, cur + 0.25);
                    options.gamma().set(next);
                    b.setMessage(Component.literal("Brillo: " + (next <= 0.1 ? "Oscuro" : (next >= 0.9 ? "Claro" : Math.round(next * 100) + "%"))));
                }
        ).bounds(colL, y + step * 4, 150, 20).build());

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
                        this.minecraft.setScreenAndShow(new VideoSettingsScreen(this, this.minecraft, this.options));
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
        if (this.minecraft != null) this.minecraft.setScreenAndShow(screen);
    }

    @Override
    public void onClose() {
        cfg.save();
        options.save();
        if (this.minecraft != null) this.minecraft.setScreenAndShow(parent);
    }
}
