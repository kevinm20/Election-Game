package org.cis120.electiongame;

import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.net.URL;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;
import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.event.PopupMenuEvent;
import javax.swing.event.PopupMenuListener;
import javax.swing.plaf.basic.BasicScrollBarUI;

/** Collection artwork and the paper choice menus shared by the browser and index. */
final class CollectionAlbumArt {
    private static final String MENU = "Dropdown menu/";
    private final DeckCaseArt caseArt;
    private final Function<String, URL> resources;
    private final String directory;
    private final Map<String, BufferedImage> images = new HashMap<>();

    CollectionAlbumArt(DeckCaseArt caseArt, Function<String, URL> resources, String directory) {
        this.caseArt = caseArt;
        this.resources = resources;
        this.directory = directory;
    }

    BufferedImage image(String path) {
        if (!images.containsKey(path)) {
            String base = path.startsWith(MENU) ? "collection-album" : directory;
            String resource = "files/" + base + "/" + path;
            URL url = resources.apply(resource);
            BufferedImage result = null;
            try {
                if (url != null) result = ImageIO.read(url);
            } catch (IOException ex) {
                System.err.println("Could not read " + resource + ": " + ex.getMessage());
            }
            images.put(path, result);
        }
        return images.get(path);
    }

    void paint(Graphics g, String path, int x, int y, int width, int height) {
        BufferedImage image = image(path);
        if (image != null) g.drawImage(image, x, y, width, height, null);
    }

    void paintCase(Graphics g, int width, int height) {
        caseArt.paintCase(g, width, height);
    }

    JPopupMenu menu(List<String> options, String selected, Consumer<String> choose, float fontSize) {
        Font font = GameFonts.font(Font.PLAIN, Math.max(12, Math.round(fontSize)));
        int unit = font.getSize();
        JList<String> list = new JList<>(options.toArray(new String[0]));
        list.setFont(font);
        list.setOpaque(false);
        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        list.setFixedCellHeight(Math.round(unit * 1.68f));
        list.setVisibleRowCount(Math.max(1, Math.min(8, options.size())));
        list.getAccessibleContext().setAccessibleName("Choices");
        list.setSelectedValue(selected, false);
        if (list.getSelectedIndex() < 0 && !options.isEmpty()) list.setSelectedIndex(0);
        int[] hover = {-1};
        int[] pressed = {-1};
        list.setCellRenderer((items, value, index, highlighted, focus) -> new JLabel(value) {
            @Override protected void paintComponent(Graphics g) {
                boolean current = value.equals(selected);
                String wash = pressed[0] == index ? "Pressed row" : hover[0] == index ? "Hovered row"
                        : current ? "Selected row" : null;
                if (wash != null) paintLayer(g, wash);
                if (current) CollectionAlbumArt.this.paint(g, MENU + "Selected check.png",
                        unit / 3, (getHeight()-unit)/2, unit, unit);
                g.setColor(new Color(current ? 0x482c20 : 0x3b3024));
                g.setFont(current ? font.deriveFont(Font.BOLD) : font);
                FontMetrics metrics = g.getFontMetrics();
                g.drawString(value, unit * 3 / 2, (getHeight() - metrics.getHeight()) / 2 + metrics.getAscent());
                if (highlighted && list.isFocusOwner()) paintLayer(g, "Focus outline");
            }

            private void paintLayer(Graphics g, String name) {
                CollectionAlbumArt.this.paint(g, MENU + name + ".png", 0, 0, getWidth(), getHeight());
            }
        });
        JPopupMenu popup = new JPopupMenu() {
            @Override protected void paintComponent(Graphics g) {
                g.setColor(new Color(0xf2e5c5));
                g.fillRect(1, 1, getWidth()-2, getHeight()-2);
                CollectionAlbumArt.this.paint(g, MENU + "Popup paper.png", 0, 0, getWidth(), getHeight());
            }
            @Override public void show(Component anchor, int x, int y) {
                Dimension size = getPreferredSize();
                setPopupSize(Math.max(size.width, anchor.getWidth()), size.height);
                super.show(anchor, x, y);
            }
        };
        popup.setFocusable(true);
        popup.setOpaque(false);
        popup.setBorder(BorderFactory.createEmptyBorder(unit/2, unit/2, unit*2/3, unit/2));
        JScrollPane scroll = new JScrollPane(list, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.setBorder(null);
        int width = unit * 8;
        FontMetrics metrics = list.getFontMetrics(font.deriveFont(Font.BOLD));
        for (String option : options) width = Math.max(width, metrics.stringWidth(option) + unit * 3);
        scroll.setPreferredSize(new Dimension(width, list.getVisibleRowCount() * list.getFixedCellHeight()));
        JScrollBar bar = scroll.getVerticalScrollBar();
        bar.setUI(new MenuScrollBar());
        bar.setPreferredSize(new Dimension(Math.max(12,unit), 0));
        popup.add(scroll);

        Runnable accept = () -> {
            String value = list.getSelectedValue();
            if (value != null) {
                popup.setVisible(false);
                choose.accept(value);
            }
        };
        MouseAdapter mouse = new MouseAdapter() {
            int row(MouseEvent event) {
                int index = list.locationToIndex(event.getPoint());
                return index >= 0 && list.getCellBounds(index,index).contains(event.getPoint()) ? index : -1;
            }
            @Override public void mouseMoved(MouseEvent e) { hover[0] = row(e); list.repaint(); }
            @Override public void mouseExited(MouseEvent e) { hover[0] = -1; list.repaint(); }
            @Override public void mousePressed(MouseEvent e) { pressed[0] = row(e); list.repaint(); }
            @Override public void mouseReleased(MouseEvent e) {
                int index = row(e);
                if (SwingUtilities.isLeftMouseButton(e) && index >= 0 && index == pressed[0]) {
                    list.setSelectedIndex(index);
                    accept.run();
                }
                pressed[0] = -1;
            }
        };
        list.addMouseListener(mouse);
        list.addMouseMotionListener(mouse);
        list.getInputMap().put(KeyStroke.getKeyStroke("ENTER"), "applyOption");
        list.getActionMap().put("applyOption", new AbstractAction() {
            @Override public void actionPerformed(ActionEvent e) { accept.run(); }
        });
        list.getInputMap().put(KeyStroke.getKeyStroke("ESCAPE"), "closeOptions");
        list.getActionMap().put("closeOptions", new AbstractAction() {
            @Override public void actionPerformed(ActionEvent e) {
                popup.setVisible(false);
                if (popup.getInvoker() != null) popup.getInvoker().requestFocusInWindow();
            }
        });
        popup.addPopupMenuListener(new PopupMenuListener() {
            public void popupMenuWillBecomeVisible(PopupMenuEvent e) {
                SwingUtilities.invokeLater(() -> {
                    list.ensureIndexIsVisible(list.getSelectedIndex());
                    list.requestFocusInWindow();
                });
            }
            public void popupMenuWillBecomeInvisible(PopupMenuEvent e) { }
            public void popupMenuCanceled(PopupMenuEvent e) { }
        });
        return popup;
    }

    private final class MenuScrollBar extends BasicScrollBarUI {
        private final String base = MENU + "Scrollbar/";
        @Override protected void paintTrack(Graphics g, JComponent c, Rectangle r) {
            CollectionAlbumArt.this.paint(g, base+"track.png",r.x,r.y,r.width,r.height);
        }
        @Override protected void paintThumb(Graphics g, JComponent c, Rectangle r) {
            String state = isDragging ? "pressed" : isThumbRollover() ? "hover" : "idle";
            CollectionAlbumArt.this.paint(g,base+"thumb-"+state+".png",r.x,r.y,r.width,r.height);
        }
        @Override protected JButton createDecreaseButton(int orientation) { return arrow("up"); }
        @Override protected JButton createIncreaseButton(int orientation) { return arrow("down"); }
        private JButton arrow(String direction) {
            JButton button = new JButton() {
                @Override public Dimension getPreferredSize() {
                    int side = Math.max(12, getParent() == null ? 16 : getParent().getWidth());
                    return new Dimension(side,side);
                }
                @Override protected void paintComponent(Graphics g) {
                    ButtonModel m = getModel();
                    String state = !isEnabled() ? "disabled" : m.isPressed() ? "pressed"
                            : m.isRollover() ? "hover" : "idle";
                    CollectionAlbumArt.this.paint(g,base+direction+"-"+state+".png",0,0,getWidth(),getHeight());
                }
            };
            button.setOpaque(false);
            button.setFocusable(false);
            button.setBorderPainted(false);
            button.setRolloverEnabled(true);
            return button;
        }
    }
}
