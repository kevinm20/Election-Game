package org.cis120.electiongame;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.util.function.Consumer;
import javax.swing.JLabel;
import javax.swing.Timer;
import org.cis120.electiongame.RoundScoreBreakdown.Beat;
import org.cis120.electiongame.RoundScoreBreakdown.Side;

/** Times and paints the count on the played cards. Game state changes only at announcement. */
final class RoundReveal {
    private static final Beat[] ORDER = Beat.values();
    private static final int BEAT_MILLIS = 2000;
    private static final Color INK = new Color(39, 29, 26);
    private static final Color GOLD = new Color(255, 211, 111);
    private static final Color CREAM = new Color(255, 245, 216);
    private final CpuTableDeal table;
    private final RoundScoreBreakdown score;
    private final JLabel[] nearCards, farCards;
    private final boolean firstNear;
    private final Timer beatTimer = new Timer(BEAT_MILLIS, e -> advance());
    private final Timer animationTimer = new Timer(32, e -> animateCount());
    private int stepIndex = -1;
    private long began;
    private int age;
    private int firstBefore, secondBefore;
    private Consumer<String> caption;
    private Runnable announce;

    RoundReveal(CpuTableDeal table, RoundScoreBreakdown score, JLabel[] nearCards, JLabel[] farCards, boolean firstNear) {
        this.table = table;
        this.score = score;
        this.nearCards = nearCards;
        this.farCards = farCards;
        this.firstNear = firstNear;
    }

    Beat currentBeat() {
        return stepIndex < 0 ? null : ORDER[stepIndex];
    }

    boolean isAnnounced() {
        return stepIndex >= 0 && announce == null;
    }

    void start(Consumer<String> showCaption, Runnable onAnnouncement) {
        caption = showCaption;
        announce = onAnnouncement;
        nextBeat();
        beatTimer.start();
    }

    private void nextBeat() {
        if (stepIndex >= 0) {
            firstBefore += score.first.points(currentBeat());
            secondBefore += score.second.points(currentBeat());
        }
        stepIndex++;
        age = 0;
        began = System.nanoTime();
        caption.accept(score.label(currentBeat()));
        repaintBoard();
        animationTimer.restart();
    }

    private void advance() {
        if (announce == null) return;
        Beat beat = currentBeat();
        boolean last = beat == Beat.TIEBREAKER || (beat == Beat.SIDE_TWO && !score.tied());
        if (last) finish();
        else nextBeat();
    }

    private void animateCount() {
        age = (int) ((System.nanoTime() - began) / 1_000_000L);
        repaintBoard();
        if (age >= 450) animationTimer.stop();
    }

    void finish() {
        if (announce == null) return;
        beatTimer.stop();
        animationTimer.stop();
        Runnable completion = announce;
        announce = null;
        caption = null;
        repaintBoard();
        completion.run();
    }

    private void repaintBoard() {
        Component board = ((BorderLayout) table.getLayout()).getLayoutComponent(BorderLayout.CENTER);
        if (board != null) table.repaint(board.getBounds());
    }

    void paint(Graphics graphics) {
        if (stepIndex < 0) return;
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            paintSeat(g, nearCards, firstNear ? score.first : score.second, firstNear ? firstBefore : secondBefore, true);
            paintSeat(g, farCards, firstNear ? score.second : score.first, firstNear ? secondBefore : firstBefore, false);
        } finally {
            g.dispose();
        }
    }

    private void paintSeat(Graphics2D g, JLabel[] cards, Side side, int before, boolean near) {
        if (cards[0] == null) return;
        Beat beat = currentBeat();
        Rectangle candidate = table.iconBounds(cards[0], cards[0].getIcon());
        float scale = Math.max(.5f, candidate.width / 183f);
        if (isAnnounced()) {
            paintTotal(g, candidate, scale, near, Integer.toString(side.total));
            return;
        }
        int mask = side.highlights(beat);
        for (int i = 0; i < cards.length; i++) {
            if ((mask & (1 << i)) != 0 && cards[i] != null) {
                Rectangle r = table.iconBounds(cards[i], cards[i].getIcon());
                g.setColor(new Color(255, 184, 62, Math.max(45, 140 - age / 4)));
                g.setStroke(new BasicStroke(7 * scale));
                g.drawRoundRect(r.x - 2, r.y - 2, r.width + 3, r.height + 3, 8, 8);
                g.setColor(CREAM);
                g.setStroke(new BasicStroke(Math.max(1f, 1.6f * scale)));
                g.drawRoundRect(r.x - 1, r.y - 1, r.width + 1, r.height + 1, 6, 6);
            }
        }
        int gain = side.points(beat);
        double count = Math.max(0, Math.min(1, (age - 100) / 210.0));
        String total = Integer.toString(before + (int) Math.round(gain * count));
        paintTotal(g, candidate, scale, near, total);
        String detail = null;
        if (beat == Beat.TIEBREAKER) detail = Integer.toString(side.tiebreakTotal);
        else if (gain > 0) detail = "+" + gain;
        if (detail != null) {
            g.setFont(GameFonts.font(Font.BOLD, Math.max(14, Math.round(29 * scale))));
            int shoulder = near ? candidate.x : candidate.x + candidate.width;
            int x = shoulder + (near ? 1 : -1) * (int) (20 * scale);
            int y = candidate.y - Math.round((17 + 5 * Math.min(age, 220) / 220f) * scale);
            int width = g.getFontMetrics().stringWidth(detail) + Math.round(16 * scale);
            pill(g, detail, x, y, width, Math.round(34 * scale), GOLD);
        }
    }

    private static void paintTotal(Graphics2D g, Rectangle candidate, float scale, boolean near, String total) {
        // The outside shoulder of each candidate stays clear of the won-election row.
        int shoulder = near ? candidate.x : candidate.x + candidate.width;
        int centerY = candidate.y + (int) (candidate.height * .45);
        g.setFont(GameFonts.font(Font.BOLD, Math.max(15, Math.round(32 * scale))));
        int badgeWidth = Math.max((int) (48 * scale), g.getFontMetrics().stringWidth(total) + (int) (14 * scale));
        int centerX = shoulder + (near ? -1 : 1) * (badgeWidth / 2 + (int) (5 * scale));
        pill(g, total, centerX, centerY, badgeWidth, Math.round(43 * scale), CREAM);
    }

    private static void pill(Graphics2D g, String text, int cx, int cy, int w, int h, Color ink) {
        int x = cx - w / 2, y = cy - h / 2;
        g.setColor(INK);
        g.fillRoundRect(x, y, w, h, h / 2, h / 2);
        g.setColor(new Color(181, 139, 73));
        g.setStroke(new BasicStroke(1.3f));
        g.drawRoundRect(x, y, w, h, h / 2, h / 2);
        FontMetrics fm = g.getFontMetrics();
        g.setColor(ink);
        g.drawString(text, cx - fm.stringWidth(text) / 2, cy + (fm.getAscent() - fm.getDescent()) / 2);
    }
}
