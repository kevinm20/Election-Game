package org.cis120.electiongame;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import javax.swing.*;
import javax.swing.plaf.basic.BasicScrollBarUI;

/** Fixed cabinet furniture surrounding a scrollable stack of trophy shelves. */
final class CampaignTrophyCabinet extends JPanel {
    private final DeckCaseArt art;
    private final List<CabinetTrophy> catalog;
    private final JPanel shelves = new JPanel(new GridLayout(0, 1));
    private final JScrollPane scroll = new JScrollPane(shelves);
    private final JButton won, all;
    private double scale;
    private int left, top;

    CampaignTrophyCabinet(DeckCaseArt art, CampaignMode campaign, Runnable click) {
        super(null);
        this.art = art;
        catalog = CabinetTrophy.catalog(campaign);
        setOpaque(false);
        getAccessibleContext().setAccessibleName("Trophy Cabinet");
        scroll.setBorder(null);
        scroll.setViewportBorder(null);
        scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        JScrollBar rail = scroll.getVerticalScrollBar();
        rail.setUI(new ShelfRail());
        rail.setFocusable(true);
        bindScrollKey(rail, "HOME", () -> rail.setValue(rail.getMinimum()));
        bindScrollKey(rail, "END", () -> rail.setValue(rail.getMaximum()));
        bindScrollKey(rail, "UP", () -> rail.setValue(rail.getValue() - rail.getUnitIncrement()));
        bindScrollKey(rail, "DOWN", () -> rail.setValue(rail.getValue() + rail.getUnitIncrement()));
        bindScrollKey(rail, "PAGE_UP", () -> rail.setValue(rail.getValue() - rail.getBlockIncrement()));
        bindScrollKey(rail, "PAGE_DOWN", () -> rail.setValue(rail.getValue() + rail.getBlockIncrement()));
        rail.getAccessibleContext().setAccessibleName("Trophy shelves");
        add(scroll);
        won = selector("Won", false, click);
        all = selector("All", true, click);
        showShelves(false);
    }

    private void bindScrollKey(JScrollBar rail, String key, Runnable move) {
        KeyStroke stroke = KeyStroke.getKeyStroke(key);
        AbstractAction action = new AbstractAction() {
            @Override public void actionPerformed(java.awt.event.ActionEvent event) { move.run(); }
        };
        rail.getInputMap().put(stroke, key);
        rail.getActionMap().put(key, action);
        getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(stroke, key);
        getActionMap().put(key, action);
    }

    private JButton selector(String name, boolean includeUnwon, Runnable click) {
        JButton button = new JButton(name) {
            @Override protected void paintComponent(Graphics graphics) {
                Graphics2D g = canvas(graphics);
                try {
                    ButtonModel model = getModel();
                    String state = model.isArmed() && model.isPressed() ? "pressed"
                            : model.isRollover() ? "hover" : "idle";
                    String face = isSelected() ? "selected" : "unselected";
                    draw(g, "Controls/face-" + face + "-" + state, 0, 0, getWidth(), getHeight());
                    if (ButtonFocus.isKeyboardFocused(this))
                        draw(g, "Controls/focus-overlay", 0, 0, getWidth(), getHeight());
                    g.setColor(isSelected() ? new Color(0x382415) : DeckCaseArt.CREAM);
                    DeckCaseArt.centerText(g, getText(), GameFonts.titleFont(getHeight() * .68f),
                            getWidth(), getHeight(), model.isPressed() ? 1 : 0);
                } finally { g.dispose(); }
            }
        };
        DeckCaseArt.plainButton(button);
        button.addActionListener(e -> { click.run(); showShelves(includeUnwon); });
        add(button);
        return button;
    }

    private void showShelves(boolean includeUnwon) {
        all.setSelected(includeUnwon);
        won.setSelected(!includeUnwon);
        List<CabinetTrophy> visible = new ArrayList<>();
        for (CabinetTrophy trophy : catalog) if (includeUnwon || trophy.wins > 0) visible.add(trophy);
        shelves.removeAll();
        for (int i = 0; i < Math.max(1, visible.size()); i += 4)
            shelves.add(new Shelf(visible.subList(i, Math.min(i + 4, visible.size()))));
        scroll.setVerticalScrollBarPolicy(shelves.getComponentCount() > 1
                ? ScrollPaneConstants.VERTICAL_SCROLLBAR_ALWAYS : ScrollPaneConstants.VERTICAL_SCROLLBAR_NEVER);
        doLayout();
        scroll.getViewport().setViewPosition(new Point(0, 0));
        shelves.revalidate();
        revalidate();
        repaint();
    }

    @Override public Dimension getPreferredSize() { return new Dimension(240, 150); }

    private int px(double units) { return (int) Math.round(units * scale); }

    private void bounds(Component c, int x, int y, int w, int h) {
        c.setBounds(left + px(x), top + px(y), px(x + w) - px(x), px(y + h) - px(y));
    }

    @Override public void doLayout() {
        scale = Math.min(getWidth() / 1840.0, getHeight() / 742.0);
        left = (getWidth() - px(1754)) / 2;
        top = (getHeight() - px(682)) / 2;
        bounds(scroll, 87, 83, 1580, 568);
        bounds(won, 732, 20, 143, 40);
        bounds(all, 879, 20, 143, 40);
        int rows = shelves.getComponentCount();
        int contentHeight = rows <= 1 ? scroll.getHeight() : rows * px(401);
        Dimension pref = new Dimension(1, contentHeight);
        if (!pref.equals(shelves.getPreferredSize())) shelves.setPreferredSize(pref);
        JScrollBar bar = scroll.getVerticalScrollBar();
        bar.setPreferredSize(new Dimension(Math.max(8, px(20)), 0));
        bar.setUnitIncrement(Math.max(8, px(40)));
        bar.setBlockIncrement(scroll.getHeight());
        scroll.doLayout();
    }

    private static Graphics2D canvas(Graphics g) {
        Graphics2D copy = (Graphics2D) g.create();
        copy.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        copy.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        return copy;
    }

    private void draw(Graphics g, String path, int x, int y, int width, int height) {
        g.drawImage(art.trophyArt(path), x, y, width, height, null);
    }

    @Override protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        art.paintCase(graphics, getWidth(), getHeight());
        Graphics2D g = canvas(graphics);
        try {
            g.translate(left, top);
            draw(g, "Furniture/Cabinet frame", 0, 0, px(1754), px(682));
            draw(g, "Controls/selector-mount", px(721), px(13), px(312), px(54));
        } finally { g.dispose(); }
    }

    private final class Shelf extends JPanel {
        Shelf(List<CabinetTrophy> group) {
            super(null);
            for (CabinetTrophy trophy : group) add(new Bay(trophy));
            if (group.isEmpty()) getAccessibleContext().setAccessibleName("No trophies won yet. Win a league division or a tournament to earn your first cup.");
        }

        @Override public void doLayout() {
            int n = getComponentCount(), start = (4 - n) * getWidth() / 8;
            for (int i = 0; i < n; i++)
                getComponent(i).setBounds(start + i * getWidth() / 4, 0,
                        (i + 1) * getWidth() / 4 - i * getWidth() / 4, getHeight());
        }

        @Override protected void paintComponent(Graphics graphics) {
            Graphics2D g = canvas(graphics);
            try {
                draw(g, "Furniture/Repeating shelf", 0, 0, getWidth(), getHeight());
                if (getComponentCount() == 0) {
                    g.setColor(DeckCaseArt.CREAM);
                    DeckCaseArt.centerText(g, "No trophies won yet.", GameFonts.titleFont(Math.max(10, px(37))),
                            getWidth(), getHeight(), -px(48));
                    DeckCaseArt.centerText(g, "Win a league division or a tournament to earn your first cup.",
                            GameFonts.font(Font.BOLD, Math.max(9, px(25))), getWidth(), getHeight(), -px(8));
                }
            } finally { g.dispose(); }
        }
    }

    private final class Bay extends JLabel {
        private final CabinetTrophy trophy;
        Bay(CabinetTrophy trophy) {
            this.trophy = trophy;
            setName(trophy.id);
            String description = trophy.name + ", " + trophy.result();
            getAccessibleContext().setAccessibleName(description);
        }

        @Override protected void paintComponent(Graphics graphics) {
            int center = getWidth() / 2, h = getHeight();
            Graphics2D g = canvas(graphics);
            try {
                if (trophy.wins > 0) {
                    int base = (int) Math.round(h * .7307);
                    draw(g, "Trophies/Cup contact shadow", center - px(89), base - px(13), px(178), px(24));
                    art.paintTrophy(g, trophy, center, base, px(351), px(shelves.getComponentCount() == 1 ? 284 : 252));
                }
                int w = px(353), ph = px(79);
                g.translate(center - w / 2, (int) Math.round(h * .8928) - ph / 2);
                BufferedImage plaque = art.trophyArt(trophy.wins > 0 ? "Plaques/Won" : "Plaques/Unwon");
                if (plaque != null) DeckCaseArt.drawSections(g, plaque,
                        new int[]{0,14,plaque.getWidth()-14,plaque.getWidth()}, new int[]{0,12,plaque.getHeight()-12,plaque.getHeight()},
                        new int[]{0,px(14),w-px(14),w}, new int[]{0,px(12),ph-px(12),ph});
                g.translate(px(18), 0);
                int inner = w - 2 * px(18);
                g.setColor(new Color(trophy.wins > 0 ? 0x3d2718 : 0x403932));
                DeckCaseArt.centerText(g, trophy.name, GameFonts.titleFont(Math.max(8, px(31))), inner, ph, -px(14));
                DeckCaseArt.centerText(g, trophy.result(), GameFonts.font(Font.BOLD, Math.max(8, px(23))), inner, ph, px(16));
            } finally { g.dispose(); }
        }
    }

    private final class ShelfRail extends BasicScrollBarUI {
        private JButton noArrow() {
            JButton b = new JButton();
            b.setPreferredSize(new Dimension(0, 0));
            b.setFocusable(false);
            return b;
        }
        @Override protected JButton createDecreaseButton(int orientation) { return noArrow(); }
        @Override protected JButton createIncreaseButton(int orientation) { return noArrow(); }
        @Override protected Dimension getMinimumThumbSize() { return new Dimension(1, Math.max(12, px(40))); }
        @Override protected void paintTrack(Graphics g, JComponent c, Rectangle rect) {
            draw(g, "Controls/scroll-track", rect.x, rect.y, rect.width, rect.height);
        }
        @Override protected void paintThumb(Graphics graphics, JComponent c, Rectangle b) {
            if (b.isEmpty()) return;
            String state = isDragging ? "pressed" : isThumbRollover() ? "hover" : "idle";
            BufferedImage source = art.trophyArt("Controls/scroll-thumb-" + state);
            if (source == null) return;
            Graphics2D g = canvas(graphics);
            try {
                g.translate(b.x, b.y);
                int cap = Math.min(px(5), b.height / 5), grip = Math.min(px(14), b.height - 2 * cap);
                int middle = (b.height - grip) / 2;
                DeckCaseArt.drawSections(g, source, new int[]{0,source.getWidth()}, new int[]{0,5,37,51,83,88},
                        new int[]{0,b.width}, new int[]{0,cap,middle,middle + grip,b.height-cap,b.height});
            } finally { g.dispose(); }
        }
    }
}
