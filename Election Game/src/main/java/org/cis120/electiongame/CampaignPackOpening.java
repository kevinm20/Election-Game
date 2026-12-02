package org.cis120.electiongame;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.ActionEvent;
import java.awt.event.HierarchyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.Locale;
import javax.swing.AbstractAction;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

/** Plays an already-awarded pack on the Rally Lights stage. */
final class CampaignPackOpening extends JPanel {
    private static final int W = 1440, H = 900, CX = W / 2, CY = 475, CW = 315, CH = 420;
    private static final double WRAPPER_TIME = 2.0, FLIP_TIME = .64;
    private static final double GATHER_FLIGHT = .42, GATHER_STAGGER = .12, GATHER_SETTLE = .06;
    private static final Color IVORY = new Color(252, 238, 212);
    private static final Color GOLD = new Color(238, 200, 139);
    private static final Color MUTED = new Color(220, 211, 188);
    private static final Rectangle ACTION = new Rectangle(1072, 793, 164, 49);
    private static final Rectangle QUICKSELL = new Rectangle(682, 793, 360, 49);
    private static final Font DISPLAY = GameFonts.titleFont(23);
    private static final Font BODY = GameFonts.font(Font.PLAIN, 24);

    private final String title, continueLabel;
    private final Runnable onContinue;
    private static final String OPEN_PROMPT = "Click pack to open";
    private final JButton sealedPack, action, quicksell;
    private final CardSlot[] slots;
    private final PackWrapperMotion wrapper;
    private final PackTableDeal deal;
    private final double openingRate;
    private final BufferedImage stage, back, button;
    private BufferedImage stageSized;
    private final Timer timer;
    private PackOpeningSound sound;
    private PackMusicVolume duckedMusic;

    private enum Phase { SEALED, WRAPPER, DEAL, TABLE, GATHER }
    private Phase phase = Phase.SEALED;
    private double since, pausedAt;
    private boolean enteredStage, ripPlayed, dealPlayed, completed;
    private int nextTap, revealed, duplicates, inspected = -1, selected = -1;

    private enum PullTier {
        ORDINARY(null, null), SILVER("silver", new Color(214, 225, 235)), GOLD("gold", new Color(255, 207, 95));

        final String cue;
        final Color rim;
        PullTier(String cue, Color rim) { this.cue = cue; this.rim = rim; }
        static PullTier of(double rating) {
            long displayedHundredths = Math.round(rating * 100);
            return displayedHundredths >= 600 ? GOLD : displayedHundredths >= 400 ? SILVER : ORDINARY;
        }
    }

    private static final double GLINT_SECONDS = .60;
    private double glintUntil;

    private static final class CardSlot {
        final JButton hit;
        final String name, rating;
        final BufferedImage face;
        final boolean duplicate;
        final PullTier tier;
        double glintAt = Double.NEGATIVE_INFINITY;
        boolean faceUp, flipSound;
        double flipStarted = Double.NaN;

        CardSlot(JButton hit, President card, boolean duplicate, BufferedImage face) {
            this.hit = hit;
            name = card.getName();
            tier = PullTier.of(card.getAv());
            rating = String.format(Locale.US, "%.2f", card.getAv());
            this.face = face;
            this.duplicate = duplicate;
        }

        boolean turning() { return !faceUp && !Double.isNaN(flipStarted); }
        String status() { return duplicate ? "Duplicate +1" : "New"; }
    }

    CampaignPackOpening(CampaignImageCache images, String title, String wrapperPath, List<President> cards,
            List<Boolean> duplicateFlags, String continueLabel, JButton quicksell, Runnable onContinue) {
        super(null);
        if (cards.isEmpty() || cards.size() != duplicateFlags.size()) {
            throw new IllegalArgumentException("A pack opening requires a status for each awarded card.");
        }
        this.title = title;
        this.continueLabel = continueLabel;
        this.onContinue = onContinue;
        this.quicksell = quicksell;
        setBackground(Color.BLACK);
        setFocusable(true);
        getAccessibleContext().setAccessibleName("Rally Lights pack opening");
        getAccessibleContext().setAccessibleDescription(title);
        stage = image(images, "files/rally-lights/stage.png", 1920, 1200, "");
        back = image(images, "files/rally-lights/back.png", 420, 560, "Campaign Clash");
        button = image(images, "files/matched-walnut/action-idle.png", 225, 75, "");
        wrapper = new PackWrapperMotion(image(images, wrapperPath, 1100, 1400, title));
        slots = new CardSlot[cards.size()];
        deal = new PackTableDeal(slots.length);
        // Keep the original recording at its native pitch. Its last beat is the last landing.
        openingRate = (WRAPPER_TIME + deal.duration) / PackOpeningSound.ROLL_SECONDS;
        sealedPack = hitButton();
        sealedPack.getAccessibleContext().setAccessibleName(OPEN_PROMPT);
        sealedPack.addActionListener(e -> openPack());
        add(sealedPack);
        for (int i = 0; i < slots.length; i++) {
            final int index = i;
            President card = cards.get(i);
            boolean duplicate = duplicateFlags.get(i);
            if (duplicate) duplicates++;
            JButton hit = hitButton();
            hit.addActionListener(e -> choose(index));
            CardInspection.onRightClick(hit, () -> {
                if (slots[index].faceUp) choose(index);
            });
            add(hit);
            slots[i] = new CardSlot(hit, card, duplicate, image(images, card.getImageURL(), 660, 880, card.getName()));
        }
        if (quicksell != null) add(quicksell);
        action = hitButton();
        action.addActionListener(e -> primary());
        add(action);
        timer = new Timer(16, e -> advance(clock()));
        timer.setCoalesce(true);
        addHierarchyListener(e -> {
            if ((e.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0) {
                // CardLayout can briefly expose a new child while adding it, before selecting its page.
                if (isShowing()) SwingUtilities.invokeLater(this::showingChanged);
                else showingChanged();
            }
        });
        addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent event) {
                if (SwingUtilities.isLeftMouseButton(event) && inspected >= 0) leaveInspection();
            }
        });
        bind("LEFT", () -> move(-1));
        bind("RIGHT", () -> move(1));
        bind("A", () -> { if (inspected < 0) revealAll(); });
        bind("ESCAPE", () -> {
            if (inspected >= 0) leaveInspection();
            else if (revealed != slots.length) revealAll();
        });
        bind("ENTER", this::activate);
        bind("SPACE", this::activate);
        refresh();
    }

    private static BufferedImage image(CampaignImageCache images, String path, int w, int h, String fallback) {
        ImageIcon icon = images.getFitted(path, w, h);
        if (icon != null) return (BufferedImage) icon.getImage();
        BufferedImage tile = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = tile.createGraphics();
        try {
            quality(g);
            g.setColor(fallback.isEmpty() ? new Color(42, 42, 46) : new Color(248, 238, 211));
            g.fillRect(0, 0, w, h);
            g.setColor(new Color(135, 112, 75));
            g.setStroke(new BasicStroke(5));
            g.drawRect(4, 4, w - 9, h - 9);
            Font f = DISPLAY.deriveFont(Math.max(12f, w * .09f));
            int measured = g.getFontMetrics(f).stringWidth(fallback);
            if (measured > w - 24) f = f.deriveFont(f.getSize2D() * (w - 24) / measured);
            g.setFont(f);
            FontMetrics m = g.getFontMetrics();
            g.setColor(new Color(43, 51, 45));
            g.drawString(fallback, (w - m.stringWidth(fallback)) / 2, (h + m.getAscent() - m.getDescent()) / 2);
        } finally {
            g.dispose();
        }
        return tile;
    }

    private JButton hitButton() {
        JButton hit = new JButton() {
            @Override protected void paintComponent(Graphics g) { /* The stage paints the moving face. */ }
        };
        hit.setOpaque(false);
        hit.setContentAreaFilled(false);
        hit.setBorderPainted(false);
        hit.setFocusPainted(false);
        hit.setRolloverEnabled(true);
        hit.getModel().addChangeListener(e -> repaint());
        return hit;
    }

    private static double clock() { return System.nanoTime() / 1_000_000_000.0; }
    private static double ease(double value) {
        double p = Math.min(1, Math.max(0, value));
        return p * p * (3 - 2 * p);
    }

    private void bind(String key, Runnable task) {
        getInputMap(WHEN_FOCUSED).put(KeyStroke.getKeyStroke(key), key);
        getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(KeyStroke.getKeyStroke(key), key);
        getActionMap().put(key, new AbstractAction() {
            @Override public void actionPerformed(ActionEvent e) { if (!completed) task.run(); }
        });
    }

    private void showingChanged() {
        if (isShowing() && !completed) {
            double now = clock();
            if (since == 0) since = now;
            else if (pausedAt != 0) {
                double pause = now - pausedAt;
                since += pause;
                for (CardSlot slot : slots) {
                    if (slot.turning()) slot.flipStarted += pause;
                    slot.glintAt += pause;
                }
                if (glintUntil > 0) glintUntil += pause;
            }
            pausedAt = 0;
            if (duckedMusic == null && revealed < slots.length) {
                SoundtrackPlayer player = GameAudioManager.getSoundtrackPlayer();
                if (player != null) {
                    duckedMusic = player.packVolume;
                    duckedMusic.enterPack();
                }
            }
            if (sound == null) {
                sound = new PackOpeningSound(!enteredStage);
                enteredStage = true;
                if (phase == Phase.WRAPPER || phase == Phase.DEAL) sound.startDrumroll(since);
            }
            SwingUtilities.invokeLater(this::requestFocusInWindow);
            refresh();
        } else {
            timer.stop();
            if (pausedAt == 0 && since != 0) pausedAt = clock();
            releaseMusic(false);
            if (sound != null) { sound.close(); sound = null; }
        }
    }

    void openPack() {
        if (phase != Phase.SEALED || !isShowing() || completed) return;
        since = clock();
        phase = Phase.WRAPPER;
        if (sound != null) sound.startDrumroll(since);
        requestFocusInWindow();
        refresh();
    }

    private void cue(String name) { if (sound != null) sound.play(name); }

    private void advance(double now) {
        if (completed) return;
        if (phase == Phase.GATHER) {
            double duration = GATHER_FLIGHT + gatherDelay(slots.length - 1) + GATHER_SETTLE;
            if (now - since >= duration) {
                completed = true;
                timer.stop();
                if (sound != null) { sound.close(); sound = null; }
                onContinue.run();
            } else {
                repaint();
            }
            return;
        }
        Phase priorPhase = phase;
        int priorRevealed = revealed;
        double elapsed = (now - since) * openingRate;
        if (phase == Phase.WRAPPER) {
            if (!ripPlayed && elapsed >= .62) { ripPlayed = true; cue("rip"); }
            if (!dealPlayed && elapsed >= 1.87) { dealPlayed = true; cue("deal"); }
            if (elapsed >= WRAPPER_TIME) {
                phase = Phase.DEAL;
            }
        }
        if (phase == Phase.DEAL) {
            elapsed -= WRAPPER_TIME;
            while (nextTap < slots.length && elapsed >= PackTableDeal.FLIGHT + nextTap * PackTableDeal.STAGGER) {
                cue("tap");
                nextTap++;
            }
            if (elapsed >= deal.duration) {
                phase = Phase.TABLE;
                if (sound != null) sound.stopDrumroll();
            }
        }
        if (phase == Phase.TABLE) {
            for (CardSlot slot : slots) {
                if (!slot.turning()) continue;
                elapsed = now - slot.flipStarted;
                if (elapsed >= .34 && !slot.flipSound) {
                    slot.flipSound = true;
                    cue("card");
                    if (slot.tier.cue != null) {
                        cue(slot.tier.cue);
                        startGlint(slot, slot.flipStarted + .50);
                    }
                }
                if (elapsed >= FLIP_TIME) { slot.faceUp = true; revealed++; }
            }
        }
        boolean glintFinished = glintUntil > 0 && now >= glintUntil;
        if (glintFinished) glintUntil = 0;
        if (priorPhase != phase || priorRevealed != revealed || glintFinished) {
            refresh();
        } else {
            repaint();
        }
    }

    private void choose(int index) {
        if (phase != Phase.TABLE || inspected >= 0 || completed) return;
        CardSlot slot = slots[index];
        selected = index;
        if (slot.faceUp) inspected = index;
        else if (!slot.turning()) slot.flipStarted = clock();
        refresh();
        if (inspected >= 0) action.requestFocusInWindow();
    }

    private void primary() {
        if (phase != Phase.TABLE || completed) return;
        if (inspected >= 0) { leaveInspection(); return; }
        if (revealed < slots.length) { revealAll(); return; }
        phase = Phase.GATHER;
        since = clock();
        refresh();
        requestFocusInWindow();
    }

    private void startGlint(CardSlot slot, double now) {
        slot.glintAt = now;
        glintUntil = Math.max(glintUntil, now + GLINT_SECONDS);
    }

    private void revealAll() {
        if (phase != Phase.TABLE || completed || revealed == slots.length) return;
        double now = clock();
        PullTier strongest = PullTier.ORDINARY;
        for (CardSlot slot : slots) {
            if (slot.faceUp) continue;
            if (!slot.flipSound && slot.tier != PullTier.ORDINARY) {
                startGlint(slot, now);
                if (slot.tier.ordinal() > strongest.ordinal()) strongest = slot.tier;
            }
            slot.faceUp = true;
        }
        if (strongest.cue != null) cue(strongest.cue);
        revealed = slots.length;
        refresh();
    }

    private void leaveInspection() {
        int index = inspected;
        inspected = -1;
        refresh();
        if (index >= 0) slots[index].hit.requestFocusInWindow();
    }

    private void move(int direction) {
        if (phase != Phase.TABLE) return;
        if (inspected >= 0) {
            for (int offset = 1; offset <= slots.length; offset++) {
                int candidate = Math.floorMod(inspected + direction * offset, slots.length);
                if (slots[candidate].faceUp) { inspected = candidate; break; }
            }
        } else {
            int focused = selected;
            for (int i = 0; i < slots.length; i++) if (slots[i].hit.isFocusOwner()) focused = i;
            selected = focused < 0 ? (direction > 0 ? 0 : slots.length - 1)
                    : Math.floorMod(focused + direction, slots.length);
            slots[selected].hit.requestFocusInWindow();
        }
        repaint();
    }

    private void activate() {
        if (phase == Phase.SEALED) openPack();
        else if (action.isFocusOwner()) primary();
        else if (quicksell != null && quicksell.isFocusOwner()) quicksell.doClick();
        else if (inspected >= 0) leaveInspection();
        else if (phase == Phase.TABLE) {
            for (int i = 0; i < slots.length; i++) if (slots[i].hit.isFocusOwner()) { choose(i); return; }
            choose(selected < 0 ? 0 : selected);
        }
    }

    private void releaseMusic(boolean lastCardRevealed) {
        if (duckedMusic == null) return;
        duckedMusic.leavePack(lastCardRevealed);
        duckedMusic = null;
    }

    private void refresh() {
        if (revealed == slots.length) releaseMusic(true);
        sealedPack.setVisible(phase == Phase.SEALED);
        action.setVisible(phase == Phase.TABLE);
        boolean moving = phase == Phase.WRAPPER || phase == Phase.DEAL || phase == Phase.GATHER || glintUntil > 0;
        for (int i = 0; i < slots.length; i++) {
            CardSlot slot = slots[i];
            moving |= slot.turning();
            slot.hit.setVisible(phase == Phase.TABLE && inspected < 0);
            slot.hit.setEnabled(!slot.turning());
            String access = slot.faceUp ? "Inspect " + slot.name : "Reveal card " + (i + 1) + " of " + slots.length;
            if (!access.equals(slot.hit.getAccessibleContext().getAccessibleName())) {
                slot.hit.getAccessibleContext().setAccessibleName(access);
            }
        }
        String label = inspected >= 0 ? "Back to cards" : revealed == slots.length ? continueLabel : "Reveal All";
        if (!label.equals(action.getText())) action.setText(label);
        if (quicksell != null) quicksell.setVisible(phase == Phase.TABLE && revealed == slots.length && inspected < 0);
        if (moving && isShowing() && since != 0 && !completed && pausedAt == 0) timer.start();
        else timer.stop();
        repaint();
    }

    @Override public Dimension getPreferredSize() { return new Dimension(W, H); }

    private double scale() { return Math.min(getWidth() / (double) W, getHeight() / (double) H); }

    private void place(JComponent component, double x, double y, double w, double h) {
        double s = scale();
        int left = (int) Math.round((getWidth() - W * s) / 2 + x * s);
        int top = (int) Math.round((getHeight() - H * s) / 2 + y * s);
        component.setBounds(left, top, Math.max(1, (int) Math.round(w * s)), Math.max(1, (int) Math.round(h * s)));
    }

    @Override public void doLayout() {
        Rectangle2D bounds = PackWrapperMotion.SEALED_BOUNDS;
        place(sealedPack, bounds.getX(), bounds.getY(), bounds.getWidth(), bounds.getHeight());
        for (int i = 0; i < slots.length; i++) {
            place(slots[i].hit, deal.slotX(i) - deal.width / 2, PackTableDeal.ROW_Y - deal.height / 2, deal.width, deal.height);
        }
        place(action, ACTION.x, ACTION.y, ACTION.width, ACTION.height);
        if (quicksell != null) {
            place(quicksell, QUICKSELL.x, QUICKSELL.y, QUICKSELL.width, QUICKSELL.height);
            // Walnut actions draw to their preferred size. Use the full slot for the count as the stage resizes.
            if (!quicksell.getPreferredSize().equals(quicksell.getSize())) quicksell.setPreferredSize(quicksell.getSize());
        }
    }

    private static void quality(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
    }

    @Override protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        double scale = scale();
        int w = (int) Math.round(W * scale), h = (int) Math.round(H * scale);
        if (w < 1 || h < 1) return;
        if (stageSized == null || stageSized.getWidth() != w || stageSized.getHeight() != h) {
            stageSized = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
            Graphics2D bg = stageSized.createGraphics();
            quality(bg);
            bg.drawImage(stage, 0, 0, w, h, null);
            bg.dispose();
        }
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            quality(g);
            g.translate((getWidth() - w) / 2, (getHeight() - h) / 2);
            g.clipRect(0, 0, w, h);
            g.drawImage(stageSized, 0, 0, null);
            g.scale(w / (double) W, h / (double) H);
            double now = pausedAt == 0 ? clock() : pausedAt;
            double elapsed = Math.max(0, now - since) * openingRate;
            if (phase == Phase.SEALED) {
                wrapper.paint(g, back, 0, slots.length);
                text(g, OPEN_PROMPT, CX, 228, DISPLAY, 40,
                        ButtonFocus.isHighlighted(sealedPack) ? IVORY : GOLD, 900);
            } else if (phase == Phase.WRAPPER) wrapper.paint(g, back, elapsed, slots.length);
            else if (phase == Phase.DEAL) deal.paint(g, back, elapsed - WRAPPER_TIME);
            else if (phase == Phase.GATHER) gather(g, now - since);
            else {
                table(g, now);
                if (inspected >= 0) inspection(g);
                drawAction(g);
            }
        } finally {
            g.dispose();
        }
    }

    private double gatherDelay(int index) {
        return slots.length == 1 ? 0 : GATHER_STAGGER * index / (slots.length - 1);
    }

    private void gather(Graphics2D canvas, double elapsed) {
        for (int i = 0; i < slots.length; i++) {
            double p = ease((elapsed - gatherDelay(i)) / GATHER_FLIGHT);
            double startX = deal.slotX(i);
            double edge = (slots.length - 1 - i) * 2.0;
            double x = startX + (W - 72 - edge - startX) * p;
            double y = PackTableDeal.ROW_Y + (H - 86 - edge - PackTableDeal.ROW_Y) * p;
            double scale = 1 + (82 / deal.width - 1) * p;
            Graphics2D moving = (Graphics2D) canvas.create();
            try {
                moving.translate(x, y - 26 * Math.sin(Math.PI * p));
                moving.scale(scale, scale);
                card(moving, i, 0, 0, deal.width, deal.height);
            } finally {
                moving.dispose();
            }
        }
    }

    private void drawAction(Graphics2D g) {
        boolean pressed = action.getModel().isArmed() && action.getModel().isPressed();
        int y = ACTION.y + (pressed ? 2 : 0);
        g.drawImage(button, ACTION.x, y, ACTION.width, ACTION.height, null);
        if (ButtonFocus.isHighlighted(action)) {
            g.setColor(new Color(255, 223, 157, pressed ? 12 : 21));
            g.fillRect(ACTION.x + 6, y + 5, ACTION.width - 12, ACTION.height - 10);
        }
        text(g, action.getText(), ACTION.getCenterX(), y + ACTION.height / 2.0 + 2, DISPLAY, 23, GOLD, ACTION.width - 17);
    }

    private static void text(Graphics2D g, String message, double x, double y, Font base, int size, Color ink, int width) {
        Font font = base.deriveFont((float) size);
        FontMetrics metrics = g.getFontMetrics(font);
        int needed = metrics.stringWidth(message);
        if (needed > width) {
            font = base.deriveFont(Math.max(1f, (float) size * (width - 2) / needed));
            metrics = g.getFontMetrics(font);
        }
        g.setFont(font);
        float left = (float) (x - metrics.stringWidth(message) / 2.0);
        float baseline = (float) (y + (metrics.getAscent() - metrics.getDescent()) / 2.0);
        g.setColor(new Color(24, 15, 12, 175));
        g.drawString(message, left, baseline + 1);
        g.setColor(ink);
        g.drawString(message, left, baseline);
    }

    private void card(Graphics2D g, int index, double x, double y, double w, double h) {
        int left = (int) Math.round(x - w / 2), top = (int) Math.round(y - h / 2);
        int width = (int) Math.round(w), height = (int) Math.round(h);
        g.setColor(new Color(15, 10, 8, 115));
        g.fillRect(left + 2, top + 4, width, height);
        g.setColor(new Color(159, 143, 114));
        g.fillRect(left - 1, top - 1, width + 2, height + 2);
        g.drawImage(slots[index].face, left, top, width, height, null);
        CardSlot slot = slots[index];
        if (slot.tier.rim == null) return;
        Graphics2D glow = (Graphics2D) g.create();
        try {
            double age = clock() - slot.glintAt;
            float flash = age >= 0 && age < GLINT_SECONDS ? (float)(1 - age / GLINT_SECONDS) : 0;
            glow.setColor(slot.tier.rim);
            // Soft outer light and a bright inner band remain even after the reveal spark ends.
            glow.setStroke(new BasicStroke(2f));
            for (int spread = 13; spread >= 1; spread -= 2) {
                float strength = (15 - spread) / 14f;
                glow.setComposite(AlphaComposite.SrcOver.derive(strength * strength * (.82f + .16f * flash)));
                glow.drawRoundRect(left - spread, top - spread, width + 2 * spread - 1,
                        height + 2 * spread - 1, spread * 2, spread * 2);
            }
            glow.setComposite(AlphaComposite.SrcOver);
            glow.drawRect(left, top, width - 1, height - 1);
            if (flash > 0) {
                int sparkX = left + (int)(width * .14), sparkY = top;
                int reach = Math.max(2, Math.round(13 * flash));
                glow.setColor(Color.WHITE);
                glow.setComposite(AlphaComposite.SrcOver.derive(flash));
                glow.fillPolygon(new int[]{sparkX, sparkX+2, sparkX+reach, sparkX+2, sparkX, sparkX-2, sparkX-reach, sparkX-2},
                        new int[]{sparkY-reach, sparkY-2, sparkY, sparkY+2, sparkY+reach, sparkY+2, sparkY, sparkY-2}, 8);
            }
        } finally { glow.dispose(); }
    }

    private void table(Graphics2D g, double now) {
        text(g, title, CX, 236, DISPLAY, 45, IVORY, 1150);
        int fresh = slots.length - duplicates;
        String caption = revealed == slots.length ? fresh + " new   ·   " + duplicates + (duplicates == 1 ? " duplicate" : " duplicates")
                : revealed + " of " + slots.length + " revealed";
        text(g, caption, CX, 279, BODY, 26, GOLD, 1160);
        for (int i = 0; i < slots.length; i++) {
            CardSlot slot = slots[i];
            double x = deal.slotX(i), y = PackTableDeal.ROW_Y;
            if (inspected < 0 && !slot.turning() && ButtonFocus.isHighlighted(slot.hit)) {
                g.setColor(new Color(218, 177, 98));
                g.setStroke(new BasicStroke(2f));
                g.draw(new RoundRectangle2D.Double(x - deal.width / 2 - 5, y - deal.height / 2 - 5,
                        deal.width + 10, deal.height + 10, 6, 6));
            }
            if (slot.turning()) {
                Graphics2D turning = (Graphics2D) g.create();
                turning.translate(x, y);
                turning.scale(deal.width / CW, deal.height / CH);
                turning.translate(-CX, -CY);
                flip(turning, i, now - slot.flipStarted);
                turning.dispose();
            } else if (slot.faceUp) {
                card(g, i, x, y, deal.width, deal.height);
            } else {
                PackWrapperMotion.drawStack(g, back, x, y, deal.width, deal.height, 1);
            }
            double opacity = slot.faceUp ? 1 : slot.turning() ? ease((now - slot.flipStarted - .36) / .2) : 0;
            if (opacity > 0) {
                Graphics2D ink = (Graphics2D) g.create();
                ink.setComposite(AlphaComposite.SrcOver.derive((float) opacity));
                text(ink, slot.rating + "   ·   " + slot.status(), x, y + deal.height / 2 + 27,
                        DISPLAY, 23, slot.duplicate ? GOLD : IVORY, (int) deal.width);
                ink.dispose();
            }
        }
        text(g, revealed == slots.length ? "Select a card to inspect" : "Choose any face-down card to reveal it",
                CX, 717, BODY, 24, MUTED, 1100);
    }

    private void inspection(Graphics2D g) {
        g.setColor(new Color(0, 0, 0, 222));
        g.fillRect(0, 0, W, H);
        card(g, inspected, CX, 423, 461, 615);
        CardSlot slot = slots[inspected];
        text(g, "Rating " + slot.rating + "   ·   " + slot.status(), CX, 767, DISPLAY, 30, GOLD, 830);
        text(g, "Click or press Escape to return", CX, 810, BODY, 23, IVORY, 650);
    }

    private void flip(Graphics2D g,int i,double t){
        double p=ease((t-.035)/.505);
        if(p>=.9999){card(g,i,CX,CY,CW,CH);return;}
        double angle=p*Math.PI, depth=Math.sin(angle);
        double span=Math.max(1.9,Math.abs(Math.cos(angle))*CW);
        double midY=CY-13*depth;
        BufferedImage stock=p<.5?back:slots[i].face;
        double left=CX-span/2;
        if(span<4){
            g.setColor(new Color(215,201,164));g.fill(new Rectangle2D.Double(CX-1.5,midY-CH*.52,3,CH*1.04));return;
        }
        // Paint narrow slices at their perspective heights. Source order stays readable on either side.
        int n=Math.min(52,Math.max(1,(int)(span/2)));
        for(int k=0;k<n;k++){
            double f0=k/(double)n,f1=(k+1)/(double)n;
            double f=(f0+f1)/2;
            double side=p<.5?(f-.5):(.5-f);
            double h=CH*(1+.13*depth*side+.018*depth);
            double dx=left+span*f0, dw=(f1-f0)*span;
            int sx=(int)Math.round(stock.getWidth()*f0),ex=(int)Math.round(stock.getWidth()*f1);
            Graphics2D sl=(Graphics2D)g.create();
            sl.clip(new Rectangle2D.Double(dx,midY-h/2,dw+.28,h));
            sl.translate(dx,midY-h/2);sl.scale(dw/(ex-sx),h/stock.getHeight());
            sl.drawImage(stock,-sx,0,null);sl.dispose();
            g.setColor(new Color(23,21,22,(int)(depth*(28+23*f))));
            g.fill(new Rectangle2D.Double(dx,midY-h/2,dw+.22,h));
        }
    }
}
