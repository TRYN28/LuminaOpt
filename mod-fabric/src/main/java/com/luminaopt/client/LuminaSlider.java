package com.luminaopt.client;

import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.network.chat.Component;

import java.util.function.DoubleConsumer;
import java.util.function.DoubleFunction;

/**
 * Reusable native Minecraft slider bar (AbstractSliderButton) matching OptiFine's sliders.
 */
public final class LuminaSlider extends AbstractSliderButton {
    private final DoubleFunction<String> labelProvider;
    private final DoubleConsumer onApply;

    public LuminaSlider(int x, int y, int width, int height, double initialNormalized,
                        DoubleFunction<String> labelProvider, DoubleConsumer onApply) {
        super(x, y, width, height, Component.literal(labelProvider.apply(clamp01(initialNormalized))), clamp01(initialNormalized));
        this.labelProvider = labelProvider;
        this.onApply = onApply;
    }

    private static double clamp01(double v) {
        return Math.max(0.0, Math.min(1.0, v));
    }

    @Override
    protected void updateMessage() {
        this.setMessage(Component.literal(labelProvider.apply(this.value)));
    }

    @Override
    protected void applyValue() {
        onApply.accept(this.value);
    }

    public static int toInt(double norm, int min, int max) {
        return min + (int) Math.round(clamp01(norm) * (max - min));
    }

    public static double fromInt(int val, int min, int max) {
        if (max <= min) return 0.0;
        return clamp01((double) (val - min) / (double) (max - min));
    }
}
