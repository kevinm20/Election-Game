package org.cis120.electiongame;

import java.awt.*;
import java.awt.event.*;
import java.util.*;
import java.util.List;
import java.util.function.Consumer;
import javax.swing.*;
import javax.swing.event.*;

/** The four pinned directory drawers share one filtered and sorted list. */
final class CampaignSetBrowser extends SetsArt.Surface {
    private final CampaignPlayer player;
    private final Consumer<CampaignSet> onSelect;
    private final Group all = new Group("All", "", null);
    private final Group general = new Group("General", "General", all);
    private final Group scoped = new Group("Scoped", "Scoped", all);
    private final Group administrations = new Group("Administrations", "Administrations", all);
    private final Map<Group, JButton> buttons = new LinkedHashMap<>();
    private final Map<CampaignSet, Status> status = new HashMap<>();
    private final JTextField search = new JTextField();
    private final JCheckBox ready = new JCheckBox("Ready only");
    private final JButton subgroup;
    private final JButton inventory;
    private int hovered = -1;
    private List<CampaignSet> visibleSets = Collections.emptyList();
    private final JList<CampaignSet> list = new JList<>();
    private final JScrollPane scroll = SetsArt.scroll(list);
    private Group selectedGroup = all;
    private CampaignSet selected;
    private boolean rebuilding;


    CampaignSetBrowser(CampaignMode campaign, Consumer<CampaignSet> onSelect, Runnable openInventory,
            Runnable clickSound) {
        super(354, 690);
        this.player = campaign.getPlayer();
        this.onSelect = onSelect;
        for (CampaignSet set : campaign.getSets()) register(set);
        getAccessibleContext().setAccessibleName("Set directory");
        inventory = new SetsArt.Button("Duplicate inventory", false, () -> {
            clickSound.run();
            openInventory.run();
        });
        subgroup = new JButton();
        subgroup.setOpaque(false);
        subgroup.setContentAreaFilled(false);
        subgroup.setBorderPainted(false);
        subgroup.setForeground(SetsArt.INK);
        subgroup.addActionListener(e -> subgroupMenu());
        add(subgroup);
        add(inventory);
        for (Group group : new Group[] {all, general, scoped, administrations}) {
            JButton button = new SetsArt.Button(group.label, true, () -> {
                clickSound.run();
                choose(group);
            });
            buttons.put(group,button);
            add(button);
        }
        search.setOpaque(false);
        search.setBorder(BorderFactory.createEmptyBorder(0,5,0,3));
        search.getAccessibleContext().setAccessibleName("Search sets");
        add(search);
        ready.setOpaque(false);
        ready.setContentAreaFilled(false);
        ready.setBorderPainted(false);
        ready.setFocusPainted(false);
        ready.setForeground(SetsArt.CREAM);
        ready.setMargin(new Insets(0,0,0,0));
        add(ready);
        list.setOpaque(false);
        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        list.setCellRenderer(new SetCell());
        list.setFixedCellWidth(1);
        list.getAccessibleContext().setAccessibleName("Sets sorted by available progress");
        list.addMouseMotionListener(new MouseMotionAdapter() {
            @Override public void mouseMoved(MouseEvent e) {
                int row = list.locationToIndex(e.getPoint());
                if (hovered != row) { hovered = row; list.repaint(); }
            }
        });
        list.addMouseListener(new MouseAdapter() {
            @Override public void mouseExited(MouseEvent e) { hovered = -1; list.repaint(); }
        });
        add(scroll);
        list.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && !rebuilding) select(list.getSelectedValue(),false);
        });
        search.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { filter(); }
            public void removeUpdate(DocumentEvent e) { filter(); }
            public void changedUpdate(DocumentEvent e) { filter(); }
        });
        ready.addActionListener(e -> filter());
        updateStatus();
        rebuild(null,false,false);
    }

    private void choose(Group group) {
        selectedGroup = group;
        rebuild(selected,false,true);
    }

    private Group mainGroup() {
        Group group = selectedGroup;
        while (group.parent != null && group.parent != all) group = group.parent;
        return group;
    }

    private void subgroupMenu() {
        Group main = mainGroup();
        JPopupMenu popup = new JPopupMenu();
        addGroups(popup,main);
        popup.show(subgroup,0,subgroup.getHeight());
    }

    private void addGroups(JComponent menu, Group group) {
        JMenuItem any = new JMenuItem("All " + group.label);
        any.addActionListener(e -> choose(group));
        menu.add(any);
        for (Group child : group.children.values()) {
            if (child.children.isEmpty()) {
                JMenuItem item = new JMenuItem(child.label);
                item.addActionListener(e -> choose(child));
                menu.add(item);
            } else {
                JMenu branch = new JMenu(child.label);
                addGroups(branch,child);
                menu.add(branch);
            }
        }
    }

    private int branchTop() {
        return 183 + 51 * new ArrayList<>(buttons.keySet()).indexOf(mainGroup());
    }

    @Override public void doLayout() {
        place(search,23,63,308,35);
        search.setFont(body(20,false));
        place(ready,23,98,308,29);
        ready.setFont(body(18,false));
        Icon clear = checkIcon(false), checked = checkIcon(true);
        ready.setIcon(clear);
        ready.setSelectedIcon(checked);
        int top = 134;
        for (Map.Entry<Group,JButton> entry : buttons.entrySet()) {
            place(entry.getValue(),15,top,324,48);
            top += 51;
            if (entry.getKey() == mainGroup()) top += 293;
        }
        int branch = branchTop();
        boolean filtered = mainGroup() != all;
        int offset = filtered ? 38 : 4;
        place(subgroup,29,branch+4,281,31);
        subgroup.setFont(body(17,true));
        place(scroll,28,branch+offset,298,286-offset);
        list.setFixedCellHeight(Math.max(20,y(filtered ? 54 : 48)));
        scroll.getVerticalScrollBar().setPreferredSize(new Dimension(Math.max(6,x(10)),0));
        scroll.getVerticalScrollBar().setUnitIncrement(list.getFixedCellHeight());
        place(inventory,26,636,302,42);
    }

    private Icon checkIcon(boolean selected) {
        int side = size(17);
        return new Icon() {
            public int getIconWidth() { return side; }
            public int getIconHeight() { return side; }
            public void paintIcon(Component c, Graphics g, int x, int y) {
                SetsArt.paint(g,"Controls/Filters/Ready only - " + (selected ? "Checked" : "Clear"),x,y,side,side);
            }
        };
    }

    @Override protected void paintComponent(Graphics graphics) {
        Graphics2D g = SetsArt.graphics(graphics);
        try {
            art(g,"Artwork/Directory cabinet",0,0,354,690);
            line(g,"Set directory",title(33),SetsArt.CREAM,23,10,308,47,false);
            art(g,"Controls/Filters/Search field",23,63,308,35);
            if (search.getText().isEmpty() && !search.isFocusOwner())
                line(g,"Search sets",body(19,false),new Color(0x716858),31,63,290,35,false);
            int branch = branchTop();
            art(g,"Artwork/Directory well",23,branch,312,290);
            if (mainGroup() != all) art(g,"Controls/Filters/Subgroup field",29,branch+4,281,31);
            if (visibleSets.isEmpty())
                line(g,"No matching sets",body(20,false),SetsArt.CREAM,30,branch+66,280,42,true);
        } finally { g.dispose(); }
    }
    CampaignSet getSelectedSet() {
        return selected;
    }

    void refreshFromCollection() {
        updateStatus();
        rebuild(selected, true, true);
    }

    private void filter() {
        rebuild(selected, false, true);
    }

    private void updateStatus() {
        status.clear();
        for (CampaignSet set : all.sets) {
            status.put(set, new Status(set, player));
        }
    }

    private static final class Group {
        final String label;
        final String path;
        final Group parent;
        final List<CampaignSet> sets = new ArrayList<>();
        final Map<String, Group> children = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);

        Group(String label, String path, Group parent) {
            this.label = label;
            this.path = path;
            this.parent = parent;
        }

        Group child(String name) {
            return children.computeIfAbsent(name, key -> new Group(key, path + " / " + key, this));
        }
    }

    private void register(CampaignSet set) {
        Group leaf;
        if (set.isAdministration()) {
            String era = set.getRewardPool().isEmpty() ? "" : set.getRewardPool().get(0).getEra();
            leaf = era == null || era.isEmpty() ? administrations : administrations.child(era);
        } else if (CampaignSet.SCOPED.equals(set.getCategory())) {
            String[] parts = set.getScope().split("\\s*\u00b7\\s*", 2);
            Group dimension = scoped.child(dimensionName(parts[0]));
            leaf = parts.length > 1 ? dimension.child(parts[1]) : dimension;
        } else {
            String name = set.getName();
            String kind = name.substring(name.lastIndexOf(' ') + 1);
            leaf = general.child(kind + "s");
        }
        for (Group group = leaf; group != null; group = group.parent) {
            group.sets.add(set);
        }
    }

    private static String dimensionName(String dimension) {
        if ("Party".equals(dimension)) return "Parties";
        if ("Ideology".equals(dimension)) return "Ideologies";
        return dimension + "s";
    }

    private String query() {
        return search.getText().trim().toLowerCase(Locale.ROOT);
    }

    private boolean matches(CampaignSet set, String query) {
        return (!ready.isSelected() || status.get(set).ready)
                && (set.getName() + " " + set.getScope()).toLowerCase(Locale.ROOT).contains(query);
    }

    private int compareSets(CampaignSet left, CampaignSet right) {
        Status a = status.get(left);
        Status b = status.get(right);
        int comparison = Boolean.compare(a.claimed, b.claimed);
        if (comparison == 0) comparison = Boolean.compare(b.ready, a.ready);
        if (comparison == 0) comparison = Integer.compare(b.have * a.need, a.have * b.need);
        if (comparison == 0) comparison = left.getName().compareToIgnoreCase(right.getName());
        if (comparison == 0) comparison = left.getScope().compareToIgnoreCase(right.getScope());
        return comparison == 0 ? left.getId().compareTo(right.getId()) : comparison;
    }

    private void rebuild(CampaignSet preferred, boolean refresh, boolean notify) {
        int oldFirst = list.getFirstVisibleIndex();
        CampaignSet top = oldFirst >= 0 && oldFirst < visibleSets.size() ? visibleSets.get(oldFirst) : null;
        int offset = oldFirst >= 0 ? scroll.getViewport().getViewPosition().y - oldFirst * list.getFixedCellHeight() : 0;
        String query = query();
        List<CampaignSet> visible = new ArrayList<>();
        for (CampaignSet set : selectedGroup.sets) {
            if (matches(set, query)) visible.add(set);
        }
        visible.sort(this::compareSets);

        rebuilding = true;
        CampaignSet next;
        try {
            if (!visible.equals(visibleSets)) {
                visibleSets = visible;
                list.setListData(visible.toArray(new CampaignSet[visible.size()]));
            } else if (refresh) {
                list.repaint(); // Progress can change without moving a row.
            }
            int choice = preferred == null ? -1 : visible.indexOf(preferred);
            list.setSelectedIndex(choice >= 0 ? choice : visible.isEmpty() ? -1 : 0);
            next = list.getSelectedValue();
            int anchor = top == null ? -1 : visible.indexOf(top);
            if (refresh && anchor >= 0) {
                scroll.getViewport().setViewPosition(new Point(0, anchor * list.getFixedCellHeight() + offset));
            } else if (next != null) {
                list.ensureIndexIsVisible(list.getSelectedIndex());
            }
        } finally {
            rebuilding = false;
        }
        Group main = selectedGroup;
        while (main.parent != null && main.parent != all) main = main.parent;
        for (Map.Entry<Group, JButton> entry : buttons.entrySet()) {
            boolean active = entry.getKey() == main;
            entry.getValue().setSelected(active);
        }
        subgroup.setVisible(main != all);
        subgroup.setText((selectedGroup == main ? "All " + main.label : selectedGroup.label) + "  ▾");
        subgroup.setToolTipText(selectedGroup == main ? null : selectedGroup.path);
        revalidate();
        repaint();
        if (notify) {
            select(next, refresh);
        } else {
            selected = next;
        }
    }

    private void select(CampaignSet next, boolean force) {
        if (next != selected || force) {
            selected = next;
            onSelect.accept(next);
        }
    }

    private static final class Status {
        final int have;
        final int need;
        final boolean claimed;
        final boolean ready;
        final String text, marker;
        Status(CampaignSet set, CampaignPlayer player) {
            have = set.getProgress(player);
            need = set.getInputCount();
            claimed = set.isAdministration() && player.getSetCompletionCount(set.getId()) > 0;
            ready = !claimed && have == need;

            text = claimed ? "Claimed" : ready ? "Ready" : have + "/" + need;
            marker = claimed ? "Claimed" : ready ? "Ready" : 3*have <= need ? "Low" : "Partial";
        }
    }

    private final class SetCell extends JLabel implements ListCellRenderer<CampaignSet> {
        private CampaignSet set;
        private Status row;
        private String face;
        private boolean active;
        @Override public Component getListCellRendererComponent(JList<? extends CampaignSet> owner,
                CampaignSet set, int index, boolean selected, boolean focus) {
            this.set = set;
            row = status.get(set);
            active = selected;
            boolean over = index == hovered;
            face = selected ? (over ? "Selected hover" : "Selected") : over ? "Hover" : "Idle";
            String details = set.getName() + " · " + row.text;
            getAccessibleContext().setAccessibleName(details);
            return this;
        }
        @Override protected void paintComponent(Graphics graphics) {
            Graphics2D g = SetsArt.graphics(graphics);
            try {
                int w=getWidth(), h=getHeight();
                SetsArt.paint(g,"Controls/Set rows/"+face,0,0,w,h);
                Color ink = active ? SetsArt.INK : SetsArt.CREAM;
                Font statusFont=body(17,true), nameFont=title(20);
                int right=x(6), dot=CampaignSetBrowser.this.size(12);
                int word=g.getFontMetrics(statusFont).stringWidth(row.text);
                int marker=w-right-word-x(5)-dot;
                SetsArt.paint(g,"Controls/Progress/"+row.marker,marker,(h-dot)/2,dot,dot);
                SetsArt.text(g,row.text,statusFont,ink,w-right-word,0,word,h,false);
                int left=x(8), available=Math.max(1,marker-left-x(7));
                String name=set.getName();
                FontMetrics fm=g.getFontMetrics(nameFont);
                int split=name.lastIndexOf(' ');
                while(split>0 && fm.stringWidth(name.substring(0,split))>available)
                    split=name.lastIndexOf(' ',split-1);
                if (fm.stringWidth(name)>available && split>0) {
                    SetsArt.text(g,name.substring(0,split),nameFont,ink,left,0,available,h/2,false);
                    SetsArt.text(g,name.substring(split+1),nameFont,ink,left,h/2,available,h/2,false);
                } else SetsArt.text(g,name,nameFont,ink,left,0,available,h,false);
            } finally { g.dispose(); }
        }
    }
}

