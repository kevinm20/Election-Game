package org.cis120.electiongame;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.imageio.ImageIO;
import javax.swing.*;

/** Native-size Matched Walnut sprites. Scaling follows the current owner screen. */
final class MatchedWalnutArt {
    static final Color INK = new Color(0x352119);
    private static final Color GOLD = new Color(0xf5d58a);
    private static final String ART = "files/matched-walnut/";
    private static final Map<String, BufferedImage> IMAGES = new HashMap<>();
    private static final Map<String, String> ACTIONS = actionMap();

    static final String SAVE_LOAD = "Save / Load";
    static final String CONFIRM = "Confirm";

    private MatchedWalnutArt() { }

    private static Map<String,String> actionMap() {
        Map<String,String> actions = new HashMap<>();
        Pattern entry = Pattern.compile("\"([^\"\\\\]*)\"\\s*:\\s*\"([a-z0-9-]+)\"");
        try (InputStream input = RunElectionGameCombined.loadImage(ART + "Options/options.json")) {
            if (input != null) {
                BufferedReader reader = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8));
                String line;
                while ((line = reader.readLine()) != null) {
                    Matcher match = entry.matcher(line);
                    while (match.find()) actions.put(match.group(1),match.group(2));
                }
            }
        } catch (IOException ex) {
            System.err.println("Could not read dialog caption map: " + ex.getMessage());
        }
        return actions;
    }

    static synchronized BufferedImage image(String path) {
        if (!IMAGES.containsKey(path)) {
            BufferedImage result = null;
            try (InputStream input = RunElectionGameCombined.loadImage(path)) {
                if (input != null) result = ImageIO.read(input);
                if (result == null) System.err.println("Missing dialog artwork: " + path);
            } catch (IOException ex) {
                System.err.println("Could not read " + path + ": " + ex.getMessage());
            }
            IMAGES.put(path, result);
        }
        return IMAGES.get(path);
    }

    static void preload() {
        for (String file : new String[]{"board", "action-idle", "action-hover", "action-pressed",
                "close-idle", "close-hover", "close-pressed"}) image(ART + file + ".png");
        image("files/election-result-summary.png");
        image("files/election-result-detail.png");
    }

    private static Graphics2D canvas(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        return g;
    }

    static void paintBoard(Graphics graphics, int w, int h, double scale, String resultArt) {
        Graphics2D g = canvas(graphics);
        if (resultArt == null) {
            nineSlice(g, image(ART+"board.png"), w,h,125,110,scale);
        } else {
            BufferedImage result = image(resultArt);
            if (result != null) g.drawImage(result,0,0,w,h,null);
        }
        g.dispose();
    }

    private static void nineSlice(Graphics g, BufferedImage im, int w, int h, int capX, int capY, double scale) {
        if (im == null) return;
        int x = Math.min(w/2, (int)Math.round(capX * scale));
        int y = Math.min(h/2, (int)Math.round(capY * scale));
        int[] sx = {0,capX,im.getWidth()-capX,im.getWidth()};
        int[] sy = {0,capY,im.getHeight()-capY,im.getHeight()};
        int[] dx = {0,x,w-x,w};
        int[] dy = {0,y,h-y,h};
        for (int i=0; i<3; i++) {
            for (int j=0; j<3; j++) {
                g.drawImage(im,dx[i],dy[j],dx[i+1],dy[j+1],sx[i],sy[j],sx[i+1],sy[j+1],null);
            }
        }
    }

    static String titleName(String title) {
        if (title == null || title.trim().isEmpty()) return "";
        if (!title.toLowerCase(Locale.ROOT).endsWith(".png")) return title;
        String filename = title.substring(title.lastIndexOf('/')+1).replaceFirst("(?i)(title)?\\.png$","");
        if (filename.isEmpty()) return "";
        return Character.toUpperCase(filename.charAt(0)) + filename.substring(1);
    }

    static JComponent title(String name, boolean compact) {
        final String key = SAVE_LOAD.equals(name) ? "save-load" : name.toLowerCase(Locale.ROOT);
        final boolean baked = key.matches("settings|setup|resign|error|help|round|save-load|confirm");
        return new JComponent() {
            @Override protected void paintComponent(Graphics graphics) {
                String path = baked ? "Titles/"+(compact ? "Compact/" : "")+key+".png" : "title.png";
                BufferedImage face = image(ART+path);
                Graphics2D g = canvas(graphics);
                g.drawImage(face,0,0,getWidth(),getHeight(),null);
                if (!baked) drawGold(g,name,GameFonts.titleFont(getHeight()*.56f),getWidth(),getHeight(),0);
                g.dispose();
            }
        };
    }

    private static void drawGold(Graphics g, String label, Font font, int w, int h, int offset) {
        // The title font has no down-triangle glyph. Draw the category caret with the caption.
        boolean caret = label.endsWith(" \u25be");
        if (caret) label = label.substring(0, label.length() - 2);
        FontMetrics fm = g.getFontMetrics(font);
        int caretWidth = caret ? Math.max(6, Math.round(font.getSize2D() * 0.69f)) : 0;
        int room = Math.max(1,w-w/9-caretWidth);
        if (fm.stringWidth(label) > room) {
            font = font.deriveFont(Math.max(1f,font.getSize2D()*room / fm.stringWidth(label)));
            fm = g.getFontMetrics(font);
        }
        g.setFont(font);
        int x=(w-fm.stringWidth(label)-caretWidth)/2;
        int y=(h-fm.getHeight())/2+fm.getAscent()+offset;
        g.setColor(new Color(0x29190f));
        g.drawString(label,x,y+1);
        g.setColor(GOLD);
        g.drawString(label,x,y);
        if (caret) {
            int right = x + fm.stringWidth(label) + caretWidth;
            int size = Math.max(4, caretWidth / 2);
            int top = (h - size / 2) / 2 + offset;
            g.fillPolygon(new int[]{right-size, right, right-size/2},
                    new int[]{top, top, top+size/2}, 3);
        }
    }

    /** Shared campaign, gameplay and dialog actions use the same button faces. */
    static JButton action(String label, int width, int height) {
        return action(label, null, false, width, height);
    }

    static JButton action(String label, String fullCaption, boolean close, int width, int height) {
        JButton button = new JButton(close ? "" : label) {
            private JLabel richCaption;

            @Override protected void paintComponent(Graphics graphics) {
                String text = getText() == null ? "" : getText();
                String mapped = fullCaption == null ? ACTIONS.get(text) : null;
                ButtonModel model = getModel();
                boolean pressed = isEnabled() && model.isPressed() && model.isArmed();
                boolean highlighted = isEnabled() && ButtonFocus.isHighlighted(this);
                String state = pressed || model.isSelected() ? "pressed" : highlighted ? "hover" : "idle";
                String path = close ? "close-" + state
                        : mapped == null ? "action-" + state : "Options/" + mapped + "/" + state;
                BufferedImage face = image(ART + path + ".png");
                Dimension preferred = getPreferredSize();
                int w = Math.min(getWidth(), preferred.width);
                int h = Math.min(getHeight(), preferred.height);
                if (w <= 0 || h <= 0) return;
                Graphics2D g = canvas(graphics);
                try {
                    g.translate((getWidth() - w) / 2, (getHeight() - h) / 2);
                    if (face != null && (mapped != null || close)) {
                        double fit = Math.min((double) w / face.getWidth(), (double) h / face.getHeight());
                        int fw = Math.max(1, (int) Math.round(face.getWidth() * fit));
                        int fh = Math.max(1, (int) Math.round(face.getHeight() * fit));
                        int x = (w - fw) / 2;
                        int y = (h - fh) / 2;
                        g.drawImage(face, x, y, fw, fh, null);
                        if (!isEnabled()) {
                            g.setColor(new Color(65, 68, 70, 100));
                            g.fillRect(x, y, fw, fh);
                        }
                    } else {
                        nineSlice(g, face, w, h, 16, 12, Math.min(w / 225.0, h / 75.0));
                        if (!isEnabled() && face != null) {
                            g.setColor(new Color(75, 77, 79, 135));
                            g.fillRect(0, 0, w, h);
                        }
                        int offset = Math.round((pressed ? 3 : -1) * h / 75f);
                        if (text.regionMatches(true, 0, "<html>", 0, 6)) {
                            if (richCaption == null) richCaption = new JLabel("", SwingConstants.CENTER);
                            richCaption.setText(text);
                            richCaption.setForeground(GOLD);
                            richCaption.setFont(GameFonts.font(Font.BOLD, Math.max(1, Math.round(19 * h / 75f))));
                            richCaption.setSize(Math.max(1, w - 8), h);
                            g.translate(4, offset);
                            richCaption.paint(g);
                        } else {
                            // Compact controls on the Sets sheet still need legible live labels.
                            float fontSize = h < 45 ? h * 0.48f : 31 * h / 75f;
                            drawGold(g, text, GameFonts.titleFont(fontSize), w, h, offset);
                        }
                    }
                } finally {
                    g.dispose();
                }
            }
        };
        button.setPreferredSize(new Dimension(width,height));
        button.setBorder(BorderFactory.createEmptyBorder());
        button.setOpaque(false);
        button.setFocusPainted(false);
        button.setContentAreaFilled(false);
        button.setBorderPainted(false);
        button.setRolloverEnabled(true);
        if (close || fullCaption != null) {
            button.getAccessibleContext().setAccessibleName(close ? "Close" : fullCaption);
        }
        if (fullCaption!=null) button.setToolTipText(fullCaption);
        button.addFocusListener(new java.awt.event.FocusAdapter() {
            @Override public void focusGained(java.awt.event.FocusEvent e) {
                button.scrollRectToVisible(new java.awt.Rectangle(0,0,button.getWidth(),button.getHeight()));
            }
        });
        return button;
    }

    static JTextField field(double scale) {
        JTextField field = new JTextField() {
            @Override protected void paintComponent(Graphics graphics) {
                Graphics2D g=canvas(graphics);
                nineSlice(g,image(ART+"forms/input.png"),getWidth(),getHeight(),12,8,scale);
                g.dispose();
                super.paintComponent(graphics);
            }
        };
        field.setOpaque(false);
        field.setForeground(INK);
        field.setCaretColor(INK);
        field.setFont(GameFonts.font(Font.PLAIN,Math.max(1,(int)Math.round(26*scale))));
        int pad=(int)Math.round(17*scale);
        field.setBorder(BorderFactory.createEmptyBorder(0,pad,0,pad));
        return field;
    }

    static void styleCheckBox(JCheckBox box, double scale) {
        int size=Math.max(1,(int)Math.round(24*scale));
        box.setOpaque(false);
        box.setMargin(new java.awt.Insets(0,0,0,0));
        box.setBorder(BorderFactory.createEmptyBorder());
        box.setFont(GameFonts.font(Font.PLAIN,Math.max(1,(int)Math.round(20*scale))));
        box.setForeground(INK);
        box.setIconTextGap(Math.max(3,(int)Math.round(8*scale)));
        box.setIcon(checkIcon("unchecked",size));
        box.setSelectedIcon(checkIcon("checked",size));
    }

    private static Icon checkIcon(String state,int size) {
        BufferedImage im=image(ART+"forms/"+state+".png");
        return new Icon() {
            public int getIconWidth(){return size;}
            public int getIconHeight(){return size;}
            public void paintIcon(java.awt.Component c,Graphics graphics,int x,int y){
                Graphics2D g=canvas(graphics);
                g.drawImage(im,x,y,size,size,null);
                g.dispose();
            }
        };
    }
}
