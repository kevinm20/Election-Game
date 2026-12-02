package org.cis120.electiongame;

import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.HierarchyEvent;
import java.net.URL;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JViewport;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

/** The shared rotation and scrollable event board on the campaign's Tavern Card Tray. */
final class TournamentMenu extends JPanel {
    private static final int DESIGN_WIDTH = 1860;
    private static final int TWO_COLUMN_WIDTH = 1230;
    private static final Color INK = new Color(43, 51, 44);
    private static final Color STATUS_INK = new Color(72, 83, 63);
    private static final Color RULE = new Color(147, 139, 106);
    private static final ImageIcon HEADER = loadHeader();

    private final CampaignMode campaign;
    private final JButton refresh;
    private final JButton resume;
    private final Runnable reloadRotation;
    private final JLabel heading = new JLabel("Tournaments", SwingConstants.CENTER) {
        @Override
        protected void paintComponent(Graphics graphics) {
            if (HEADER == null) {
                super.paintComponent(graphics);
                return;
            }
            Graphics2D g = (Graphics2D) graphics.create();
            try {
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                g.drawImage(HEADER.getImage(), 0, 0, getWidth(), getHeight(), this);
            } finally {
                g.dispose();
            }
        }
    };
    private final JLabel erasLabel = label("Active eras", STATUS_INK);
    private final JLabel tagsLabel = label("Active tags", STATUS_INK);
    private final JLabel eraNames;
    private final JLabel tagNames;
    private final JLabel rotationLabel = label("Next rotation", STATUS_INK);
    private final JLabel countdown = label("", INK);
    private final JPanel topRule = rule();
    private final JPanel bottomRule = rule();
    private final JPanel divider = rule();
    private final JScrollPane events;
    private final Timer clock;
    private long nextRotationAt;

    TournamentMenu(CampaignMode campaign, List<TournamentTile> tiles, JButton refreshButton,
                   JButton continueRunButton, Runnable reloadRotation) {
        super(null);
        this.campaign = campaign;
        refresh = refreshButton;
        resume = continueRunButton;
        this.reloadRotation = reloadRotation;
        setOpaque(false);
        getAccessibleContext().setAccessibleName("Tournaments");
        eraNames = label(campaign == null ? "None" : campaign.getActiveEraNamesText().replace(", ", "  \u00b7  "), INK);
        tagNames = label(campaign == null ? "None" : campaign.getActiveTagNamesText().replace(", ", "  \u00b7  "), INK);
        events = new JScrollPane(new EventGrid(tiles), JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        events.setBorder(BorderFactory.createEmptyBorder());
        events.setOpaque(false);
        events.getViewport().setOpaque(false);
        events.getViewport().setScrollMode(JViewport.SIMPLE_SCROLL_MODE);
        events.getAccessibleContext().setAccessibleName("Tournament events");
        for (Component part : new Component[] { heading, topRule, erasLabel, eraNames,
                tagsLabel, tagNames, divider, rotationLabel, countdown, refresh, bottomRule, events }) {
            add(part);
        }
        if (resume != null) {
            add(resume);
        }
        clock = new Timer(60000, e -> updateClock());
        clock.setRepeats(false);
        if (campaign == null) {
            countdown.setText("\u2014");
        } else {
            countdown.setText(campaign.getTournamentRotationCountdownText());
            nextRotationAt = System.currentTimeMillis() + campaign.getMillisUntilNextTournamentRotation();
            addHierarchyListener(event -> {
                if ((event.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0) {
                    if (isShowing()) {
                        clock.setInitialDelay(0);
                        clock.restart();
                    } else {
                        clock.stop();
                    }
                }
            });
        }
    }

    private static ImageIcon loadHeader() {
        URL resource = RunElectionGameCombined.loadResourceURL("files/tournaments/federal-eagle-and-trophy.png");
        return resource == null ? null : new ImageIcon(resource);
    }

    private static JLabel label(String text, Color color) {
        JLabel label = new JLabel(text);
        label.setForeground(color);
        return label;
    }

    private static JPanel rule() {
        JPanel rule = new JPanel();
        rule.setBackground(RULE);
        return rule;
    }

    private void updateClock() {
        if (!isShowing()) {
            return;
        }
        long remaining = nextRotationAt - System.currentTimeMillis();
        if (remaining <= 0) {
            reloadRotation.run();
            return;
        }
        countdown.setText(campaign.getTournamentRotationCountdownText());
        long toMinute = (remaining - 1) % 60000 + 1;
        clock.setInitialDelay((int) Math.min(60000, toMinute + 30));
        clock.restart();
    }

    private static int px(double scale, int nativePixels) {
        return (int) Math.round(nativePixels * scale);
    }

    private static void placeLabel(JLabel label, int x, int centerY, int width, int size, boolean bold) {
        label.setFont(GameFonts.font(bold ? Font.BOLD : Font.PLAIN, size));
        int height = label.getFontMetrics(label.getFont()).getHeight() + 2;
        label.setBounds(x, centerY - height / 2, Math.max(0, width), height);
    }

    private static void placeButton(JButton button, int x, int y, int width, int height, int fontSize) {
        button.setFont(GameFonts.font(Font.BOLD, fontSize));
        Dimension size = new Dimension(width, height);
        if (!size.equals(button.getPreferredSize())) {
            button.setPreferredSize(size);
        }
        button.setBounds(x, y, width, height);
    }

    @Override
    public Dimension getPreferredSize() {
        // The existing tray owns an outer viewport. Event scrolling belongs to the board.
        return new Dimension(0, 240);
    }

    @Override
    public void doLayout() {
        int width = getWidth();
        boolean compact = width < TWO_COLUMN_WIDTH;
        double scale = Math.min(1.25, width / (double) DESIGN_WIDTH);
        int margin = Math.max(12, px(scale, 43));
        int headerWidth = Math.min(width - margin * 2, compact ? Math.min(575, (int) (width * .68)) : px(scale, 880));
        int headerHeight = Math.max(1, Math.round(headerWidth * 240f / 1880));
        int top = Math.max(2, px(scale, 3));
        heading.setFont(GameFonts.titleFont(Math.max(20, headerHeight / 2)));
        heading.setBounds((width - headerWidth) / 2, top, headerWidth, headerHeight);

        int size = Math.max(14, px(scale, 22));
        int barTop = top + headerHeight + Math.max(6, px(scale, 10));
        topRule.setBounds(margin, barTop, width - 2 * margin, 1);
        int labelX = margin + px(scale, 6);
        int nameX = labelX + Math.max(77, px(scale, 134));
        int barBottom;
        if (compact) {
            int row = Math.max(18, size + 5);
            int firstY = barTop + row / 2 + 3;
            int actionTop = barTop + 2 * row + 7;
            int actionHeight = Math.max(35, px(scale, 54));
            int buttonWidth = Math.max(126, px(scale, 257));
            int refreshX = width - margin - buttonWidth;
            int resumeWidth = Math.max(156, px(scale, 287));
            int resumeX = refreshX - 8 - resumeWidth;
            int clockEnd = (resume == null ? refreshX : resumeX) - 7;
            placeLabel(erasLabel, labelX, firstY, nameX - labelX, size, true);
            placeLabel(tagsLabel, labelX, firstY + row, nameX - labelX, size, true);
            placeLabel(eraNames, nameX, firstY, width - margin - nameX, size, false);
            placeLabel(tagNames, nameX, firstY + row, width - margin - nameX, size, false);
            placeLabel(rotationLabel, labelX, actionTop + actionHeight / 4, clockEnd - labelX, size, true);
            placeLabel(countdown, labelX, actionTop + 3 * actionHeight / 4, clockEnd - labelX, size, false);
            placeButton(refresh, refreshX, actionTop, buttonWidth, actionHeight, Math.max(14, size));
            if (resume != null) {
                placeButton(resume, resumeX, actionTop, resumeWidth, actionHeight, Math.max(14, size));
            }
            barBottom = actionTop + actionHeight + 5;
            divider.setVisible(false);
        } else {
            int firstY = barTop + px(scale, 21);
            int secondY = barTop + px(scale, 50);
            int buttonWidth = px(scale, 257);
            int buttonHeight = px(scale, 52);
            int refreshX = width - margin - px(scale, 8) - buttonWidth;
            int resumeWidth = px(scale, 267);
            int resumeX = refreshX - px(scale, 14) - resumeWidth;
            int clockX = (resume == null ? refreshX : resumeX) - px(scale, 247);
            int splitX = clockX - px(scale, 28);
            placeLabel(erasLabel, labelX, firstY, nameX - labelX, size, true);
            placeLabel(tagsLabel, labelX, secondY, nameX - labelX, size, true);
            placeLabel(eraNames, nameX, firstY, splitX - nameX - 3, size, false);
            placeLabel(tagNames, nameX, secondY, splitX - nameX - 3, size, false);
            divider.setBounds(splitX, barTop + px(scale, 11), 1, px(scale, 47));
            divider.setVisible(true);
            placeLabel(rotationLabel, clockX, firstY, px(scale, 237), size, true);
            placeLabel(countdown, clockX, secondY, px(scale, 237), size, false);
            int buttonY = barTop + px(scale, 9);
            placeButton(refresh, refreshX, buttonY, buttonWidth, buttonHeight, px(scale, 24));
            if (resume != null) {
                placeButton(resume, resumeX, buttonY, resumeWidth, buttonHeight, px(scale, 23));
            }
            barBottom = barTop + px(scale, 69);
        }
        eraNames.setToolTipText(eraNames.getPreferredSize().width > eraNames.getWidth() ? eraNames.getText() : null);
        tagNames.setToolTipText(tagNames.getPreferredSize().width > tagNames.getWidth() ? tagNames.getText() : null);
        bottomRule.setBounds(margin, barBottom, width - 2 * margin, 1);
        int gridX = margin + px(scale, 3);
        int gridY = barBottom + Math.max(4, px(scale, 9));
        int right = Math.max(10, px(scale, 22));
        events.setBounds(gridX, gridY, Math.max(1, width - gridX - right), Math.max(1, getHeight() - gridY - 3));
    }

    private static final class EventGrid extends JPanel implements Scrollable {
        private final boolean empty;

        EventGrid(List<TournamentTile> tiles) {
            super(null);
            empty = tiles.isEmpty();
            setOpaque(false);
            if (empty) {
                JLabel message = label("No tournaments are available in this rotation.", INK);
                message.setHorizontalAlignment(SwingConstants.CENTER);
                message.setFont(GameFonts.font(Font.PLAIN, 19));
                add(message);
            }
            for (TournamentTile tile : tiles) {
                add(tile);
                watchFocus(tile, tile);
            }
        }

        private void watchFocus(Component component, TournamentTile tile) {
            if (component instanceof JButton) {
                component.addFocusListener(new FocusAdapter() {
                    @Override
                    public void focusGained(FocusEvent event) {
                        Rectangle visibleTarget = tile.getBounds();
                        if (visibleTarget.height > getVisibleRect().height) {
                            visibleTarget = SwingUtilities.convertRectangle(component.getParent(),
                                    component.getBounds(), EventGrid.this);
                            visibleTarget.grow(2, 6);
                        }
                        scrollRectToVisible(visibleTarget);
                    }
                });
            } else if (component instanceof Container) {
                for (Component child : ((Container) component).getComponents()) {
                    watchFocus(child, tile);
                }
            }
        }

        private int columns() {
            Component menu = SwingUtilities.getAncestorOfClass(TournamentMenu.class, this);
            return menu != null && menu.getWidth() < TWO_COLUMN_WIDTH ? 1 : 2;
        }

        private int gap(int width) {
            return Math.max(8, Math.round(width * 26f / 1754));
        }

        private int tileWidth(int width, int columns) {
            return columns == 1 ? Math.min(width, 900) : (width - gap(width)) / 2;
        }

        private int tileHeight(int width) {
            return Math.max(1, Math.round(width * 270f / 840));
        }

        private int rowGap(int width) {
            return Math.max(3, Math.round(width * 4f / 864));
        }

        @Override
        public Dimension getPreferredSize() {
            int width = getParent() instanceof JViewport ? getParent().getWidth() : getWidth();
            if (width <= 0) {
                Component scroll = SwingUtilities.getAncestorOfClass(JScrollPane.class, this);
                width = scroll == null ? 1 : scroll.getWidth();
            }
            int columns = columns();
            int tileWidth = tileWidth(Math.max(1, width), columns);
            int rows = (getComponentCount() + columns - 1) / columns;
            int height = empty ? 68 : rows * tileHeight(tileWidth) + Math.max(0, rows - 1) * rowGap(tileWidth);
            return new Dimension(1, height);
        }

        @Override
        public void doLayout() {
            int width = getWidth();
            if (empty) {
                getComponent(0).setBounds(0, 8, width, 50);
                return;
            }
            int columns = columns();
            int tileWidth = tileWidth(width, columns);
            int tileHeight = tileHeight(tileWidth);
            int startX = columns == 1 ? (width - tileWidth) / 2 : 0;
            for (int i = 0; i < getComponentCount(); i++) {
                int x = startX + (i % columns) * (tileWidth + gap(width));
                int y = (i / columns) * (tileHeight + rowGap(tileWidth));
                getComponent(i).setBounds(x, y, tileWidth, tileHeight);
            }
        }

        public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        public int getScrollableUnitIncrement(Rectangle area, int orientation, int direction) { return 28; }
        public int getScrollableBlockIncrement(Rectangle area, int orientation, int direction) {
            return Math.max(28, area.height - 28);
        }
        public boolean getScrollableTracksViewportWidth() { return true; }
        public boolean getScrollableTracksViewportHeight() { return false; }
    }
}
