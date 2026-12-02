package org.cis120.electiongame;

import java.awt.*;
import java.util.function.Consumer;
import javax.swing.*;

/** The new manager's letter and the deck assembled from the committed starter receipts. */
final class CampaignStarterCase extends JPanel {
    private final DeckCaseArt art;
    private final CampaignImageCache images;
    private final StarterIntroduction intro;
    private final String manager;
    private final JButton primary, secondary;
    private JTextField signature;
    private JButton wrapper;

    CampaignStarterCase(DeckCaseArt art, CampaignImageCache images, StarterIntroduction intro,
            String manager, Consumer<String> proceed, Runnable back) {
        super(null);
        this.art = art;
        this.images = images;
        this.intro = intro;
        this.manager = manager;
        boolean naming = intro == null;
        if (naming) {
            signature = new JTextField(20);
            signature.setHorizontalAlignment(JTextField.CENTER);
            signature.setBackground(new Color(0xfff7e2));
            signature.setForeground(new Color(0x252e22));
            signature.getAccessibleContext().setAccessibleName("Campaign manager name");
            add(signature);
        }
        String label = naming ? "Sign and Continue" : intro.ready() ? "Play Your First Match"
                : "Open " + intro.packs.get(intro.step).name;
        primary = art.action(label, true, () -> proceed.accept(signature == null ? "" : signature.getText().trim()));
        add(primary);
        if (signature != null) signature.addActionListener(e -> primary.doClick());
        secondary = naming || intro.ready() ? art.action(naming ? "Back" : "Explore Campaign", false, back) : null;
        if (secondary != null) add(secondary);
        if (!naming && !intro.ready()) {
            String path = CampaignRewardPacksView.wrapperPath(intro.packs.get(intro.step).name);
            wrapper = new JButton() {
                @Override protected void paintComponent(Graphics g) {
                    ImageIcon icon = images.getFitted(path, getWidth(), getHeight());
                    if (icon != null) icon.paintIcon(this, g, (getWidth() - icon.getIconWidth()) / 2,
                            (getHeight() - icon.getIconHeight()) / 2);
                }
            };
            DeckCaseArt.plainButton(wrapper);
            wrapper.getAccessibleContext().setAccessibleName(label);
            wrapper.addActionListener(e -> primary.doClick(0));
            add(wrapper);
        }
        getAccessibleContext().setAccessibleName(naming ? "New campaign correspondence" :
                intro.ready() ? "Your deck is ready" : label);
    }

    private double scale() { return Math.min(getWidth() / 1440.0, getHeight() / 900.0); }

    private Rectangle box(int x, int y, int w, int h) {
        double scale = scale();
        return new Rectangle((int) Math.round((getWidth() - 1440 * scale) / 2 + x * scale),
                (int) Math.round((getHeight() - 900 * scale) / 2 + y * scale),
                (int) Math.round(w * scale), (int) Math.round(h * scale));
    }

    @Override public void doLayout() {
        if (signature != null) {
            signature.setBounds(box(488, 443, 464, 54));
            signature.setFont(GameFonts.font(Font.PLAIN, Math.max(12, (int) (30 * scale()))));
            primary.setBounds(box(600, 525, 300, 60));
            secondary.setBounds(box(433, 525, 150, 60));
        } else if (intro.ready()) {
            primary.setBounds(box(380, 785, 365, 65));
            secondary.setBounds(box(760, 785, 300, 65));
        } else {
            wrapper.setBounds(box(125, 305, 298, 363));
            primary.setBounds(box(66, 692, 416, 65));
        }
    }

    @Override public void addNotify() {
        super.addNotify();
        SwingUtilities.invokeLater(() -> {
            if (isShowing()) (signature == null ? primary : signature).requestFocusInWindow();
        });
    }

    private void paper(Graphics2D g, int x, int y, int width) {
        Rectangle r = box(x, y, width, (int) Math.round(width * 770.0 / 2043));
        ImageIcon note = images.getFitted("files/manager-note.png", r.width, r.height);
        if (note != null) note.paintIcon(this, g, r.x, r.y);
        else { g.setColor(new Color(0xf4e6ce)); g.fill(r); }
    }

    private void text(Graphics2D g, String line, int centerX, int baseline, int width, int size,
            boolean title, Color color) {
        Rectangle r = box(centerX - width / 2, baseline, width, 1);
        Font f = title ? GameFonts.titleFont(Math.max(1, (float) (size * scale())))
                : GameFonts.font(Font.PLAIN, Math.max(1, (int) Math.round(size * scale())));
        int actual = g.getFontMetrics(f).stringWidth(line);
        if (actual > r.width && actual != 0) f = f.deriveFont(Math.max(1f, f.getSize2D() * r.width / actual));
        g.setFont(f);
        g.setColor(color);
        g.drawString(line, r.x + (r.width - g.getFontMetrics().stringWidth(line)) / 2, r.y);
    }

    @Override protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        if (getWidth() <= 0 || getHeight() <= 0) return;
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            art.paintCase(g, getWidth(), getHeight());
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            Color ink = new Color(0x2c382d);
            if (intro == null) {
                paper(g, 175, 235, 1090);
                text(g, "Welcome to the campaign", 720, 365, 805, 51, true, ink);
                text(g, "What name should we put on your campaign correspondence?", 720, 415, 865, 30, false, ink);
                return;
            }
            boolean ready = intro.ready();
            int count = 0;
            for (int i = 0; i < intro.step; i++) count += intro.packs.get(i).cards.size();
            paper(g, 395, 34, 650);
            String[] titles = {"Your first candidate", "Build out the ticket", "Fill the last six seats"};
            String[] body = {"Open the Elite Pack to meet the leader of your deck.",
                    "Open the Mid Pack to add three more candidates.",
                    "Your last starter pack holds six candidates."};
            text(g, ready ? "Your deck is ready, " + manager : titles[intro.step],
                    730, 149, 523, 38, true, ink);
            text(g, ready ? "Ten candidates. Your first election awaits." : body[intro.step],
                    720, 198, 570, 25, false, ink);
            int left = ready ? 245 : 490, pitch = ready ? 191 : 169;
            int index = 0;
            for (int pack = 0; pack < intro.packs.size(); pack++) {
                for (President card : intro.packs.get(pack).cards) {
                    Rectangle r = box(left + (index % 5) * pitch, 306 + (index / 5) * 222, 148, 207);
                    art.paint(g, "Controls/Card slots/mount.png", r.x, r.y, r.width, r.height);
                    int inset = Math.max(2, (int) Math.round(5 * scale()));
                    if (pack < intro.step) art.paintFace(g, this, card, r.x + inset, r.y + inset,
                            r.width - 2 * inset, r.height - 2 * inset);
                    index++;
                }
            }
            text(g, count + " / 10 candidates", ready ? 720 : 901, ready ? 770 : 798,
                    390, 30, true, DeckCaseArt.CREAM);
        } finally { g.dispose(); }
    }
}
