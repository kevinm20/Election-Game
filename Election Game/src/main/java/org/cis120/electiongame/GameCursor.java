package org.cis120.electiongame;

import java.awt.AWTEvent;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.Point;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.event.HierarchyEvent;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.net.URL;
import java.util.Collections;
import java.util.Locale;
import java.util.Set;
import java.util.WeakHashMap;
import javax.imageio.ImageIO;
import javax.swing.ImageIcon;
import javax.swing.JDialog;
import javax.swing.SwingUtilities;

final class GameCursor {
    static final Cursor ARROW = createArrow();

    private static final Set<Window> gameFrames = Collections.newSetFromMap(new WeakHashMap<Window, Boolean>());
    private static final boolean WINDOWS = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).startsWith("windows");
    private static boolean installed;

    private GameCursor() {
    }

    static synchronized void install(Window frame) {
        gameFrames.add(frame);
        frame.setCursor(ARROW);
        if (installed) {
            return;
        }
        // Dialogs and popup windows have their own cursor. Swing text controls can
        // also install one locally, even when their containing window uses the arrow.
        Toolkit.getDefaultToolkit().addAWTEventListener(event -> {
            HierarchyEvent change = (HierarchyEvent) event;
            if ((change.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) == 0) {
                return;
            }
            Component component = change.getComponent();
            if (WINDOWS && component instanceof JDialog) {
                JDialog dialog = (JDialog) component;
                if (SwingUtilities.isEventDispatchThread() && dialog.isShowing()) {
                    // AWT has shown the native dialog. Cover the board before the next input event.
                    ModalCursorBackdrop.update(dialog, gameFrames);
                } else {
                    SwingUtilities.invokeLater(() -> ModalCursorBackdrop.update(dialog, gameFrames));
                }
            }
            if ((component instanceof Window || component.isCursorSet())
                    && component.isShowing() && component.getCursor() != ARROW) {
                component.setCursor(ARROW);
            }
        }, AWTEvent.HIERARCHY_EVENT_MASK);
        installed = true;
    }

    private static Cursor createArrow() {
        try {
            Toolkit toolkit = Toolkit.getDefaultToolkit();
            Dimension size = toolkit.getBestCursorSize(32, 32);
            if (size.width <= 0 || size.height <= 0) {
                return Cursor.getDefaultCursor();
            }
            URL url = RunElectionGameCombined.loadResourceURL("files/mouse.PNG");
            BufferedImage source = url == null ? null : ImageIO.read(url);
            BufferedImage arrow = source == null ? null : trimTransparentMargins(source);
            if (arrow != null) {
                return toolkit.createCustomCursor(fitToCanvas(arrow, size),
                        new Point(0, 0), "Campaign Clash Arrow");
            }
        } catch (IOException | UnsupportedOperationException | SecurityException ex) {
            // The system pointer remains usable if custom artwork is unavailable.
        }
        return Cursor.getDefaultCursor();
    }

    private static BufferedImage trimTransparentMargins(BufferedImage source) {
        int width = source.getWidth();
        int height = source.getHeight();
        int left = width;
        int right = -1;
        int top = height;
        int bottom = -1;
        int[] row = new int[width];
        for (int y = 0; y < height; y++) {
            source.getRGB(0, y, width, 1, row, 0, width);
            for (int x = 0; x < width; x++) {
                if ((row[x] >>> 24) != 0) {
                    left = Math.min(left, x);
                    right = Math.max(right, x);
                    top = Math.min(top, y);
                    bottom = y;
                }
            }
        }
        return right < left ? null : source.getSubimage(left, top, right - left + 1, bottom - top + 1);
    }

    private static BufferedImage fitToCanvas(BufferedImage arrow, Dimension canvasSize) {
        double scale = Math.min(canvasSize.getWidth() / arrow.getWidth(),
                canvasSize.getHeight() / arrow.getHeight());
        int width = Math.max(1, (int) Math.round(arrow.getWidth() * scale));
        int height = Math.max(1, (int) Math.round(arrow.getHeight() * scale));
        BufferedImage canvas = new BufferedImage(canvasSize.width, canvasSize.height,
                BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = canvas.createGraphics();
        try {
            // The arrow's tip is the top-left pixel of the trimmed artwork.
            Image scaled = arrow.getScaledInstance(width, height, Image.SCALE_AREA_AVERAGING);
            new ImageIcon(scaled).paintIcon(null, graphics, 0, 0);
        } finally {
            graphics.dispose();
        }
        return canvas;
    }
}
