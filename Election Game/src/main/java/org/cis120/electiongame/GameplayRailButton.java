package org.cis120.electiongame;

import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.event.ActionEvent;
import java.awt.event.HierarchyEvent;
import java.util.Locale;
import javax.swing.ButtonModel;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.Timer;

/** A match control with five painted faces and the normal Swing button actions. */
final class GameplayRailButton extends JButton {
    private static final String[] SUFFIX = {"", "hover", "down1", "down2", "clicked"};
    private static final CampaignImageCache ART = new CampaignImageCache(RunElectionGameCombined::loadResourceURL);
    private static final long DOWN_NANOS = 100_000_000L;
    private static final long UP_NANOS = 110_000_000L;
    private static final long BOTTOM_HOLD_NANOS = 30_000_000L;

    private final int artworkWidth;
    private final int artworkHeight;
    private final ImageIcon[] states = new ImageIcon[SUFFIX.length];
    private final Timer animation = new Timer(12, event -> tick());
    private String face;
    private int cachedWidth;
    private int cachedHeight;
    private boolean pressing;
    private boolean finishingClick;
    private double depth;
    private long lastUpdate;
    private long reachedBottom;

    GameplayRailButton(String face, int width, int height) {
        this.artworkWidth = width;
        this.artworkHeight = height;
        setPreferredSize(new Dimension(width, height));
        setOpaque(false);
        setContentAreaFilled(false);
        setBorderPainted(false);
        setFocusPainted(false);
        setRequestFocusEnabled(false);
        setRolloverEnabled(true);
        setFace(face);
        getModel().addChangeListener(event -> modelChanged());
        addHierarchyListener(event -> {
            if ((event.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0 && !isShowing()) {
                resetMotion();
            }
        });
    }

    void setFace(String face) {
        if (face.equals(this.face)) return;
        this.face = face;
        setText(face);
        getAccessibleContext().setAccessibleName(face);
        cachedWidth = 0;
        // Warm every frame together so the first press doesn't decode PNGs mid-stroke.
        cacheFrames(getWidth() > 0 ? getWidth() : artworkWidth, getHeight() > 0 ? getHeight() : artworkHeight);
        repaint();
    }

    private void cacheFrames(int availableWidth, int availableHeight) {
        double scale = Math.min(Math.min(availableWidth, artworkWidth) / 772.0,
                Math.min(availableHeight, artworkHeight) / 476.0);
        int width = Math.max(1, (int) Math.round(772 * scale));
        int height = Math.max(1, (int) Math.round(476 * scale));
        if (width == cachedWidth && height == cachedHeight) return;
        String base = "files/" + face.toLowerCase(Locale.ROOT);
        for (int i = 0; i < states.length; i++) {
            states[i] = ART.getFitted(base + SUFFIX[i] + ".PNG", width, height);
        }
        cachedWidth = width;
        cachedHeight = height;
    }

    private void modelChanged() {
        ButtonModel model = getModel();
        if (!isShowing() || !model.isEnabled()) {
            resetMotion();
            return;
        }
        boolean down = model.isArmed() && model.isPressed();
        if (down == pressing) return;
        long now = System.nanoTime();
        advance(now);
        pressing = down;
        // Dragging out while the mouse is held cancels the stroke. Dragging back in resumes it.
        if (down || model.isPressed()) finishingClick = false;
        startAnimation(now);
    }

    @Override protected void fireActionPerformed(ActionEvent event) {
        // DefaultButtonModel calls listeners before announcing its released state.
        // Start the visual release here so it also runs inside a listener's modal loop.
        if (isEnabled() && isShowing()) {
            long now = System.nanoTime();
            advance(now);
            pressing = false;
            finishingClick = true;
            startAnimation(now);
        }
        super.fireActionPerformed(event);
    }

    private void startAnimation(long now) {
        lastUpdate = now;
        if (!animation.isRunning()) animation.start();
        repaint();
    }

    private void advance(long now) {
        long elapsed = lastUpdate == 0 ? 0 : now - lastUpdate;
        lastUpdate = now;
        if (pressing || finishingClick) {
            if (depth < 1.0) {
                depth = Math.min(1.0, depth + elapsed / (double) DOWN_NANOS);
                if (depth == 1.0) reachedBottom = now;
            }
            if (finishingClick && depth == 1.0 && now - reachedBottom >= BOTTOM_HOLD_NANOS) {
                finishingClick = false;
            }
        } else {
            depth = Math.max(0.0, depth - elapsed / (double) UP_NANOS);
        }
    }

    private void tick() {
        advance(System.nanoTime());
        if ((pressing && depth == 1.0) || (!pressing && !finishingClick && depth == 0.0)) {
            animation.stop();
        }
        repaint();
    }

    private void resetMotion() {
        animation.stop();
        pressing = false;
        finishingClick = false;
        depth = 0.0;
        lastUpdate = 0;
        reachedBottom = 0;
    }

    @Override public void removeNotify() {
        resetMotion();
        super.removeNotify();
    }

    @Override protected void paintComponent(Graphics g) {
        cacheFrames(getWidth(), getHeight());
        int frame;
        if (depth >= 0.85) frame = 4;
        else if (depth >= 0.40) frame = 3;
        else if (depth > 0 || pressing || finishingClick) frame = 2;
        else frame = isEnabled() && ButtonFocus.isHighlighted(this) ? 1 : 0;
        ImageIcon icon = states[frame];
        if (icon == null) {
            super.paintComponent(g);
            return;
        }
        icon.paintIcon(this, g, (getWidth() - icon.getIconWidth()) / 2, (getHeight() - icon.getIconHeight()) / 2);
    }
}
