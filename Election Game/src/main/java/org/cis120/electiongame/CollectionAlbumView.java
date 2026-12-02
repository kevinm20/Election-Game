package org.cis120.electiongame;

import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.ActionEvent;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.event.PopupMenuEvent;
import javax.swing.event.PopupMenuListener;

/** The Collection browser's fitted case, twelve-card spread and optional six-card filter sheet. */
final class CollectionAlbumView extends JPanel {
    static final class Card {
        final President president;
        final boolean owned;
        final boolean favorite;
        final int extraCopies;

        Card(President president, boolean owned, boolean favorite, int extraCopies) {
            this.president = president;
            this.owned = owned;
            this.favorite = favorite;
            this.extraCopies = extraCopies;
        }
    }

    interface Controls {
        String value(String key);
        String[] options(String key);
        void change(String key, String value);
        void page(int firstIndex, boolean sheetOpen);
        void detail(President card, boolean owned);
        void load(CollectionAlbumView view, List<Card> visible, int maxWidth, int height);
    }

    private static final String BROWSE = "Browse controls/";
    private static final String SHEET = "Full Filters/";
    private static final String FIELDS = BROWSE + "Fields/";
    private static final String[] FACETS = {"Era", "Tag", "Party", "State", "Region", "Ideology", "Stat Sort"};
    private static final int[] COLUMNS = {315, 562, 809, 1111, 1358, 1605};
    private static final Color INK = new Color(0x2e2922);
    private static final Color CREAM = new Color(0xf3dfb1);
    private static final Color BRASS = new Color(0xf3d79c);
    private static final Color MUTED = new Color(0x665a47);

    private final CollectionAlbumArt art;
    private final List<Card> cards;
    private final Controls controls;
    private final boolean sheetOpen;
    private final int pageSize;
    private final Map<Component, Rectangle> positions = new LinkedHashMap<>();
    private final List<CardButton> cardButtons = new ArrayList<>();
    private final JTextField search = new JTextField();
    private final Map<String, AlbumButton> actions = new LinkedHashMap<>();
    private final Map<String, String[]> optionLists = new LinkedHashMap<>();
    private int first;
    private AlbumPageTurn pageTurn;
    private final Timer pageClock = new Timer(16, e -> tickPageTurn());
    private int requestedWidth;
    private int requestedHeight;
    private List<Card> visible = Collections.emptyList();
    private List<ImageIcon> faces = Collections.emptyList();
    private double scale;
    private double originX;
    private double originY;
    private boolean searchHover;
    private String openMenu;
    private JPopupMenu popup;

    CollectionAlbumView(CollectionAlbumArt art, List<Card> cards, Controls controls,
            boolean sheetOpen, int firstIndex) {
        super(null);
        this.art = art;
        this.controls = controls;
        this.cards = cards;
        this.sheetOpen = sheetOpen;
        this.pageSize = sheetOpen ? 6 : 12;
        first = clampToPage(firstIndex);
        getAccessibleContext().setAccessibleName("Collection album");
        SwingUtilities.invokeLater(() -> {
            if (isShowing()) {
                art.image("Page turn/Right leaf.png");
                art.image("Page turn/Left leaf.png");
            }
        });
        CampaignPageKeys.install(this, this::turn);
        buildSearch();
        addButton("View", 554, 369, 302, 53, this::chooseView);
        addButton("Ownership", 880, 369, 300, 53, this::chooseOwnership);
        addButton("Sort", 1202, 369, 270, 53, this::chooseSort);
        addButton("Sheet", 1519, 371, 264, 49, () -> toggleSheet(!sheetOpen));
        actions.get("Sheet").getAccessibleContext().setAccessibleName(sheetOpen ? "Close Full Filters" : "Full Filters");
        addButton("Previous", 1396, 992, 140, 40, () -> turn(-1));
        addButton("Next", 1670, 992, 140, 40, () -> turn(1));
        if (sheetOpen) buildSheet();
        for (int i = 0; i < pageSize; i++) {
            CardButton button = new CardButton(i);
            cardButtons.add(button);
            add(button);
        }
        refreshSpread();
        updateControlNames();
        getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "closeSheet");
        getActionMap().put("closeSheet", new AbstractAction() {
            @Override public void actionPerformed(ActionEvent event) {
                if (popup != null && popup.isVisible()) popup.setVisible(false);
                else if (sheetOpen) toggleSheet(false);
            }
        });
    }

    private void buildSearch() {
        search.setName("Search");
        search.getAccessibleContext().setAccessibleName("Search by name");
        search.setToolTipText("Search by name · Press Enter to apply");
        search.setOpaque(false);
        search.setBorder(BorderFactory.createEmptyBorder());
        search.setForeground(INK);
        search.setText(controls.value("Search"));
        position(search, 185, 374, 291, 42);
        search.addActionListener(e -> controls.change("Search", search.getText().trim()));
        search.addFocusListener(new FocusAdapter() {
            @Override public void focusGained(FocusEvent e) { repaint(); }
            @Override public void focusLost(FocusEvent e) { repaint(); }
        });
        search.addMouseListener(new MouseAdapter() {
            @Override public void mouseEntered(MouseEvent e) { searchHover = true; repaint(); }
            @Override public void mouseExited(MouseEvent e) { searchHover = false; repaint(); }
        });
        addButton("Clear query", 478, 374, 42, 42, () -> {
            search.setText("");
            controls.change("Search", "");
        });
        AlbumButton clear = actions.get("Clear query");
        clear.getAccessibleContext().setAccessibleName("Clear name search");
        clear.setVisible(!search.getText().isEmpty());
        search.getDocument().addDocumentListener(new DocumentListener() {
            private void changed() {
                clear.setVisible(!search.getText().isEmpty());
                repaint();
            }
            public void insertUpdate(DocumentEvent e) { changed(); }
            public void removeUpdate(DocumentEvent e) { changed(); }
            public void changedUpdate(DocumentEvent e) { changed(); }
        });
        addMouseListener(new MouseAdapter() {
            @Override public void mousePressed(MouseEvent e) {
                if (bounds(136, 374, 385, 42).contains(e.getPoint())) search.requestFocusInWindow();
            }
        });
    }

    private void buildSheet() {
        for (int i = 0; i < FACETS.length; i++) {
            String key = FACETS[i];
            if ("Stat Sort".equals(key) && !statsAvailable()) continue;
            addButton(key, 142 + (i % 2 == 0 ? 51 : 396), 431 + 156 + 84 * (i / 2), 329, 41,
                    () -> choose(key, key, value -> controls.change(key, value)));
        }
        addButton("Clear Filters", 544, 881, 159, 52, () -> controls.change("Clear Filters", ""));
        addButton("Close filters", 707, 879, 160, 50, () -> toggleSheet(false));
    }

    private boolean isActiveFacet(String key, String value) {
        String[] choices = options(key);
        return choices.length > 0 && !choices[0].equals(value);
    }

    private void updateControlNames() {
        for (String key : actions.keySet()) {
            if (key.equals("View") || key.equals("Ownership") || key.equals("Sort") || Arrays.asList(FACETS).contains(key)) {
                String full = displayValue(key);
                AlbumButton button = actions.get(key);
                boolean facet = Arrays.asList(FACETS).contains(key);
                Font font = facet ? sans(25, isActiveFacet(key, full)) : GameFonts.titleFont(25);
                int room = positions.get(button).width - (facet ? 46 : 53);
                button.caption = elide(button.getFontMetrics(font), full, room);
                button.getAccessibleContext().setAccessibleName(key + ": " + full);
                button.setToolTipText(full.equals(button.caption) ? null : full);
            }
        }
    }

    private String displayValue(String key) {
        String value = controls.value(key);
        if ("Ownership".equals(key) && "All Cards".equals(value)) return "Owned + missing";
        if ("View".equals(key) && ("Era".equals(value) || "Tag".equals(value))) return controls.value(value + " scope");
        if ("Sort".equals(key) && statsAvailable() && !"None".equals(controls.value("Stat Sort"))) {
            return controls.value("Stat Sort");
        }
        return value == null ? "" : value;
    }

    private String[] options(String key) {
        return optionLists.computeIfAbsent(key, controls::options);
    }

    private boolean statsAvailable() {
        String[] options = options("Stat Sort");
        return options != null && options.length > 0;
    }

    private void chooseView() {
        choose("View", "View", value -> {
            if ("Era".equals(value) || "Tag".equals(value)) {
                String key = value + " scope";
                SwingUtilities.invokeLater(() -> choose("View", key, choice -> controls.change(key, choice)));
            } else if ("Full Filters".equals(value)) {
                toggleSheet(true);
            } else {
                controls.change("View", value);
            }
        });
    }

    private void chooseOwnership() {
        List<String> labels = new ArrayList<>();
        for (String item : options("Ownership")) {
            labels.add("All Cards".equals(item) ? "Owned + missing" : item);
        }
        menu("Ownership", labels, displayValue("Ownership"), chosen ->
                controls.change("Ownership", "Owned + missing".equals(chosen) ? "All Cards" : chosen));
    }

    private void chooseSort() {
        List<String> sorts = new ArrayList<>(Arrays.asList(options("Sort")));
        if (statsAvailable()) sorts.add("Stat Sort…");
        menu("Sort", sorts, sorts.contains(displayValue("Sort")) ? displayValue("Sort") : "Stat Sort…", chosen -> {
            if ("Stat Sort…".equals(chosen)) {
                SwingUtilities.invokeLater(() -> choose("Sort", "Stat Sort", value -> controls.change("Stat Sort", value)));
            } else controls.change("Sort", chosen);
        });
    }

    private void choose(String anchor, String key, Consumer<String> apply) {
        menu(anchor, Arrays.asList(options(key)), controls.value(key), apply);
    }

    private void menu(String anchor, List<String> labels, String selected, Consumer<String> apply) {
        JButton button = actions.get(anchor);
        if (labels.isEmpty() || !button.isShowing()) return;
        openMenu = anchor;
        button.repaint();
        JPopupMenu drop = art.menu(labels, selected, apply, (float) Math.max(10, 24 * scale));
        popup = drop;
        drop.addPopupMenuListener(new PopupMenuListener() {
            public void popupMenuWillBecomeVisible(PopupMenuEvent e) { }
            public void popupMenuWillBecomeInvisible(PopupMenuEvent e) { clear(); }
            public void popupMenuCanceled(PopupMenuEvent e) { clear(); }
            private void clear() {
                if (popup == drop) { popup = null; openMenu = null; button.repaint(); }
            }
        });
        drop.show(button, 0, button.getHeight());
    }

    private void toggleSheet(boolean open) {
        int anchor = "Full Filters".equals(controls.value("View")) ? first : 0;
        controls.page(anchor, open);
        controls.change("Sheet", open ? "open" : "closed");
    }

    void focusSheet() { SwingUtilities.invokeLater(() -> actions.get("Era").requestFocusInWindow()); }
    void focusFiltersButton() { SwingUtilities.invokeLater(() -> actions.get("Sheet").requestFocusInWindow()); }

    private int clampToPage(int index) {
        return Math.min(Math.max(0, index), Math.max(0, cards.size() - 1)) / pageSize * pageSize;
    }

    private void turn(int direction) {
        int next = clampToPage(first + direction * pageSize);
        if (first == next) return;
        finishPageTurn();
        // A second navigation immediately targets the next spread, even during a cold image load.
        if (isShowing() && scale > 0 && faces.size() == visible.size()) {
            BufferedImage before = snapshotSpread();
            if (before != null) {
                pageTurn = new AlbumPageTurn(before, direction > 0, sheetOpen);
                pageClock.start();
            }
        }
        first = next;
        controls.page(first, sheetOpen);
        refreshSpread();
        doLayout();
        repaint();
    }

    private BufferedImage snapshotSpread() {
        BufferedImage right = art.image("Page turn/Right leaf.png");
        BufferedImage left = sheetOpen ? null : art.image("Page turn/Left leaf.png");
        if (right == null || (!sheetOpen && left == null)) return null;
        BufferedImage spread = new BufferedImage(AlbumPageTurn.WIDTH, AlbumPageTurn.HEIGHT,
                BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D g = spread.createGraphics();
        try {
            if (left != null) g.drawImage(left, 0, 0, null);
            g.drawImage(right, 0, 0, null);
            g.translate(-AlbumPageTurn.X, -AlbumPageTurn.Y);
            quality(g);
            for (int i = 0; i < visible.size(); i++) paintCard(g, i, false);
        } finally {
            g.dispose();
        }
        return spread;
    }

    private void tickPageTurn() {
        if (pageTurn == null || pageTurn.finished(System.nanoTime())) {
            finishPageTurn();
            repaint();
        } else {
            repaint(bounds(AlbumPageTurn.X, AlbumPageTurn.Y, AlbumPageTurn.WIDTH, AlbumPageTurn.HEIGHT));
        }
    }

    private void finishPageTurn() {
        pageClock.stop();
        if (pageTurn != null) {
            pageTurn = null;
            for (CardButton button : cardButtons) button.setEnabled(true);
        }
    }

    @Override public void removeNotify() {
        finishPageTurn();
        super.removeNotify();
    }

    List<Card> nextPageCards() {
        int start = Math.min(cards.size(), first + pageSize);
        return cards.subList(start, Math.min(cards.size(), start + pageSize));
    }

    private void refreshSpread() {
        visible = new ArrayList<>(cards.subList(first, Math.min(first + pageSize, cards.size())));
        faces = Collections.emptyList();
        requestedWidth = requestedHeight = 0;
        for (int i = 0; i < cardButtons.size(); i++) {
            CardButton button = cardButtons.get(i);
            button.setEnabled(pageTurn == null);
            button.setVisible(i < visible.size());
            if (i < visible.size()) button.describe(visible.get(i));
        }
        actions.get("Previous").setEnabled(first > 0);
        actions.get("Next").setEnabled(first + visible.size() < cards.size());
        getAccessibleContext().setAccessibleDescription(rangeText() + " · " + pageText());
    }

    private String rangeText() {
        return cards.isEmpty() ? "0 cards" : String.format(Locale.US, "%,d–%,d of %,d %s",
                first + 1, first + visible.size(), cards.size(), cards.size() == 1 ? "card" : "cards");
    }

    private String pageText() {
        return cards.isEmpty() ? "0 / 0" : (first / pageSize + 1) + " / " + ((cards.size() - 1) / pageSize + 1);
    }

    void setFaces(List<Card> loaded, List<ImageIcon> icons) {
        if (!visible.equals(loaded) || icons.size() != visible.size()) return;
        faces = new ArrayList<>(icons);
        layoutFaces();
        if (pageTurn != null && pageTurn.waiting()) {
            BufferedImage after = snapshotSpread();
            if (after == null) finishPageTurn();
            else pageTurn.arrive(after);
        }
        repaint();
    }

    private void addButton(String name, int x, int y, int w, int h, Runnable command) {
        AlbumButton button = new AlbumButton(name);
        button.addActionListener(e -> command.run());
        actions.put(name, button);
        position(button, x, y, w, h);
    }

    private void position(JComponent component, int x, int y, int w, int h) {
        positions.put(component, new Rectangle(x, y, w, h));
        add(component);
    }

    private Rectangle bounds(double x, double y, double w, double h) {
        int left = (int) Math.round(originX + x * scale);
        int top = (int) Math.round(originY + y * scale);
        return new Rectangle(left, top, (int) Math.round(originX + (x + w) * scale) - left,
                (int) Math.round(originY + (y + h) * scale) - top);
    }

    @Override public void doLayout() {
        scale = Math.min(getWidth() / 1840.0, getHeight() / 742.0);
        originX = (getWidth() - 1840 * scale) / 2 - 40 * scale;
        originY = (getHeight() - 742 * scale) / 2 - 331 * scale;
        positions.forEach((component, rect) -> component.setBounds(bounds(rect.x, rect.y, rect.width, rect.height)));
        search.setFont(GameFonts.font(Font.PLAIN, Math.max(1, (int) Math.round(25 * scale))));
        layoutFaces();
        int width = (int) Math.round(223 * scale);
        int height = (int) Math.round(220 * scale);
        if (!visible.isEmpty() && width > 0 && height > 0 && (width != requestedWidth || height != requestedHeight)) {
            if (requestedWidth > 0 && pageTurn != null) finishPageTurn();
            requestedWidth = width;
            requestedHeight = height;
            controls.load(this, visible, width, height);
        }
    }

    private int positionIndex(int slot) { return sheetOpen ? slot + 6 : slot; }
    private int centerX(int slot) {
        int index = positionIndex(slot);
        return COLUMNS[index / 6 * 3 + index % 3];
    }
    private int topY(int slot) { return positionIndex(slot) % 6 < 3 ? 462 : 715; }

    private double faceWidth(int i) {
        ImageIcon icon = i < faces.size() ? faces.get(i) : null;
        return icon == null ? 165 : Math.min(223, 220.0 * icon.getIconWidth() / icon.getIconHeight());
    }

    private double faceHeight(int i) {
        ImageIcon icon = i < faces.size() ? faces.get(i) : null;
        return icon == null ? 220 : faceWidth(i) * icon.getIconHeight() / icon.getIconWidth();
    }

    private void layoutFaces() {
        for (int i = 0; i < visible.size(); i++) {
            double width = faceWidth(i);
            cardButtons.get(i).setBounds(bounds(centerX(i) - width / 2, topY(i), width, faceHeight(i)));
        }
    }

    @Override protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        art.paintCase(graphics, getWidth(), getHeight());
        if (scale <= 0) return;
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.translate(originX, originY);
            g.scale(scale, scale);
            quality(g);
            art.paint(g, BROWSE + "Toolbar stock.png", 106, 357, 1708, 83);
            String field = search.isFocusOwner() ? "focus" : searchHover ? "hover" : "idle";
            art.paint(g, FIELDS + "Search - " + field + ".png", 136, 374, 385, 42);
            if (search.getText().isEmpty() && !search.isFocusOwner()) {
                text(g, "Search by name", sans(25, false), new Color(0x716651), 187, 394, 0);
            }
            art.paint(g, "Album/Bookcloth spread.png", 112, 428, 1696, 576);
            if (pageTurn != null) {
                pageTurn.paint(g);
            } else {
                for (int i = 0; i < visible.size(); i++) paintCard(g, i, true);
            }
            if (sheetOpen) {
                art.paint(g, SHEET + "Clipped sheet.png", 142, 431, 809, 560);
                text(g, "Filter sheet", GameFonts.titleFont(38), new Color(0x552d2d), 192, 520, 0);
                for (int i = 0; i < FACETS.length; i++) {
                    AlbumButton facet = actions.get(FACETS[i]);
                    if (facet != null) {
                        text(g, FACETS[i], sans(22, true), new Color(0x4c3a2b),
                                i % 2 == 0 ? 193 : 538, 571 + 84 * (i / 2), 0);
                    }
                }
            }
            if (visible.isEmpty()) {
                text(g, "No cards match these filters", GameFonts.titleFont(29), CREAM,
                        sheetOpen ? 1358 : 562, 705, 1);
            }
            text(g, rangeText(), sans(25, true), new Color(0xf2e8d1), 146, 1012, 0);
            art.paint(g, BROWSE + "Paging/Page dividers.png", 1544, 1001, 120, 22);
            text(g, pageText(), GameFonts.titleFont(23), new Color(0xf4e4ba), 1604, 1012, 1);
        } finally {
            g.dispose();
        }
    }

    private void paintCard(Graphics2D g, int i, boolean showFocus) {
        Card card = visible.get(i);
        int width = (int) Math.round(faceWidth(i));
        int height = (int) Math.round(faceHeight(i));
        int x = (int) Math.rint(centerX(i) - width / 2.0);
        int y = topY(i);
        ImageIcon icon = i < faces.size() ? faces.get(i) : null;
        if (icon != null) {
            g.drawImage(icon.getImage(), x, y, width, height, this);
        } else {
            g.setColor(new Color(0xb8b6a2));
            g.fillRect(x, y, width, height);
            Font font = sans(21, true);
            text(g, elide(g.getFontMetrics(font), card.president.getName(), width - 12), font,
                    INK, centerX(i), y + height / 2, 1);
        }
        paintMount(g, card.favorite ? "Favorite mount.png" : "Card mount.png", x, y, width, height);
        CardButton button = cardButtons.get(i);
        if (showFocus && ButtonFocus.isHighlighted(button)) {
            g.setColor(new Color(255, 242, 210, 38));
            g.fillRect(x, y, width, height);
        }
        paintCaption(g, card, centerX(i), y + height + 14);
    }

    private void paintMount(Graphics2D g, String filename, int x, int y, int w, int h) {
        BufferedImage mount = art.image("Album/" + filename);
        if (mount == null) return;
        // Keep each 23px photo corner intact while spanning differently proportioned faces.
        int[] sx = {0, 23, mount.getWidth() - 23, mount.getWidth()};
        int[] sy = {0, 23, mount.getHeight() - 23, mount.getHeight()};
        int[] dx = {x - 12, x + 11, x + w - 11, x + w + 12};
        int[] dy = {y - 12, y + 11, y + h - 11, y + h + 12};
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 3; col++) {
                g.drawImage(mount, dx[col], dy[row], dx[col + 1], dy[row + 1],
                        sx[col], sy[row], sx[col + 1], sy[row + 1], this);
            }
        }
    }

    private static String rating(Card c) { return String.format(Locale.US, "Rating  %.2f", c.president.getAv()); }

    private void paintCaption(Graphics2D g, Card card, int cx, int cy) {
        String rating = card.favorite || !card.owned || card.extraCopies > 0
                ? String.format(Locale.US, "%.2f", card.president.getAv()) : rating(card);
        if (card.extraCopies > 0 && card.owned) {
            String extras = " · " + card.extraCopies + (card.extraCopies == 1 ? " extra copy" : " extra copies");
            Font font = sans(20, true);
            String tail = (card.favorite ? "Favorite" : "") + extras;
            int ratingWidth = g.getFontMetrics(font).stringWidth(rating);
            int starWidth = card.favorite ? 22 : 0;
            int width = ratingWidth + starWidth + g.getFontMetrics(font).stringWidth(tail);
            Graphics2D run = (Graphics2D) g.create();
            try {
                run.translate(cx, cy);
                // Keep the whole one-line caption inside its own column, including five-digit inventories.
                double fit = Math.min(1, 236.0 / Math.max(1, width));
                run.scale(fit, fit);
                int left = -width / 2;
                text(run, rating, font, CREAM, left, 0, 0);
                if (card.favorite) art.paint(run, "Album/Favorite star.png", left + ratingWidth + 2, -6, 18, 18);
                text(run, tail, font, card.favorite ? BRASS : CREAM, left + ratingWidth + starWidth, 0, 0);
            } finally {
                run.dispose();
            }
        } else if (card.favorite) {
            text(g, rating, sans(20, true), new Color(0xf3ead1), cx - 21, cy, 2);
            BufferedImage star = art.image("Album/Favorite star.png");
            if (star != null) g.drawImage(star, cx - 11, cy - 6, this);
            text(g, "Favorite", sans(19, true), BRASS, cx + 10, cy, 0);
        } else if (!card.owned) {
            text(g, rating, sans(20, true), new Color(0xe5e0cd), cx - 12, cy, 2);
            text(g, "·", sans(20, true), new Color(0xc0b498), cx, cy, 1);
            text(g, "Missing", sans(19, false), new Color(0xe7d9b7), cx + 11, cy, 0);
        } else {
            text(g, rating, sans(20, true), new Color(0xeee4ca), cx, cy, 1);
        }
    }

    private void paintControl(Graphics2D g, AlbumButton button, Rectangle r) {
        String key = button.getName();
        boolean down = button.getModel().isPressed() && button.getModel().isArmed();
        boolean hot = ButtonFocus.isHighlighted(button);
        boolean open = key.equals(openMenu);
        String state = !button.isEnabled() ? "disabled" : down ? "pressed" : hot ? "hover" : "idle";
        if ("Clear query".equals(key)) {
            art.paint(g, FIELDS + "Clear query.png", 484, 382, 26, 26);
        } else if ("Sheet".equals(key)) {
            String pose = sheetOpen ? ("idle".equals(state) ? "open" : "open-" + state) : state;
            art.paint(g, BROWSE + "Full filters/" + pose + ".png", r.x, r.y, r.width, r.height);
            text(g, "Full Filters", GameFonts.titleFont(26), sheetOpen ? new Color(0x302319) : CREAM,
                    1658, down ? 395 : 394, 1);
        } else if ("Previous".equals(key) || "Next".equals(key)) {
            art.paint(g, BROWSE + "Paging/" + key.toLowerCase(Locale.ROOT) + "-" + state + ".png",
                    r.x, r.y, r.width, r.height);
            text(g, key, button.isEnabled() ? GameFonts.titleFont(24) : sans(23, false),
                    button.isEnabled() ? CREAM : new Color(0xa9b59e),
                    "Previous".equals(key) ? 1439 : 1690, down ? 1013 : 1012, 0);
        } else if ("Close filters".equals(key)) {
            art.paint(g, "Common actions/" + state + ".png", r.x, r.y, r.width, r.height);
            text(g, key, GameFonts.titleFont(23), CREAM, 787, down ? 904 : 903, 1);
        } else if ("Clear Filters".equals(key)) {
            text(g, key, GameFonts.titleFont(25), new Color(0x693a30), 631, 904, 1);
            g.setColor(hot ? new Color(0x693a30) : new Color(0xa48a67));
            g.drawLine(573, 923, 689, 923);
        } else if ("Ownership".equals(key) || "Sort".equals(key) || "View".equals(key)) {
            if (open || hot || down) {
                art.paint(g, FIELDS + "Dropdown - " + (open ? "open" : state) + ".png", r.x, r.y, r.width, r.height);
            }
            text(g, key.toUpperCase(Locale.ROOT), sans(16, true), MUTED, r.x + 10, 382, 0);
            Font font = GameFonts.titleFont(25);
            text(g, button.caption, font, INK, r.x + 10, 402, 0);
            art.paint(g, FIELDS + "Caret - " + (open ? "up" : "down") + ".png",
                    r.x + r.width - ("Sort".equals(key) ? 32 : 30), 387, 17, 17);
        } else {
            String value = displayValue(key);
            boolean active = isActiveFacet(key, value);
            String label = active ? "Active" : "Default";
            art.paint(g, SHEET + "Fields/" + label + " - " + state + ".png", r.x, r.y, r.width, r.height);
            Font font = sans(25, active);
            text(g, button.caption, font,
                    active ? new Color(0x39271d) : new Color(0x4a4031), r.x + 13, r.y + 20, 0);

        }
    }

    private static Font sans(int size, boolean bold) { return GameFonts.font(bold ? Font.BOLD : Font.PLAIN, size); }

    private static String elide(FontMetrics metrics, String value, int width) {
        if (metrics.stringWidth(value) <= width) return value;
        int end = value.length();
        while (end > 0 && metrics.stringWidth(value.substring(0, end) + "…") > width) {
            end = value.offsetByCodePoints(end, -1);
        }
        return value.substring(0, end).trim() + "…";
    }

    private static void text(Graphics2D g, String value, Font font, Color color, int x, int centerY, int alignment) {
        g.setFont(font);
        g.setColor(color);
        FontMetrics fm = g.getFontMetrics();
        int w = fm.stringWidth(value);
        int left = alignment == 1 ? x - w / 2 : alignment == 2 ? x - w : x;
        g.drawString(value, left, centerY + (fm.getAscent() - fm.getDescent()) / 2);
    }

    private static void quality(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
    }

    private static void enterActivates(JButton b) {
        b.getInputMap(WHEN_FOCUSED).put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0, false), "pressed");
        b.getInputMap(WHEN_FOCUSED).put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0, true), "released");
    }

    private final class AlbumButton extends JButton {
        private String caption;

        AlbumButton(String name) {
            super(name);
            setName(name);
            DeckCaseArt.plainButton(this);
            setRequestFocusEnabled(false);
            enterActivates(this);
            addFocusListener(new FocusAdapter() {
                @Override public void focusGained(FocusEvent e) { CollectionAlbumView.this.repaint(); }
                @Override public void focusLost(FocusEvent e) { CollectionAlbumView.this.repaint(); }
            });
        }
        @Override protected void paintComponent(Graphics graphics) {
            Rectangle r = positions.get(this);
            if (r == null) return;
            Graphics2D g = (Graphics2D) graphics.create();
            try {
                g.scale((double) getWidth() / r.width, (double) getHeight() / r.height);
                g.translate(-r.x, -r.y);
                quality(g);
                paintControl(g, this, r);
            } finally {
                g.dispose();
            }
        }
    }

    private final class CardButton extends JButton {
        CardButton(int index) {
            DeckCaseArt.plainButton(this);
            setRequestFocusEnabled(false);
            enterActivates(this);
            addActionListener(e -> {
                if (index < visible.size()) {
                    Card card = visible.get(index);
                    controls.detail(card.president, card.owned);
                }
            });
            CardInspection.onRightClick(this, () -> doClick(0));
            getModel().addChangeListener(e -> CollectionAlbumView.this.repaint());
            addFocusListener(new FocusAdapter() {
                @Override public void focusGained(FocusEvent e) { CollectionAlbumView.this.repaint(); }
                @Override public void focusLost(FocusEvent e) { CollectionAlbumView.this.repaint(); }
            });
        }

        @Override public String getToolTipText(MouseEvent event) {
            return pageTurn == null ? super.getToolTipText(event) : null;
        }

        private void describe(Card card) {
            String name = card.president.getName();
            setName(name);
            String description = name + " · " + rating(card) + (card.owned ? " · Owned" : " · Missing")
                    + (card.favorite ? " · Favorite" : "") + (card.extraCopies > 0
                            ? " · " + card.extraCopies + (card.extraCopies == 1 ? " extra copy" : " extra copies") : "");
            getAccessibleContext().setAccessibleName(name);
            getAccessibleContext().setAccessibleDescription(description + " · Open card details");
            setToolTipText(description);
        }

        @Override protected void paintComponent(Graphics g) {
            // The parent paints the face, captions and mounts so focus can extend beyond the face hit area.
        }
    }
}
