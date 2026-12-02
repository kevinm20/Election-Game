package org.cis120.electiongame;

import java.awt.*;
import java.awt.event.*;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;
import javax.accessibility.Accessible;
import javax.accessibility.AccessibleContext;
import javax.accessibility.AccessibleAction;
import javax.swing.*;
import javax.swing.plaf.basic.BasicScrollBarUI;

/** A fixed draft over a scrolling, virtualized drawer of owned cards. */
final class CampaignDeckEditor extends JPanel {
    private static final Color CREAM = new Color(244, 232, 202);
    private static final Color INK = new Color(53, 39, 25);
    private static final String SLOTS = "Controls/Card slots/";
    private static final String SCROLL = "Controls/Scrollbar/";
    private final DeckCaseArt art;
    private final List<President> owned;
    private final Set<String> ownedNames = new HashSet<>();
    private final Set<String> draftNames = new HashSet<>();
    private final Consumer<President> addCard;
    private final Consumer<President> removeCard;
    private final Consumer<President> inspect;
    private final DraftSlot[] slots;
    private final JButton[] actions;
    private final JLabel draftTitle = label("Deck draft", SwingConstants.LEFT);
    private final JLabel ownedTitle = label("Owned Collection", SwingConstants.LEFT);
    private final JLabel count = label("", SwingConstants.LEFT);
    private final JLabel strength = label("", SwingConstants.LEFT);
    private final JLabel hint = label("", SwingConstants.RIGHT);
    private final JLabel empty = label("", SwingConstants.CENTER);
    private final FilterButton available;
    private final FilterButton all;
    private final OwnedList list;
    private final JScrollPane drawer;
    private boolean allOwned;
    private int hover = -1;
    private int pressed = -1;

    CampaignDeckEditor(DeckCaseArt art, List<President> owned, List<President> draft,
            int maxSize, double draftStrength, Runnable view, Runnable auto, Runnable best,
            Runnable clear, Runnable save, Consumer<President> add, Consumer<President> remove,
            Consumer<President> inspect) {
        super(null);
        this.art = art;
        this.owned = new ArrayList<>(owned);
        for (President card : owned) ownedNames.add(key(card));
        addCard = add;
        removeCard = remove;
        this.inspect = inspect;
        setOpaque(false);
        getAccessibleContext().setAccessibleName("Active Deck Editor");

        actions = new JButton[] {
            art.action("View Active Deck", false, view), art.action("Use Auto-Best", false, auto),
            art.action("Draft Best 10", false, best), art.action("Clear Draft", false, clear),
            art.action("Save Custom", true, save)
        };
        for (JButton action : actions) add(action);
        slots = new DraftSlot[maxSize];
        for (int i = 0; i < slots.length; i++) {
            slots[i] = new DraftSlot(i + 1);
            add(slots[i]);
        }
        available = new FilterButton("Available", false);
        all = new FilterButton("All owned", true);
        for (JComponent c : new JComponent[] { draftTitle, ownedTitle, count, strength,
                hint, available, all, empty }) add(c);

        list = new OwnedList();
        drawer = new JScrollPane(list, JScrollPane.VERTICAL_SCROLLBAR_ALWAYS,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER) {
            @Override public void doLayout() {
                super.doLayout();
                int barWidth = Math.max(1, dx(49));
                int contentWidth = Math.max(1, getWidth() - barWidth);
                getViewport().setBounds(0, 0, contentWidth, getHeight());
                getVerticalScrollBar().setBounds(contentWidth, dy(15), barWidth, dy(306));
                int cw = Math.max(1, contentWidth / 7);
                int ch = Math.max(1, getHeight());
                if (list.getFixedCellWidth() != cw) list.setFixedCellWidth(cw);
                if (list.getFixedCellHeight() != ch) list.setFixedCellHeight(ch);
            }
        };
        drawer.setBorder(null);
        drawer.setViewportBorder(null);
        drawer.setOpaque(false);
        drawer.getViewport().setOpaque(false);
        drawer.getViewport().setScrollMode(JViewport.SIMPLE_SCROLL_MODE);
        JScrollBar bar = drawer.getVerticalScrollBar();
        bar.setOpaque(false);
        bar.setBorder(null);
        bar.setUI(new DrawerScrollUI());
        bar.getAccessibleContext().setAccessibleName("Scroll owned cards");
        add(drawer);
        updateDraft(draft, draftStrength);
    }

    private static String key(President p) { return p.getName().toLowerCase(Locale.ROOT); }

    void updateDraft(List<President> draft, double draftStrength) {
        draftNames.clear();
        for (President p : draft) draftNames.add(key(p));
        for (int i = 0; i < slots.length; i++) {
            slots[i].bind(i < draft.size() ? draft.get(i) : null);
        }
        count.setText(draft.size() + " / " + slots.length);
        strength.setText(String.format(Locale.US, "Strength %.2f", draftStrength));
        hint.setText(draft.size() >= slots.length ? "Remove a draft card to make room."
                : "Click an owned card to fill the open slot.");
        actions[4].setEnabled(draft.size() == slots.length && draftNames.size() == slots.length
                && ownedNames.containsAll(draftNames));
        updateDrawer(false);
        repaint();
    }

    private void updateDrawer(boolean resetScroll) {
        President selected = list.getSelectedValue();
        int previous = list.getSelectedIndex();
        List<President> visible = new ArrayList<>();
        for (President card : owned) {
            if (allOwned || !draftNames.contains(key(card))) visible.add(card);
        }
        list.setListData(visible.toArray(new President[0]));
        int index = selected == null ? -1 : visible.indexOf(selected);
        if (index < 0 && !resetScroll) index = Math.min(previous, visible.size() - 1);
        if (index >= 0) list.setSelectedIndex(index);
        hover = pressed = -1;
        available.setSelected(!allOwned);
        all.setSelected(allOwned);
        if (resetScroll) drawer.getViewport().setViewPosition(new Point(0, 0));
        empty.setText(owned.isEmpty() ? "Open packs to add cards to your collection."
                : "Every owned card is in your draft.");
        empty.setVisible(visible.isEmpty());
    }

    private static JLabel label(String value, int alignment) {
        JLabel label = new JLabel(value, alignment);
        label.setOpaque(false);
        label.setForeground(CREAM);
        return label;
    }

    private int dx(double design) { return (int) Math.round(design * getWidth() / 1840.0); }
    private int dy(double design) { return (int) Math.round(design * getHeight() / 742.0); }
    private int px(double design) {
        return Math.max(1, Math.min(dx(design), dy(design)));
    }

    private void place(Component c, int x, int y, int w, int h) {
        c.setBounds(dx(x - 40), dy(y - 331), Math.max(1, dx(w)), Math.max(1, dy(h)));
    }

    private void line(JLabel label, int x, int cy, int w, int size, boolean title, boolean bold) {
        place(label, x, cy - 27, w, 54);
        label.setFont(title ? GameFonts.titleFont(px(size))
                : GameFonts.font(bold ? Font.BOLD : Font.PLAIN, px(size)));
    }

    @Override public Dimension getPreferredSize() { return new Dimension(0, 0); }

    @Override public void doLayout() {
        line(draftTitle, 92, 380, 163, 36, true, true);
        line(count, 291, 381, 150, 26, false, true);
        line(strength, 459, 381, 238, 26, false, true);
        line(ownedTitle, 94, 671, 357, 34, true, true);
        line(hint, 847, 673, 933, 26, false, false);
        int[] x = {712, 942, 1146, 1358, 1553};
        int[] widths = {215, 189, 197, 180, 245};
        for (int i = 0; i < actions.length; i++) place(actions[i], x[i], 356, widths[i], 53);
        place(available, 465, 647, 170, 48);
        place(all, 640, 647, 190, 48);
        for (int i = 0; i < slots.length; i++) place(slots[i], 95 + i * 174, 423, 160, 198);
        place(drawer, 73, 695, 1775, 343);
        line(empty, 100, 847, 1650, 27, false, true);
    }

    @Override protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        art.paintCase(g, getWidth(), getHeight());
        art.paint(g, "Surfaces/Drawer divider.png", dx(36), dy(299), dx(1768), dy(17));
        g.setColor(new Color(146, 128, 90));
        g.drawLine(dx(220), dy(37), dx(220), dy(65));
    }

    private void paintTile(Graphics g, JComponent owner, President card, Rectangle face, String state) {
        int edge = px(3);
        art.paintFace(g, owner, card, face.x, face.y, face.width, face.height);
        art.paint(g, SLOTS + state + ".png", face.x - edge, face.y - edge,
                face.width + edge * 2, face.height + edge * 2);
    }

    private Rectangle faceRect(int width, int centerY, int designHeight) {
        int h = Math.max(1, Math.min(dy(designHeight), (int) ((width - px(8)) * 1.327)));
        int w = Math.max(1, (int) Math.round(h / 1.327));
        return new Rectangle((width - w) / 2, centerY - h / 2, w, h);
    }

    private class FilterButton extends JButton {
        FilterButton(String name, boolean showAll) {
            super(name);
            DeckCaseArt.plainButton(this);
            addActionListener(e -> {
                if (allOwned != showAll) {
                    allOwned = showAll;
                    updateDrawer(true);
                }
            });
        }
        @Override protected void paintComponent(Graphics g) {
            ButtonModel model = getModel();
            String state = model.isPressed() ? "pressed" : ButtonFocus.isHighlighted(this) ? "hover" : "";
            if (isSelected()) state = state.isEmpty() ? "selected" : "selected-" + state;
            if (!state.isEmpty()) art.paint(g, "Controls/Filters/" + state + ".png", 0, 0, getWidth(), getHeight());
            g.setFont(GameFonts.font(Font.BOLD, px(25)));
            g.setColor(isSelected() ? INK : CREAM);
            centerText(g, getText(), getWidth()/2, getHeight()/2);
        }
    }

    private static void centerText(Graphics g, String text, int cx, int cy) {
        ((Graphics2D) g).setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        FontMetrics fm = g.getFontMetrics();
        g.drawString(text, cx - fm.stringWidth(text) / 2, cy + (fm.getAscent() - fm.getDescent()) / 2);
    }

    private class DraftSlot extends JButton {
        private final int number;
        private President card;

        DraftSlot(int number) {
            this.number = number;
            DeckCaseArt.plainButton(this);
            addActionListener(e -> { if (card != null) removeCard.accept(card); });
            CardInspection.onRightClick(this, () -> inspect.accept(card));
        }
        void bind(President value) {
            card = value;
            setEnabled(card != null);
            String action = card == null ? "Open slot " + number : "Remove " + card.getName() + " from the draft";
            getAccessibleContext().setAccessibleName(action);
            setToolTipText(card == null ? null : action);
        }
        @Override protected void paintComponent(Graphics g) {
            Rectangle face = faceRect(getWidth(), getHeight()/2, 192);
            if (card == null) {
                art.paint(g, SLOTS + "open-slot.png", face.x, face.y, face.width, face.height);
                g.setFont(GameFonts.titleFont(px(24)));
                g.setColor(CREAM);
                centerText(g, "Open slot", getWidth()/2, getHeight()/2);
            } else {
                String state = getModel().isPressed() ? "pressed"
                        : ButtonFocus.isHighlighted(this) ? "hover-focus" : "mount";
                paintTile(g, this, card, face, state);
            }
        }
    }

    private String cardAction(President card) {
        return draftNames.contains(key(card)) ? "Remove " + card.getName() + " from the draft"
                : "Add " + card.getName() + " to the draft";
    }

    private void activate(President card) {
        if (card != null) {
            if (draftNames.contains(key(card))) removeCard.accept(card);
            else addCard.accept(card);
        }
    }

    private class OwnedList extends JList<President> {
        OwnedList() {
            setOpaque(false);
            setLayoutOrientation(HORIZONTAL_WRAP);
            setVisibleRowCount(-1);
            setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
            setFixedCellWidth(180);
            setFixedCellHeight(270);
            getAccessibleContext().setAccessibleName("Owned Collection cards");
            getAccessibleContext().setAccessibleDescription("Use the arrow keys to browse. Press Enter or Space to add or remove the selected card.");
            setCellRenderer(new OwnedRenderer());
            ToolTipManager.sharedInstance().registerComponent(this);
            MouseAdapter mouse = new MouseAdapter() {
                @Override public void mouseClicked(MouseEvent e) {
                    if (SwingUtilities.isRightMouseButton(e) && e.getClickCount() == 1) {
                        int index = hit(e.getPoint());
                        if (index >= 0) inspect.accept(getModel().getElementAt(index));
                    }
                }
                @Override public void mouseMoved(MouseEvent e) { pointAt(hit(e.getPoint()), false); }
                @Override public void mouseExited(MouseEvent e) { pointAt(-1, false); }
                @Override public void mousePressed(MouseEvent e) {
                    if (SwingUtilities.isLeftMouseButton(e)) pointAt(hit(e.getPoint()), true);
                }
                @Override public void mouseReleased(MouseEvent e) {
                    int index = hit(e.getPoint());
                    boolean clicked = SwingUtilities.isLeftMouseButton(e) && pressed >= 0 && index == pressed;
                    pointAt(index, false);
                    if (clicked) activate(getModel().getElementAt(index));
                }
            };
            addMouseMotionListener(mouse);
            addMouseListener(mouse);
            getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "toggleDraft");
            getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_SPACE, 0), "toggleDraft");
            getActionMap().put("toggleDraft", new AbstractAction() {
                @Override public void actionPerformed(ActionEvent e) { activate(getSelectedValue()); }
            });
        }
        private int hit(Point p) {
            int index = locationToIndex(p);
            Rectangle cell = index < 0 ? null : getCellBounds(index, index);
            if (cell == null || !cell.contains(p)) return -1;
            Rectangle face = faceRect(cell.width, dy(152), 273);
            return face.contains(p.x - cell.x, p.y - cell.y) ? index : -1;
        }
        private void pointAt(int index, boolean down) {
            if (hover == index && pressed == (down ? index : -1)) return;
            hover = index;
            pressed = down ? index : -1;
            repaint();
        }
        @Override public String getToolTipText(MouseEvent e) {
            int index = hit(e.getPoint());
            return index < 0 ? null : cardAction(getModel().getElementAt(index));
        }
        @Override public int getScrollableUnitIncrement(Rectangle r, int orientation, int direction) {
            return Math.max(1, dy(35));
        }
        @Override public AccessibleContext getAccessibleContext() {
            if (accessibleContext == null) accessibleContext = new AccessibleJList() {
                @Override public Accessible getAccessibleChild(final int index) {
                    if (index < 0 || index >= getModel().getSize()) return null;
                    return new AccessibleCard(index);
                }
                class AccessibleCard extends AccessibleJListChild implements AccessibleAction {
                    private final President president;
                    AccessibleCard(int index) {
                        super(OwnedList.this, index);
                        president = getModel().getElementAt(index);
                    }
                    @Override public String getAccessibleName() { return cardAction(president); }
                    @Override public AccessibleAction getAccessibleAction() { return this; }
                    @Override public int getAccessibleActionCount() { return 1; }
                    @Override public String getAccessibleActionDescription(int i) {
                        return i == 0 ? cardAction(president) : null;
                    }
                    @Override public boolean doAccessibleAction(int i) {
                        if (i != 0) return false;
                        SwingUtilities.invokeLater(() -> activate(president));
                        return true;
                    }
                }
            };
            return accessibleContext;
        }
    }

    private class OwnedRenderer extends JPanel implements ListCellRenderer<President> {
        private President card;
        private int index;
        private boolean focused;
        OwnedRenderer() { setOpaque(false); }
        @Override public Component getListCellRendererComponent(JList<? extends President> owner,
                President value, int i, boolean selected, boolean focus) {
            card = value;
            index = i;
            focused = focus;
            return this;
        }
        @Override protected void paintComponent(Graphics g) {
            boolean inDraft = draftNames.contains(key(card));
            String state = index == pressed ? "pressed" : index == hover || focused ? "hover-focus"
                    : inDraft ? "in-draft" : "mount";
            paintTile(g, this, card, faceRect(getWidth(), dy(152), 273), state);
            if (inDraft) {
                g.setFont(GameFonts.font(Font.BOLD, px(25)));
                g.setColor(new Color(234, 215, 172));
                centerText(g, "In draft", getWidth()/2, dy(313));
            }
        }
    }

    /** Native scroll actions, bounds model and dragging, with the drawer's engraved faces. */
    private class DrawerScrollUI extends BasicScrollBarUI {
        @Override protected JButton createDecreaseButton(int ignored) { return arrow("up"); }
        @Override protected JButton createIncreaseButton(int ignored) { return arrow("down"); }
        private JButton arrow(String direction) {
            JButton button = new JButton() {
                @Override public Dimension getPreferredSize() {
                    return new Dimension(dx(49), Math.max(1, dy(49)));
                }
                @Override protected void paintComponent(Graphics g) {
                    String state = !isEnabled() ? "disabled" : getModel().isPressed() ? "pressed"
                            : getModel().isRollover() ? "hover" : "idle";
                    art.paint(g, SCROLL + direction + "-" + state + ".png", 0, 0, getWidth(), getHeight());
                }
            };
            DeckCaseArt.plainButton(button);
            button.setFocusable(false);
            button.getAccessibleContext().setAccessibleName(direction.equals("up") ? "Scroll up" : "Scroll down");
            return button;
        }
        @Override protected void layoutVScrollbar(JScrollBar bar) {
            decrGap = dy(15);
            incrGap = dy(20);
            super.layoutVScrollbar(bar);
            decrButton.setEnabled(bar.isEnabled() && bar.getValue() > bar.getMinimum());
            incrButton.setEnabled(bar.isEnabled() && bar.getValue() + bar.getVisibleAmount() < bar.getMaximum());
        }
        @Override protected Dimension getMinimumThumbSize() {
            return new Dimension(Math.max(1, dx(9)), Math.max(8, dy(28)));
        }
        @Override protected void paintTrack(Graphics g, JComponent c, Rectangle r) {
            int width = Math.max(1, dx(11));
            art.paint(g, SCROLL + "track.png", r.x + (r.width - width)/2, r.y, width, r.height);
        }
        @Override protected void paintThumb(Graphics g, JComponent c, Rectangle r) {
            if (r.isEmpty()) return;
            String state = isDragging ? "pressed" : isThumbRollover() ? "hover" : "idle";
            int width = Math.max(1, dx(9));
            art.paint(g, SCROLL + "thumb-" + state + ".png", r.x + (r.width - width)/2, r.y, width, r.height);
        }
    }
}
