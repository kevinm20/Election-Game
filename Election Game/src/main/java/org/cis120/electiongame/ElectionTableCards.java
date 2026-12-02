package org.cis120.electiongame;

import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.geom.Area;
import javax.swing.ImageIcon;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

/** Moves the actual round election between the table and its winner's collection. */
final class ElectionTableCards {
    private static final int DEAL_MS = 270;
    private static final int CAPTURE_MS = 330;
    private final CpuTableDeal table;
    private final Timer timer = new Timer(16, event -> advance());
    private OpeningHandDeal.CardLabel slot;
    private WonElectionRack winner;
    private Election captured;
    private ImageIcon face;
    private ImageIcon movingFace;
    private Rectangle moving;
    private long started;

    ElectionTableCards(CpuTableDeal table) {
        this.table = table;
    }

    void deal(OpeningHandDeal.CardLabel center) {
        finish();
        if (center == null) return;
        center.setPending(false);
        if (center.isShowing()) start(center);
    }

    void capture(OpeningHandDeal.CardLabel center, Election election, WonElectionRack rack) {
        finish();
        winner = rack;
        winner.reserveNext();
        captured = election;
        start(center);
    }

    private void start(OpeningHandDeal.CardLabel center) {
        slot = center;
        face = (ImageIcon) center.getIcon();
        center.setPending(true);
        started = System.nanoTime();
        timer.start();
        advance();
    }

    private void advance() {
        if (!slot.isShowing() || slot.getWidth() == 0 || slot.getHeight() == 0) {
            finish();
            return;
        }
        boolean collecting = winner != null;
        int duration = collecting ? CAPTURE_MS : DEAL_MS;
        double t = (System.nanoTime() - started) / (duration * 1_000_000.0);
        if (t >= 1) {
            finish();
            return;
        }

        Rectangle center = table.iconBounds(slot, face);
        if (moving != null) table.repaint(moving);
        double progress = t * t * (3 - 2 * t);
        if (collecting) {
            Rectangle miniature = winner.nextSlot();
            if (miniature.isEmpty() || !winner.isShowing()) {
                finish();
                return;
            }
            Rectangle to = SwingUtilities.convertRectangle(winner, miniature, table);
            moving = CpuTableDeal.between(center, to, progress);
            movingFace = face;
        } else {
            Rectangle from = table.tray.origin(DealerTray.Kind.ELECTION);
            if (from == null || from.isEmpty()) {
                finish();
                return;
            }
            // Drop beside the far hand before curving into the center of the table.
            double rest = 1 - progress;
            int boardTop = SwingUtilities.convertPoint(slot.getParent(), 0, 0, table).y;
            int bendY = Math.max(center.y, boardTop + from.height / 3);
            moving = CpuTableDeal.between(from, center, progress);
            moving.x = (int) Math.round(from.x + (center.x - from.x) * progress * progress);
            moving.y = (int) Math.round(rest * rest * from.y + 2 * rest * progress * bendY
                    + progress * progress * center.y);
            // Keep the stock's colors visible as the card lifts, then rotate it about its vertical axis.
            double turn = Math.max(0, Math.min(1, (t - .18) / .64));
            movingFace = turn < .5 ? table.tray.back(DealerTray.Kind.ELECTION) : face;
            int width = Math.max(2, (int) Math.round(moving.width * Math.abs(Math.cos(Math.PI * turn))));
            moving.x += (moving.width - width) / 2;
            moving.width = width;
        }
        table.repaint(moving);
    }

    void paint(Graphics g) {
        if (moving == null || movingFace == null) return;
        Rectangle hand = winner == null ? table.tray.opponentHandBounds() : null;
        if (hand == null || !moving.intersects(hand)) {
            table.paintCard(g, movingFace, moving);
            return;
        }
        // On shallow windows the center card can extend into the hand row. Pass behind its backs.
        Graphics2D behind = (Graphics2D) g.create();
        try {
            Area visible = new Area(moving);
            visible.subtract(new Area(hand));
            behind.clip(visible);
            table.paintCard(behind, movingFace, moving);
        } finally {
            behind.dispose();
        }
    }

    void finish() {
        if (slot == null) return;
        timer.stop();
        if (moving != null) table.repaint(moving);
        if (winner != null) {
            winner.addWin(captured, face);
        } else {
            slot.setPending(false);
        }
        moving = null;
        movingFace = null;
        slot = null;
        winner = null;
        captured = null;
        face = null;
    }
}
