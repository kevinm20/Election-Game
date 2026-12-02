package org.cis120.electiongame;

import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.util.Arrays;
import java.util.concurrent.ThreadLocalRandom;
import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.JLabel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

/** Paints cards traveling across the match table, above the board and hands. */
final class CpuTableDeal extends BackgroundPanel {
    private static final int READ_MS = 5000;
    private static final int WINDOW_MS = 30000;
    private static final int SLIDE_MS = 300;
    private MatchScoreboard scoreboard;
    RoundReveal roundReveal;
    final DealerTray tray = new DealerTray(this);
    final ElectionTableCards electionCards = new ElectionTableCards(this);
    final OpeningHandDeal openingDeal = new OpeningHandDeal(this);
    final PlayerCardSlide playerSlide = new PlayerCardSlide(this);
    private final Rectangle[] origins = new Rectangle[3];
    private final Timer timer = new Timer(0, event -> tick());
    private final JLabel[] sources = new JLabel[3];
    private final JLabel[] targets = new JLabel[3];
    private final ImageIcon[] backs = new ImageIcon[3];
    private final Rectangle[] moving = new Rectangle[3];
    private final int[] startMs = new int[3];
    private final Runnable playCardSound;
    private final boolean[] started = new boolean[3];
    private final boolean[] landed = new boolean[3];
    private long roundStart;
    private Icon candidateInHand;

    CpuTableDeal(String tableImage, Runnable playCardSound) {
        super(tableImage, true);
        this.playCardSound = playCardSound;
        timer.setRepeats(false);
    }

    void setHandCard(int slot, JLabel source) {
        sources[slot] = source;
        if (slot == 0) {
            candidateInHand = source.getIcon();
        }
    }

    private void showCandidateInHand(boolean present) {
        JLabel source = sources[0];
        if (source == null || source.isVisible() == present) return;
        source.setIcon(present ? candidateInHand : null);
        source.setVisible(present);
        // FlowLayout now centers exactly the backs still in the hand.
        source.getParent().doLayout();
        source.getParent().repaint();
    }

    JLabel slot(int index, ImageIcon placeholder, ImageIcon back) {
        backs[index] = back;
        JLabel label = new JLabel(landed[index] ? back : placeholder);
        label.getAccessibleContext().setAccessibleName(slotName(index));
        targets[index] = label;
        return label;
    }

    private String slotName(int index) {
        String name = index == 0 ? "CPU candidate" : "CPU policy " + index;
        return name + (landed[index] ? ", face down" : ", empty");
    }

    void startRound() {
        stopMotion();
        Arrays.fill(landed, false);
        Arrays.fill(started, false);
        Arrays.fill(origins, null);
        showCandidateInHand(true);
        roundStart = System.nanoTime();
        for (int i = 0; i < startMs.length; i++) {
            startMs[i] = READ_MS + ThreadLocalRandom.current().nextInt(WINDOW_MS - SLIDE_MS + 1);
        }
        tick();
    }

    void finishNow() {
        stopMotion();
        showCandidateInHand(false);
        for (int i = 0; i < landed.length; i++) land(i);
    }

    private void land(int i) {
        landed[i] = true;
        if (targets[i] != null) {
            targets[i].setIcon(backs[i]);
            targets[i].getAccessibleContext().setAccessibleName(slotName(i));
        }
    }

    private void stopMotion() {
        timer.stop();
        roundStart = 0;
        for (int i = 0; i < moving.length; i++) updateBounds(i, null);
    }

    @Override public void removeNotify() {
        electionCards.finish();
        openingDeal.finish();
        playerSlide.finish();
        stopMotion();
        showCandidateInHand(true);
        super.removeNotify();
    }

    private void tick() {
        if (roundStart == 0) return;
        int elapsed = (int) Math.min(Integer.MAX_VALUE, (System.nanoTime() - roundStart) / 1_000_000L);
        int next = Integer.MAX_VALUE;
        for (int i = 0; i < landed.length; i++) {
            if (landed[i]) continue;
            int age = elapsed - startMs[i];
            if (age >= 0) {
                if (!started[i]) {
                    started[i] = true;
                    playCardSound.run();
                }
                // Keep the launch position even if the hand recenters during this flight.
                JLabel source = sources[i];
                if (age < SLIDE_MS && origins[i] == null && source != null && source.isShowing()) {
                    origins[i] = iconBounds(source, source.getIcon());
                }
                if (i == 0) showCandidateInHand(false);
            }
            if (age < 0) {
                next = Math.min(next, -age);
            } else if (age >= SLIDE_MS) {
                updateBounds(i, null);
                land(i);
            } else {
                updateBounds(i, slideBounds(i, age / (double) SLIDE_MS));
                next = Math.min(next, Math.min(16, SLIDE_MS - age));
            }
        }
        // Sleep until the next card moves. Only a slide needs frame-rate updates.
        if (next != Integer.MAX_VALUE) {
            timer.setInitialDelay(next);
            timer.restart();
        }
    }

    Rectangle iconBounds(JLabel label, Icon icon) {
        if (label.getParent() instanceof CandidateColumn) {
            CandidateColumn column = (CandidateColumn) label.getParent();
            return SwingUtilities.convertRectangle(column, column.faceBounds(icon), this);
        }
        int w = icon.getIconWidth(), h = icon.getIconHeight();
        return SwingUtilities.convertRectangle(label,
                new Rectangle((label.getWidth() - w) / 2, (label.getHeight() - h) / 2, w, h), this);
    }

    private Rectangle slideBounds(int slot, double progress) {
        JLabel target = targets[slot];
        // Zoom replaces the slots. Keep time without drawing over the enlarged card.
        if (origins[slot] == null || target == null || !target.isShowing()) return null;
        Rectangle to = iconBounds(target, target.getIcon());
        return between(origins[slot], to, progress * progress * (3 - 2 * progress));
    }

    static Rectangle between(Rectangle from, Rectangle to, double ease) {
        return new Rectangle(blend(from.x, to.x, ease), blend(from.y, to.y, ease),
                blend(from.width, to.width, ease), blend(from.height, to.height, ease));
    }

    private static int blend(int a, int b, double progress) {
        return (int) Math.round(a + (b - a) * progress);
    }

    private void updateBounds(int index, Rectangle bounds) {
        Rectangle previous = moving[index];
        moving[index] = bounds;
        if (previous != null) repaint(previous);
        if (bounds != null) repaint(bounds);
    }

    void setScoreboard(MatchScoreboard value) {
        scoreboard = value;
    }

    @Override protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        tray.paint(graphics);
        if (scoreboard != null) scoreboard.paintMount(graphics, this);
    }

    @Override protected boolean isPaintingOrigin() { return true; }

    @Override protected void paintChildren(Graphics graphics) {
        super.paintChildren(graphics);
        for (int i = 0; i < moving.length; i++) {
            Rectangle r = moving[i];
            if (r == null || !targets[i].isShowing()) continue;
            paintCard(graphics, backs[i], r);
        }
        electionCards.paint(graphics);
        openingDeal.paint(graphics);
        playerSlide.paint(graphics);
        if (roundReveal != null) roundReveal.paint(graphics);
    }

    void paintCard(Graphics graphics, ImageIcon card, Rectangle bounds) {
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.drawImage(card.getImage(), bounds.x, bounds.y, bounds.width, bounds.height, this);
        } finally { g.dispose(); }
    }
}
