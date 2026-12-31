package com.luminaopt.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

import java.nio.file.Path;

public final class LuminaOptClient implements ClientModInitializer {
    private static LuminaConfig config;
    private static final WaterEffectsHandler waterEffects = new WaterEffectsHandler();

    @Override
    public void onInitializeClient() {
        Path gameDir = Minecraft.getInstance().gameDirectory.toPath();
        config = new LuminaConfig(gameDir);
        config.load();

        // Client-side water splash & swimming particles + lightweight dynamic FPS
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            waterEffects.onClientTick(client, config);
            if (config.dynamicFps && !client.isWindowActive()) {
                try {
                    Thread.sleep(35L);
                } catch (InterruptedException ignored) {
                    Thread.currentThread().interrupt();
                }
            }
        });

        // Inject native Minecraft "LuminaOpt..." button into Video Settings / Options screens
        ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
            String name = screen.getClass().getSimpleName();
            if (name.contains("VideoSettings") || name.equals("OptionsScreen")) {
                Button luminaBtn = Button.builder(
                        Component.translatable("luminaopt.button"),
                        btn -> client.setScreenAndShow(new LuminaSettingsScreen(screen, config))
                ).bounds(scaledWidth - 108, 6, 100, 20).build();
                Screens.getWidgets(screen).add(luminaBtn);
            }
        });
    }
}
