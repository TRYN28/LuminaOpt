package com.luminaopt.skin;

import net.minecraft.client.Minecraft;

import javax.imageio.ImageIO;
import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * 64x64 Minecraft Skin Multi-Layer Priority Compositor & Body-Part Editor.
 * - Supports a full Layer Stack (Index 0 = TOP layer with highest priority, drawn over lower layers).
 * - Independent editing of Base (inner) and Overlay (outer "layout") layers for all 6 body parts.
 * - Built-in loader for Minecraft's official Steve (wide) and Alex (slim) textures.
 */
public final class LuminaSkinCompositor {
    public enum BodyPart {
        HEAD("Cabeza",           0,  0, 32, 16,  32,  0, 32, 16),
        TORSO("Torso",          16, 16, 24, 16,  16, 32, 24, 16),
        RIGHT_ARM("Brazo Der.", 40, 16, 16, 16,  40, 32, 16, 16),
        LEFT_ARM("Brazo Izq.",  32, 48, 16, 16,  48, 48, 16, 16),
        RIGHT_LEG("Pierna Der.", 0, 16, 16, 16,   0, 32, 16, 16),
        LEFT_LEG("Pierna Izq.", 16, 48, 16, 16,   0, 48, 16, 16);

        public final String label;
        public final int bx, by, bw, bh; // Base (inner) layer UV rectangle
        public final int ox, oy, ow, oh; // Overlay (outer layout) UV rectangle

        BodyPart(String label, int bx, int by, int bw, int bh, int ox, int oy, int ow, int oh) {
            this.label = label;
            this.bx = bx; this.by = by; this.bw = bw; this.bh = bh;
            this.ox = ox; this.oy = oy; this.ow = ow; this.oh = oh;
        }
    }

    /**
     * One layer in the Skin Editor Layer Stack.
     * Layers higher in the list (smaller index) have HIGHER PRIORITY and render on top!
     */
    public static final class SkinLayer {
        public String name;
        public BufferedImage original;
        public BufferedImage image;
        public boolean visible = true;

        public SkinLayer(String name, BufferedImage img) {
            this.name = name;
            this.original = copy(img);
            this.image = copy(img);
        }
    }

    private LuminaSkinCompositor() {}

    /**
     * Composes a stack of layers where index 0 is the TOP layer (HIGHEST PRIORITY)
     * and index (size - 1) is the BOTTOM layer.
     */
    public static BufferedImage composeLayers(List<SkinLayer> layers) {
        BufferedImage out = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        if (layers == null || layers.isEmpty()) return out;
        Graphics2D g = out.createGraphics();
        g.setComposite(AlphaComposite.SrcOver);
        // Draw bottom-to-top so index 0 always overrides layers below it!
        for (int i = layers.size() - 1; i >= 0; i--) {
            SkinLayer layer = layers.get(i);
            if (layer != null && layer.visible && layer.image != null) {
                g.drawImage(layer.image, 0, 0, null);
            }
        }
        g.dispose();
        return out;
    }

    /**
     * Loads Minecraft's built-in Steve or Alex skin texture from the game JAR resources
     * (with a clean procedural fallback if unavailable).
     */
    public static BufferedImage loadDefaultSkin(boolean slimAlex) {
        String resourcePath = slimAlex
                ? "/assets/minecraft/textures/entity/player/slim/alex.png"
                : "/assets/minecraft/textures/entity/player/wide/steve.png";
        try (InputStream is = Minecraft.class.getResourceAsStream(resourcePath)) {
            if (is != null) {
                BufferedImage img = ImageIO.read(is);
                if (img != null) return normalizeTo64x64(img);
            }
        } catch (Exception ignored) {}
        try (InputStream is = LuminaSkinCompositor.class.getResourceAsStream(resourcePath)) {
            if (is != null) {
                BufferedImage img = ImageIO.read(is);
                if (img != null) return normalizeTo64x64(img);
            }
        } catch (Exception ignored) {}
        return createFallbackSkin(slimAlex);
    }

    public static BufferedImage createEmpty64x64() {
        return new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
    }

    private static BufferedImage createFallbackSkin(boolean alex) {
        BufferedImage img = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setColor(alex ? new Color(0xF5C9A6) : new Color(0xC69676));
        g.fillRect(0, 0, 32, 16); // Head
        g.setColor(alex ? new Color(0x52883A) : new Color(0x00A8A8));
        g.fillRect(16, 16, 24, 16); // Torso
        g.fillRect(40, 16, 16, 16); // Right arm
        g.fillRect(32, 48, 16, 16); // Left arm
        g.setColor(alex ? new Color(0x4E3F35) : new Color(0x3B40A4));
        g.fillRect(0, 16, 16, 16);  // Right leg
        g.fillRect(16, 48, 16, 16); // Left leg
        g.dispose();
        return img;
    }

    public static BufferedImage fromBytes(byte[] pngBytes) throws IOException {
        BufferedImage raw = ImageIO.read(new ByteArrayInputStream(pngBytes));
        if (raw == null) throw new IOException("PNG de skin invalido");
        return normalizeTo64x64(raw);
    }

    public static BufferedImage fromFile(Path path) throws IOException {
        return fromBytes(Files.readAllBytes(path));
    }

    public static byte[] toPngBytes(BufferedImage img) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(img, "PNG", out);
        return out.toByteArray();
    }

    public static BufferedImage copy(BufferedImage src) {
        BufferedImage dst = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        if (src != null) {
            Graphics2D g = dst.createGraphics();
            g.drawImage(src, 0, 0, null);
            g.dispose();
        }
        return dst;
    }

    public static BufferedImage normalizeTo64x64(BufferedImage src) {
        BufferedImage dst = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = dst.createGraphics();
        g.drawImage(src, 0, 0, Math.min(64, src.getWidth()), Math.min(64, src.getHeight()), null);
        g.dispose();
        if (src.getHeight() == 32) {
            copyRect(dst, dst, BodyPart.RIGHT_ARM.bx, BodyPart.RIGHT_ARM.by, BodyPart.LEFT_ARM.bx, BodyPart.LEFT_ARM.by, 16, 16);
            copyRect(dst, dst, BodyPart.RIGHT_LEG.bx, BodyPart.RIGHT_LEG.by, BodyPart.LEFT_LEG.bx, BodyPart.LEFT_LEG.by, 16, 16);
        }
        return dst;
    }

    public static void clearPartLayer(BufferedImage img, BodyPart part, boolean overlayLayer) {
        int x = overlayLayer ? part.ox : part.bx;
        int y = overlayLayer ? part.oy : part.by;
        int w = overlayLayer ? part.ow : part.bw;
        int h = overlayLayer ? part.oh : part.bh;
        for (int py = y; py < y + h && py < img.getHeight(); py++) {
            for (int px = x; px < x + w && px < img.getWidth(); px++) {
                img.setRGB(px, py, 0x00000000);
            }
        }
    }

    public static void keepOnlyHead(BufferedImage img) {
        for (BodyPart p : BodyPart.values()) {
            if (p != BodyPart.HEAD) {
                clearPartLayer(img, p, false);
                clearPartLayer(img, p, true);
            }
        }
    }

    public static void eraseOnlyHead(BufferedImage img) {
        clearPartLayer(img, BodyPart.HEAD, false);
        clearPartLayer(img, BodyPart.HEAD, true);
    }

    public static void pasteHeadFrom(BufferedImage targetSkin, BufferedImage headSourceSkin) {
        copyRect(headSourceSkin, targetSkin, BodyPart.HEAD.bx, BodyPart.HEAD.by, BodyPart.HEAD.bx, BodyPart.HEAD.by, BodyPart.HEAD.bw, BodyPart.HEAD.bh);
        copyRect(headSourceSkin, targetSkin, BodyPart.HEAD.ox, BodyPart.HEAD.oy, BodyPart.HEAD.ox, BodyPart.HEAD.oy, BodyPart.HEAD.ow, BodyPart.HEAD.oh);
    }

    public static void pastePartFrom(BufferedImage targetSkin, BufferedImage sourceSkin, BodyPart part, boolean includeOverlay) {
        copyRect(sourceSkin, targetSkin, part.bx, part.by, part.bx, part.by, part.bw, part.bh);
        if (includeOverlay) {
            copyRect(sourceSkin, targetSkin, part.ox, part.oy, part.ox, part.oy, part.ow, part.oh);
        }
    }

    private static void copyRect(BufferedImage src, BufferedImage dst, int sx, int sy, int dx, int dy, int w, int h) {
        for (int row = 0; row < h; row++) {
            for (int col = 0; col < w; col++) {
                if (sx + col < src.getWidth() && sy + row < src.getHeight()
                        && dx + col < dst.getWidth() && dy + row < dst.getHeight()) {
                    dst.setRGB(dx + col, dy + row, src.getRGB(sx + col, sy + row));
                }
            }
        }
    }
}
