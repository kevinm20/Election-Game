package org.cis120.electiongame;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.KeyStroke;
import javax.swing.event.PopupMenuEvent;
import javax.swing.event.PopupMenuListener;
import org.cis120.electiongame.RunCampaignMode.CollectionProgressRow;

/** The live two-leaf index inside the Collection fitted case. */
@SuppressWarnings("serial")
final class CollectionAlbumIndex extends JPanel {
    private static final int BODY_X = 40, BODY_Y = 331, BODY_W = 1840, BODY_H = 742;
    private static final int PAGE_SIZE = 6;
    private static final String TOOLBAR = "Controls/Toolbar/";
    private static final String PAGES = "Controls/Page actions/";
    private static final String ACTION = "Controls/Row action/";
    private static final String LEDGER = "Ledger/";
    private static final Color INK = new Color(0x332c24), GREEN = new Color(0x315543);
    private static final Color CREAM = new Color(0xf4e8cb), CAPTION = new Color(0xe6d4a4);
    private static final Color RUBRIC = new Color(0x5b3030), BROWN = new Color(0x635039);
    private static final Color CLOSE = new Color(0x89481e), LOCKED = new Color(0x6e6254);
    private static final Color MUTED = new Color(0x857860), FOOTER = new Color(0x6b5944);
    private static final List<String> VIEWS = Arrays.asList("Progress Dashboard", "All Cards", "Era", "Tag", "Full Filters");
    private static final List<String> SCOPES = Arrays.asList("Eras + Tags", "Eras Only", "Tags Only");
    private static final List<String> SORTS = Arrays.asList("Eligible / Close", "Closest Locked", "% Owned",
            "Owned Count", "Deck Strength", "Alphabetical", "Chronological Era");

    private final CollectionAlbumArt art;
    private final Consumer<CollectionProgressRow> openRow;
    private final Leaf eras, tags;
    private final JButton browseAll;
    private static final Rectangle BROWSE_ALL = new Rectangle(411, 950, 271, 54);
    private final HitButton view, show, sort;
    private final int eligibleCount, closeCount, totalCount;
    private HitButton expanded;

    CollectionAlbumIndex(CollectionAlbumArt art, List<CollectionProgressRow> rows,
            String showChoice, String sortChoice, Consumer<String> changeView, Consumer<String> changeShow,
            Consumer<String> changeSort, Consumer<CollectionProgressRow> openRow, Runnable browseCatalogue) {
        this.art = art;
        this.openRow = openRow;
        setLayout(null);
        setOpaque(false);
        getAccessibleContext().setAccessibleName("Collection Progress Dashboard");
        view = selector("View", "Progress Dashboard", VIEWS, changeView, new Rectangle(99,377,411,55));
        show = selector("Show", showChoice, SCOPES, changeShow, new Rectangle(552,385,249,42));
        sort = selector("Sort", sortChoice, SORTS, changeSort, new Rectangle(826,385,260,42));

        browseAll = MatchedWalnutArt.action("Browse All Cards", BROWSE_ALL.width, BROWSE_ALL.height);
        browseAll.setToolTipText("Browse your owned cards. Change Ownership to see missing cards.");
        browseAll.addActionListener(e -> browseCatalogue.run());
        add(browseAll);

        List<CollectionProgressRow> eraRows = new ArrayList<>(), tagRows = new ArrayList<>();
        int eligible = 0, close = 0;
        for (CollectionProgressRow row : rows) {
            ("Era".equals(row.getTypeLabel()) ? eraRows : tagRows).add(row);
            if (row.isEligible()) eligible++;
            else if (row.getNeeded() > 0 && row.getNeeded() <= 3) close++;
        }
        eligibleCount = eligible;
        closeCount = close;
        totalCount = rows.size();
        eras = new Leaf("Eras", 168, eraRows, !"Tags Only".equals(showChoice));
        tags = new Leaf("Tags", 1001, tagRows, !"Eras Only".equals(showChoice));
        getAccessibleContext().setAccessibleDescription(eligible + " eligible, " + close
                + " within 3 cards, " + totalCount + " total groups.");
    }

    /** Real Swing targets keep native focus, keyboard activation and accessible actions. */
    private final class HitButton extends JButton {
        final Rectangle designBounds;
        HitButton(String label, String name, Rectangle bounds) {
            super(label);
            designBounds = bounds;
            setName(name);
            getAccessibleContext().setAccessibleName(name);
            setOpaque(false);
            setBorderPainted(false);
            setContentAreaFilled(false);
            setFocusPainted(false);
            setRolloverEnabled(true);
            getModel().addChangeListener(e -> CollectionAlbumIndex.this.repaint());
            addFocusListener(new FocusAdapter() {
                @Override public void focusGained(FocusEvent e) { CollectionAlbumIndex.this.repaint(); }
                @Override public void focusLost(FocusEvent e) { CollectionAlbumIndex.this.repaint(); }
            });
            // Space uses Swing's standard button binding. Enter should activate this same target.
            getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0, false), "pressed");
            getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0, true), "released");
            CollectionAlbumIndex.this.add(this);
        }
        @Override protected void paintComponent(Graphics g) { /* Drawn with the artwork on the parent. */ }
        String state() {
            if (!isEnabled()) return "disabled";
            if (getModel().isArmed() && getModel().isPressed()) return "pressed";
            if (this == expanded) return "open";
            if (ButtonFocus.isHighlighted(this)) return "hover";
            return "idle";
        }
    }

    private HitButton selector(String caption, String value, List<String> options,
            Consumer<String> onSelection, Rectangle bounds) {
        HitButton button = new HitButton(value, caption, bounds);
        button.getAccessibleContext().setAccessibleDescription("Current selection: " + value);
        button.addActionListener(e -> {
            JPopupMenu menu = art.menu(options, value, onSelection, (float) (25 * scale()));
            expanded = button;
            menu.addPopupMenuListener(new PopupMenuListener() {
                public void popupMenuWillBecomeVisible(PopupMenuEvent e) { repaint(); }
                public void popupMenuWillBecomeInvisible(PopupMenuEvent e) { closeMenu(button); }
                public void popupMenuCanceled(PopupMenuEvent e) { closeMenu(button); }
            });
            menu.show(button, 0, button.getHeight());
        });
        return button;
    }

    private void closeMenu(HitButton owner) {
        if (expanded == owner) expanded = null;
        repaint();
    }

    private final class Leaf {
        final String plural;
        final int x;
        final List<CollectionProgressRow> rows;
        final boolean included;
        final int eligible;
        final HitButton[] actions = new HitButton[PAGE_SIZE];
        final HitButton previous, next;
        int page;
        Leaf(String plural, int x, List<CollectionProgressRow> rows, boolean included) {
            this.plural = plural;
            this.x = x;
            this.rows = rows;
            this.included = included;
            int count = 0;
            for (CollectionProgressRow row : rows) if (row.isEligible()) count++;
            eligible = count;
            for (int slot = 0; slot < PAGE_SIZE; slot++) {
                final int index = slot;
                HitButton button = new HitButton("View", "View", new Rectangle(x + 662, 594 + slot * 60, 82, 39));
                actions[slot] = button;
                button.addActionListener(e -> openRow.accept(rows.get(page * PAGE_SIZE + index)));
            }
            String type = "Eras".equals(plural) ? "eras" : "tags";
            previous = new HitButton("Previous", "Previous " + type + " page", new Rectangle(x + 555, 957, 52, 42));
            next = new HitButton("Next", "Next " + type + " page", new Rectangle(x + 683, 957, 52, 42));
            previous.addActionListener(e -> turn(-1));
            next.addActionListener(e -> turn(1));
            updateTargets();
        }
        int pageCount() { return (rows.size() + PAGE_SIZE - 1) / PAGE_SIZE; }
        void turn(int direction) {
            int target = page + direction;
            if (target < 0 || target >= pageCount()) return;
            HitButton source = direction < 0 ? previous : next;
            boolean wasFocused = source.isFocusOwner();
            page = target;
            updateTargets();
            if (wasFocused && !source.isEnabled()) (direction < 0 ? next : previous).requestFocusInWindow();
            repaint();
        }
        void updateTargets() {
            previous.setVisible(included);
            next.setVisible(included);
            previous.setEnabled(page > 0);
            next.setEnabled(page + 1 < pageCount());
            for (int i = 0; i < PAGE_SIZE; i++) {
                int at = page * PAGE_SIZE + i;
                HitButton button = actions[i];
                if (at < rows.size()) {
                    CollectionProgressRow row = rows.get(at);
                    String name = "View owned cards for " + row.getDisplayName();
                    button.setName(name);
                    button.getAccessibleContext().setAccessibleName(name);
                    String detail = row.getOwned() + " / " + row.getTotal() + " owned, " + percent(row)
                            + ", " + row.getStatusText() + ", strength " + row.getStrengthText();
                    button.getAccessibleContext().setAccessibleDescription(detail);
                    button.setToolTipText(name + " · " + detail);
                }
                button.setVisible(at < rows.size());
            }
        }
    }

    private double scale() {
        return Math.max(0.01, Math.min(getWidth() / (double) BODY_W, getHeight() / (double) BODY_H));
    }
    private double dx(double s) { return (getWidth() - BODY_W * s) / 2 - BODY_X * s; }
    private double dy(double s) { return (getHeight() - BODY_H * s) / 2 - BODY_Y * s; }

    @Override public void doLayout() {
        double s = scale(), left = dx(s), top = dy(s);
        for (java.awt.Component component : getComponents()) {
            Rectangle r = component == browseAll ? BROWSE_ALL : ((HitButton) component).designBounds;
            int x = (int) Math.round(left + r.x * s), y = (int) Math.round(top + r.y * s);
            component.setBounds(x, y, (int) Math.round(left + (r.x + r.width) * s) - x,
                    (int) Math.round(top + (r.y + r.height) * s) - y);
        }
        browseAll.setFont(GameFonts.titleFont((float)Math.max(10, 30*s)));
        if (!browseAll.getSize().equals(browseAll.getPreferredSize())) browseAll.setPreferredSize(browseAll.getSize());
    }

    @Override protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        art.paintCase(graphics, getWidth(), getHeight());
        double s = scale();
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.translate(dx(s), dy(s));
            g.scale(s, s);
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            paintToolbar(g);
            art.paint(g, LEDGER + "Open cream album.png", 88,432,1746,617);
            paintLeaf(g, eras);
            paintLeaf(g, tags);
        } finally {
            g.dispose();
        }
    }

    private static Font sans(boolean bold, int size) {
        return GameFonts.font(bold ? Font.BOLD : Font.PLAIN, size);
    }
    private static void label(Graphics2D g, String value, int x, int midY, Font font, Color color, boolean centered) {
        g.setFont(font);
        FontMetrics fm = g.getFontMetrics();
        g.setColor(color);
        int left = centered ? x - fm.stringWidth(value) / 2 : x;
        g.drawString(value, left, midY + (fm.getAscent() - fm.getDescent()) / 2);
    }
    private static void endLabel(Graphics2D g, String value, int x, int midY, Font font, Color color) {
        label(g, value, x - g.getFontMetrics(font).stringWidth(value), midY, font, color, false);
    }

    private void paintToolbar(Graphics2D g) {
        label(g, "VIEW",109,368,sans(true,18),CAPTION,false);
        String state = view.state();
        if (!"idle".equals(state)) art.paint(g, TOOLBAR + "View - " + state + ".png",99,380,411,49);
        label(g, view.getText(),108,406,GameFonts.titleFont(44),CREAM,false);
        art.paint(g, TOOLBAR + "View caret - " + (expanded == view ? "up" : "down") + ".png",484,401,17,13);
        selectFace(g, show,"SHOW");
        selectFace(g, sort,"SORT");
        int[] dividers = {1134,1346,1574};
        for (int x : dividers) art.paint(g, TOOLBAR + "Summary divider.png",x,369,1,54);
        metric(g,1235,eligibleCount,"Eligible");
        metric(g,1460,closeCount,"Within 3 cards");
        metric(g,1680,totalCount,"Total groups");
    }

    private void selectFace(Graphics2D g, HitButton button, String caption) {
        Rectangle r = button.designBounds;
        label(g, caption,r.x,368,sans(true,18),CAPTION,false);
        BufferedImage img = art.image(TOOLBAR + "Select - " + button.state() + ".png");
        if (img != null) {
            int w = img.getWidth(), h = img.getHeight(), x = r.x, end = r.x + r.width;
            // All selector faces are 42 px tall. Preserve their chamfer and arrow ends.
            g.drawImage(img,x,r.y,x+7,r.y+r.height,0,0,7,h,null);
            g.drawImage(img,x+7,r.y,end-31,r.y+r.height,7,0,w-31,h,null);
            g.drawImage(img,end-31,r.y,end,r.y+r.height,w-31,0,w,h,null);
        }
        label(g,button.getText(),r.x+15,404,sans(true,25),new Color(0xf4ead4),false);
    }

    private void metric(Graphics2D g, int x, int value, String name) {
        label(g,Integer.toString(value),x,384,GameFonts.titleFont(41),new Color(0xf4e5bd),true);
        label(g,name,x,418,sans(false,22),CREAM,true);
    }

    private void paintLeaf(Graphics2D g, Leaf leaf) {
        int x = leaf.x;
        label(g,leaf.plural,x,497,GameFonts.titleFont(49),RUBRIC,false);
        endLabel(g,leaf.eligible + " of " + leaf.rows.size() + " eligible",x+749,505,sans(true,23),GREEN);
        art.paint(g,LEDGER + "Column rules.png",x,536,750,48);
        label(g,"Eras".equals(leaf.plural) ? "Era" : "Tag",x,562,sans(true,23),BROWN,false);
        label(g,"Owned / total",x+270,562,sans(true,22),BROWN,true);
        label(g,"% owned",x+383,562,sans(true,22),BROWN,true);
        label(g,"Readiness",x+447,562,sans(true,22),BROWN,false);
        label(g,"Strength",x+612,562,sans(true,22),BROWN,true);
        int first = leaf.page * PAGE_SIZE, end = Math.min(first+PAGE_SIZE,leaf.rows.size());
        for (int i = first; i < end; i++) paintRow(g,leaf,i-first,leaf.rows.get(i));
        String lower = "Eras".equals(leaf.plural) ? "eras" : "tags";
        if (leaf.rows.isEmpty()) {
            String msg = leaf.included ? "No " + lower + " available." : "Hidden by the Show filter.";
            label(g,msg,x,613,sans(false,25),FOOTER,false);
        }
        String range = leaf.rows.isEmpty() ? "0 " + lower : (first + 1) + "–" + end + " of " + leaf.rows.size() + " " + lower;
        label(g,range,x,978,sans(false,23),FOOTER,false);
        String pages = (leaf.rows.isEmpty() ? 0 : leaf.page + 1) + " / " + leaf.pageCount();
        label(g,pages,x+644,978,GameFonts.titleFont(22),new Color(0x584637),true);
        if (leaf.included) {
            pageButton(g,leaf.previous,"Previous");
            pageButton(g,leaf.next,"Next");
        }
    }

    private void paintRow(Graphics2D g, Leaf leaf, int slot, CollectionProgressRow row) {
        int x=leaf.x, y=584+60*slot, mid=y+29;
        HitButton button=leaf.actions[slot];
        String state=button.state();
        if ("hover".equals(state) || "pressed".equals(state)) {
            String wash="hover".equals(state) ? "Hover wash.png" : "Pressed wash.png";
            art.paint(g,LEDGER + wash,x,y,750,59);
            art.paint(g,ACTION + state + ".png",x+662,mid-19,82,39);
        }
        paintName(g,row.getDisplayName(),x,mid);
        label(g,row.getOwned()+" / "+row.getTotal(),x+270,mid,sans(false,25),INK,true);
        label(g,percent(row),x+383,mid,sans(false,25),INK,true);
        int shade = row.isEligible() ? 1 : row.getNeeded() <= 3 ? 2 : 3;
        Color color = row.isEligible() ? GREEN : row.getNeeded() <= 3 ? CLOSE : LOCKED;
        label(g,row.getStatusText(),x+447,mid-7,sans(true,23),color,false);
        paintMeter(g,x+447,mid+10,shade,row.getOwned(),row.getRequired());
        label(g,row.getStrengthText(),x+612,mid,sans(row.isEligible(),25),row.isEligible()?INK:MUTED,true);
        label(g,"View",x+698,mid,sans(true,23),GREEN,true);
        art.paint(g,ACTION+"View arrow.png",x+722,mid-6,13,15);
        art.paint(g,LEDGER+"Row rule.png",x,y+59,750,1);
    }

    private static String percent(CollectionProgressRow row) {
        return row.getTotal() == 0 ? "—" : String.format(java.util.Locale.ROOT,"%.1f%%",row.getOwnedPct());
    }
    private void paintMeter(Graphics2D g,int x,int y,int shade,int owned,int required) {
        BufferedImage strips = art.image(LEDGER+"Readiness meter strips.png");
        if (strips == null) return;
        g.drawImage(strips,x,y,x+104,y+5,0,0,104,5,null);
        int fill = Math.min(103, (int) Math.round(103.0*owned/Math.max(1,required)));
        if (fill > 0) g.drawImage(strips,x,y,x+fill+1,y+5,0,shade*5,fill+1,shade*5+5,null);
    }

    private static void paintName(Graphics2D g,String name,int x,int mid) {
        Font font = GameFonts.titleFont(29);
        for (int size = 29; size >= 21; size--) {
            font = GameFonts.titleFont(size);
            if (g.getFontMetrics(font).stringWidth(name) <= 203) {
                label(g,name,x,mid,font,INK,false);
                return;
            }
        }
        font=GameFonts.titleFont(23);
        FontMetrics fm=g.getFontMetrics(font);
        String[] words=name.split(" +");
        StringBuilder first=new StringBuilder();
        for (String word:words) {
            String candidate=first.length()==0 ? word : first+" "+word;
            if (first.length()>0 && fm.stringWidth(candidate)>203) break;
            first.setLength(0);
            first.append(candidate);
        }
        if (first.length() < name.length()) {
            label(g,shorten(first.toString(),fm),x,mid-12,font,INK,false);
            label(g,shorten(name.substring(first.length()).trim(),fm),x,mid+12,font,INK,false);
        } else {
            label(g,shorten(name,fm),x,mid,font,INK,false);
        }
    }
    private static String shorten(String value, FontMetrics fm) {
        if (fm.stringWidth(value)<=203) return value;
        int len=value.length();
        while (len>0 && fm.stringWidth(value.substring(0,len)+"…")>203) len--;
        return value.substring(0,len)+"…";
    }
    private void pageButton(Graphics2D g,HitButton button,String direction) {
        Rectangle r=button.designBounds;
        int x=r.x+r.width/2, y=r.y+r.height/2;
        art.paint(g,PAGES+direction+" - "+button.state()+".png",x-21,y-14,43,29);
    }
}
