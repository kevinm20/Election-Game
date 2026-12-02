package org.cis120.electiongame;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.GradientPaint;
import java.awt.Insets;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.TexturePaint;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.net.URL;
import javax.imageio.ImageIO;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JScrollBar;
import javax.swing.UIManager;
import javax.swing.plaf.ComponentUI;
import javax.swing.plaf.basic.BasicArrowButton;
import javax.swing.plaf.basic.BasicScrollBarUI;

/** Draws the game's walnut and brass trim along either scrollbar axis. */
public final class GameScrollBarUI extends BasicScrollBarUI {
    private static final Color INK = new Color(47, 29, 21);
    private static final Color WALNUT = new Color(114, 72, 47);
    private static final Color BRASS = new Color(211, 165, 99);
    private static final Color LIGHT_BRASS = new Color(248, 214, 150);
    private static final TexturePaint[] WOOD = loadButtonGrain();
    private static int defaultCardSize = 275;

    private final int thickness;
    private final boolean showArrows;

    GameScrollBarUI(int cardSize) {
        this(cardSize, true);
    }

    private GameScrollBarUI(int cardSize, boolean showArrows) {
        thickness = Math.max(12, Math.min(26, Math.round(20f * cardSize / 275)));
        this.showArrows = showArrows;
    }

    static void useTrackOnly(JScrollBar bar) {
        bar.setUI(new GameScrollBarUI(defaultCardSize, false));
    }

    static void installDefaults(int cardSize) {
        defaultCardSize = cardSize;
        UIManager.put("ScrollBarUI", GameScrollBarUI.class.getName());
    }

    public static ComponentUI createUI(JComponent c) {
        return new GameScrollBarUI(defaultCardSize);
    }

    // The sheet contains the idle, hover and pressed strips from the game's blank buttons.
    private static TexturePaint[] loadButtonGrain() {
        TexturePaint[] result = new TexturePaint[3];
        URL resource = RunElectionGameCombined.loadResourceURL("files/policy-scroll-walnut.png");
        if (resource != null) {
            try {
                BufferedImage sheet = ImageIO.read(resource);
                if (sheet != null && sheet.getHeight() >= result.length) {
                    int h = sheet.getHeight() / result.length;
                    for (int i = 0; i < result.length; i++) {
                        BufferedImage row = sheet.getSubimage(0, i * h, sheet.getWidth(), h);
                        result[i] = new TexturePaint(row, new Rectangle(0, 0, row.getWidth(), h));
                    }
                }
            } catch (IOException e) {
                System.err.println("Could not load the scrollbar wood: " + e.getMessage());
            }
        }
        return result;
    }

    private Dimension barSize(int length, boolean vertical) {
        return vertical ? new Dimension(thickness, length) : new Dimension(length, thickness);
    }

    @Override
    public Dimension getPreferredSize(JComponent c) {
        return barSize(5 * thickness, ((JScrollBar) c).getOrientation() == JScrollBar.VERTICAL);
    }

    // Short lists and combo popups need room between the end caps to drag the thumb.
    private Dimension partSize(int naturalLength, int share, boolean vertical) {
        int length = naturalLength;
        if (vertical && scrollbar.getHeight() > 0) {
            Insets insets = scrollbar.getInsets();
            int available = Math.max(0, scrollbar.getHeight() - insets.top - insets.bottom);
            length = Math.min(length, available / share);
        }
        return barSize(length, vertical);
    }

    @Override
    protected Dimension getMinimumThumbSize() {
        return partSize(2 * thickness, 3, scrollbar.getOrientation() == JScrollBar.VERTICAL);
    }

    // Paint in horizontal coordinates so the grain, bevels and brass grip turn together.
    private static Dimension orientSurface(Graphics2D g, int width, int height, boolean vertical) {
        if (vertical) {
            g.translate(width, 0);
            g.rotate(Math.PI / 2);
            return new Dimension(height, width);
        }
        return new Dimension(width, height);
    }

    @Override
    protected void paintTrack(Graphics g, JComponent c, Rectangle r) {
        if (r.isEmpty()) {
            return;
        }
        Graphics2D rail = (Graphics2D) g.create(r.x, r.y, r.width, r.height);
        try {
            Dimension size = orientSurface(rail, r.width, r.height,
                    scrollbar.getOrientation() == JScrollBar.VERTICAL);
            int w = size.width;
            int h = size.height;
            rail.setPaint(new GradientPaint(0, 0, INK, 0, h, new Color(76, 49, 35)));
            rail.fillRect(0, 0, w, h);
            rail.setColor(new Color(29, 20, 16));
            rail.fillRect(0, 0, w, 2);
            rail.setColor(new Color(144, 101, 65));
            rail.drawLine(0, h - 1, w - 1, h - 1);
        } finally {
            rail.dispose();
        }
    }

    @Override
    protected void paintThumb(Graphics g, JComponent c, Rectangle r) {
        if (r.isEmpty()) {
            return;
        }
        Graphics2D face = (Graphics2D) g.create(r.x, r.y, r.width, r.height);
        try {
            Dimension size = orientSurface(face, r.width, r.height,
                    scrollbar.getOrientation() == JScrollBar.VERTICAL);
            int state = isDragging ? 2 : isThumbRollover() ? 1 : 0;
            if (!c.isEnabled()) {
                face.setComposite(AlphaComposite.SrcOver.derive(0.55f));
                state = 0;
            }
            paintWood(face, size.width, size.height, state, c.hasFocus());
            int middle = size.width / 2;
            int top = Math.max(3, size.height / 3);
            for (int x = middle - 4; x <= middle + 4; x += 4) {
                face.setColor(INK);
                face.drawLine(x, top, x, size.height - top - 1);
                face.setColor(BRASS);
                face.drawLine(x + 1, top, x + 1, size.height - top - 1);
            }
        } finally {
            face.dispose();
        }
    }

    private static void paintWood(Graphics2D g, int w, int h, int state, boolean focus) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(INK);
        g.fillRoundRect(0, 0, w, h, 5, 5);
        g.setPaint(WOOD[state] == null ? WALNUT : WOOD[state]);
        g.fillRoundRect(1, 1, w - 2, h - 2, 4, 4);
        g.setPaint(new GradientPaint(0, 1, new Color(255, 201, 131, state == 2 ? 15 : 55),
                0, h - 1, new Color(44, 23, 12, 28)));
        g.fillRoundRect(1, 1, w - 2, h - 2, 4, 4);
        g.setColor(focus || state == 1 ? LIGHT_BRASS : BRASS);
        g.drawRoundRect(1, 1, w - 3, h - 3, 4, 4);
        g.setColor(state == 2 ? INK : new Color(255, 220, 165, 80));
        g.drawLine(3, 2, w - 4, 2);
    }

    @Override
    protected JButton createDecreaseButton(int direction) {
        return createEndButton(direction);
    }

    @Override
    protected JButton createIncreaseButton(int direction) {
        return createEndButton(direction);
    }

    private JButton createEndButton(int direction) {
        if (showArrows) return new ArrowButton(direction);
        // BasicScrollBarUI still lays out its two buttons when this style uses only the track.
        JButton spacer = new JButton();
        spacer.setPreferredSize(new Dimension());
        spacer.setFocusable(false);
        spacer.setVisible(false);
        return spacer;
    }

    // BasicScrollBarUI updates BasicArrowButton directions when orientation or reading order changes.
    private final class ArrowButton extends BasicArrowButton {
        ArrowButton(int direction) {
            super(direction);
            setOpaque(false);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusable(false);
            setRolloverEnabled(true);
            setEnabled(scrollbar.isEnabled());
        }

        @Override
        public void setDirection(int direction) {
            super.setDirection(direction);
            String name;
            switch (direction) {
                case NORTH: name = "Scroll up"; break;
                case SOUTH: name = "Scroll down"; break;
                case WEST: name = "Scroll left"; break;
                default: name = "Scroll right"; break;
            }
            getAccessibleContext().setAccessibleName(name);
        }

        private boolean isVertical() {
            return getDirection() == NORTH || getDirection() == SOUTH;
        }

        @Override
        public Dimension getPreferredSize() {
            return partSize(thickness + 6, 5, isVertical());
        }

        @Override
        public void paint(Graphics g) {
            Graphics2D cap = (Graphics2D) g.create();
            try {
                Dimension size = orientSurface(cap, getWidth(), getHeight(), isVertical());
                boolean down = isEnabled() && getModel().isPressed() && getModel().isArmed();
                int state = down ? 2 : isEnabled() && getModel().isRollover() ? 1 : 0;
                paintWood(cap, size.width, size.height, state, false);
                double cx = size.width / 2.0;
                double cy = size.height / 2.0 + (down ? 1 : 0);
                double radius = Math.max(2.5, size.height * 0.19);
                boolean backward = getDirection() == WEST || getDirection() == NORTH;
                double offset = backward ? radius * 0.6 : -radius * 0.6;
                Path2D arrow = new Path2D.Double();
                arrow.moveTo(cx + offset, cy - radius);
                arrow.lineTo(cx - offset, cy);
                arrow.lineTo(cx + offset, cy + radius);
                cap.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                cap.setColor(isEnabled() ? LIGHT_BRASS : BRASS);
                cap.draw(arrow);
            } finally {
                cap.dispose();
            }
        }
    }
}
