package org.cis120.electiongame;

import java.awt.Graphics;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;
import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

/** Paints the cards involved in a committed move on one animation clock. */
final class PlayerCardSlide {
    private static final int DURATION_MS = 125;
    private final CpuTableDeal table;
    private final Timer timer = new Timer(16, e -> advance());
    private final List<Flight> flights = new ArrayList<>(3);

    private static final class Flight {
        final Rectangle origin;
        final JComponent target;
        final ImageIcon face;
        final Icon restingFace;
        final boolean returning;
        final long started = System.nanoTime();
        Rectangle moving;

        Flight(Rectangle from, JComponent target, ImageIcon face, Icon placeholder, boolean returning) {
            origin = moving = from;
            this.target = target;
            this.face = face;
            this.returning = returning;
            restingFace = target instanceof JLabel ? ((JLabel) target).getIcon() : null;
            if (restingFace != null) ((JLabel) target).setIcon(placeholder);
        }
    }

    PlayerCardSlide(CpuTableDeal table) {
        this.table = table;
    }

    Rectangle departFrom(JLabel source) {
        if (source == null || !source.isShowing()) return null;
        for (int i = 0; i < flights.size(); i++) {
            Flight flight = flights.get(i);
            if (flight.target == source) {
                finish(i);
                return flight.moving;
            }
        }
        return table.iconBounds(source, source.getIcon());
    }

    void start(Rectangle from, JLabel slot, ImageIcon face, ImageIcon placeholder) {
        begin(from, slot, face, placeholder, false);
    }

    void returnToHand(Rectangle from, JLabel card, JComponent handSwitch, boolean policy) {
        JComponent destination = card;
        if (!card.isShowing() || card.getVisibleRect().width == 0) destination = policy ? table : handSwitch;
        if (destination.isShowing()) begin(from, destination, (ImageIcon) card.getIcon(), null, true);
    }

    private void begin(Rectangle from, JComponent target, ImageIcon face, Icon placeholder, boolean returning) {
        flights.add(new Flight(from, target, face, placeholder, returning));
        table.repaint(from);
        timer.start();
    }

    private Rectangle landingBounds(Flight f) {
        if (f.restingFace != null) return table.iconBounds((JLabel) f.target, f.restingFace);
        if (f.target == table) {
            Rectangle stock = table.tray.origin(DealerTray.Kind.POLICY);
            return OpeningHandDeal.hiddenHandBounds(true, table.getWidth(), table.getHeight(),
                    stock.isEmpty() ? f.origin : stock);
        }
        double scale = Math.min(f.target.getHeight() * .65 / f.face.getIconHeight(),
                (double) f.target.getWidth() / f.face.getIconWidth());
        int w = Math.max(1, (int) Math.round(f.face.getIconWidth() * scale));
        int h = Math.max(1, (int) Math.round(f.face.getIconHeight() * scale));
        return SwingUtilities.convertRectangle(f.target,
                new Rectangle((f.target.getWidth() - w) / 2, (f.target.getHeight() - h) / 2, w, h), table);
    }

    private void advance() {
        long now = System.nanoTime();
        for (int i = flights.size() - 1; i >= 0; i--) {
            Flight f = flights.get(i);
            double t = (now - f.started) / (DURATION_MS * 1_000_000.0);
            if (t >= 1 || !f.target.isShowing() || (f.returning && f.target.getVisibleRect().isEmpty())) {
                finish(i);
            } else {
                Rectangle previous = f.moving;
                f.moving = CpuTableDeal.between(f.origin, landingBounds(f), 1 - (1 - t) * (1 - t));
                table.repaint(previous);
                table.repaint(f.moving);
            }
        }
    }

    void paint(Graphics graphics) {
        for (Flight f : flights) table.paintCard(graphics, f.face, f.moving);
    }

    void finishReturn() {
        for (int i = flights.size() - 1; i >= 0; i--) {
            if (flights.get(i).returning) finish(i);
        }
    }

    void finish() {
        while (!flights.isEmpty()) finish(flights.size() - 1);
    }

    private void finish(int index) {
        Flight f = flights.remove(index);
        if (f.restingFace != null) ((JLabel) f.target).setIcon(f.restingFace);
        table.repaint(f.moving);
        if (flights.isEmpty()) timer.stop();
    }
}
