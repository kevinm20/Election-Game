package org.cis120.electiongame;

import java.awt.*;
import java.awt.event.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import javax.swing.*;
import javax.swing.event.PopupMenuEvent;
import javax.swing.event.PopupMenuListener;

/** Paged, live view of the campaign's permanent objective ledger. */
final class CampaignObjectivesPanel extends JPanel {
    private static final Color INK = new Color(0x40271d), MUTED = new Color(0x675446),
            CREAM = new Color(0xf9edcc), GREEN = new Color(0x2b453d);
    private static final int PER_PAGE = 4;
    private final DeckCaseArt art;
    private final CampaignObjectiveProgress progress;
    private final Runnable sound;
    private final Predicate<CampaignObjective> collect;
    private final List<CampaignObjective> ordered = new ArrayList<>();
    private final Control[] index = new Control[ObjectiveCategory.values().length];
    private final Row[] rows = new Row[PER_PAGE];
    private final Control sort, previous, next;
    private ObjectiveCategory chapter = ObjectiveCategory.CAREER_MILESTONES;
    private int page, completed, ready;
    private boolean closest;
    private JPopupMenu popup;
    private double scale;
    private int left, top;

    CampaignObjectivesPanel(DeckCaseArt art, CampaignObjectiveProgress progress, Runnable sound,
                            Predicate<CampaignObjective> collect) {
        super(null);
        this.art = art;
        this.progress = progress;
        this.sound = sound;
        this.collect = collect;
        setOpaque(false);
        getAccessibleContext().setAccessibleName("Permanent objectives");
        for (ObjectiveCategory c : ObjectiveCategory.values()) {
            Control b = new Control(c.title, "Categories", 378, 65);
            index[c.ordinal()] = b;
            b.addActionListener(e -> { sound.run(); chapter = c; page = 0; refresh(); });
            add(b);
        }
        sort = new Control("Book order", "Sort", 145, 36);
        sort.addActionListener(e -> { sound.run(); openSort(); });
        add(sort);
        for (int i = 0; i < rows.length; i++) {
            rows[i] = new Row();
            add(rows[i]);
        }
        for (ObjectiveCategory c : ObjectiveCategory.values()) {
            if (c.entries.stream().anyMatch(progress::rewardReady)) {
                chapter = c;
                break;
            }
        }
        previous = pageButton("‹", "Previous page", -1);
        next = pageButton("›", "Next page", 1);
        refresh();
    }

    private Control pageButton(String text, String name, int delta) {
        Control button = new Control(text, "Paging", 50, 36);
        button.getAccessibleContext().setAccessibleName(name);
        button.addActionListener(e -> {
            sound.run();
            page += delta;
            refresh();
            if (!button.isEnabled()) (delta > 0 ? previous : next).requestFocusInWindow();
        });
        add(button);
        return button;
    }

    private boolean complete(CampaignObjective o) { return progress.get(o) == o.getTarget(); }
    private int pages() { return (ordered.size() + PER_PAGE - 1) / PER_PAGE; }
    static String percent(int count, int target) {
        if (count == 0) return "0%";
        if (count >= target) return "100%";
        long rounded = Math.round(100.0 * count / target);
        return rounded == 0 ? "<1%" : Math.min(99, rounded) + "%";
    }

    private void refresh() {
        completed = 0;
        ready = 0;
        for (ObjectiveCategory c : ObjectiveCategory.values()) {
            int done = 0, pending = 0;
            for (CampaignObjective o : c.entries) if (complete(o)) {
                done++;
                if (progress.rewardReady(o)) pending++;
            }
            completed += done;
            ready += pending;
            Control button = index[c.ordinal()];
            button.setSelected(c == chapter);
            button.pending = pending;
            button.count = done + " / " + c.entries.size();
            String status = button.count + " complete" + (pending == 0 ? "" : ", " + pending + " ready to collect");
            button.getAccessibleContext().setAccessibleDescription(status);
            button.setToolTipText(pending == 0 ? null : pending + (pending == 1 ? " reward" : " rewards") + " ready to collect");
        }
        ordered.clear();
        ordered.addAll(chapter.entries);
        ordered.sort((a, b) -> {
            int byReward = Boolean.compare(progress.rewardReady(b), progress.rewardReady(a));
            if (byReward != 0) return byReward;
            int byClaim = Boolean.compare(progress.isRewardClaimed(a), progress.isRewardClaimed(b));
            if (byClaim != 0 || !closest) return byClaim;
            return Long.compare((long) progress.get(b) * a.getTarget(), (long) progress.get(a) * b.getTarget());
        });
        sort.setText(closest ? "Closest first" : "Book order");
        previous.setEnabled(page > 0);
        next.setEnabled(page + 1 < pages());
        for (int i = 0; i < PER_PAGE; i++) {
            int n = page * PER_PAGE + i;
            rows[i].showObjective(n < ordered.size() ? ordered.get(n) : null);
        }
        getAccessibleContext().setAccessibleDescription(chapter.title + ", page " + (page + 1) + " of " + pages()
                + ". " + completed + " of " + CampaignObjective.values().length + " complete. " + ready + " rewards ready.");
        revalidate();
        repaint();
    }

    @Override public Dimension getPreferredSize() { return new Dimension(240, 150); }
    private int px(double logical) { return (int) Math.round(logical * scale); }
    private void place(Component c, int x, int y, int w, int h) {
        c.setBounds(left + px(x), top + px(y), px(x+w) - px(x), px(y+h) - px(y));
    }

    @Override public void doLayout() {
        scale = Math.min(getWidth()/1840.0, getHeight()/742.0);
        left = (getWidth() - px(1754)) / 2;
        top = (getHeight() - px(682)) / 2;
        for (int i = 0; i < index.length; i++) place(index[i],48,173+69*i,378,65);
        place(sort,1543,52,145,36);
        for (int i = 0; i < PER_PAGE; i++) {
            int y = Math.round(i*113.75f), end = Math.round((i+1)*113.75f);
            place(rows[i],535,129+y,1153,end-y);
        }
        place(previous,1470,600,50,36);
        place(next,1638,600,50,36);
    }

    private static Graphics2D canvas(Graphics raw) {
        Graphics2D g = (Graphics2D) raw.create();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS,RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        return g;
    }

    private void image(Graphics g,String file,int x,int y,int w,int h) {
        g.drawImage(art.objectiveArt(file),x,y,w,h,null);
    }

    private static Font serif(int size) { return GameFonts.titleFont(size); }
    private static Font sans(int size) { return GameFonts.font(Font.PLAIN,size); }
    private static Font bold(int size) { return GameFonts.font(Font.BOLD,size); }
    private static void ink(Graphics2D g,String text,Font font,Color color,int x,int baseline) {
        g.setFont(font); g.setColor(color); g.drawString(text,x,baseline);
    }
    private static void right(Graphics2D g,String text,Font f,Color color,int x,int base) {
        ink(g,text,f,color,x-g.getFontMetrics(f).stringWidth(text),base);
    }
    private static void centered(Graphics2D g,String text,Font f,Color color,int width,int height) {
        FontMetrics fm = g.getFontMetrics(f);
        ink(g,text,f,color,(width-fm.stringWidth(text))/2,(height-fm.getHeight())/2+fm.getAscent());
    }
    private void meter(Graphics2D g,String family,int x,int y,int w,int h,int value,int target) {
        String path="Artwork/"+family+" meter ";
        image(g,path+"track",x,y,w,h);
        if(value>0) {
            Graphics2D fill=(Graphics2D)g.create();
            try {
                fill.clip(new java.awt.geom.Rectangle2D.Double(x+1,y+1,(w-2)*value/(double)target,h-2));
                image(fill,path+"fill",x+1,y+1,w-2,h-2);
            } finally {fill.dispose();}
        }
    }

    @Override protected void paintComponent(Graphics raw) {
        super.paintComponent(raw);
        art.paintCase(raw,getWidth(),getHeight());
        if(scale<=0)return;
        Graphics2D g=canvas(raw);
        try {
            g.translate(left,top);g.scale(scale,scale);
            image(g,"Artwork/Campaign register",0,0,1754,682);
            int total=CampaignObjective.values().length;
            ink(g,"Objective index",serif(44),CREAM,48,77);
            ink(g,completed+" of "+total+" complete",sans(25),CREAM,48,117);
            right(g,percent(completed,total),bold(25),CREAM,426,117);
            meter(g,"Index",48,133,378,12,completed,total);
            if(ready>0)ink(g,ready+(ready==1?" reward":" rewards")+" ready to collect",sans(20),CREAM,60,622);
            ink(g,chapter.title,serif(49),INK,535,74);
            ink(g,index[chapter.ordinal()].count.replace(" / "," of ")+" complete",sans(22),MUTED,535,105);
            right(g,"Sort",sans(22),INK,1534,77);
            g.setColor(MUTED);g.drawLine(535,126,1688,126);g.drawLine(535,128,1688,128);
            g.setColor(new Color(121,94,52,95));g.drawLine(535,584,1688,584);
            ink(g,(page*4+1)+"–"+Math.min((page+1)*4,ordered.size())+" of "+ordered.size()+" objectives",sans(22),MUTED,535,625);
            centeredAt(g,"Page "+(page+1)+" of "+pages(),sans(22),MUTED,1579,625);
        } finally {g.dispose();}
    }
    private static void centeredAt(Graphics2D g,String text,Font font,Color color,int x,int baseline){
        ink(g,text,font,color,x-g.getFontMetrics(font).stringWidth(text)/2,baseline);
    }

    private final class Control extends JButton {
        final String family;
        final int w,h;
        String count="";
        int pending;
        Control(String text,String family,int w,int h) {
            super(text);
            this.family=family;this.w=w;this.h=h;
            DeckCaseArt.plainButton(this);
            getInputMap().put(KeyStroke.getKeyStroke("ENTER"),"activate");
            getActionMap().put("activate",new AbstractAction(){
                @Override public void actionPerformed(ActionEvent e){doClick(0);}
            });
        }
        @Override protected void paintComponent(Graphics raw){
            Graphics2D g=canvas(raw);
            try {
                g.scale(getWidth()/(double)w,getHeight()/(double)h);
                String base="Controls/"+family+"/";
                boolean category=family.equals("Categories");
                ButtonModel m=getModel();
                String state=!isEnabled()?"disabled":m.isPressed()&&m.isArmed()?"pressed":m.isRollover()?"hover":"idle";
                String prefix=category?(isSelected()?"selected-":"unselected-"):"";
                image(g,base+prefix+state,0,0,w,h);
                if(ButtonFocus.isKeyboardFocused(this))image(g,base+"focus",0,0,w,h);
                if(m.isPressed()&&m.isArmed())g.translate(0,1);
                if(category){
                    Color c=isSelected()?INK:CREAM;
                    if (pending > 0) CampaignCollectionSpine.paintRewardDot(g, w-15, 12, 12);
                    ink(g,getText(),serif(29),c,15,43);right(g,count,bold(21),c,w-15,41);
                }else if(family.equals("Sort")){
                    ink(g,getText(),bold(22),INK,10,25);
                    image(g,base+((popup!=null&&popup.isVisible())?"caret-up":"caret-down"),125,13,14,9);
                }else{
                    boolean reward=family.equals("Reward");
                    centered(g,getText(),bold(reward?20:25),reward?CREAM:isEnabled()?INK:new Color(100,80,55,100),w,h);
                }
            }finally{g.dispose();}
        }
    }

    private void openSort(){
        if(popup!=null&&popup.isVisible()){popup.setVisible(false);return;}
        popup=new JPopupMenu(){
            @Override protected void paintComponent(Graphics g){image(g,"Controls/Sort/popup",0,0,getWidth(),getHeight());}
        };
        popup.setOpaque(false);
        popup.setBorder(BorderFactory.createEmptyBorder(px(6),px(5),px(6),px(5)));
        for(String label:new String[]{"Book order","Closest first"}){
            boolean chosen=label.equals(sort.getText());
            JMenuItem option=new JMenuItem(label){
                @Override protected void paintComponent(Graphics raw){
                    Graphics2D g=canvas(raw);
                    try {
                        g.scale(getWidth()/170.0,getHeight()/34.0);
                        if(chosen)image(g,"Controls/Sort/option-selected",0,0,170,34);
                        if(isArmed())image(g,"Controls/Sort/option-hover",0,0,170,34);
                        ink(g,label,bold(22),INK,10,24);
                        if(chosen)image(g,"Controls/Sort/option-check",148,10,15,14);
                    }finally{g.dispose();}
                }
            };
            option.setCursor(sort.getCursor());
            option.setPreferredSize(new Dimension(px(170),px(35)));
            option.addActionListener(e->{sound.run();closest=label.equals("Closest first");page=0;refresh();});
            popup.add(option);
        }
        popup.addPopupMenuListener(new PopupMenuListener(){
            public void popupMenuWillBecomeVisible(PopupMenuEvent e){sort.repaint();}
            public void popupMenuWillBecomeInvisible(PopupMenuEvent e){sort.repaint();sort.requestFocusInWindow();}
            public void popupMenuCanceled(PopupMenuEvent e){sort.repaint();}
        });
        popup.show(sort,sort.getWidth()-popup.getPreferredSize().width,sort.getHeight()+px(2));
        MenuSelectionManager.defaultManager().setSelectedPath(new MenuElement[]{
                popup,(JMenuItem)popup.getComponent(closest?1:0)});
    }

    private final class Row extends JPanel {
        CampaignObjective objective;
        final Control reward=new Control("Collect Reward","Reward",155,36);
        Row(){
            super(null);setOpaque(false);setFocusable(true);
            reward.addActionListener(e->{
                CampaignObjective o=objective;
                if(o!=null&&complete(o)&&!progress.isRewardClaimed(o)&&collect.test(o)){
                    refresh();requestFocusInWindow();
                }
            });
            add(reward);
        }
        void showObjective(CampaignObjective o){
            objective=o;setVisible(o!=null);
            if(o==null)return;
            boolean claimed=progress.isRewardClaimed(o);
            reward.setVisible(complete(o)&&!claimed);
            String amount=String.format(java.util.Locale.US, "%,d Political Capital", o.getRewardPC());
            reward.setToolTipText(amount);
            reward.getAccessibleContext().setAccessibleDescription(o.getName()+", "+amount);
            String extra=null;
            if(o==CampaignObjective.NINE_SEATS_ON_THE_COURT){
                Set<String> members=progress.getMembers(o.getId());
                if(!members.isEmpty())extra="Recorded justices: "+String.join(", ",members)+".";
            }
            String description=o.getDescription()+(extra==null?"":" "+extra)+" "+progress.get(o)+" / "+o.getTarget()+" ("+percent(progress.get(o),o.getTarget())+")."
                    +" Reward: "+amount+"."+(claimed?" Collected.":complete(o)?" Ready to collect.":"");
            getAccessibleContext().setAccessibleName(o.getName());
            getAccessibleContext().setAccessibleDescription(description);
            setToolTipText(extra==null ? null : "<html><body width='340'>"+PoliticalCapitalDisplay.htmlText(extra)+"</body></html>");
        }
        @Override public void doLayout(){
            reward.setBounds(getWidth()-px(155),getHeight()/2+px(10),px(155),px(36));
        }
        @Override protected void paintComponent(Graphics raw){
            if(objective==null||scale<=0)return;
            Graphics2D g=canvas(raw);
            try{
                g.scale(getWidth()/1153.0,getHeight()/114.0);
                g.setColor(new Color(121,94,52,90));g.drawLine(0,113,1153,113);
                if(isFocusOwner()){g.setColor(new Color(151,114,63));g.drawRoundRect(1,2,836,108,5,5);}
                Font name=serif(33);
                while(g.getFontMetrics(name).stringWidth(objective.getName())>831)name=name.deriveFont(name.getSize2D()-1);
                Font font=sans(24);List<String> lines=wrapped(g,objective.getDescription(),font);
                while(lines.size()*g.getFontMetrics(font).getHeight()>72 && font.getSize()>12){
                    font=font.deriveFont(font.getSize2D()-1);lines=wrapped(g,objective.getDescription(),font);
                }
                int lineStep=g.getFontMetrics(font).getHeight()-3;
                int nameBase=(114-(38+lineStep*lines.size()))/2+29;
                ink(g,objective.getName(),name,INK,0,nameBase);
                int base=nameBase+32;
                for(String line:lines){ink(g,line,font,new Color(0x44392f),0,base);base+=lineStep;}
                int value=progress.get(objective),target=objective.getTarget();
                boolean claimed=progress.isRewardClaimed(objective);
                int barY=!complete(objective)?66:claimed?51:45;
                ink(g,value+" / "+target,bold(24),INK,865,barY-9);
                right(g,percent(value,target),bold(28),GREEN,1153,barY-9);
                meter(g,"Objective",865,barY,288,16,value,target);
                int rewardBase = complete(objective) ? 93 : 106;
                String digits = String.format(java.util.Locale.US, "%,d", objective.getRewardPC());
                Font amountFont = bold(23);
                ImageIcon pin = PoliticalCapitalDisplay.iconAtDiameter(22);
                ink(g, pin == null ? digits + " PC" : digits, amountFont, INK, 865, rewardBase);
                if (pin != null) pin.paintIcon(this, g, 870 + g.getFontMetrics(amountFont).stringWidth(digits), rewardBase - 19);
                if(claimed)right(g,"Collected",bold(18),GREEN,1153,barY+40);
            }finally{g.dispose();}
        }
    }

    private static List<String> wrapped(Graphics2D g,String text,Font font){
        List<String> lines=new ArrayList<>();String line="";
        FontMetrics metrics=g.getFontMetrics(font);
        for(String word:text.split(" ")){
            String extended=line.isEmpty()?word:line+" "+word;
            if(!line.isEmpty()&&metrics.stringWidth(extended)>790){lines.add(line);line=word;}
            else line=extended;
        }
        lines.add(line);return lines;
    }
}
