package org.cis120.electiongame;

import java.awt.*;
import java.awt.event.*;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import javax.swing.*;

/** The upper counter holds the draft while the independent gallery scrolls through spare copies. */
final class CampaignSetWorkspace extends SetsArt.Surface {
    private final CampaignPlayer player;
    private final CampaignImageCache faces;
    private final Consumer<President> inspect;
    private final BiConsumer<CampaignSet,List<President>> redeem;
    private final JButton autofill, exchange;
    private final List<President> draft = new ArrayList<>();
    private final List<CardTile> slots = new ArrayList<>();
    private final Map<President,Integer> staged = new LinkedHashMap<>();
    private final CopyModel copies = new CopyModel();
    private final JList<President> pool;
    private final JScrollPane gallery;
    private CampaignSet entry;
    private long cardValue;
    private int hovered = -1;
    private String focusDetail = "";

    CampaignSetWorkspace(CampaignPlayer player, BiConsumer<CampaignSet,List<President>> redeem,
            CampaignImageCache faces, Runnable sound, Consumer<President> inspect) {
        super(1421,690);
        this.player = player;
        this.faces = faces;
        this.inspect = inspect;
        this.redeem = redeem;
        autofill = new SetsArt.Button("Autofill",false,() -> { sound.run(); fill(); });
        exchange = new SetsArt.Button("Exchange",false,() -> { sound.run(); confirm(); });
        autofill.setToolTipText("Fill empty slots with the lowest-value eligible extra copies.");
        add(autofill);
        add(exchange);

        pool = new JList<President>(copies) {
            @Override public String getToolTipText(MouseEvent event) {
                int index = hit(event.getPoint());
                return index < 0 ? null : describe(copies.getElementAt(index),"Add one extra copy");
            }
        };
        pool.setLayoutOrientation(JList.HORIZONTAL_WRAP);
        pool.setVisibleRowCount(-1);
        pool.setOpaque(false);
        pool.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        pool.getAccessibleContext().setAccessibleName("Eligible duplicate copies");
        pool.setToolTipText("");
        CardTile renderer = new CardTile();
        pool.setCellRenderer((list,card,index,selected,focused) -> {
            renderer.bind(card,false,false);
            renderer.emphasis = index == hovered || focused;
            return renderer;
        });
        pool.addMouseMotionListener(new MouseMotionAdapter() {
            @Override public void mouseMoved(MouseEvent event) {
                int over = hit(event.getPoint());
                if (hovered != over) { hovered = over; pool.repaint(); }
            }
        });
        pool.addMouseListener(new MouseAdapter() {
            @Override public void mouseExited(MouseEvent e) { hovered = -1; pool.repaint(); }
            @Override public void mouseClicked(MouseEvent e) {
                int index = hit(e.getPoint());
                if (index < 0 || e.getClickCount() != 1) return;
                President card = copies.getElementAt(index);
                if (SwingUtilities.isLeftMouseButton(e)) choose(card);
                else if (SwingUtilities.isRightMouseButton(e)) inspect.accept(card);
            }
        });
        pool.getInputMap().put(KeyStroke.getKeyStroke("ENTER"),"stage");
        pool.getInputMap().put(KeyStroke.getKeyStroke("SPACE"),"stage");
        pool.getActionMap().put("stage",new AbstractAction() {
            public void actionPerformed(ActionEvent e) { choose(pool.getSelectedValue()); }
        });
        pool.addListSelectionListener(e -> showFocusDetail());
        pool.addFocusListener(new FocusAdapter() {
            @Override public void focusGained(FocusEvent e) {
                if (pool.getSelectedIndex()<0 && copies.getSize()>0) pool.setSelectedIndex(0);
                showFocusDetail();
            }
            @Override public void focusLost(FocusEvent e) { detail(""); }
        });
        gallery = SetsArt.scroll(pool);
        gallery.getViewport().addChangeListener(e -> sizeGalleryCells());
        add(gallery);
        showSet(null);
    }

    private boolean admin() { return entry != null && entry.isAdministration(); }
    private void detail(String text) { focusDetail = text == null ? "" : text; repaint(); }
    private void showFocusDetail() {
        if (pool.isFocusOwner()) detail(describe(pool.getSelectedValue(),"Add one extra copy"));
    }
    private static String describe(President card, String action) {
        return card == null ? "" : String.format(Locale.US,"%s · Rating %.2f · %s",card.getName(),card.getAv(),action);
    }

    void showSet(CampaignSet next) {
        entry = next;
        for (CardTile slot : slots) remove(slot);
        slots.clear();
        draft.clear();
        detail("");
        if (entry != null) for (int i=0; i<entry.getInputCount(); i++) {
            final int index=i;
            CardTile slot = new CardTile();
            slot.addActionListener(e -> {
                if (!admin() && draft.get(index)!=null) {
                    draft.set(index,null);
                    updateDraft();
                }
            });
            CardInspection.onRightClick(slot, () -> {
                if (slot.card != null) inspect.accept(slot.card);
            });
            slot.addFocusListener(new FocusAdapter() {
                @Override public void focusGained(FocusEvent e) { detail(slot.getToolTipText()); }
                @Override public void focusLost(FocusEvent e) { detail(""); }
            });
            slots.add(slot);
            draft.add(null);
            add(slot);
        }
        pool.clearSelection();
        refreshFromCollection();
        gallery.getViewport().setViewPosition(new Point());
    }

    void refreshFromCollection() {
        Map<President,Integer> kept = new LinkedHashMap<>();
        for (int i=0; i<draft.size(); i++) {
            President card=draft.get(i);
            if (card==null) continue;
            int count=kept.getOrDefault(card,0);
            if (count>=player.getDuplicateCount(card)) draft.set(i,null);
            else kept.put(card,count+1);
        }
        updateDraft();
    }

    private void updateDraft() {
        Point position=gallery.getViewport().getViewPosition();
        int cursor=pool.getSelectedIndex();
        staged.clear();
        double sum=0;
        for (President card : draft) if (card!=null) {
            staged.put(card,staged.getOrDefault(card,0)+1);
            sum+=card.getValue();
        }
        cardValue=Math.round(sum);
        copies.refresh();
        hovered=-1;
        if (cursor>=0 && copies.getSize()>0) pool.setSelectedIndex(Math.min(cursor,copies.getSize()-1));
        gallery.setVisible(entry!=null && !admin() && copies.getSize()>0);
        autofill.setVisible(entry!=null && !admin());
        autofill.setEnabled(copies.getSize()>0 && draft.contains(null));
        exchange.setVisible(entry!=null);
        if (entry!=null) {
            List<President> selection=selectedCards();
            String unmet=entry.getUnmetRequirement(player,selection);
            exchange.setText(admin() ? player.getSetCompletionCount(entry.getId())>0 ? "Claimed" : "Claim reward" : "Exchange");
            exchange.setEnabled(unmet==null);
            exchange.setToolTipText(unmet);
            exchange.getAccessibleContext().setAccessibleDescription(entry.getRewardText());
            for (int i=0;i<slots.size();i++) {
                President card=admin() ? entry.getRequiredCards().get(i) : draft.get(i);
                CardTile tile=slots.get(i);
                tile.bind(card,true,admin() && !player.ownsPresident(card));
                tile.setFocusable(card!=null);
                if (tile.isFocusOwner()) detail(tile.getToolTipText());
            }
        }
        gallery.getViewport().setViewPosition(position);
        showFocusDetail();
        revalidate();
        repaint();
    }

    private List<President> selectedCards() {
        List<President> result=new ArrayList<>();
        for (President card : draft) if (card!=null) result.add(card);
        return result;
    }

    /** Cumulative counts provide a virtual cell for each copy, even with a large inventory. */
    private final class CopyModel extends AbstractListModel<President> {
        final List<President> cards=new ArrayList<>();
        int[] ends=new int[0];
        int total;
        public int getSize() { return total; }
        public President getElementAt(int index) {
            if (index<0 || index>=total) return null;
            int found=Arrays.binarySearch(ends,0,cards.size(),index+1);
            return cards.get(found>=0 ? found : -found-1);
        }
        void refresh() {
            int old=total;
            total=0;
            cards.clear();
            if (entry!=null && !admin()) {
                List<President> eligible=entry.getEligibleInputs();
                if (ends.length<eligible.size()) ends=new int[eligible.size()];
                for (President card : eligible) {
                    int n=player.getDuplicateCount(card)-staged.getOrDefault(card,0);
                    if (n>0) {
                        total+=n;
                        ends[cards.size()]=total;
                        cards.add(card);
                    }
                }
            }
            if (total<old) fireIntervalRemoved(this,total,old-1);
            if (total>old) fireIntervalAdded(this,old,total-1);
            int shared=Math.min(old,total);
            if (shared>0) fireContentsChanged(this,0,shared-1);
        }
    }

    private int hit(Point point) {
        int i=pool.locationToIndex(point);
        Rectangle cell=i<0 ? null : pool.getCellBounds(i,i);
        if (cell==null) return -1;
        Rectangle face=faceBounds(cell.width,cell.height,false);
        face.translate(cell.x,cell.y);
        return face.contains(point) ? i : -1;
    }
    private void choose(President card) {
        int index=draft.indexOf(null);
        if (index<0 || card==null || admin() || player.getDuplicateCount(card)<=staged.getOrDefault(card,0)) return;
        draft.set(index,card);
        updateDraft();
    }
    private void fill() {
        int index=draft.indexOf(null);
        if (entry==null || admin() || index<0) return;
        for (President card : entry.getEligibleInputs()) {
            int available=player.getDuplicateCount(card)-staged.getOrDefault(card,0);
            while (available-- > 0 && index>=0) {
                draft.set(index,card);
                index=draft.indexOf(null);
            }
            if (index<0) break;
        }
        updateDraft();
    }
    private void confirm() {
        CampaignSet current=entry;
        List<President> selection=selectedCards();
        if (current==null || !current.canRedeem(player,selection)) return;
        StringBuilder message=new StringBuilder(admin()
                ? "Claim this one-time reward? Your five cards stay in your collection." : "Exchange these extra copies?");
        for (Map.Entry<President,Integer> item : staged.entrySet())
            message.append("<br>").append(item.getValue()).append(" × ")
                    .append(PoliticalCapitalDisplay.htmlText(item.getKey().getName()));
        message.append("<br><br>Reward: ").append(PoliticalCapitalDisplay.htmlText(current.getRewardText()));
        int answer=CustomDialog.showCustomDialog(this,message.toString(),current.getName(),
                new String[]{"Ok","Cancel"},"settings",0.95,1.15);
        if (answer==0 && current==entry && current.canRedeem(player,selection)) redeem.accept(current,selection);
        else if (answer==0) refreshFromCollection();
    }

    private void sizeGalleryCells() {
        if (gallery==null) return;
        int w=Math.max(1,gallery.getViewport().getExtentSize().width/7);
        int h=Math.max(1,y(214));
        if (pool.getFixedCellWidth()!=w) pool.setFixedCellWidth(w);
        if (pool.getFixedCellHeight()!=h) pool.setFixedCellHeight(h);
    }

    @Override public void doLayout() {
        boolean admin=admin();
        place(gallery,12,367,1397,315);
        gallery.getVerticalScrollBar().setPreferredSize(new Dimension(Math.max(6,x(10)),0));
        gallery.getVerticalScrollBar().setUnitIncrement(Math.max(12,y(60)));
        sizeGalleryCells();
        place(autofill,1070,213,166,42);
        if (admin) place(exchange,1070,436,341,42);
        else place(exchange,1244,213,168,42);
        for (int i=0;i<slots.size();i++) {
            if (admin) place(slots.get(i),7+Math.round(i*212.5f),282,176,228);
            else {
                int center=515+(int)Math.round((i-(slots.size()-1)/2.0)*297.5);
                place(slots.get(i),center-79,103,158,204);
            }
        }
    }

    @Override protected void paintComponent(Graphics graphics) {
        Graphics2D g=SetsArt.graphics(graphics);
        try {
            if (entry==null) {
                line(g,"Select a set to see its cards and reward.",title(30),SetsArt.CREAM,0,230,1421,90,true);
                return;
            }
            boolean admin=admin();
            Color cream=SetsArt.CREAM;
            String name=entry.getName();
            int titleWidth=Math.min(790,Math.max(200,(int)(g.getFontMetrics(title(42)).stringWidth(name)*1421.0/Math.max(1,getWidth()))+18));
            line(g,name,title(42),cream,10,0,titleWidth,58,false);
            line(g,entry.getRequirementText(),body(23,false),cream,titleWidth+30,2,1225-titleWidth,56,false);
            line(g,admin ? "One-time" : "Repeatable",body(19,false),cream,1280,5,130,54,true);
            g.setColor(new Color(0xb4a17d)); g.drawLine(x(8),y(61),x(1410),y(61));
            int caption=admin ? 233 : 65;
            int filled=admin ? entry.getProgress(player) : selectedCards().size();
            line(g,(admin ? "REQUIRED CARDS    " : "EXCHANGE SLOTS    ")+filled+" / "+slots.size()
                    +(admin ? " owned" : " staged"),body(19,true),cream,10,caption,450,37,false);
            if (!admin) {
                money(g,"Card value  ",cardValue,692,caption,338,37);
                art(g,"Artwork/Duplicate gallery",0,319,1421,371);
                line(g,"Eligible duplicates",title(32),cream,18,320,245,44,false);
                line(g,focusDetail.isEmpty() ? "Choose a copy to fill an open slot." : focusDetail,
                        body(19,false),cream,270,321,780,43,false);
                line(g,copies.total+" available "+(copies.total==1 ? "copy" : "copies"),
                        body(20,true),cream,1160,320,242,44,true);
                if (copies.total==0) line(g,"No eligible extra copies available.",body(24,false),cream,18,458,1380,56,true);
            } else {
                line(g,focusDetail,body(20,false),cream,10,574,1010,42,true);
                for (int i=0;i<slots.size();i++) {
                    boolean missing=slots.get(i).missing;
                    line(g,missing ? "Missing" : "✓ Owned",body(22,true),
                            missing ? new Color(0xf1c5aa) : new Color(0xc3e5b6),
                            10+Math.round(i*212.5f),510,170,30,true);
                }
            }
            int top=admin ? 262 : 98, height=admin ? 161 : 103;
            art(g,"Artwork/Reward certificate",1070,top,341,height);
            Color ink=SetsArt.INK;
            line(g,admin ? "ADMINISTRATION REWARD" : "EXCHANGE REWARD",body(15,true),ink,1086,top+7,309,20,true);
            line(g,entry.getRewardPackName(),title(27),ink,1084,top+(admin?35:24),313,34,true);
            String reward=entry.getRewardText();
            int start=reward.indexOf('('), end=reward.lastIndexOf(')');
            if (start>=0 && end>start)
                line(g,reward.substring(start+1,end),body(19,true),ink,1084,top+(admin?74:55),313,24,true);
            if (entry.getRewardPC()>0)
                money(g,"+ ",entry.getRewardPC(),1085,top+(admin?105:77),311,admin?30:21);
            String hint=admin ? entry.getProgress(player)+" / "+slots.size()+" owned"
                    : filled==slots.size() ? "Ready to exchange." : "Select "+(slots.size()-filled)+" more to exchange.";
            line(g,hint,body(18,false),cream,1070,admin?484:259,341,30,true);
        } finally { g.dispose(); }
    }

    private void money(Graphics2D g,String prefix,long amount,int left,int top,int w,int h) {
        Font font=body(Math.min(20,h-2),true);
        String text=prefix+String.format(Locale.US,"%,d",amount);
        int width=g.getFontMetrics(font).stringWidth(text), side=size(Math.min(23,h));
        int start=x(left)+(x(w)-width-side-size(4))/2;
        SetsArt.text(g,text,font,prefix.startsWith("Card")?SetsArt.CREAM:SetsArt.INK,start,y(top),width+1,y(h),false);
        SetsArt.paint(g,"Controls/Pocket Pin - 28",start+width+size(4),y(top)+(y(h)-side)/2,side,side);
    }

    private Rectangle faceBounds(int w,int h,boolean isAdmin) {
        int fw=size(isAdmin?170:152), fh=size(isAdmin?222:198);
        return new Rectangle((w-fw)/2,(h-fh)/2,fw,fh);
    }
    private final class CardTile extends JButton {
        President card;
        boolean slot,missing,emphasis;
        CardTile() {
            setOpaque(false);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setRolloverEnabled(true);
        }
        void bind(President value,boolean isSlot,boolean isMissing) {
            card=value; slot=isSlot; missing=isMissing;
            String hint=card==null ? "Open slot" : describe(card,slot
                    ? admin() ? missing ? "Missing" : "Owned" : "Remove from slot" : "Add one extra copy");
            setToolTipText(card == null ? null : hint);
            getAccessibleContext().setAccessibleName(hint);
        }
        @Override protected void paintComponent(Graphics graphics) {
            Graphics2D g=SetsArt.graphics(graphics);
            try {
                Rectangle r=faceBounds(getWidth(),getHeight(),slot && admin());
                SetsArt.paint(g,card==null?"Controls/Cards/Open slot":"Controls/Cards/Card mount",r.x,r.y,r.width,r.height);
                if (card==null) {
                    SetsArt.text(g,"+",title(32),SetsArt.CREAM,r.x,r.y+r.height/3,r.width,r.height/5,true);
                    SetsArt.text(g,"Open slot",title(23),SetsArt.CREAM,r.x,r.y+r.height/2,r.width,r.height/4,true);
                } else {
                    ImageIcon icon=faces.get(card.getImageURL(),Math.max(1,r.width-2),Math.max(1,r.height-2),missing,true);
                    if (icon!=null) {
                        if (missing) g.setComposite(AlphaComposite.SrcOver.derive(.57f));
                        icon.paintIcon(this,g,r.x+(r.width-icon.getIconWidth())/2,r.y+(r.height-icon.getIconHeight())/2);
                        g.setComposite(AlphaComposite.SrcOver);
                    } else {
                        // Some catalog entries have no image file. Keep those copies identifiable, too.
                        g.setColor(new Color(0xede3cb));
                        g.fillRect(r.x+1,r.y+1,r.width-2,r.height-2);
                        g.setColor(new Color(0x334755));
                        int band = r.height / 3;
                        g.fillRect(r.x+1,r.y+1,r.width-2,band);
                        SetsArt.text(g,card.getName(),title(23),SetsArt.CREAM,r.x+3,r.y,r.width-6,band,true);
                        SetsArt.text(g,String.format(Locale.US,"Rating %.2f",card.getAv()),body(18,true),
                                SetsArt.INK,r.x+3,r.y+band,r.width-6,r.height/3,true);
                    }
                    if (emphasis || slot && ButtonFocus.isHighlighted(this)) {
                        int rim=CampaignSetWorkspace.this.size(3);
                        SetsArt.paint(g,"Controls/Cards/Hover rim",r.x-rim,r.y-rim,r.width+2*rim,r.height+2*rim);
                    }
                }
            } finally { g.dispose(); }
        }
    }
}

