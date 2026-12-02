package org.cis120.electiongame;

import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Image;
import java.net.URL;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.JLabel;
import javax.swing.JTextPane;
import javax.swing.SwingConstants;
import javax.swing.text.BadLocationException;
import javax.swing.text.IconView;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;
import javax.swing.text.StyledEditorKit;
import javax.swing.text.View;
import javax.swing.text.ViewFactory;

/** Presentation of Political Capital in labels, HTML captions and selectable receipts. */
final class PoliticalCapitalDisplay {
    private static final String NAME = "Political Capital";
    private static final int GAP = 4;
    private static final int[] ART_SIZES = {16, 18, 20, 22, 24, 28, 32, 48, 64, 96};
    private static final Map<Integer, ImageIcon> ICONS = new HashMap<>();
    private static final Map<Integer, String> INLINE_HTML = new HashMap<>();
    private static final Pattern RECEIPT_AMOUNT = Pattern.compile(
            "(?<![\\p{L}\\p{N}.,_+\\-])([+-]?(?:[0-9]{1,3}(?:,[0-9]{3})+|[0-9]+)) PC\\b");

    private PoliticalCapitalDisplay() { }

    private static String number(long amount) {
        return String.format(Locale.US, "%,d", amount);
    }

    private static int diameter(int fontSize) {
        return Math.max(1, Math.round(fontSize * (22f / 18f)));
    }

    private static int nearestArtSize(int pixels) {
        int nearest = ART_SIZES[0];
        for (int size : ART_SIZES) {
            if (Math.abs(size - pixels) < Math.abs(nearest - pixels)) {
                nearest = size;
            }
        }
        return nearest;
    }

    private static URL artwork(int pixels) {
        if (pixels <= ART_SIZES[ART_SIZES.length - 1]) {
            int nearest = nearestArtSize(pixels);
            URL miniature = RunElectionGameCombined.loadResourceURL("files/political-capital/" + nearest + ".png");
            if (miniature != null) {
                return miniature;
            }
        }
        return RunElectionGameCombined.loadResourceURL("files/political-capital.png");
    }

    static ImageIcon icon(int fontSize) {
        return iconAtDiameter(diameter(fontSize));
    }

    /** Choose a native pin large enough for a single resample on a scaled drawing surface. */
    static ImageIcon sourceForDrawing(int devicePixels) {
        for (int size : ART_SIZES) {
            if (size >= devicePixels) return iconAtDiameter(size);
        }
        return iconAtDiameter(devicePixels);
    }

    static ImageIcon iconAtDiameter(int pixels) {
        if (!ICONS.containsKey(pixels)) {
            URL url = artwork(pixels);
            ImageIcon result = null;
            if (url != null) {
                ImageIcon source = new ImageIcon(url);
                if (source.getIconWidth() > 0 && source.getIconHeight() > 0) {
                    if (source.getIconWidth() == pixels && source.getIconHeight() == pixels) {
                        result = source;
                    } else {
                        Image scaled = source.getImage().getScaledInstance(pixels, pixels, Image.SCALE_SMOOTH);
                        result = new ImageIcon(scaled);
                    }
                    result.setDescription(NAME);
                }
            }
            ICONS.put(pixels, result);
        }
        return ICONS.get(pixels);
    }

    static void setAmount(JLabel label, long amount) {
        setAmount(label, amount, diameter(label.getFont().getSize()), GAP);
    }

    static void setAmount(JLabel label, long amount, int pinSize, int gap) {
        String digits = number(amount);
        String spoken = digits + " " + NAME;
        ImageIcon pin = iconAtDiameter(pinSize);
        label.setIcon(pin);
        label.setHorizontalTextPosition(SwingConstants.LEADING);
        label.setIconTextGap(gap);
        label.setText(pin == null ? digits + " PC" : digits);
        label.getAccessibleContext().setAccessibleName(spoken);
        label.setToolTipText(spoken);
    }

    static String htmlText(String plain) {
        return plain == null ? "" : plain.replace("&", "&amp;").replace("<", "&lt;")
                .replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&#39;");
    }

    static String iconHtml(int fontSize) {
        return INLINE_HTML.computeIfAbsent(fontSize, PoliticalCapitalDisplay::buildIconHtml);
    }

    private static String buildIconHtml(int fontSize) {
        int pixels = diameter(fontSize);
        int nearest = nearestArtSize(pixels);
        URL url = RunElectionGameCombined.loadResourceURL("files/political-capital/inline-" + nearest + ".png");
        int height = pixels;
        if (url != null) {
            // Transparent padding below the pin lifts its center onto the digits in Swing HTML.
            int padding = Math.round(nearest * 0.45f);
            height = Math.round((float) pixels * (nearest + padding) / nearest);
        } else {
            url = artwork(pixels);
            if (url == null || icon(fontSize) == null) {
                return "PC";
            }
        }
        return "<img src=\"" + htmlText(url.toExternalForm()) + "\" width=\"" + pixels
                + "\" height=\"" + height + "\" align=\"middle\" alt=\"" + NAME + "\">";
    }

    static String html(long amount, int fontSize) {
        return "<nobr>" + number(amount) + "&nbsp;" + iconHtml(fontSize) + "</nobr>";
    }

    /**
     * Render complete monetary amounts as one inline object, while retaining the
     * original words and offsets in the document for copying and accessibility.
     */
    static JTextPane receipt(String plain, Font font, String... literalNames) {
        String text = plain == null ? "" : plain;
        JTextPane pane = new JTextPane();
        pane.setEditorKit(new ReceiptEditorKit());
        pane.setEditable(false);
        pane.setFont(font);
        StyledDocument doc = pane.getStyledDocument();
        try {
            doc.insertString(0, text, null);
        } catch (BadLocationException ex) {
            throw new IllegalStateException("Could not insert text into an empty receipt", ex);
        }
        ImageIcon pin = icon(font.getSize());
        if (pin != null) {
            Matcher match = RECEIPT_AMOUNT.matcher(text);
            while (match.find()) {
                if (!inLiteralName(text, match.start(), match.end(), literalNames)) {
                    ReceiptAmount graphic = new ReceiptAmount(match.group(1), pin, font, pane.getFontMetrics(font));
                    SimpleAttributeSet attributes = new SimpleAttributeSet();
                    StyleConstants.setIcon(attributes, graphic);
                    doc.setCharacterAttributes(match.start(), match.end() - match.start(), attributes, false);
                }
            }
        }
        pane.setCaretPosition(0);
        return pane;
    }

    private static boolean inLiteralName(String text, int start, int end, String[] names) {
        if (names != null) {
            for (String name : names) {
                if (name != null && name.length() >= end - start) {
                    int at = text.indexOf(name, Math.max(0, end - name.length()));
                    if (at >= 0 && at <= start) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private static final class ReceiptAmount extends ImageIcon {
        private final String digits;
        private final ImageIcon pin;
        private final Font font;
        private final int textWidth;
        private final int height;
        private final int baseline;

        ReceiptAmount(String digits, ImageIcon pin, Font font, FontMetrics metrics) {
            super(pin.getImage(), digits + " " + NAME);
            this.digits = digits;
            this.pin = pin;
            this.font = font;
            textWidth = metrics.stringWidth(digits);
            height = Math.max(metrics.getHeight(), pin.getIconHeight());
            baseline = (height - metrics.getHeight()) / 2 + metrics.getAscent();
        }

        @Override public int getIconWidth() { return textWidth + GAP + pin.getIconWidth(); }
        @Override public int getIconHeight() { return height; }

        @Override public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics copy = g.create();
            try {
                copy.setFont(font);
                copy.setColor(c == null ? Color.BLACK : c.getForeground());
                copy.drawString(digits, x, y + baseline);
                pin.paintIcon(c, copy, x + textWidth + GAP, y + (height - pin.getIconHeight()) / 2);
            } finally {
                copy.dispose();
            }
        }

    }

    private static final class ReceiptEditorKit extends StyledEditorKit {
        @Override public ViewFactory getViewFactory() {
            ViewFactory standard = super.getViewFactory();
            return elem -> {
                Icon icon = StyleConstants.getIcon(elem.getAttributes());
                if (icon instanceof ReceiptAmount) {
                    ReceiptAmount amount = (ReceiptAmount) icon;
                    return new IconView(elem) {
                        @Override public float getAlignment(int axis) {
                            return axis == View.Y_AXIS ? (float) amount.baseline / amount.height
                                    : super.getAlignment(axis);
                        }
                    };
                }
                return standard.create(elem);
            };
        }
    }
}