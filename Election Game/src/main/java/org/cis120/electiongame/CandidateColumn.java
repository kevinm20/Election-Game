package org.cis120.electiongame;

import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import javax.swing.Icon;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.plaf.basic.BasicLabelUI;

/** Keeps a seat's won elections next to its played candidate, inside the playing area. */
final class CandidateColumn extends JPanel {
    // Approved 1920 x 1200 layout: a 243 px candidate, a 132 px rack and 10 px between them.
    private static final double RACK_TO_CANDIDATE_HEIGHT = 132.0 / 243;
    private static final double GAP_TO_CANDIDATE_HEIGHT = 10.0 / 243;
    private final JLabel candidate;
    private final WonElectionRack rack;
    private final boolean near;

    CandidateColumn(JLabel candidate, WonElectionRack rack, boolean near) {
        super(null);
        this.candidate = candidate;
        this.rack = rack;
        this.near = near;
        setOpaque(false);
        // The rack receives clicks on its miniatures; the original card keeps its play/recall listeners.
        add(rack);
        add(candidate);
        candidate.setUI(new BasicLabelUI() {
            @Override public void paint(Graphics graphics, JComponent label) {
                Icon icon = candidate.getIcon();
                if (icon == null) return;
                Rectangle face = faceBounds(icon);
                Graphics2D g = (Graphics2D) graphics.create();
                try {
                    g.translate(face.x, face.y);
                    if (face.width != icon.getIconWidth() || face.height != icon.getIconHeight()) {
                        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                        g.scale(face.width / (double) icon.getIconWidth(), face.height / (double) icon.getIconHeight());
                    }
                    icon.paintIcon(candidate, g, 0, 0);
                } finally {
                    g.dispose();
                }
            }
        });
    }

    private int rackHeight(Icon icon) {
        return Math.min(getHeight() / 4, (int) Math.round(icon.getIconHeight() * RACK_TO_CANDIDATE_HEIGHT));
    }

    private int gap(Icon icon) {
        return Math.max(2, Math.min(getHeight() / 16, (int) Math.round(icon.getIconHeight() * GAP_TO_CANDIDATE_HEIGHT)));
    }

    /** Used by both painting and the flights that arrive at or depart from this card. */
    Rectangle faceBounds(Icon icon) {
        int space = rackHeight(icon) + gap(icon);
        double scale = Math.min(1, Math.min(getWidth() / (double) icon.getIconWidth(),
                Math.max(1, getHeight() - space) / (double) icon.getIconHeight()));
        int w = (int) Math.round(icon.getIconWidth() * scale);
        int h = (int) Math.round(icon.getIconHeight() * scale);
        int centered = (getHeight() - h) / 2;
        int y = near ? Math.min(centered, getHeight() - h - space) : Math.max(centered, space);
        return new Rectangle((getWidth() - w) / 2, y, w, h);
    }

    @Override public void doLayout() {
        candidate.setBounds(0, 0, getWidth(), getHeight());
        Icon icon = candidate.getIcon();
        if (icon == null) return;
        Rectangle face = faceBounds(icon);
        int height = rackHeight(icon);
        int y = near ? face.y + face.height + gap(icon) : face.y - gap(icon) - height;
        rack.setBounds(0, y, getWidth(), height);
    }
}
