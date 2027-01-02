package com.luminaopt.skin;

import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.awt.image.BufferedImage;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Native Minecraft 64x64 Skin Layer & Head/Body Editor:
 * - Independently erase Base (inner) or Overlay (outer "layout") on each of the 6 body parts:
 *   Cabeza, Torso, Brazo Der., Brazo Izq., Pierna Der., Pierna Izq.
 * - One-click: "Dejar solo Cabeza" (save reusable head), "Borrar solo Cabeza" (from NovaSkin/Skindex),
 *   and "Pegar Cabeza guardada" (graft any saved head onto this skin!).
 * - Save with custom name + Apply directly to Premium account & Official Launcher!
 */
public final class LuminaSkinEditorScreen extends Screen {
    private final Screen parent;
    private final BufferedImage originalImg;
    private BufferedImage workingImg;
    private final boolean slimModel;
    private String skinName;
    private int savedHeadIdx = 0;
    private String statusMsg = "Edita capas Base / Exterior o combina una cabeza guardada.";

    public LuminaSkinEditorScreen(Screen parent, String skinName, BufferedImage sourceImg, boolean slimModel) {
        super(Component.literal("Editor de Capas de Skin (Base + Layout)"));
        this.parent = parent;
        this.skinName = (skinName == null || skinName.isBlank()) ? "SkinEditada" : skinName;
        this.originalImg = LuminaSkinCompositor.copy(sourceImg);
        this.workingImg = LuminaSkinCompositor.copy(sourceImg);
        this.slimModel = slimModel;
    }

    @Override
    protected void init() {
        int colL = this.width / 2 - 190;
        int colM = this.width / 2 - 35;
        int colR = this.width / 2 + 120;
        int y = 24;

        // Top: Skin Name Box + Restaurar Original
        EditBox nameBox = new EditBox(this.font, colL, y, 220, 18, Component.literal("Nombre"));
        nameBox.setValue(skinName);
        nameBox.setResponder(s -> skinName = s);
        this.addRenderableWidget(nameBox);

        this.addRenderableWidget(Button.builder(Component.literal("Restaurar Original"), b -> {
            workingImg = LuminaSkinCompositor.copy(originalImg);
            statusMsg = "Skin restaurada a su estado original.";
            this.rebuildWidgets();
        }).bounds(colL + 226, y, 154, 18).build());

        // Rows 1..6: Erase Base Layer | Erase Overlay ("Layout") Layer for ALL 6 Body Parts!
        LuminaSkinCompositor.BodyPart[] parts = LuminaSkinCompositor.BodyPart.values();
        for (int i = 0; i < parts.length; i++) {
            LuminaSkinCompositor.BodyPart p = parts[i];
            int rowY = 50 + i * 21;

            this.addRenderableWidget(Button.builder(
                    Component.literal("Borrar Base: " + p.label),
                    b -> {
                        LuminaSkinCompositor.clearPartLayer(workingImg, p, false);
                        statusMsg = "Capa interna (Base) borrada en: " + p.label;
                        this.rebuildWidgets();
                    }
            ).bounds(colL, rowY, 150, 19).build());

            this.addRenderableWidget(Button.builder(
                    Component.literal("Borrar Capa Ext: " + p.label),
                    b -> {
                        LuminaSkinCompositor.clearPartLayer(workingImg, p, true);
                        statusMsg = "Capa exterior (Layout) borrada en: " + p.label;
                        this.rebuildWidgets();
                    }
            ).bounds(colM, rowY, 150, 19).build());
        }

        // Right column: Head Swap & Quick Actions!
        List<LuminaSkinService.SkinEntry> saved = LuminaSkinService.listSavedSkins("");
        String chosenHeadName = saved.isEmpty() ? "(Sin guardadas)" : saved.get(savedHeadIdx % saved.size()).name();

        this.addRenderableWidget(Button.builder(Component.literal("Dejar SOLO Cabeza"), b -> {
            LuminaSkinCompositor.keepOnlyHead(workingImg);
            statusMsg = "Todo borrado excepto la cabeza (Base + Exterior).";
            this.rebuildWidgets();
        }).bounds(colR, 50, 130, 19).build());

        this.addRenderableWidget(Button.builder(Component.literal("Borrar SOLO Cabeza"), b -> {
            LuminaSkinCompositor.eraseOnlyHead(workingImg);
            statusMsg = "Cabeza borrada. Ahora puedes pegar una cabeza guardada.";
            this.rebuildWidgets();
        }).bounds(colR, 71, 130, 19).build());

        this.addRenderableWidget(Button.builder(Component.literal("Cabeza: " + trim(chosenHeadName, 11)), b -> {
            if (!saved.isEmpty()) {
                savedHeadIdx = (savedHeadIdx + 1) % saved.size();
                this.rebuildWidgets();
            }
        }).bounds(colR, 92, 130, 19).build());

        this.addRenderableWidget(Button.builder(Component.literal("Pegar Cabeza Aquí"), b -> {
            if (saved.isEmpty()) {
                statusMsg = "Primero guarda una skin o cabeza en Mis Skins.";
                this.rebuildWidgets();
                return;
            }
            LuminaSkinService.SkinEntry headEntry = saved.get(savedHeadIdx % saved.size());
            try {
                BufferedImage headImg = LuminaSkinService.loadSkinImage(headEntry);
                LuminaSkinCompositor.pasteHeadFrom(workingImg, headImg);
                statusMsg = "Cabeza de '" + headEntry.name() + "' pegada en esta skin!";
            } catch (Exception ex) {
                statusMsg = "Error pegando cabeza: " + ex.getMessage();
            }
            this.rebuildWidgets();
        }).bounds(colR, 113, 130, 19).build());

        this.addRenderableWidget(Button.builder(Component.literal("Guardar (+Launcher)"), b -> {
            try {
                LuminaSkinService.saveSkinLocally(skinName, workingImg, slimModel);
                statusMsg = "Skin '" + skinName + "' guardada y sincronizada al Launcher!";
            } catch (Exception ex) {
                statusMsg = "Error: " + ex.getMessage();
            }
            this.rebuildWidgets();
        }).bounds(colR, 134, 130, 19).build());

        this.addRenderableWidget(Button.builder(Component.literal("Aplicar Skin Ahora"), b -> {
            statusMsg = "Subiendo skin editada...";
            this.rebuildWidgets();
            BufferedImage snap = LuminaSkinCompositor.copy(workingImg);
            String name = skinName;
            CompletableFuture.runAsync(() -> {
                String msg = LuminaSkinService.applySkin(name, snap, slimModel);
                if (this.minecraft != null) {
                    this.minecraft.execute(() -> { statusMsg = msg; this.rebuildWidgets(); });
                }
            });
        }).bounds(colR, 155, 130, 19).build());

        // Status bar & Back button
        int bottomY = this.height - 26;
        Button statusBtn = Button.builder(Component.literal(trim(statusMsg, 54)), b -> {}).bounds(colL, bottomY - 22, 440, 18).build();
        statusBtn.active = false;
        this.addRenderableWidget(statusBtn);

        this.addRenderableWidget(Button.builder(Component.literal("Volver"), b -> onClose())
                .bounds(this.width / 2 - 100, bottomY, 200, 20).build());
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
