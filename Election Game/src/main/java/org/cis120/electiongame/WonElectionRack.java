package org.cis120.electiongame;

import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.Rectangle;
import java.util.function.Consumer;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JPanel;

/** Three settled elections on one side of the match table. */
final class WonElectionRack extends JPanel {
    private static final Color CREAM = new Color(255, 238, 200);
    private static final Color BRASS = new Color(221, 181, 103);
    private static final double CARD_RATIO = 0.888888889 / 1.17777778;

    private String owner;
    private final Miniature[] slots = new Miniature[3];
    private int count;
    private boolean reserved;

    WonElectionRack(Consumer<Election> inspect) {
        super(null);
        setOpaque(false);
        for (int i = 0; i < slots.length; i++) {
            Miniature slot = new Miniature();
            slots[i] = slot;
            slot.addActionListener(e -> {
                if (slot.election != null) inspect.accept(slot.election);
            });
            CardInspection.onRightClick(slot, () -> slot.doClick(0));
            add(slot);
        }
        reset("");
    }

    void reset(String name) {
        count = 0;
        reserved = false;
        for (Miniature slot : slots) {
            slot.setVisible(false);
            slot.election = null;
            slot.face = null;
            slot.scaled = null;
        }
        setOwner(name);
        revalidate();
        repaint();
    }

    void setOwner(String name) {
        owner = name == null ? "" : name;
        getAccessibleContext().setAccessibleName("Elections won by " + owner);
        for (Miniature slot : slots) describe(slot);
    }

    private void describe(Miniature slot) {
        String text = slot.election == null ? null
                : "Inspect the " + slot.election.getYear() + " election won by " + owner;
        CardInspection.identify(slot, slot.election);
        slot.setToolTipText(text);
        slot.getAccessibleContext().setAccessibleName(text);
    }

    void addWin(Election election, ImageIcon face) {
        if (election == null || count == slots.length) return;
        reserved = false;
        Miniature slot = slots[count++];
        slot.election = election;
        slot.face = face;
        describe(slot);
        slot.setVisible(true);
        revalidate();
        repaint();
    }

    int winCount() {
        return count;
    }

    /** Make room for the incoming card before it leaves the middle of the table. */
    void reserveNext() {
        if (reserved || count == slots.length) return;
        reserved = true;
        doLayout();
        repaint();
    }

    /** The incoming face lands exactly on its finished button. */
    Rectangle nextSlot() {
        return count == slots.length ? new Rectangle() : slotBounds(count, count + 1);
    }

    private Rectangle slotBounds(int index, int groupSize) {
        int gap = Math.min(getWidth() / 10, Math.max(2, getHeight() / 16));
        int maxWidth = Math.max(0, (getWidth() - 2 * gap) / slots.length);
        int height = Math.min(Math.max(0, getHeight() - gap), (int) (maxWidth / CARD_RATIO));
        int width = (int) Math.round(height * CARD_RATIO);
        int groupWidth = groupSize * width + (groupSize - 1) * gap;
        int x = (getWidth() - groupWidth) / 2 + index * (width + gap);
        return new Rectangle(x, (getHeight() - height) / 2, width, height);
    }

    @Override public void doLayout() {
        int groupSize = count + (reserved ? 1 : 0);
        for (int i = 0; i < groupSize; i++) {
            slots[i].setBounds(slotBounds(i, groupSize));
        }
    }

    private final class Miniature extends JButton {
        private Election election;
        private ImageIcon face;
        private ImageIcon scaled;

        Miniature() {
            setBorderPainted(false);
            setContentAreaFilled(false);
            setFocusPainted(false);
            setRolloverEnabled(true);
            setOpaque(false);
        }

        @Override protected void paintComponent(Graphics graphics) {
            if (election == null) return;
            int w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;
            Graphics2D g = (Graphics2D) graphics.create();
            try {
                g.setColor(CREAM);
                g.fillRect(0, 0, w, h);
                if (face != null && face.getIconWidth() > 0 && face.getIconHeight() > 0) {
                    if (scaled == null || scaled.getIconWidth() != w || scaled.getIconHeight() != h) {
                        scaled = face.getIconWidth() == w && face.getIconHeight() == h ? face
                                : new ImageIcon(face.getImage().getScaledInstance(w, h, Image.SCALE_AREA_AVERAGING));
                    }
                    scaled.paintIcon(this, g, 0, 0);
                }
                if (ButtonFocus.isHighlighted(this)) {
                    g.setColor(BRASS);
                    g.drawRect(0, 0, w - 1, h - 1);
                    if (w > 3 && h > 3) g.drawRect(1, 1, w - 3, h - 3);
                }
            } finally {
                g.dispose();
            }
        }
    }
}
