package org.cis120.electiongame;

import java.awt.*;
import java.net.URL;
import java.util.ArrayDeque;
import java.util.Collection;
import java.util.Deque;
import javax.swing.*;

/** One mouse-transparent queue shared by all screens in a game window. */
final class AchievementNotice extends JComponent {
    private static final String KEY = AchievementNotice.class.getName();
    private static final int SLIDE = 235, HOLD = 2700;
    private final Deque<CampaignObjective> queue = new ArrayDeque<>();
    private final Timer timer = new Timer(16, e -> tick());
    private final Image face;
    private long started;
    private final JLayeredPane pane;

    private AchievementNotice(JLayeredPane pane) {
        this.pane = pane;
        URL url = RunElectionGameCombined.loadResourceURL("files/clubhouse-pin.png");
        face = url == null ? null : new ImageIcon(url).getImage();
        setFocusable(false);
        setVisible(false);
        pane.add(this, Integer.valueOf(JLayeredPane.DRAG_LAYER + 1));
    }

    static void show(JFrame frame, Collection<CampaignObjective> awards) {
        if (frame == null || awards.isEmpty()) return;
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(() -> show(frame, awards));
            return;
        }
        JLayeredPane pane = frame.getLayeredPane();
        AchievementNotice notice = (AchievementNotice) pane.getClientProperty(KEY);
        if (notice == null) {
            notice = new AchievementNotice(pane);
            pane.putClientProperty(KEY, notice);
        }
        notice.queue.addAll(awards);
        if (!notice.timer.isRunning()) notice.next();
    }

    static void clear(JFrame frame) {
        if (frame == null) return;
        AchievementNotice notice = (AchievementNotice) frame.getLayeredPane().getClientProperty(KEY);
        if (notice != null) {
            notice.queue.clear();
            notice.next();
        }
    }

    private void next() {
        setVisible(!queue.isEmpty());
        if (queue.isEmpty()) {
            timer.stop();
            return;
        }
        started = System.nanoTime();
        getAccessibleContext().setAccessibleName("Achievement unlocked: " + queue.peek().getName());
        tick();
        timer.start();
    }

    @Override public javax.accessibility.AccessibleContext getAccessibleContext() {
        if (accessibleContext == null) accessibleContext = new AccessibleJComponent() {};
        return accessibleContext;
    }

    @Override public boolean contains(int x, int y) { return false; }

    private void tick() {
        double elapsed = (System.nanoTime() - started) / 1_000_000.0;
        if (elapsed >= 2 * SLIDE + HOLD) {
            queue.remove();
            next();
            return;
        }
        double t = Math.max(0, Math.min(1, Math.min(elapsed, 2 * SLIDE + HOLD - elapsed) / SLIDE));
        double eased = t * t * (3 - 2 * t);
        double scale = Math.min(pane.getWidth() / 1920.0, pane.getHeight() / 1200.0);
        int width = Math.min(pane.getWidth(), Math.max(245, (int) Math.round(460 * scale)));
        int inset = (int) Math.round(25 * scale);
        setBounds(pane.getWidth() - (int) Math.round((width + inset) * eased),
                (int) Math.round(13 * scale), width, Math.max(1, width * 164 / 880));
        repaint();
    }

    @Override protected void paintComponent(Graphics graphics) {
        if (queue.isEmpty()) return;
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.scale(getWidth() / 880.0, getHeight() / 164.0);
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            if (face != null) g.drawImage(face, 0, 0, 880, 164, this);
            else { g.setColor(new Color(0x192c40)); g.fillRoundRect(4, 10, 868, 144, 22, 22); }
            g.setColor(new Color(0xe5bf73));
            g.setFont(GameFonts.font(Font.BOLD, 24));
            g.drawString("ACHIEVEMENT UNLOCKED", 162, 62);
            String name = queue.peek().getName();
            Font font = GameFonts.titleFont(61);
            int measured = g.getFontMetrics(font).stringWidth(name);
            if (measured > 660) font = font.deriveFont(61f * 660 / measured);
            g.setFont(font);
            g.setColor(new Color(0xffefd4));
            g.drawString(name, 162, 117);
        } finally { g.dispose(); }
    }
}
