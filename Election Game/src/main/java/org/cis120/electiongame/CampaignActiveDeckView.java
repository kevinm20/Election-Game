package org.cis120.electiongame;

import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;

/** Ten collection cards in a fitted case, with access to the full campaign card details. */
final class CampaignActiveDeckView extends JPanel {
    private static final Color INK = new Color(59, 40, 37);
    private static final Color CAPTION = new Color(112, 84, 59);
    private static final Color CREAM = new Color(248, 237, 209);

    private final DeckCaseArt art;
    private final JPanel slip;
    private final JLabel[] headings = new JLabel[3];
    private final JLabel[] values = new JLabel[3];
    private final JButton edit;
    private final List<JButton> cards = new ArrayList<>();
    private final JLabel empty = new JLabel("No active deck cards yet. Open starter packs first.", SwingConstants.CENTER);

    CampaignActiveDeckView(DeckCaseArt art, List<President> deck, String mode, int maxSize,
            double strength, Runnable editDeck, Consumer<President> openDetail) {
        super(null);
        this.art = art;
        setOpaque(false);
        getAccessibleContext().setAccessibleName("Active Deck");
        slip = new JPanel(null) {
            @Override protected void paintComponent(Graphics g) {
                art.paint(g, "Surfaces/Deck summary slip.png", 0, 0, getWidth(), getHeight());
            }
        };
        slip.setOpaque(false);
        add(slip);

        String[] titles = {"DECK STRENGTH", "MODE", "CARDS"};
        String[] details = {String.format(Locale.US, "%.2f", strength), mode, deck.size() + "/" + maxSize};
        for (int i = 0; i < titles.length; i++) {
            headings[i] = centeredLabel(titles[i], CAPTION);
            values[i] = centeredLabel(details[i], INK);
            values[i].getAccessibleContext().setAccessibleName(titles[i] + " " + details[i]);
            slip.add(headings[i]);
            slip.add(values[i]);
        }
        edit = art.action("Edit Deck", false, editDeck);
        slip.add(edit);

        for (President card : deck) {
            JButton button = cardButton(card, openDetail);
            cards.add(button);
            add(button);
        }
        if (cards.isEmpty()) {
            empty.setForeground(CREAM);
            add(empty);
        }
    }

    private static JLabel centeredLabel(String text, Color color) {
        JLabel label = new JLabel(text, SwingConstants.CENTER);
        label.setForeground(color);
        return label;
    }

    private JButton cardButton(President card, Consumer<President> openDetail) {
        JButton button = new JButton() {
            @Override protected void paintComponent(Graphics g) {
                String state = "mount";
                if (getModel().isPressed() && getModel().isArmed()) {
                    state = "pressed";
                } else if (ButtonFocus.isHighlighted(this)) {
                    state = "hover-focus";
                }
                int edge = Math.max(1, Math.round(3f * getHeight() / 338));
                art.paint(g, "Controls/Card slots/" + state + ".png", 0, 0, getWidth(), getHeight());
                art.paintFace(g, this, card, edge, edge, getWidth() - 2 * edge, getHeight() - 2 * edge);
            }
        };
        DeckCaseArt.plainButton(button);
        button.getAccessibleContext().setAccessibleName("View details for " + card.getName());
        button.setToolTipText(String.format(Locale.US, "%s · Average %.2f · View card details", card.getName(), card.getAv()));
        button.addActionListener(e -> openDetail.accept(card));
        CardInspection.onRightClick(button, () -> button.doClick(0));
        return button;
    }

    private static int scaled(double value, double scale) {
        return (int) Math.round(value * scale);
    }

    private static void place(Component component, double scale, int x, int y, int width, int height) {
        component.setBounds(scaled(x, scale), scaled(y, scale),
                Math.max(1, scaled(width, scale)), Math.max(1, scaled(height, scale)));
    }

    @Override public Dimension getPreferredSize() {
        return new Dimension(0, 0);
    }

    @Override protected void paintComponent(Graphics g) {
        art.paintCase(g, getWidth(), getHeight());
    }

    @Override public void doLayout() {
        double sx = getWidth() / 1840.0;
        double sy = getHeight() / 742.0;
        double scale = Math.min(sx, sy);
        if (scale <= 0) return;
        int slipW = scaled(266, scale), slipH = scaled(465, scale);
        slip.setBounds(scaled(164, sx) - slipW / 2, scaled(356.5, sy) - slipH / 2, slipW, slipH);
        int[] headingCenters = {58, 215, 295};
        int[] valueCenters = {115, 252, 328};
        int[] valueSizes = {72, 37, 34};
        for (int i = 0; i < headings.length; i++) {
            headings[i].setFont(GameFonts.font(Font.BOLD, Math.max(1, scaled(i == 0 ? 18 : 19, scale))));
            place(headings[i], scale, 5, headingCenters[i] - 17, 256, 34);
            int lineHeight = valueSizes[i] + 16;
            values[i].setFont(GameFonts.titleFont(Math.max(1f, (float) (valueSizes[i] * scale))));
            place(values[i], scale, 5, valueCenters[i] - lineHeight / 2, 256, lineHeight);
        }
        place(edit, scale, 37, 365, 190, 52);
        edit.setFont(GameFonts.titleFont(Math.max(1f, (float) (28 * scale))));
        int cardWidth = scaled(255, scale), cardHeight = scaled(338, scale);
        for (int i = 0; i < cards.size(); i++) {
            int cx = scaled(460 + 295 * (i % 5), sx);
            int cy = scaled(197 + 345 * (i / 5), sy);
            cards.get(i).setBounds(cx - cardWidth / 2, cy - cardHeight / 2, cardWidth, cardHeight);
        }
        if (cards.isEmpty()) {
            empty.setFont(GameFonts.font(Font.BOLD, Math.max(1, scaled(26, scale))));
            empty.setBounds(scaled(320, sx), 0, scaled(1470, sx), getHeight());
        }
    }
}
