package com.luminaopt.skin;

import net.minecraft.client.gui.GuiGraphicsExtractor;

import java.awt.image.BufferedImage;
import java.util.Arrays;

/**
 * Pure-Java 3D Z-Buffered Animated Minecraft Player Skin Previewer (Skindex / Nova Skin style).
 * - Renders all 6 body parts (Base + inflated Overlay/Layout cubes) in real 3D with Z-buffer.
 * - Supports both Steve (4px Classic arms) and Alex (3px Slim arms).
 * - Supports smooth Walking animation (toggleable Walk / Still) and 360-degree mouse drag rotation.
 * - Renders via run-length-merged GuiGraphicsExtractor.fill() calls: 100% compatible with
 *   Minecraft 26.1-26.4.1, RenderPearl, OpenGL, Vulkan, Sodium, and Iris!
 */
public final class LuminaSkinPreview3D {
    private static final int RASTER_W = 64;
    private static final int RASTER_H = 88;

    private final int[] colorBuf = new int[RASTER_W * RASTER_H];
    private final float[] depthBuf = new float[RASTER_W * RASTER_H];

    private float yawDeg = 22.0f;
    private float pitchDeg = 8.0f;
    private boolean walking = true;
    private boolean showOverlay = true;
    private boolean dragging = false;
    private long startTimeMs = System.currentTimeMillis();

    private int lastX, lastY, lastW, lastH;

    public boolean isWalking() { return walking; }
    public void toggleWalking() { walking = !walking; }
    public boolean isShowOverlay() { return showOverlay; }
    public void toggleShowOverlay() { showOverlay = !showOverlay; }
    public void rotateYaw(float deltaDeg) { yawDeg = (yawDeg + deltaDeg) % 360.0f; }
    public void resetView() { yawDeg = 22.0f; pitchDeg = 8.0f; }

    public boolean isInside(double mx, double my) {
        return mx >= lastX && mx <= lastX + lastW && my >= lastY && my <= lastY + lastH;
    }

    public boolean onMouseClicked(double mx, double my) {
        if (isInside(mx, my)) {
            dragging = true;
            return true;
        }
        return false;
    }

    public void onMouseReleased() {
        dragging = false;
    }

    public boolean onMouseDragged(double dragX, double dragY) {
        if (!dragging) return false;
        yawDeg += (float) dragX * 1.4f;
        pitchDeg = Math.max(-55.0f, Math.min(55.0f, pitchDeg + (float) dragY * 0.9f));
        return true;
    }

    /**
     * Renders the 3D animated character inside the rectangle (boxX, boxY, boxW, boxH).
     */
    public void render(GuiGraphicsExtractor g, BufferedImage skin, boolean slim, int boxX, int boxY, int boxW, int boxH) {
        this.lastX = boxX;
        this.lastY = boxY;
        this.lastW = boxW;
        this.lastH = boxH;

        // Clean Minecraft-style preview frame (subtle dark backdrop + border)
        g.fill(boxX - 1, boxY - 1, boxX + boxW + 1, boxY + boxH + 1, 0xFF555555);
        g.fill(boxX, boxY, boxX + boxW, boxY + boxH, 0xCC181B22);
        // Subtle floor shadow oval
        int floorY = boxY + boxH - 14;
        g.fill(boxX + boxW / 2 - 22, floorY, boxX + boxW / 2 + 22, floorY + 5, 0x55000000);

        if (skin == null) return;

        Arrays.fill(colorBuf, 0);
        Arrays.fill(depthBuf, Float.POSITIVE_INFINITY);

        double t = (System.currentTimeMillis() - startTimeMs) / 1000.0;
        float swing = walking ? (float) Math.sin(t * 4.5) : 0.0f;
        float legAngle = swing * 32.0f;
        float armAngle = swing * 28.0f;
        float headYaw = walking ? (float) Math.sin(t * 1.8) * 10.0f : 0.0f;
        float bob = walking ? (float) Math.abs(Math.sin(t * 4.5)) * 0.6f : 0.0f;

        int armW = slim ? 3 : 4;
        float armOffX = slim ? 5.5f : 6.0f;

        // Model coordinates: Y increases UPWARD, character center at Y = 0 (feet at -16, top of head at +16)
        // 1) Head (8x8x8, pivot at neck y=+8)
        drawBox(skin, 8, 8, 8, 0, 12 + bob, 0, 0, 8 + bob, 0, 0, headYaw, 0, 0, 0, false);
        if (showOverlay) {
            drawBox(skin, 8, 8, 8, 0, 12 + bob, 0, 0, 8 + bob, 0, 0, headYaw, 32, 0, 0.55f, true);
        }

        // 2) Torso (8x12x4, center y=+2)
        drawBox(skin, 8, 12, 4, 0, 2 + bob, 0, 0, 2 + bob, 0, 0, 0, 16, 16, 0, false);
        if (showOverlay) {
            drawBox(skin, 8, 12, 4, 0, 2 + bob, 0, 0, 2 + bob, 0, 0, 0, 16, 32, 0.35f, true);
        }

        // 3) Right Arm (viewer's left, x = -armOffX, pivot at shoulder y=+6)
        drawBox(skin, armW, 12, 4, -armOffX, 2 + bob, 0, -armOffX, 6 + bob, 0, armAngle, 0, 40, 16, 0, false);
        if (showOverlay) {
            drawBox(skin, armW, 12, 4, -armOffX, 2 + bob, 0, -armOffX, 6 + bob, 0, armAngle, 0, 40, 32, 0.35f, true);
        }

        // 4) Left Arm (viewer's right, x = +armOffX, pivot at shoulder y=+6)
        drawBox(skin, armW, 12, 4, armOffX, 2 + bob, 0, armOffX, 6 + bob, 0, -armAngle, 0, 32, 48, 0, false);
        if (showOverlay) {
            drawBox(skin, armW, 12, 4, armOffX, 2 + bob, 0, armOffX, 6 + bob, 0, -armAngle, 0, 48, 48, 0.35f, true);
        }

        // 5) Right Leg (viewer's left, x = -2, pivot at hip y=-4)
        drawBox(skin, 4, 12, 4, -2, -10 + bob, 0, -2, -4 + bob, 0, -legAngle, 0, 0, 16, 0, false);
        if (showOverlay) {
            drawBox(skin, 4, 12, 4, -2, -10 + bob, 0, -2, -4 + bob, 0, -legAngle, 0, 0, 32, 0.35f, true);
        }

        // 6) Left Leg (viewer's right, x = +2, pivot at hip y=-4)
        drawBox(skin, 4, 12, 4, 2, -10 + bob, 0, 2, -4 + bob, 0, legAngle, 0, 16, 48, 0, false);
        if (showOverlay) {
            drawBox(skin, 4, 12, 4, 2, -10 + bob, 0, 2, -4 + bob, 0, legAngle, 0, 0, 48, 0.35f, true);
        }

        // Blit raster buffer to screen using horizontal run-length merging (super fast!)
        float scaleX = (float) boxW / RASTER_W;
        float scaleY = (float) boxH / RASTER_H;
        for (int ry = 0; ry < RASTER_H; ry++) {
            int rowOff = ry * RASTER_W;
            int sy1 = boxY + Math.round(ry * scaleY);
            int sy2 = boxY + Math.round((ry + 1) * scaleY);
            if (sy2 <= sy1) sy2 = sy1 + 1;

            int rx = 0;
            while (rx < RASTER_W) {
                int c = colorBuf[rowOff + rx];
                if ((c >>> 24) == 0) {
                    rx++;
                    continue;
                }
                int start = rx;
                while (rx < RASTER_W && colorBuf[rowOff + rx] == c) {
                    rx++;
                }
                int sx1 = boxX + Math.round(start * scaleX);
                int sx2 = boxX + Math.round(rx * scaleX);
                if (sx2 <= sx1) sx2 = sx1 + 1;
                g.fill(sx1, sy1, sx2, sy2, c);
            }
        }
    }

    /**
     * Draws one textured 3D box (with standard Minecraft skin UV unfolding) into colorBuf/depthBuf.
     */
    private void drawBox(BufferedImage skin, int w, int h, int d,
                         float cx, float cy, float cz,
                         float px, float py, float pz,
                         float limbPitchDeg, float limbYawDeg,
                         int u, int v, float inflate, boolean overlay) {
        float hw = w * 0.5f + inflate;
        float hh = h * 0.5f + inflate;
        float hd = d * 0.5f + inflate;

        // 8 local corners around box center (cx, cy, cz)
        float[][] corners = {
                {-hw, -hh, +hd}, {+hw, -hh, +hd}, {+hw, +hh, +hd}, {-hw, +hh, +hd}, // 0..3 Front (+Z)
                {-hw, -hh, -hd}, {+hw, -hh, -hd}, {+hw, +hh, -hd}, {-hw, +hh, -hd}  // 4..7 Back (-Z)
        };

        // Transform corners: limb rotation -> global yaw/pitch -> screen space
        float lpRad = (float) Math.toRadians(limbPitchDeg);
        float lyRad = (float) Math.toRadians(limbYawDeg);
        float cosLP = (float) Math.cos(lpRad), sinLP = (float) Math.sin(lpRad);
        float cosLY = (float) Math.cos(lyRad), sinLY = (float) Math.sin(lyRad);

        float gYaw = (float) Math.toRadians(yawDeg);
        float gPitch = (float) Math.toRadians(pitchDeg);
        float cosGY = (float) Math.cos(gYaw), sinGY = (float) Math.sin(gYaw);
        float cosGP = (float) Math.cos(gPitch), sinGP = (float) Math.sin(gPitch);

        float[] sx = new float[8];
        float[] sy = new float[8];
        float[] sz = new float[8];

        float camDist = 66.0f;
        float fovScale = 148.0f;

        for (int i = 0; i < 8; i++) {
            float x = cx + corners[i][0] - px;
            float y = cy + corners[i][1] - py;
            float z = cz + corners[i][2] - pz;

            // Limb X-axis pitch (swing forward/back)
            float y1 = y * cosLP - z * sinLP;
            float z1 = y * sinLP + z * cosLP;
            // Limb Y-axis yaw (head turn)
            float x2 = x * cosLY + z1 * sinLY;
            float z2 = -x * sinLY + z1 * cosLY;

            x2 += px;
            y1 += py;
            z2 += pz;

            // Global turntable Yaw
            float gx = x2 * cosGY + z2 * sinGY;
            float gz = -x2 * sinGY + z2 * cosGY;
            // Global Pitch
            float gy = y1 * cosGP - gz * sinGP;
            float gz2 = y1 * sinGP + gz * cosGP;

            float depth = camDist - gz2;
            if (depth < 5.0f) depth = 5.0f;
            float inv = fovScale / depth;

            sx[i] = RASTER_W * 0.5f + gx * inv;
            sy[i] = RASTER_H * 0.5f - gy * inv;
            sz[i] = depth;
        }

        // 6 faces with standard Minecraft UV rectangles:
        // Front (+Z): (u + d, v + d, w, h)
        rasterQuad(skin, sx, sy, sz, 3, 2, 1, 0, u + d, v + d, w, h, 1.00f, overlay);
        // Back (-Z): (u + d + w + d, v + d, w, h)
        rasterQuad(skin, sx, sy, sz, 6, 7, 4, 5, u + d + w + d, v + d, w, h, 0.88f, overlay);
        // Right side of character (-X, viewer's left): (u, v + d, d, h)
        rasterQuad(skin, sx, sy, sz, 7, 3, 0, 4, u, v + d, d, h, 0.84f, overlay);
        // Left side of character (+X, viewer's right): (u + d + w, v + d, d, h)
        rasterQuad(skin, sx, sy, sz, 2, 6, 5, 1, u + d + w, v + d, d, h, 0.84f, overlay);
        // Top (+Y): (u + d, v, w, d)
        rasterQuad(skin, sx, sy, sz, 7, 6, 2, 3, u + d, v, w, d, 1.05f, overlay);
        // Bottom (-Y): (u + d + w, v, w, d)
        rasterQuad(skin, sx, sy, sz, 0, 1, 5, 4, u + d + w, v, w, d, 0.68f, overlay);
    }

    private void rasterQuad(BufferedImage skin, float[] sx, float[] sy, float[] sz,
                            int i0, int i1, int i2, int i3,
                            int uvX, int uvY, int uvW, int uvH, float shade, boolean overlay) {
        // Back-face culling in screen space (skip faces pointing away unless overlay)
        float e1x = sx[i1] - sx[i0], e1y = sy[i1] - sy[i0];
        float e2x = sx[i3] - sx[i0], e2y = sy[i3] - sy[i0];
        float cross = e1x * e2y - e1y * e2x;
        if (cross < 0 && !overlay) return;

        rasterTri(skin, sx[i0], sy[i0], sz[i0], 0, 0,
                sx[i1], sy[i1], sz[i1], 1, 0,
                sx[i2], sy[i2], sz[i2], 1, 1,
                uvX, uvY, uvW, uvH, shade);
        rasterTri(skin, sx[i0], sy[i0], sz[i0], 0, 0,
                sx[i2], sy[i2], sz[i2], 1, 1,
                sx[i3], sy[i3], sz[i3], 0, 1,
                uvX, uvY, uvW, uvH, shade);
    }

    private void rasterTri(BufferedImage skin,
                           float x0, float y0, float z0, float u0, float v0,
                           float x1, float y1, float z1, float u1, float v1,
                           float x2, float y2, float z2, float u2, float v2,
                           int uvX, int uvY, int uvW, int uvH, float shade) {
        int minX = Math.max(0, (int) Math.floor(Math.min(x0, Math.min(x1, x2))));
        int maxX = Math.min(RASTER_W - 1, (int) Math.ceil(Math.max(x0, Math.max(x1, x2))));
        int minY = Math.max(0, (int) Math.floor(Math.min(y0, Math.min(y1, y2))));
        int maxY = Math.min(RASTER_H - 1, (int) Math.ceil(Math.max(y0, Math.max(y1, y2))));

        float denom = (y1 - y2) * (x0 - x2) + (x2 - x1) * (y0 - y2);
        if (Math.abs(denom) < 1e-4f) return;
        float invDenom = 1.0f / denom;

        int imgW = skin.getWidth();
        int imgH = skin.getHeight();

        for (int py = minY; py <= maxY; py++) {
            float fy = py + 0.5f;
            for (int px = minX; px <= maxX; px++) {
                float fx = px + 0.5f;
                float w0 = ((y1 - y2) * (fx - x2) + (x2 - x1) * (fy - y2)) * invDenom;
                float w1 = ((y2 - y0) * (fx - x2) + (x0 - x2) * (fy - y2)) * invDenom;
                float w2 = 1.0f - w0 - w1;
                if (w0 < -0.001f || w1 < -0.001f || w2 < -0.001f) continue;

                float depth = w0 * z0 + w1 * z1 + w2 * z2;
                int idx = py * RASTER_W + px;
                if (depth >= depthBuf[idx]) continue;

                float tu = w0 * u0 + w1 * u1 + w2 * u2;
                float tv = w0 * v0 + w1 * v1 + w2 * v2;
                int tx = uvX + Math.min(uvW - 1, Math.max(0, (int) (tu * uvW)));
                int ty = uvY + Math.min(uvH - 1, Math.max(0, (int) (tv * uvH)));
                if (tx < 0 || tx >= imgW || ty < 0 || ty >= imgH) continue;

                int argb = skin.getRGB(tx, ty);
                int a = (argb >>> 24) & 0xFF;
                if (a < 20) continue; // Transparent overlay pixel -> let inner layer show through!

                int r = Math.min(255, (int) (((argb >>> 16) & 0xFF) * shade));
                int gr = Math.min(255, (int) (((argb >>> 8) & 0xFF) * shade));
                int b = Math.min(255, (int) ((argb & 0xFF) * shade));

                depthBuf[idx] = depth;
                colorBuf[idx] = 0xFF000000 | (r << 16) | (gr << 8) | b;
            }
        }
    }
}
