package com.luminaopt.skin;

import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Native Minecraft Skin Browser & Manager Screen (accessible from Personalizar aspecto...):
 * - Search skins by name/tag across: Mis Skins Guardadas, Jugador (Mojang), Nova Skin, Skindex
 * - Select any skin from the scrollable list
 * - Save with custom name (also syncs to Official Launcher!)
 * - Open in the 64x64 Layer & Head/Body Editor
 * - Apply directly to Premium account (Mojang API) & Launcher!
 */
public final class LuminaSkinManagerScreen extends Screen {
    private static final int VISIBLE_ROWS = 5;

    private final Screen parent;
    private LuminaSkinService.Provider provider = LuminaSkinService.Provider.SAVED;
    private List<LuminaSkinService.SkinEntry> results = new ArrayList<>();
    private int selectedIdx = -1;
    private int scrollOffset = 0;
    private boolean slimModel = false;
    private String searchText = "";
    private String saveNameText = "MiSkin";
    private String statusMsg = "Elige proveedor, busca o edita tus skins.";

    private EditBox searchBox;
    private EditBox saveNameBox;

    public LuminaSkinManagerScreen(Screen parent) {
        super(Component.literal("LuminaOpt — Gestor de Skins"));
        this.parent = parent;
        this.results = LuminaSkinService.listSavedSkins("");
    }

    @Override
    protected void init() {
        int leftX = this.width / 2 - 190;
        int rightX = this.width / 2 + 25;

        // Top row: Search Box + Provider Cycle + Search Button
        this.searchBox = new EditBox(this.font, leftX, 24, 150, 18, Component.literal("Buscar skin"));
        this.searchBox.setValue(searchText);
        this.searchBox.setResponder(s -> searchText = s);
        this.addRenderableWidget(this.searchBox);

        this.addRenderableWidget(Button.builder(
                Component.literal(provider.label),
                b -> {
                    provider = provider.next();
                    if (provider == LuminaSkinService.Provider.SAVED) {
                        results = LuminaSkinService.listSavedSkins(searchText);
                        selectedIdx = results.isEmpty() ? -1 : 0;
                        scrollOffset = 0;
                    }
                    this.rebuildWidgets();
                }
        ).bounds(leftX + 154, 24, 130, 18).build());

        this.addRenderableWidget(Button.builder(
                Component.literal("Buscar"),
                b -> runSearchAsync()
        ).bounds(leftX + 288, 24, 92, 18).build());

        // Left: Clickable Skin Results List
        int listY = 50;
        int maxScroll = Math.max(0, results.size() - VISIBLE_ROWS);
        scrollOffset = Math.max(0, Math.min(scrollOffset, maxScroll));

        for (int i = 0; i < VISIBLE_ROWS; i++) {
            int idx = scrollOffset + i;
            if (idx >= results.size()) break;
            LuminaSkinService.SkinEntry entry = results.get(idx);
            boolean sel = (idx == selectedIdx);
            String label = sel ? ("► " + trim(entry.name(), 22) + " ◄") : trim(entry.name(), 26);
            final int fIdx = idx;
            this.addRenderableWidget(Button.builder(Component.literal(label), b -> {
                selectedIdx = fIdx;
                saveNameText = entry.name().replaceAll("[^a-zA-Z0-9_\\- ]", "").trim();
                this.rebuildWidgets();
            }).bounds(leftX, listY + i * 22, 205, 20).build());
        }

        if (results.size() > VISIBLE_ROWS) {
            this.addRenderableWidget(Button.builder(Component.literal("▲"), b -> {
                if (scrollOffset > 0) { scrollOffset--; this.rebuildWidgets(); }
            }).bounds(leftX, listY + VISIBLE_ROWS * 22 + 2, 100, 16).build());
            this.addRenderableWidget(Button.builder(Component.literal("▼"), b -> {
                if (scrollOffset < maxScroll) { scrollOffset++; this.rebuildWidgets(); }
            }).bounds(leftX + 105, listY + VISIBLE_ROWS * 22 + 2, 100, 16).build());
        }

        // Right: Save Name + Model (Steve/Alex) + Actions (Edit / Apply / Save)
        this.saveNameBox = new EditBox(this.font, rightX, listY, 165, 18, Component.literal("Nombre para guardar"));
        this.saveNameBox.setValue(saveNameText);
        this.saveNameBox.setResponder(s -> saveNameText = s);
        this.addRenderableWidget(this.saveNameBox);

        this.addRenderableWidget(Button.builder(
                Component.literal("Modelo: " + (slimModel ? "Alex (Slim)" : "Steve (Clásico)")),
                b -> { slimModel = !slimModel; this.rebuildWidgets(); }
        ).bounds(rightX, listY + 24, 165, 20).build());

        this.addRenderableWidget(Button.builder(
                Component.literal("Editar Capas / Cabeza..."),
                b -> openSelectedInEditor()
        ).bounds(rightX, listY + 48, 165, 20).build());

        this.addRenderableWidget(Button.builder(
                Component.literal("Guardar Skin (+Launcher)"),
                b -> saveSelectedAsync()
        ).bounds(rightX, listY + 72, 165, 20).build());

        this.addRenderableWidget(Button.builder(
                Component.literal("Aplicar Skin Ahora"),
                b -> applySelectedAsync()
        ).bounds(rightX, listY + 96, 165, 20).build());

        // Status indicator button (inactive info bar) + Aceptar
        int bottomY = this.height - 28;
        Button statusBtn = Button.builder(Component.literal(trim(statusMsg, 44)), b -> {}).bounds(leftX, bottomY - 24, 380, 18).build();
        statusBtn.active = false;
        this.addRenderableWidget(statusBtn);

        this.addRenderableWidget(Button.builder(
                Component.literal("Volver"),
                b -> onClose()
        ).bounds(this.width / 2 - 100, bottomY, 200, 20).build());
    }

    private void runSearchAsync() {
        statusMsg = "Buscando en " + provider.label + "...";
        this.rebuildWidgets();
        LuminaSkinService.Provider p = this.provider;
        String q = this.searchText;
        CompletableFuture.supplyAsync(() -> LuminaSkinService.search(p, q)).thenAccept(found -> {
            if (this.minecraft != null) {
                this.minecraft.execute(() -> {
                    results = found;
                    selectedIdx = found.isEmpty() ? -1 : 0;
                    scrollOffset = 0;
                    statusMsg = found.isEmpty() ? "Sin resultados en " + p.label : ("Encontradas " + found.size() + " skins en " + p.label);
                    this.rebuildWidgets();
                });
            }
        });
    }

    private void openSelectedInEditor() {
        if (selectedIdx < 0 || selectedIdx >= results.size()) {
            statusMsg = "Selecciona primero una skin de la lista.";
            this.rebuildWidgets();
            return;
        }
        LuminaSkinService.SkinEntry entry = results.get(selectedIdx);
        statusMsg = "Cargando skin en el editor...";
        this.rebuildWidgets();
        CompletableFuture.runAsync(() -> {
            try {
                BufferedImage img = LuminaSkinService.loadSkinImage(entry);
                if (this.minecraft != null) {
                    this.minecraft.execute(() ->
                            this.minecraft.gui.setScreen(new LuminaSkinEditorScreen(this, saveNameText, img, slimModel)));
                }
            } catch (Exception e) {
                if (this.minecraft != null) {
                    this.minecraft.execute(() -> { statusMsg = "Error: " + e.getMessage(); this.rebuildWidgets(); });
                }
            }
        });
    }

    private void saveSelectedAsync() {
        if (selectedIdx < 0 || selectedIdx >= results.size()) {
            statusMsg = "Selecciona primero una skin.";
            this.rebuildWidgets();
            return;
        }
        LuminaSkinService.SkinEntry entry = results.get(selectedIdx);
        statusMsg = "Guardando '" + saveNameText + "'...";
        this.rebuildWidgets();
        CompletableFuture.runAsync(() -> {
            try {
                BufferedImage img = LuminaSkinService.loadSkinImage(entry);
                LuminaSkinService.saveSkinLocally(saveNameText, img, slimModel);
                if (this.minecraft != null) {
                    this.minecraft.execute(() -> {
                        statusMsg = "Skin '" + saveNameText + "' guardada y agregada al Launcher!";
                        this.rebuildWidgets();
                    });
                }
            } catch (Exception e) {
                if (this.minecraft != null) {
                    this.minecraft.execute(() -> { statusMsg = "Error: " + e.getMessage(); this.rebuildWidgets(); });
                }
            }
        });
    }

    private void applySelectedAsync() {
        if (selectedIdx < 0 || selectedIdx >= results.size()) {
            statusMsg = "Selecciona primero una skin.";
            this.rebuildWidgets();
            return;
        }
        LuminaSkinService.SkinEntry entry = results.get(selectedIdx);
        statusMsg = "Aplicando skin a tu cuenta...";
        this.rebuildWidgets();
        CompletableFuture.runAsync(() -> {
            try {
                BufferedImage img = LuminaSkinService.loadSkinImage(entry);
                String msg = LuminaSkinService.applySkin(saveNameText, img, slimModel);
                if (this.minecraft != null) {
                    this.minecraft.execute(() -> { statusMsg = msg; this.rebuildWidgets(); });
                }
            } catch (Exception e) {
                if (this.minecraft != null) {
                    this.minecraft.execute(() -> { statusMsg = "Error: " + e.getMessage(); this.rebuildWidgets(); });
                }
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
