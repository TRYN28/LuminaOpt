package com.luminaopt.core;

/**
 * LuminaCore FastMath:
 * 65536-entry high-precision lookup table for sin/cos (OptiFine/Sodium-grade math acceleration)
 * built 100% from scratch with zero external dependencies.
 */
public final class LuminaFastMath {
    private static final int TABLE_BITS = 16;
    private static final int TABLE_SIZE = 1 << TABLE_BITS;
    private static final int TABLE_MASK = TABLE_SIZE - 1;
    private static final double RAD_TO_INDEX = TABLE_SIZE / (Math.PI * 2.0);
    private static final float[] SIN_TABLE = new float[TABLE_SIZE];

    static {
        for (int i = 0; i < TABLE_SIZE; i++) {
            SIN_TABLE[i] = (float) Math.sin((i * Math.PI * 2.0) / TABLE_SIZE);
        }
    }

    private LuminaFastMath() {}

    public static float sin(double radians) {
        return SIN_TABLE[(int) (radians * RAD_TO_INDEX) & TABLE_MASK];
    }

    public static float cos(double radians) {
        return SIN_TABLE[(int) (radians * RAD_TO_INDEX + (TABLE_SIZE >> 2)) & TABLE_MASK];
    }
}
