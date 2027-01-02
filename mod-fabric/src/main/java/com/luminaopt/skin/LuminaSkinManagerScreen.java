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
 * Native Minecraft Skin Browser & Manager Screen (Personalizar aspecto... -> Skins y Editor...):
 * - Live animated 3D preview (Steve 4px Classic & Alex 3px Slim) with Walk / Still toggle & 360 drag rotation!
 * - Always shows Steve & Alex built-in defaults alongside Saved Skins, Mojang Player, Nova Skin, and Skindex.
 * - Opens any skin directly into the Multi-Layer Priority Editor.
 * - Saves with custom name + syncs to Official Launcher + uploads to Premium Mojang account.
 */
public final class LuminaSkinManagerScreen extends Screen {
    private static final int VISIBLE_ROWS = 5;
    private static final String BUILTIN_STEVE = "builtin://steve";
    private static final String BUILTIN_ALEX = "builtin://alex";

    // Cross-version bridge: Minecraft 26.1-26.3 calls 4-arg extractRenderState(g, mx, my, pt),
    // while Minecraft 26.4+ calls 1-arg extractRenderState(g).
    private static final MethodHandle SUPER_EXTRACT_4ARG = resolveSuperExtract4Arg();

    private static MethodHandle resolveSuperExtract4Arg() {
        try {
            return MethodHandles.lookup().findSpecial(
                    Screen.class,
                    "extractRenderState",
                    MethodType.methodType(void.class, GuiGraphicsExtractor.class, int.class, int.class, float.class),
                    LuminaSkinManagerScreen.class
            );
        } catch (Throwable ignored) {
            return null;
        }
    }

    private final Screen parent;
    private final LuminaSkinPreview3D preview = new LuminaSkinPreview3D();

    private LuminaSkinService.Provider provider = LuminaSkinService.Provider.SAVED;
    private List<LuminaSkinService.SkinEntry> results = new ArrayList<>();
    private int selectedIdx = 0;
    private int scrollOffset = 0;
    private boolean slimModel = false;
    private String searchText = "";
    private String saveNameText = "Steve";
    private String statusMsg = "Arrastra el personaje para rotar 360°. Elige skin o edita capas.";

    private volatile BufferedImage previewImage;
    private EditBox searchBox;
    private EditBox saveNameBox;

    public LuminaSkinManagerScreen(Screen parent) {
        super(Component.literal("LuminaOpt — Gestor de Skins"));
        this.parent = parent;
        this.previewImage = LuminaSkinCompositor.loadDefaultSkin(false);
        reloadSavedList();
    }

    private void reloadSavedList() {
        List<LuminaSkinService.SkinEntry> list = new ArrayList<>();
        list.add(new LuminaSkinService.SkinEntry("Steve (Clásico)", "Guardada", BUILTIN_STEVE, null));
        list.add(new LuminaSkinService.SkinEntry("Alex (Slim)", "Guardada", BUILTIN_ALEX, null));
        list.addAll(LuminaSkinService.listSavedSkins(searchText));
        this.results = list;
        this.selectedIdx = 0;
        this.scrollOffset = 0;
        loadEntryIntoPreview(list.get(0));
    }

    @Override
    protected void init() {
        int leftX = this.width / 2 - 198;
        int previewX = leftX + 142;
        int rightX = leftX + 260;

        // Top row: Search Box + Provider Cycle + Search Button
        this.searchBox = new EditBox(this.font, leftX, 18, 152, 18, Component.literal("Buscar skin"));
        this.searchBox.setValue(searchText);
        this.searchBox.setResponder(s -> searchText = s);
        this.addRenderableWidget(this.searchBox);

        this.addRenderableWidget(Button.builder(
                Component.literal(provider.label),
                b -> {
                    provider = provider.next();
                    if (provider == LuminaSkinService.Provider.SAVED) {
                        reloadSavedList();
                    }
                    this.rebuildWidgets();
                }
        ).bounds(leftX + 156, 18, 142, 18).build());

        this.addRenderableWidget(Button.builder(
                Component.literal("Buscar"),
                b -> runSearchAsync()
        ).bounds(leftX + 302, 18, 94, 18).build());

        // Left column: Clickable Skin Results List
        int listY = 42;
        int maxScroll = Math.max(0, results.size() - VISIBLE_ROWS);
        scrollOffset = Math.max(0, Math.min(scrollOffset, maxScroll));

        for (int i = 0; i < VISIBLE_ROWS; i++) {
            int idx = scrollOffset + i;
            if (idx >= results.size()) break;
            LuminaSkinService.SkinEntry entry = results.get(idx);
            boolean sel = (idx == selectedIdx);
            String label = sel ? ("► " + trim(entry.name(), 15)) : trim(entry.name(), 18);
            final int fIdx = idx;
            this.addRenderableWidget(Button.builder(Component.literal(label), b -> {
                selectedIdx = fIdx;
                saveNameText = entry.name().replaceAll("[^a-zA-Z0-9_\\- ]", "").trim();
                loadEntryIntoPreview(entry);
                this.rebuildWidgets();
            }).bounds(leftX, listY + i * 21, 136, 19).build());
        }

        if (results.size() > VISIBLE_ROWS) {
            this.addRenderableWidget(Button.builder(Component.literal("▲"), b -> {
                if (scrollOffset > 0) { scrollOffset--; this.rebuildWidgets(); }
            }).bounds(leftX, listY + VISIBLE_ROWS * 21 + 2, 66, 16).build());
            this.addRenderableWidget(Button.builder(Component.literal("▼"), b -> {
                if (scrollOffset < maxScroll) { scrollOffset++; this.rebuildWidgets(); }
            }).bounds(leftX + 70, listY + VISIBLE_ROWS * 21 + 2, 66, 16).build());
        }

        // Center column (below 3D preview box): Walk/Still + Rotate
        this.addRenderableWidget(Button.builder(
                Component.literal(preview.isWalking() ? "Caminar" : "Quieto"),
                b -> { preview.toggleWalking(); this.rebuildWidgets(); }
        ).bounds(previewX, 169, 55, 16).build());

        this.addRenderableWidget(Button.builder(
                Component.literal("⟳ 90°"),
                b -> preview.rotateYaw(90.0f)
        ).bounds(previewX + 57, 169, 55, 16).build());

        // Right column: Name + Model (Steve/Alex) + Actions
        this.saveNameBox = new EditBox(this.font, rightX, listY, 136, 18, Component.literal("Nombre"));
        this.saveNameBox.setValue(saveNameText);
        this.saveNameBox.setResponder(s -> saveNameText = s);
        this.addRenderableWidget(this.saveNameBox);

        this.addRenderableWidget(Button.builder(
                Component.literal("Modelo: " + (slimModel ? "Alex (Slim)" : "Steve")),
                b -> {
                    slimModel = !slimModel;
                    // If currently previewing a built-in default, switch Steve <-> Alex texture automatically!
                    if (selectedIdx >= 0 && selectedIdx < results.size()) {
                        String u = results.get(selectedIdx).downloadUrl();
                        if (BUILTIN_STEVE.equals(u) || BUILTIN_ALEX.equals(u)) {
                            previewImage = LuminaSkinCompositor.loadDefaultSkin(slimModel);
                            saveNameText = slimModel ? "Alex" : "Steve";
                        }
                    }
                    this.rebuildWidgets();
                }
        ).bounds(rightX, listY + 22, 136, 19).build());

        this.addRenderableWidget(Button.builder(
                Component.literal("Editar Capas..."),
                b -> openCurrentInEditor()
        ).bounds(rightX, listY + 44, 136, 19).build());

        this.addRenderableWidget(Button.builder(
                Component.literal("Guardar (+Launcher)"),
                b -> saveCurrentAsync()
        ).bounds(rightX, listY + 66, 136, 19).build());

        this.addRenderableWidget(Button.builder(
                Component.literal("Aplicar Skin Ahora"),
                b -> applyCurrentAsync()
        ).bounds(rightX, listY + 88, 136, 19).build());

        this.addRenderableWidget(Button.builder(
                Component.literal("Ver Layout: " + (preview.isShowOverlay() ? "SÍ" : "NO")),
                b -> { preview.toggleShowOverlay(); this.rebuildWidgets(); }
        ).bounds(rightX, listY + 110, 136, 19).build());

        // Bottom: Back button
        this.addRenderableWidget(Button.builder(
                Component.literal("Volver"),
                b -> onClose()
        ).bounds(this.width / 2 - 80, this.height - 22, 160, 18).build());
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
        // Title
        g.centeredText(this.font, "LuminaOpt — Gestor y Preview 3D de Skins", this.width / 2, 5, 0xFFFFFFFF);

        // Center 3D Animated Preview
        int leftX = this.width / 2 - 198;
        int previewX = leftX + 142;
        preview.render(g, previewImage, slimModel, previewX, 42, 112, 124);

        // Status text
        g.centeredText(this.font, trim(statusMsg, 64), this.width / 2, this.height - 36, 0xFFE0E0E0);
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

    private void loadEntryIntoPreview(LuminaSkinService.SkinEntry entry) {
        if (entry == null) return;
        if (BUILTIN_STEVE.equals(entry.downloadUrl())) {
            this.slimModel = false;
            this.previewImage = LuminaSkinCompositor.loadDefaultSkin(false);
            this.statusMsg = "Vista previa 3D: Steve (Clásico 4px)";
            return;
        }
        if (BUILTIN_ALEX.equals(entry.downloadUrl())) {
            this.slimModel = true;
            this.previewImage = LuminaSkinCompositor.loadDefaultSkin(true);
            this.statusMsg = "Vista previa 3D: Alex (Slim 3px)";
            return;
        }
        statusMsg = "Cargando vista previa de '" + entry.name() + "'...";
        if (entry.slimHint()) {
            this.slimModel = true;
        }
        CompletableFuture.runAsync(() -> {
            try {
                BufferedImage img = LuminaSkinService.loadSkinImage(entry);
                this.previewImage = img;
                if (this.minecraft != null) {
                    this.minecraft.execute(() -> statusMsg = "Vista previa 3D lista: " + entry.name() + " (" + entry.provider() + ")");
                }
            } catch (Exception e) {
                if (this.minecraft != null) {
                    this.minecraft.execute(() -> statusMsg = "Error cargando preview: " + e.getMessage());
                }
            }
        });
    }

    private void runSearchAsync() {
        if (provider == LuminaSkinService.Provider.SAVED) {
            reloadSavedList();
            statusMsg = "Mostrando " + results.size() + " skins locales y predeterminadas.";
            this.rebuildWidgets();
            return;
        }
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
                    if (!found.isEmpty()) {
                        saveNameText = found.get(0).name().replaceAll("[^a-zA-Z0-9_\\- ]", "").trim();
                        loadEntryIntoPreview(found.get(0));
                    }
                    statusMsg = found.isEmpty() ? "Sin resultados en " + p.label : ("Encontradas " + found.size() + " skins en " + p.label);
                    this.rebuildWidgets();
                });
            }
        });
    }

    private void openCurrentInEditor() {
        BufferedImage img = this.previewImage != null
                ? LuminaSkinCompositor.copy(this.previewImage)
                : LuminaSkinCompositor.loadDefaultSkin(slimModel);
        if (this.minecraft != null) {
            this.minecraft.gui.setScreen(new LuminaSkinEditorScreen(this, saveNameText, img, slimModel));
        }
    }

    private void saveCurrentAsync() {
        BufferedImage snap = this.previewImage != null
                ? LuminaSkinCompositor.copy(this.previewImage)
                : LuminaSkinCompositor.loadDefaultSkin(slimModel);
        String name = saveNameText;
        boolean slim = slimModel;
        statusMsg = "Guardando '" + name + "'...";
        CompletableFuture.runAsync(() -> {
            try {
                LuminaSkinService.saveSkinLocally(name, snap, slim);
                if (this.minecraft != null) {
                    this.minecraft.execute(() -> {
                        statusMsg = "Skin '" + name + "' guardada y agregada al Launcher!";
                        if (provider == LuminaSkinService.Provider.SAVED) reloadSavedList();
                        this.rebuildWidgets();
                    });
                }
            } catch (Exception e) {
                if (this.minecraft != null) {
                    this.minecraft.execute(() -> statusMsg = "Error: " + e.getMessage());
                }
            }
        });
    }

    private void applyCurrentAsync() {
        BufferedImage snap = this.previewImage != null
                ? LuminaSkinCompositor.copy(this.previewImage)
                : LuminaSkinCompositor.loadDefaultSkin(slimModel);
        String name = saveNameText;
        boolean slim = slimModel;
        statusMsg = "Aplicando skin a tu cuenta...";
        CompletableFuture.runAsync(() -> {
            String msg = LuminaSkinService.applySkin(name, snap, slim);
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
