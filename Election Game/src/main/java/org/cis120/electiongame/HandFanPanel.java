package org.cis120.electiongame;

import java.awt.Component;
import java.awt.Graphics;
import java.awt.Point;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import javax.swing.Icon;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.Timer;

/** Briefly paints the two visible hands using their existing card icons. */
class HandFanPanel extends JPanel {
    private static final int DURATION_MS = 230;
    private final Timer fanTimer = new Timer(16, e -> advanceFan());
    private List<Face> outgoing = Collections.emptyList();
    private List<Face> incoming = Collections.emptyList();
    private Rectangle viewport;
    private long started;
    private boolean toPolicies;

    static final class Face {
        final Icon icon;
        final int x, y;

        Face(Icon icon, int x, int y) {
            this.icon = icon;
            this.x = x;
            this.y = y;
        }
    }

    final List<Face> visibleFaces() {
        Rectangle view = getVisibleRect();
        List<Face> result = new ArrayList<>();
        for (Component child : getComponents()) {
            if (!(child instanceof JLabel) || !child.isVisible() || !view.intersects(child.getBounds())) continue;
            Icon icon = ((JLabel) child).getIcon();
            if (icon != null) {
                result.add(new Face(icon, child.getX() - view.x + (child.getWidth() - icon.getIconWidth()) / 2,
                        child.getY() - view.y + (child.getHeight() - icon.getIconHeight()) / 2));
            }
        }
        return result;
    }

    final int calculateDropIndex(Point drop) {
        int index = 0;
        for (Component card : getComponents()) {
            if (drop.x < card.getX() + card.getWidth() / 2) break;
            index++;
        }
        return index;
    }

    final boolean isFanning() { return fanTimer.isRunning(); }

    final void fanFrom(List<Face> previous, boolean policies) {
        if (previous.isEmpty() || !isShowing()) return;
        incoming = visibleFaces();
        if (incoming.isEmpty()) return;
        outgoing = previous;
        toPolicies = policies;
        viewport = getVisibleRect();
        started = System.nanoTime();
        fanTimer.start();
        repaint(viewport);
    }

    final void cancelFan() {
        if (!isFanning()) return;
        fanTimer.stop();
        outgoing = Collections.emptyList();
        incoming = Collections.emptyList();
        repaint(viewport);
    }

    private double progress() {
        return (System.nanoTime() - started) / (DURATION_MS * 1_000_000.0);
    }

    private void advanceFan() {
        if (progress() >= 1 || !viewport.equals(getVisibleRect())) cancelFan();
        else repaint(viewport);
    }

    @Override public void removeNotify() {
        cancelFan();
        super.removeNotify();
    }

    @Override protected boolean isPaintingOrigin() { return true; }

    @Override protected void paintChildren(Graphics graphics) {
        if (!isFanning() || !viewport.equals(getVisibleRect())) {
            super.paintChildren(graphics);
            return;
        }
        double time = progress();
        Graphics g = graphics.create(viewport.x, viewport.y, viewport.width, viewport.height);
        try {
            // The outgoing row stacks at one edge. The other hand opens from the opposite edge.
            if (time < .55) paintHand(g, outgoing, 1 - ease(time / .55), toPolicies);
            if (time > .25) paintHand(g, incoming, ease((time - .25) / .75), !toPolicies);
        } finally {
            g.dispose();
        }
    }

    private void paintHand(Graphics g, List<Face> cards, double spread, boolean left) {
        for (int i = 0; i < cards.size(); i++) {
            Face face = cards.get(i);
            int stack = left ? -face.icon.getIconWidth() - 3 * i : viewport.width + 3 * i;
            int x = (int) Math.round(stack + (face.x - stack) * spread);
            face.icon.paintIcon(this, g, x, face.y);
        }
    }

    private static double ease(double t) {
        t = Math.max(0, Math.min(1, t));
        return t * t * (3 - 2 * t);
    }
}
