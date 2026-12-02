package org.cis120.electiongame;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import javax.swing.ButtonModel;
import javax.swing.JButton;
import javax.swing.JPanel;

/** The album spine stays above the scrolling content on all five Collection tabs. */
final class CampaignCollectionSpine extends JPanel {
    private static final String[] LABELS = {"Active Deck", "Collection", "Hall of Fame", "Trophy Cabinet", "Objectives"};
    private static final int[] TAB_X = {618, 839, 1060, 1281, 1502, 1723};
    private final DeckCaseArt art;
    private int selected, readyRewards;
    CampaignCollectionSpine(DeckCaseArt art, Runnable... destinations) {
        super(null);
        this.art = art;
        setOpaque(false);
        getAccessibleContext().setAccessibleName("Collection navigation");
        for (int i = 0; i < LABELS.length; i++) {
            final int index = i;
            JButton tab = new JButton(LABELS[i]) {
                @Override protected void paintComponent(Graphics graphics) {
                    int h = getHeight();
                    double sx = CampaignCollectionSpine.this.getWidth() / 1840.0;
                    double sy = CampaignCollectionSpine.this.getHeight() / 79.0;
                    ButtonModel m = getModel();
                    boolean press = m.isPressed() && m.isArmed();
                    boolean highlighted = ButtonFocus.isHighlighted(this);
                    String state = null;
                    if (isSelected()) state = press ? "Selected pressed" : highlighted ? "Selected hover" : "Selected";
                    else if (press || highlighted) state = press ? "Pressed" : "Hover";
                    int x = (int) Math.round(5 * sx);
                    int w = (int) Math.round(211 * sx);
                    if (state != null) art.paint(graphics, "Header/Tab - " + state + ".png",
                            x, (int) Math.round(9 * sy), w, (int) Math.round(44 * sy));
                    Graphics2D g = (Graphics2D) graphics.create();
                    try {
                        g.translate(x, 0);
                        float size = Math.max(10f, (float) ((isSelected() ? 28 : 29) * Math.min(sx, sy)));
                        int offset = (int) Math.round((press ? 0 : -1.5) * sy);
                        if (!isSelected()) {
                            g.setColor(new Color(0x3c170e));
                            DeckCaseArt.centerText(g, getText(), GameFonts.titleFont(size), w, h, offset + 1);
                        }
                        g.setColor(isSelected() ? new Color(0x352418) : new Color(0xfff1d5));
                        DeckCaseArt.centerText(g, getText(), GameFonts.titleFont(size), w, h, offset);
                        if (index == LABELS.length - 1 && readyRewards > 0)
                            paintRewardDot(g, w - (int)(13*sx), (int)(18*sy), Math.max(7, (int)(14*Math.min(sx,sy))));
                    } finally {
                        g.dispose();
                    }
                    if (ButtonFocus.isKeyboardFocused(this)) {
                        graphics.setColor(new Color(0xf8df9b));
                        graphics.drawRoundRect(3, 3, getWidth() - 7, h - 7, 4, 4);
                    }
                }
            };
            DeckCaseArt.plainButton(tab);
            tab.addActionListener(event -> destinations[index].run());
            tab.getInputMap().put(javax.swing.KeyStroke.getKeyStroke("LEFT"), "previous");
            tab.getInputMap().put(javax.swing.KeyStroke.getKeyStroke("RIGHT"), "next");
            tab.getActionMap().put("previous", moveFocus(index - 1));
            tab.getActionMap().put("next", moveFocus(index + 1));
            add(tab);
        }
    }

    private javax.swing.Action moveFocus(int destination) {
        return new javax.swing.AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent event) {
                getComponent(Math.floorMod(destination, LABELS.length)).requestFocusInWindow();
            }
        };
    }

    static void paintRewardDot(Graphics2D g, int x, int y, int diameter) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(new Color(0xffdf9a));
        g.fillOval(x - diameter/2, y - diameter/2, diameter, diameter);
        g.setColor(new Color(0xb62624));
        g.fillOval(x - diameter/2 + 1, y - diameter/2 + 1, diameter - 2, diameter - 2);
    }

    void setReadyRewards(int count) {
        if (readyRewards == count) return;
        readyRewards = count;
        JButton tab = (JButton)getComponent(LABELS.length - 1);
        String status = count == 0 ? null : count + (count == 1 ? " reward" : " rewards") + " ready to collect";
        tab.setToolTipText(status);
        tab.getAccessibleContext().setAccessibleDescription(status);
        tab.repaint();
    }

    void select(String tab) {
        for (int i = 0; i < LABELS.length; i++) {
            JButton button = (JButton) getComponent(i);
            boolean active = LABELS[i].equals(tab);
            button.setSelected(active);
            if (active) selected = i;
        }
        repaint();
    }

    @Override public Dimension getPreferredSize() {
        int width = getParent() == null ? 0 : getParent().getWidth();
        return new Dimension(0, Math.max(35, (int) Math.round(width * 79.0 / 1840)));
    }

    @Override public void doLayout() {
        double sx = getWidth() / 1840.0;
        double sy = getHeight() / 79.0;
        for (int i = 0; i < LABELS.length; i++) {
            int x = (int) Math.round(TAB_X[i] * sx);
            getComponent(i).setBounds(x, (int) Math.round(8 * sy), (int) Math.round(TAB_X[i + 1] * sx) - x,
                    (int) Math.round(61 * sy));
        }
    }

    @Override protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        art.paint(graphics, "Header/Collection spine.png", 0, 0, getWidth(), getHeight());
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.scale(getWidth() / 1840.0, getHeight() / 79.0);
            g.setColor(new Color(0xa47644));
            for (int i = 1; i < LABELS.length; i++) {
                if (selected != i && selected != i - 1) g.drawLine(TAB_X[i], 26, TAB_X[i], 50);
            }
        } finally {
            g.dispose();
        }
    }
}
