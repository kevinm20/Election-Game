package org.cis120.electiongame;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;

/** Two upright spreads, projected about the registered hinge of the Green Bookcloth Album. */
final class AlbumPageTurn {
    static final int X = 112, Y = 428, WIDTH = 1696, HEIGHT = 576;
    private static final int HINGE = 848;
    private static final int CLOTH_TOP = 26, CLOTH_BOTTOM = 537;
    private static final int INNER_EDGE = 9, OUTER_EDGE = 791;
    private static final int STRIPS = 24;
    private final BufferedImage before;
    private final boolean forward;
    private final boolean filtered;
    private final long requestedAt = System.nanoTime();
    private BufferedImage after;
    private long startedAt;

    AlbumPageTurn(BufferedImage before, boolean forward, boolean filtered) {
        this.before = before;
        this.forward = forward;
        this.filtered = filtered;
    }

    void arrive(BufferedImage after) {
        this.after = after;
        long now = System.nanoTime();
        startedAt = now - (long) (initialLift(now) * duration());
    }

    boolean waiting() { return after == null; }

    boolean finished(long now) {
        // An unsuccessful image load must still release the navigation and card controls.
        return waiting() ? now - requestedAt >= 1_500_000_000L : progress(now) >= 1;
    }

    private double duration() { return filtered ? 175_000_000.0 : 285_000_000.0; }

    private double initialLift(long now) {
        // The first few degrees expose only the bare margin. Portrait decoding can run during the lift.
        return filtered ? 0 : Math.min(0.17, Math.max(0, (now - requestedAt) / duration()));
    }

    private double progress(long now) {
        return waiting() ? initialLift(now) : Math.min(1, Math.max(0, (now - startedAt) / duration()));
    }

    void paint(Graphics2D graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.translate(X, Y);
            if (waiting() && filtered) {
                g.drawImage(before, 0, 0, null);
                return;
            }
            double t = progress(System.nanoTime());
            double phase = t * t * (3 - 2 * t);
            if (filtered) {
                half(g, after, true);
                g.setComposite(AlphaComposite.SrcOver.derive((float) (1 - phase)));
                half(g, before, true);
                return;
            }
            half(g, before, !forward);
            if (after != null) half(g, after, forward);
            double angle = phase * Math.PI;
            double lift = Math.sin(angle);
            boolean outgoing = phase < 0.5;
            boolean right = outgoing == forward;
            int side = right ? 1 : -1;
            double widthScale = Math.abs(Math.cos(angle));
            double outerX = HINGE + side * OUTER_EDGE * widthScale;

            // Light falls from the upper left. The shadow widens as the free edge rises.
            double shadowWidth = 64 * lift;
            if (shadowWidth > 0.5) {
                float edge = (float) outerX;
                g.setPaint(new GradientPaint(edge, 0, new Color(22, 17, 8, (int) (75 * lift)),
                        (float) (edge + shadowWidth), 0, new Color(22, 17, 8, 0)));
                Path2D shadow = new Path2D.Double();
                shadow.moveTo(edge, CLOTH_TOP);
                shadow.lineTo(edge + shadowWidth, CLOTH_TOP + 7 * lift);
                shadow.lineTo(edge + shadowWidth, CLOTH_BOTTOM + 9 * lift);
                shadow.lineTo(edge, CLOTH_BOTTOM);
                shadow.closePath();
                g.fill(shadow);
            }
            paintLeaf(g, outgoing ? before : after, side, widthScale, lift);
        } finally {
            g.dispose();
        }
    }

    private static void half(Graphics2D g, BufferedImage image, boolean right) {
        int x = right ? HINGE : 0;
        g.drawImage(image, x, 0, x + HINGE, HEIGHT, x, 0, x + HINGE, HEIGHT, null);
    }

    private static void paintLeaf(Graphics2D g, BufferedImage spread, int side, double scale, double lift) {
        // Adjacent strips share their end coordinates. Both images stay in native reading order.
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        int source = HINGE + side * INNER_EDGE;
        int dest = HINGE + (int) Math.round(side * INNER_EDGE * scale);
        int top = CLOTH_TOP;
        int bottom = CLOTH_BOTTOM;
        for (int i = 1; i <= STRIPS; i++) {
            double u = (double) i / STRIPS;
            int distance = INNER_EDGE + (int) Math.round((OUTER_EDGE - INNER_EDGE) * u);
            int nextSource = HINGE + side * distance;
            double bow = 0.055 * lift * Math.sin(Math.PI * u);
            int nextDest = HINGE + (int) Math.round(side * scale * (distance + bow * OUTER_EDGE));
            int nextTop = CLOTH_TOP - (int) Math.round(lift * (18 * u + 4 * Math.sin(Math.PI * u)));
            int nextBottom = CLOTH_BOTTOM - (int) Math.round(lift * 2 * u);
            if (dest != nextDest) {
                int left = Math.min(dest, nextDest), right = Math.max(dest, nextDest);
                g.drawImage(spread, left, (top + nextTop) / 2, right, (bottom + nextBottom) / 2,
                        Math.min(source, nextSource), CLOTH_TOP, Math.max(source, nextSource), CLOTH_BOTTOM, null);
            }
            source = nextSource;
            dest = nextDest;
            top = nextTop;
            bottom = nextBottom;
        }
        if (lift > 0.01) {
            double edge = side * 1.35 * lift;
            Path2D rim = new Path2D.Double();
            rim.moveTo(dest, top + 2);
            rim.lineTo(dest + edge, top + 8);
            rim.lineTo(dest + edge, bottom - 8);
            rim.lineTo(dest, bottom - 2);
            rim.closePath();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(new Color(231, 195, 131, (int) (230 * lift * lift)));
            g.fill(rim);
        }
    }
}

