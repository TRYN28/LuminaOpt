package com.luminaopt.fabric;

import com.luminaopt.client.LuminaOptClient;
import net.fabricmc.api.ClientModInitializer;

public final class LuminaFabricInit implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        LuminaOptClient.init();
    }
}
