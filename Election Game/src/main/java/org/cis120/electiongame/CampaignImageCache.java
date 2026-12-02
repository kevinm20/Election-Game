package org.cis120.electiongame;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.awt.image.WritableRaster;
import java.net.URL;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.function.Function;
import javax.swing.ImageIcon;

/** Scaled campaign artwork shared by the Swing screens and their background loaders. */
final class CampaignImageCache {
    private static final long MAX_PIXEL_BYTES = 96L * 1024 * 1024;
    private final LinkedHashMap<String, ImageIcon> icons = new LinkedHashMap<>(64, 0.75f, true);
    private final Function<String, URL> resources;
    private long pixelBytes;

    CampaignImageCache(Function<String, URL> resources) {
        this.resources = resources;
    }

    ImageIcon get(String path, int width, int height) {
        return get(path, width, height, false);
    }

    ImageIcon get(String path, int width, int height, boolean missing) {
        return get(path, width, height, missing, false);
    }

    ImageIcon getFitted(String path, int maxWidth, int maxHeight) {
        return get(path, maxWidth, maxHeight, false, true);
    }

    ImageIcon getAlbumFace(String path, int width, int height, BufferedImage tones) {
        return get(path, width, height, false, true, tones);
    }

    ImageIcon get(String path, int width, int height, boolean missing, boolean fit) {
        return get(path, width, height, missing, fit, null);
    }

    private ImageIcon get(String path, int width, int height, boolean missing, boolean fit, BufferedImage tones) {
        if (path == null || path.trim().isEmpty() || width <= 0 || height <= 0) {
            return null;
        }
        String colorKey = path + "|" + width + "x" + height + (fit ? "|fit" : "");
        String key = tones != null ? colorKey + "|album-tones" : missing ? colorKey + "|missing" : colorKey;
        ImageIcon color;
        synchronized (icons) {
            ImageIcon hit = icons.get(key);
            if (hit != null) {
                return hit;
            }
            color = missing ? icons.get(colorKey) : null;
        }

        // Keep decoding and transforming off the cache lock so navigation can use other entries.
        BufferedImage scaled = color == null ? scale(path, width, height, fit, tones) : (BufferedImage) color.getImage();
        if (scaled == null) {
            return null;
        }
        ImageIcon icon = new ImageIcon(missing ? missingPortrait(scaled) : scaled);
        synchronized (icons) {
            ImageIcon previous = icons.get(key);
            if (previous != null) {
                return previous;
            }
            long bytes = pixelBytes(icon);
            if (bytes <= MAX_PIXEL_BYTES) {
                Iterator<ImageIcon> oldest = icons.values().iterator();
                while (pixelBytes + bytes > MAX_PIXEL_BYTES) {
                    pixelBytes -= pixelBytes(oldest.next());
                    oldest.remove();
                }
                icons.put(key, icon);
                pixelBytes += bytes;
            }
        }
        return icon;
    }

    private static long pixelBytes(ImageIcon icon) {
        return 4L * icon.getIconWidth() * icon.getIconHeight();
    }

    private BufferedImage scale(String path, int width, int height, boolean fit, BufferedImage tones) {
        URL url = resources.apply(path);
        if (url == null) {
            return null;
        }
        BufferedImage source;
        try {
            source = javax.imageio.ImageIO.read(url);
        } catch (java.io.IOException ex) {
            return null;
        }
        if (source == null) {
            return null;
        }
        java.awt.Image face = source;
        if (tones != null) {
            BufferedImage toned = new BufferedImage(source.getWidth(), source.getHeight(), BufferedImage.TYPE_INT_ARGB);
            Graphics2D original = toned.createGraphics();
            try {
                original.drawImage(face, 0, 0, null);
            } finally {
                original.dispose();
            }
            int[] palette = tones.getRGB(0, 0, 256, 1, null, 0, 256);
            int[] pixels = ((java.awt.image.DataBufferInt) toned.getRaster().getDataBuffer()).getData();
            for (int i = 0; i < pixels.length; i++) {
                int pixel = pixels[i];
                int luminance = (299 * ((pixel >>> 16) & 255) + 587 * ((pixel >>> 8) & 255)
                        + 114 * (pixel & 255) + 500) / 1000;
                pixels[i] = (pixel & 0xff000000) | (palette[luminance] & 0xffffff);
            }
            face = toned;
        }
        if (fit) {
            double factor = Math.min((double) width / source.getWidth(), (double) height / source.getHeight());
            width = Math.max(1, (int) Math.round(factor * source.getWidth()));
            height = Math.max(1, (int) Math.round(factor * source.getHeight()));
        }
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, fit ? RenderingHints.VALUE_INTERPOLATION_BICUBIC : RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.drawImage(face, 0, 0, width, height, null);
        } finally {
            g.dispose();
        }
        return image;
    }

    private static BufferedImage missingPortrait(BufferedImage color) {
        int width = color.getWidth();
        int height = color.getHeight();
        BufferedImage result = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = result.createGraphics();
        try {
            g.drawImage(color, 0, 0, null);
        } finally {
            g.dispose();
        }

        WritableRaster raster = result.getRaster();
        int[] row = new int[width];
        for (int y = 0; y < height; y++) {
            raster.getDataElements(0, y, width, 1, row);
            for (int x = 0; x < width; x++) {
                int pixel = row[x];
                int alpha = pixel >>> 24;
                if (alpha != 0) {
                    int gray = (((pixel >>> 16) & 255) + ((pixel >>> 8) & 255) + (pixel & 255)) / 3;
                    gray = Math.max(25, Math.min(210, (int) (gray * 0.58 + 35)));
                    alpha = Math.max(90, (int) (alpha * 0.68));
                    row[x] = (alpha << 24) | (gray << 16) | (gray << 8) | gray;
                }
            }
            raster.setDataElements(0, y, width, 1, row);
        }
        return result;
    }
}
