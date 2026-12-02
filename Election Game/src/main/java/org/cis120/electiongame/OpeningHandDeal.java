package org.cis120.electiongame;

import java.awt.AWTEvent;
import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics;
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.event.AWTEventListener;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import javax.swing.ImageIcon;
import javax.swing.JLabel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import org.cis120.electiongame.DealerTray.Kind;

/** Deals the hands chosen by the model, both for a new match and for a round refill. */
final class OpeningHandDeal {
    private static final int BEAT_MS = 62;
    private static final int FLIGHT_MS = 250;
    private final CpuTableDeal table;
    private final List<Flight> cards = new ArrayList<>();
    private final Timer timer = new Timer(16, event -> advance());
    private final AWTEventListener input = this::handleInput;
    private int tableWidth, tableHeight;
    private long started;
    private Runnable onBeat;

    OpeningHandDeal(CpuTableDeal table) {
        this.table = table;
    }

    /** Preserve the real icon, layout and hit target while its card is moving. */
    static final class CardLabel extends JLabel {
        private boolean pending;

        CardLabel(ImageIcon icon) {
            super(icon);
        }

        void setPending(boolean value) {
            pending = value;
            repaint();
        }

        @Override public void paint(Graphics g) {
            if (!pending) super.paint(g);
        }
    }

    private static final class Flight {
        final Kind kind;
        final int delay;
        final Rectangle origin, destination;
        final CardLabel label;
        final ImageIcon face;
        final boolean audible;
        boolean departed, landed;
        Rectangle moving;
        ImageIcon image;

        Flight(Kind kind, int delay, Rectangle origin, Rectangle destination, CardLabel label,
                ImageIcon face, boolean audible) {
            this.kind = kind;
            this.delay = delay;
            this.origin = origin;
            this.destination = destination;
            this.label = label;
            this.face = face;
            this.audible = audible;
        }
    }

    void start(Container farHand, Container nearHand, boolean policiesOpen, Player near, Player far,
            boolean opening, Runnable sound) {
        finish();
        if (!table.isShowing()) return;
        tableWidth = table.getWidth();
        tableHeight = table.getHeight();
        addSeat(farHand, Kind.CANDIDATE, far, false, opening);
        addSeat(nearHand, policiesOpen ? Kind.POLICY : Kind.CANDIDATE, near, true, opening);
        if (cards.isEmpty()) return;
        // Paint the most recently dealt cards on top when their paths overlap.
        cards.sort((a, b) -> Integer.compare(a.delay, b.delay));
        for (Flight card : cards) {
            if (card.label != null) card.label.setPending(true);
        }
        onBeat = sound;
        Toolkit.getDefaultToolkit().addAWTEventListener(input,
                AWTEvent.MOUSE_EVENT_MASK | AWTEvent.MOUSE_WHEEL_EVENT_MASK | AWTEvent.KEY_EVENT_MASK);
        started = System.nanoTime();
        timer.start();
        advance();
    }

    private void addSeat(Container row, Kind visible, Player player, boolean near, boolean opening) {
        int candidates = player.getHand().size();
        int policies = player.getPolicies().size();
        int drawCandidates = opening ? candidates : Math.min(1, candidates);
        int drawPolicies = opening ? policies : Math.min(2, policies);
        int seatDelay = near ? BEAT_MS : 0;
        for (int i = 0; i < drawCandidates; i++) {
            addCard(row, visible, near, Kind.CANDIDATE, candidates - drawCandidates + i,
                    seatDelay + 2 * i * BEAT_MS, true);
        }
        // The opening's 15 policies travel in small packets alongside the five candidate beats.
        // A refill has a separate beat for each of the two appended policy cards.
        int beats = Math.max(1, drawCandidates);
        for (int i = 0; i < drawPolicies; i++) {
            int beat = opening ? i * beats / drawPolicies : i + 1;
            int firstInPacket = (beat * drawPolicies + beats - 1) / beats;
            int stagger = opening ? 12 + (i - firstInPacket) * 12 : 0;
            addCard(row, visible, near, Kind.POLICY, policies - drawPolicies + i,
                    seatDelay + 2 * beat * BEAT_MS + stagger, !opening);
        }
    }

    private void addCard(Container row, Kind visible, boolean near, Kind kind, int index,
            int delay, boolean audible) {
        Rectangle origin = table.tray.origin(kind);
        if (origin.isEmpty()) return;
        CardLabel label = null;
        if (kind == visible && index < row.getComponentCount()) {
            Component child = row.getComponent(index);
            if (child instanceof CardLabel && child.isShowing()) {
                CardLabel card = (CardLabel) child;
                if (card.getIcon() instanceof ImageIcon && !card.getVisibleRect().isEmpty()) label = card;
            }
        }
        Rectangle destination;
        if (label != null) {
            destination = table.iconBounds(label, label.getIcon());
        } else {
            destination = hiddenHandBounds(near, tableWidth, tableHeight, origin);
        }
        ImageIcon face = near && label != null ? (ImageIcon) label.getIcon() : null;
        cards.add(new Flight(kind, delay, origin, destination, label, face, audible));
    }

    /** Concealed cards enter the same hand from the deal or when withdrawn from the board. */
    static Rectangle hiddenHandBounds(boolean near, int tableWidth, int tableHeight, Rectangle card) {
        int x = near ? (int) (tableWidth * .86) : (int) (tableWidth * .57);
        return new Rectangle(x - card.width / 2, near ? tableHeight : -card.height, card.width, card.height);
    }

    private void handleInput(AWTEvent event) {
        int id = event.getID();
        if (id != MouseEvent.MOUSE_PRESSED && id != MouseEvent.MOUSE_WHEEL && id != KeyEvent.KEY_PRESSED) return;
        if (!(event.getSource() instanceof Component)) return;
        Component source = (Component) event.getSource();
        Window window = SwingUtilities.getWindowAncestor(table);
        if (source == window || SwingUtilities.getWindowAncestor(source) == window) finish();
    }

    private void advance() {
        if (tableWidth != table.getWidth() || tableHeight != table.getHeight()) {
            finish();
            return;
        }
        long elapsed = (System.nanoTime() - started) / 1_000_000L;
        boolean complete = true;
        for (Flight card : cards) {
            if (card.landed) continue;
            if (card.label != null && !card.label.isShowing()) {
                finish();
                return;
            }
            long age = elapsed - card.delay;
            if (age < 0) {
                complete = false;
                break;
            }
            if (!card.departed) {
                card.departed = true;
                if (card.audible) onBeat.run();
            }
            if (card.moving != null) table.repaint(card.moving);
            if (age >= FLIGHT_MS) {
                card.moving = null;
                card.landed = true;
                if (card.label != null) card.label.setPending(false);
            } else {
                complete = false;
                position(card, age / (double) FLIGHT_MS);
                table.repaint(card.moving);
            }
        }
        if (complete) finish();
    }

    private void position(Flight card, double t) {
        Rectangle r = CpuTableDeal.between(card.origin, card.destination, t * t * (3 - 2 * t));
        card.image = table.tray.back(card.kind);
        if (card.face != null) {
            double turn = Math.max(0, Math.min(1, (t - .36) / .48));
            int width = Math.max(2, (int) Math.round(r.width * Math.abs(Math.cos(Math.PI * turn))));
            r.x += (r.width - width) / 2;
            r.width = width;
            if (turn >= .5) card.image = card.face;
        }
        card.moving = r;
    }

    void paint(Graphics g) {
        for (Flight card : cards) {
            if (card.moving != null) table.paintCard(g, card.image, card.moving);
        }
    }

    void finish() {
        if (cards.isEmpty()) return;
        timer.stop();
        Toolkit.getDefaultToolkit().removeAWTEventListener(input);
        for (Flight card : cards) {
            if (card.moving != null) table.repaint(card.moving);
            if (card.label != null && !card.landed) card.label.setPending(false);
        }
        cards.clear();
        onBeat = null;
    }
}
