package org.cis120.electiongame;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.net.URL;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.plaf.basic.BasicLabelUI;

/** The two lines of live campaign figures printed on the Election Bulletin. */
final class CampaignBulletin extends JPanel {
    private static final int ART_WIDTH = 1888;
    private static final int ART_HEIGHT = 117;
    private static final int COMPACT_WIDTH = 1100;

    // End the native columns just before the next caption or the paper's right margin.
    private static final int[] CAPTION_X = {64, 668, 1310, 1824};
    private static final int[] VALUE_X = {266, 886, 1485};
    private static final Color CAPTION_INK = new Color(0x554232);
    private static final Color VALUE_INK = new Color(0x292C33);

    // Apply grayscale at the point of drawing, after Java 8's Windows label defaults.
    private static final BasicLabelUI INK = new BasicLabelUI() {
        @Override
        protected void paintEnabledText(JLabel label, Graphics graphics, String text, int x, int y) {
            Graphics2D g = (Graphics2D) graphics.create();
            try {
                g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_OFF);
                g.setFont(label.getFont());
                g.setColor(label.getForeground());
                g.drawString(text, x, y);
            } finally {
                g.dispose();
            }
        }
    };

    private final ImageIcon paper;
    private final Field manager = new Field("Campaign Manager");
    private final Field time = new Field("Time Played");
    private final Field record = new Field("Record");
    private final JButton recordButton = new HistoryButton();
    private boolean canOpenRecord;
    private final Field strength = new Field("Active Deck Strength");
    private final Field capital = new Field("Political Capital");
    private final Field collection = new Field("Collection");
    private final Field[] fields = {manager, time, record, strength, capital, collection};
    private Long balance;
    private int pinSize = 31;
    private int pinGap = 9;

    CampaignBulletin() {
        super(null);
        URL url = RunElectionGameCombined.loadResourceURL("files/campaign-election-bulletin.png");
        paper = url == null ? null : new ImageIcon(url);
        setBackground(new Color(0xfff5de));
        setOpaque(paper == null || paper.getIconWidth() <= 0);
        getAccessibleContext().setAccessibleName("Election Bulletin");
        for (Field field : fields) {
            add(field.caption);
            add(field.value);
        }
        add(recordButton);
        recordButton.setEnabled(false);
    }

    void onOpenRecord(Runnable open) {
        recordButton.addActionListener(event -> open.run());
    }

    void focusRecord() {
        recordButton.requestFocusInWindow();
    }

    void setRecordAvailable(boolean available) {
        canOpenRecord = available;
        recordButton.setEnabled(available && balance != null);
    }

    void showStats(String managerName, String matchRecord, String deckStrength, long pc, String owned) {
        manager.value.setText(managerName);
        updateManagerTip();
        record.value.setText(matchRecord);
        strength.value.setText(deckStrength);
        collection.value.setText(owned);
        balance = pc;
        recordButton.getAccessibleContext().setAccessibleDescription(matchRecord);
        recordButton.setEnabled(canOpenRecord);
        updateBalance();
    }

    void setPlayTime(String played) {
        time.value.setText(played);
    }

    void clearStats() {
        for (Field field : fields) {
            field.value.setText("");
        }
        manager.value.setToolTipText(null);
        balance = null;
        recordButton.setEnabled(false);
        capital.value.setIcon(null);
        capital.value.setToolTipText(null);
        capital.value.getAccessibleContext().setAccessibleName(null);
    }

    private void updateBalance() {
        if (balance != null) {
            PoliticalCapitalDisplay.setAmount(capital.value, balance, pinSize, pinGap);
        }
    }

    @Override
    public Dimension getPreferredSize() {
        int width = getParent() == null ? 0 : getParent().getWidth();
        if (width <= 0) {
            width = ART_WIDTH;
        }
        int height = width < COMPACT_WIDTH ? 98 : scale(ART_HEIGHT, width);
        return new Dimension(0, height);
    }

    private static int scale(int pixels, int width) {
        return (int) Math.round((double) pixels * width / ART_WIDTH);
    }

    @Override
    public void doLayout() {
        int width = getWidth();
        boolean compact = width < COMPACT_WIDTH;
        Font captionFont = GameFonts.font(Font.PLAIN, compact ? 16 : scale(24, width));
        Font valueFont = GameFonts.font(Font.BOLD, compact ? 20 : scale(30, width));
        int size = compact ? 21 : scale(31, width);
        int gap = compact ? 5 : scale(9, width);
        if (size != pinSize || gap != pinGap) {
            pinSize = size;
            pinGap = gap;
            updateBalance();
        }

        for (int i = 0; i < fields.length; i++) {
            int captionX, valueX, endX, baseline;
            if (compact) {
                // Read each pair across a row when the three full-width columns cannot fit.
                int column = i % 2;
                captionX = column == 0 ? 46 : width / 2 + 16;
                valueX = captionX + 148;
                endX = column == 0 ? width / 2 - 12 : width - 46;
                baseline = 30 + (i / 2) * 25;
            } else {
                int column = i / 2;
                captionX = scale(CAPTION_X[column], width);
                valueX = scale(VALUE_X[column], width);
                endX = scale(CAPTION_X[column + 1] - 12, width);
                baseline = scale(i % 2 == 0 ? 49 : 86, width);
            }
            Field field = fields[i];
            place(field.value, valueFont, valueX, endX - valueX, baseline);
            place(field.caption, captionFont, captionX, valueX - captionX - 4, baseline);
        }
        placeHistoryButton(width, compact);
        updateManagerTip();
    }

    private void placeHistoryButton(int width, boolean compact) {
        int w = compact ? 114 : scale(147, width);
        int h = compact ? 24 : scale(34, width);
        int gap = compact ? 8 : scale(12, width);
        JLabel adjacent = record.value;
        int right = adjacent.getX() + adjacent.getWidth();
        int earliest = adjacent.getX() + adjacent.getPreferredSize().width + gap;
        int x = Math.max(earliest, Math.min(compact ? 334 : scale(1110, width), right - w));
        int y = compact ? 37 : scale(24, width);
        if (x + w > right) {
            // A long record keeps its column. Reserve the upper-right slot on the bulletin.
            adjacent = compact ? time.value : capital.value;
            x = compact ? width - 47 - w : scale(1677, width);
            y = compact ? 12 : scale(24, width);
        }
        adjacent.setSize(Math.max(0, x - gap - adjacent.getX()), adjacent.getHeight());
        recordButton.setFont(GameFonts.font(Font.BOLD, compact ? 14 : Math.max(1,scale(18,width))));
        recordButton.setBounds(x,y,w,h);
    }

    private void updateManagerTip() {
        JLabel value = manager.value;
        boolean clipped = value.getWidth() > 0 && value.getPreferredSize().width > value.getWidth();
        value.setToolTipText(clipped ? "<html>" + PoliticalCapitalDisplay.htmlText(value.getText()) + "</html>" : null);
    }

    private static void place(JLabel label, Font font, int x, int width, int baseline) {
        label.setFont(font);
        int height = label.getPreferredSize().height;
        width = Math.max(1, width);
        int ascent = label.getBaseline(width, height);
        label.setBounds(x, baseline - ascent, width, height);
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        if (paper == null || paper.getIconWidth() <= 0) {
            return;
        }
        int width = getWidth();
        int height = getHeight();
        if (width == ART_WIDTH && height == ART_HEIGHT) {
            paper.paintIcon(this, graphics, 0, 0);
            return;
        }
        // Keep the tacks round when a narrow window needs a taller, three-row notice.
        int cap = Math.min(height, width / 2);
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.drawImage(paper.getImage(), 0, 0, cap, height, 0, 0, ART_HEIGHT, ART_HEIGHT, this);
            g.drawImage(paper.getImage(), cap, 0, width - cap, height,
                    ART_HEIGHT, 0, ART_WIDTH - ART_HEIGHT, ART_HEIGHT, this);
            g.drawImage(paper.getImage(), width - cap, 0, width, height,
                    ART_WIDTH - ART_HEIGHT, 0, ART_WIDTH, ART_HEIGHT, this);
        } finally {
            g.dispose();
        }
    }

    private static final class HistoryButton extends JButton {
        private static final Color SEAL_INK = new Color(0x7f4432);
        private final ImageIcon regular = loadFace("regular");
        private final ImageIcon compact = loadFace("compact");

        HistoryButton() {
            super("View History");
            DeckCaseArt.plainButton(this);
            getInputMap(WHEN_FOCUSED).put(KeyStroke.getKeyStroke("pressed ENTER"), "pressed");
            getInputMap(WHEN_FOCUSED).put(KeyStroke.getKeyStroke("released ENTER"), "released");
        }

        private static ImageIcon loadFace(String size) {
            URL url = RunElectionGameCombined.loadResourceURL("files/career-record/View History - " + size + ".png");
            return url == null ? null : new ImageIcon(url);
        }

        @Override protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            try {
                boolean small = getParent().getWidth() < COMPACT_WIDTH;
                int w = getWidth(), h = getHeight();
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                if (!isEnabled()) g.setComposite(AlphaComposite.SrcOver.derive(.55f));
                if (isEnabled() && (ButtonFocus.isHighlighted(this) || getModel().isPressed())) {
                    g.setColor(getModel().isPressed() ? new Color(0xcda177) : new Color(0xe8cda5));
                    g.fillRoundRect(1,1,w-2,h-2,5,5);
                }
                ImageIcon face = small ? compact : regular;
                if (face != null) g.drawImage(face.getImage(),0,0,w,h,this);
                g.setColor(SEAL_INK);
                g.setFont(getFont());
                FontMetrics metrics = g.getFontMetrics();
                int left = small ? 23 : Math.round(31f*w/147);
                g.drawString(getText(),left,(h-metrics.getHeight())/2+metrics.getAscent());
            } finally {
                g.dispose();
            }
        }
    }

    private static final class Field {
        final JLabel caption;
        final JLabel value;

        Field(String title) {
            caption = makeLabel(title, CAPTION_INK);
            value = makeLabel("", VALUE_INK);
            caption.setLabelFor(value);
        }

        private static JLabel makeLabel(String text, Color color) {
            JLabel label = new JLabel(text);
            label.putClientProperty("html.disable", Boolean.TRUE);
            label.setUI(INK);
            label.setForeground(color);
            return label;
        }
    }
}