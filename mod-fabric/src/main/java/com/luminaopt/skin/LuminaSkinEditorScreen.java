package com.luminaopt.skin;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.awt.image.BufferedImage;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Native Minecraft Multi-Layer Priority Skin Editor (Skindex / Nova Skin style):
 * - Left: Live animated 3D preview (Walk / Still toggle, 360 drag rotation, Steve 4px & Alex 3px).
 * - Center: Stackable Layer System where TOP layer (index 0) ALWAYS has highest priority!
 *   Move layers UP (▲) / DOWN (▼), toggle visibility (ON/OFF), add layers (Saved skins, Steve, Alex), or remove layers.
 * - Right: Edit Base (inner) / Layout (outer overlay) / Both for all 6 body parts on the selected layer,
 *   plus 1-click "Dejar SOLO Cabeza", "Borrar SOLO Cabeza", and "Restaurar Capa".
 */
public final class LuminaSkinEditorScreen extends Screen {
    private static final int VISIBLE_LAYERS = 4;

    // Cross-version bridge: Minecraft 26.1-26.3 calls 4-arg extractRenderState(g, mx, my, pt),
    // while Minecraft 26.4+ calls 1-arg extractRenderState(g).
    private static final MethodHandle SUPER_EXTRACT_4ARG = resolveSuperExtract4Arg();

    private static MethodHandle resolveSuperExtract4Arg() {
        try {
            return MethodHandles.lookup().findSpecial(
                    Screen.class,
                    "extractRenderState",
                    MethodType.methodType(void.class, GuiGraphicsExtractor.class, int.class, int.class, float.class),
                    LuminaSkinEditorScreen.class
            );
        } catch (Throwable ignored) {
            return null;
        }
    }

    private enum EditTarget {
        BASE("Base (Int.)"),
        OVERLAY("Layout (Ext.)"),
        BOTH("Base + Layout");

        final String label;
        EditTarget(String label) { this.label = label; }
        EditTarget next() {
            EditTarget[] v = values();
            return v[(ordinal() + 1) % v.length];
        }
    }

    private final Screen parent;
    private final LuminaSkinPreview3D preview = new LuminaSkinPreview3D();
    private final List<LuminaSkinCompositor.SkinLayer> layers = new ArrayList<>();

    private int activeLayerIdx = 0;
    private int layerScroll = 0;
    private int addSourceIdx = 0;
    private EditTarget editTarget = EditTarget.BOTH;
    private boolean slimModel;
    private String skinName;
    private BufferedImage composedPreview;
    private String statusMsg = "Las capas más arriba tienen prioridad. Arrastra el modelo para rotar.";

    public LuminaSkinEditorScreen(Screen parent, String skinName, BufferedImage sourceImg, boolean slimModel) {
        super(Component.literal("LuminaOpt — Editor de Capas de Skin"));
        this.parent = parent;
        this.skinName = (skinName == null || skinName.isBlank()) ? "SkinEditada" : skinName;
        this.slimModel = slimModel;
        this.layers.add(new LuminaSkinCompositor.SkinLayer(this.skinName, sourceImg));
        recompose();
    }

    private void recompose() {
        this.composedPreview = LuminaSkinCompositor.composeLayers(layers);
    }

    private LuminaSkinCompositor.SkinLayer activeLayer() {
        if (layers.isEmpty()) return null;
        activeLayerIdx = Math.max(0, Math.min(activeLayerIdx, layers.size() - 1));
        return layers.get(activeLayerIdx);
    }

    private List<String> getAddSourceLabels(List<LuminaSkinService.SkinEntry> saved) {
        List<String> out = new ArrayList<>();
        out.add("Steve");
        out.add("Alex");
        for (LuminaSkinService.SkinEntry e : saved) {
            out.add(e.name());
        }
        return out;
    }

    @Override
    protected void init() {
        int leftX = this.width / 2 - 202;
        int centerX = leftX + 118;
        int rightX = leftX + 266;

        // Top Bar: Name + Model + Save + Apply
        EditBox nameBox = new EditBox(this.font, leftX, 14, 146, 18, Component.literal("Nombre"));
        nameBox.setValue(skinName);
        nameBox.setResponder(s -> skinName = s);
        this.addRenderableWidget(nameBox);

        this.addRenderableWidget(Button.builder(
                Component.literal(slimModel ? "Mod: Alex" : "Mod: Steve"),
                b -> { slimModel = !slimModel; this.rebuildWidgets(); }
        ).bounds(leftX + 150, 14, 84, 18).build());

        this.addRenderableWidget(Button.builder(
                Component.literal("Guardar"),
                b -> saveComposed()
        ).bounds(leftX + 238, 14, 82, 18).build());

        this.addRenderableWidget(Button.builder(
                Component.literal("Aplicar"),
                b -> applyComposedAsync()
        ).bounds(leftX + 324, 14, 80, 18).build());

        // Left Column (under 3D Preview): Walk/Still + Rotate 90 + Base/Layout visibility toggles
        this.addRenderableWidget(Button.builder(
                Component.literal(preview.isWalking() ? "Caminar" : "Quieto"),
                b -> { preview.toggleWalking(); this.rebuildWidgets(); }
        ).bounds(leftX, 165, 55, 15).build());

        this.addRenderableWidget(Button.builder(
                Component.literal("⟳ 90°"),
                b -> preview.rotateYaw(90.0f)
        ).bounds(leftX + 57, 165, 55, 15).build());

        this.addRenderableWidget(Button.builder(
                Component.literal("Base:" + (preview.isShowBase() ? "SÍ" : "NO")),
                b -> { preview.toggleShowBase(); this.rebuildWidgets(); }
        ).bounds(leftX, 182, 55, 15).build());

        this.addRenderableWidget(Button.builder(
                Component.literal("Lay:" + (preview.isShowOverlay() ? "SÍ" : "NO")),
                b -> { preview.toggleShowOverlay(); this.rebuildWidgets(); }
        ).bounds(leftX + 57, 182, 55, 15).build());

        // Center Column: Priority Layer Stack (Top = Highest Priority!)
        int maxScroll = Math.max(0, layers.size() - VISIBLE_LAYERS);
        layerScroll = Math.max(0, Math.min(layerScroll, maxScroll));

        for (int i = 0; i < VISIBLE_LAYERS; i++) {
            int idx = layerScroll + i;
            if (idx >= layers.size()) break;
            LuminaSkinCompositor.SkinLayer layer = layers.get(idx);
            boolean sel = (idx == activeLayerIdx);
            String vis = layer.visible ? "[ON]" : "[OFF]";
            String text = (sel ? "►" : "") + (idx + 1) + "." + vis + " " + trim(layer.name, 9);
            final int fIdx = idx;
            this.addRenderableWidget(Button.builder(Component.literal(text), b -> {
                activeLayerIdx = fIdx;
                statusMsg = "Capa #" + (fIdx + 1) + " seleccionada (" + layer.name + ")";
                this.rebuildWidgets();
            }).bounds(centerX, 50 + i * 20, 142, 18).build());
        }

        // Move Layer UP (higher priority) | Move Layer DOWN (lower priority)
        this.addRenderableWidget(Button.builder(Component.literal("▲ Subir"), b -> {
            if (activeLayerIdx > 0) {
                LuminaSkinCompositor.SkinLayer cur = layers.remove(activeLayerIdx);
                activeLayerIdx--;
                layers.add(activeLayerIdx, cur);
                recompose();
                statusMsg = "Prioridad subida: '" + cur.name + "' ahora está en posición #" + (activeLayerIdx + 1);
                this.rebuildWidgets();
            }
        }).bounds(centerX, 132, 69, 16).build());

        this.addRenderableWidget(Button.builder(Component.literal("▼ Bajar"), b -> {
            if (activeLayerIdx < layers.size() - 1) {
                LuminaSkinCompositor.SkinLayer cur = layers.remove(activeLayerIdx);
                activeLayerIdx++;
                layers.add(activeLayerIdx, cur);
                recompose();
                statusMsg = "Prioridad bajada: '" + cur.name + "' ahora está en posición #" + (activeLayerIdx + 1);
                this.rebuildWidgets();
            }
        }).bounds(centerX + 73, 132, 69, 16).build());

        // Toggle visibility | Remove layer
        LuminaSkinCompositor.SkinLayer active = activeLayer();
        this.addRenderableWidget(Button.builder(
                Component.literal("Ver: " + (active != null && active.visible ? "SÍ" : "NO")),
                b -> {
                    LuminaSkinCompositor.SkinLayer l = activeLayer();
                    if (l != null) {
                        l.visible = !l.visible;
                        recompose();
                        this.rebuildWidgets();
                    }
                }
        ).bounds(centerX, 150, 69, 16).build());

        this.addRenderableWidget(Button.builder(Component.literal("Quitar"), b -> {
            if (layers.size() > 1) {
                String removed = layers.remove(activeLayerIdx).name;
                activeLayerIdx = Math.max(0, Math.min(activeLayerIdx, layers.size() - 1));
                recompose();
                statusMsg = "Capa '" + removed + "' eliminada.";
                this.rebuildWidgets();
            } else {
                statusMsg = "Debe quedar al menos 1 capa activa.";
            }
        }).bounds(centerX + 73, 150, 69, 16).build());

        // Add new layer on TOP (highest priority!)
        List<LuminaSkinService.SkinEntry> saved = LuminaSkinService.listSavedSkins("");
        List<String> srcLabels = getAddSourceLabels(saved);
        String srcName = srcLabels.get(addSourceIdx % srcLabels.size());

        this.addRenderableWidget(Button.builder(Component.literal("Src: " + trim(srcName, 9)), b -> {
            addSourceIdx = (addSourceIdx + 1) % srcLabels.size();
            this.rebuildWidgets();
        }).bounds(centerX, 168, 92, 16).build());

        this.addRenderableWidget(Button.builder(Component.literal("+Capa"), b -> {
            addLayerFromSource(saved);
        }).bounds(centerX + 95, 168, 47, 16).build());

        // Right Column: Edit Active Layer (Base / Layout / Both) for all 6 body parts
        this.addRenderableWidget(Button.builder(
                Component.literal("Borrar: " + editTarget.label),
                b -> { editTarget = editTarget.next(); this.rebuildWidgets(); }
        ).bounds(rightX, 38, 138, 17).build());

        LuminaSkinCompositor.BodyPart[] parts = LuminaSkinCompositor.BodyPart.values();
        String[] shortNames = { "Cabeza", "Torso", "Brazo D.", "Brazo I.", "Pierna D.", "Pierna I." };
        for (int i = 0; i < parts.length; i++) {
            LuminaSkinCompositor.BodyPart part = parts[i];
            int bx = rightX + (i % 2) * 71;
            int by = 58 + (i / 2) * 20;
            this.addRenderableWidget(Button.builder(Component.literal(shortNames[i]), b -> {
                erasePartOnActive(part);
            }).bounds(bx, by, 67, 18).build());
        }

        this.addRenderableWidget(Button.builder(Component.literal("Dejar SOLO Cabeza"), b -> {
            LuminaSkinCompositor.SkinLayer l = activeLayer();
            if (l != null) {
                LuminaSkinCompositor.keepOnlyHead(l.image);
                recompose();
                statusMsg = "Capa '" + l.name + "': solo se conserva la Cabeza.";
            }
        }).bounds(rightX, 120, 138, 17).build());

        this.addRenderableWidget(Button.builder(Component.literal("Borrar SOLO Cabeza"), b -> {
            LuminaSkinCompositor.SkinLayer l = activeLayer();
            if (l != null) {
                LuminaSkinCompositor.eraseOnlyHead(l.image);
                recompose();
                statusMsg = "Capa '" + l.name + "': Cabeza borrada (deja ver la capa inferior).";
            }
        }).bounds(rightX, 139, 138, 17).build());

        this.addRenderableWidget(Button.builder(Component.literal("Restaurar Capa"), b -> {
            LuminaSkinCompositor.SkinLayer l = activeLayer();
            if (l != null) {
                l.image = LuminaSkinCompositor.copy(l.original);
                recompose();
                statusMsg = "Capa '" + l.name + "' restaurada.";
            }
        }).bounds(rightX, 158, 138, 17).build());

        // Bottom: Back button
        this.addRenderableWidget(Button.builder(Component.literal("Volver"), b -> onClose())
                .bounds(this.width / 2 - 70, this.height - 22, 140, 18).build());
    }

    // Minecraft 26.4 / 26.4.1 render entrypoint
    @Override
    public void extractRenderState(GuiGraphicsExtractor g) {
        super.extractRenderState(g);
        renderPreviewAndOverlay(g);
    }

    // Minecraft 26.1 / 26.2 / 26.3 render entrypoint
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        if (SUPER_EXTRACT_4ARG != null) {
            try {
                SUPER_EXTRACT_4ARG.invoke(this, g, mouseX, mouseY, partialTick);
            } catch (Throwable ignored) {}
        }
        renderPreviewAndOverlay(g);
    }

    private void renderPreviewAndOverlay(GuiGraphicsExtractor g) {
        int leftX = this.width / 2 - 202;
        int centerX = leftX + 118;

        // 3D Live Preview of the composited Layer Stack
        preview.render(g, composedPreview, slimModel, leftX, 38, 112, 126);

        // Layer stack header
        g.centeredText(this.font, "Capas (Arriba=Prioridad)", centerX + 71, 39, 0xFFFFD866);

        // Status text
        g.centeredText(this.font, trim(statusMsg, 68), this.width / 2, this.height - 34, 0xFFE0E0E0);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (preview.onMouseClicked(event.x(), event.y())) {
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        preview.onMouseReleased();
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        if (preview.onMouseDragged(dragX, dragY)) {
            return true;
        }
        return super.mouseDragged(event, dragX, dragY);
    }

    private void erasePartOnActive(LuminaSkinCompositor.BodyPart part) {
        LuminaSkinCompositor.SkinLayer l = activeLayer();
        if (l == null) return;
        if (editTarget == EditTarget.BASE || editTarget == EditTarget.BOTH) {
            LuminaSkinCompositor.clearPartLayer(l.image, part, false);
        }
        if (editTarget == EditTarget.OVERLAY || editTarget == EditTarget.BOTH) {
            LuminaSkinCompositor.clearPartLayer(l.image, part, true);
        }
        recompose();
        statusMsg = "Borrado " + part.label + " (" + editTarget.label + ") en '" + l.name + "'.";
    }

    private void addLayerFromSource(List<LuminaSkinService.SkinEntry> saved) {
        int total = 2 + saved.size();
        int idx = addSourceIdx % total;
        try {
            String name;
            BufferedImage img;
            if (idx == 0) {
                name = "Steve";
                img = LuminaSkinCompositor.loadDefaultSkin(false);
            } else if (idx == 1) {
                name = "Alex";
                img = LuminaSkinCompositor.loadDefaultSkin(true);
            } else {
                LuminaSkinService.SkinEntry entry = saved.get(idx - 2);
                name = entry.name();
                img = LuminaSkinService.loadSkinImage(entry);
            }
            // Insert at index 0 -> TOP LAYER (HIGHEST PRIORITY)!
            layers.add(0, new LuminaSkinCompositor.SkinLayer(name, img));
            activeLayerIdx = 0;
            layerScroll = 0;
            recompose();
            statusMsg = "Capa '" + name + "' añadida ARRIBA (máxima prioridad).";
            this.rebuildWidgets();
        } catch (Exception ex) {
            statusMsg = "Error añadiendo capa: " + ex.getMessage();
        }
    }

    private void saveComposed() {
        try {
            BufferedImage flat = LuminaSkinCompositor.composeLayers(layers);
            LuminaSkinService.saveSkinLocally(skinName, flat, slimModel);
            statusMsg = "Skin '" + skinName + "' fusionada, guardada y añadida al Launcher!";
        } catch (Exception ex) {
            statusMsg = "Error guardando: " + ex.getMessage();
        }
    }

    private void applyComposedAsync() {
        statusMsg = "Subiendo skin fusionada...";
        BufferedImage flat = LuminaSkinCompositor.composeLayers(layers);
        String name = skinName;
        boolean slim = slimModel;
        CompletableFuture.runAsync(() -> {
            String msg = LuminaSkinService.applySkin(name, flat, slim);
            if (this.minecraft != null) {
                this.minecraft.execute(() -> statusMsg = msg);
            }
        });
    }

    private static String trim(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max - 2) + "..";
    }

    @Override
    public void onClose() {
        if (this.minecraft != null) this.minecraft.gui.setScreen(parent);
    }
}
