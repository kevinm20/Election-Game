package org.cis120.electiongame;

import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.List;
import java.util.function.Consumer;
import javax.swing.*;

/** The manager's deskbook and its scrollable index of published editions. */
final class CampaignCareerView extends JPanel {
    private static final Color INK = new Color(0x253c36), GREEN = new Color(0x254a3e),
            MUTED = new Color(0x655440), RULE = new Color(0xae9874), CREAM = new Color(0xfff1d9);
    private static final String[] WINDOWS = {"Career", "Last 10 matches", "Last 25 matches", "Last 50 matches", "Custom"};
    private final CampaignCareerRecord record;
    private final DeckCaseArt art;
    private final CollectionAlbumArt menuArt;
    private final Consumer<CampaignCareerRecord.Match> read;
    private final Map<JComponent,Rectangle> positions = new LinkedHashMap<>();
    private final JButton overview, archive, mode, window, readEdition;
    private final JButton[] modeRows = new JButton[3];
    private final JButton rivalLink, streakLink;
    private final JTextField custom = new JTextField("40");
    private final DefaultListModel<CampaignCareerRecord.Match> issues = new DefaultListModel<>();
    private final JList<CampaignCareerRecord.Match> list = new JList<>(issues);
    private final JScrollPane scroll = new JScrollPane(list);
    private final SimpleDateFormat date = new SimpleDateFormat("MMM d, yyyy", Locale.US);
    private final SimpleDateFormat time = new SimpleDateFormat("h:mm a", Locale.US);
    private CampaignCareerRecord.Sample sample;
    private String filter = CampaignCareerRecord.ALL, period = WINDOWS[0], rival;
    private int customLimit = 40;
    private boolean inArchive;
    private double scale = 1, ox, oy;

    CampaignCareerView(CampaignCareerRecord record, DeckCaseArt art, CollectionAlbumArt menuArt,
            Runnable back, Consumer<CampaignCareerRecord.Match> read) {
        super(null);
        this.record = record; this.art = art; this.menuArt = menuArt; this.read = read;
        getAccessibleContext().setAccessibleName("Career Record");
        setOpaque(false);
        CampaignPageKeys.install(this, direction -> {
            boolean showArchive = direction > 0;
            if (showArchive != inArchive) tab(showArchive);
        });
        JButton leave = walnut("Back", back);
        place(leave,1670,275,141,50);
        overview = surfaceButton("Career Overview",true,() -> tab(false));
        archive = surfaceButton("Chronicle Archive",true,() -> tab(true));
        mode = surfaceButton(filter,false,() -> pickMode());
        window = surfaceButton(period,false,() -> pickWindow());
        place(overview,99,350,246,48); place(archive,355,350,276,48);
        place(mode,1100,352,314,45); place(window,1438,352,372,45);
        place(custom,1620,352,88,45);
        custom.setHorizontalAlignment(JTextField.CENTER);
        custom.setBorder(BorderFactory.createEmptyBorder()); custom.setOpaque(false); custom.setForeground(INK);
        custom.getAccessibleContext().setAccessibleName("Custom match count");
        custom.addActionListener(e -> commitNumber());
        custom.addFocusListener(new FocusAdapter(){ @Override public void focusLost(FocusEvent e){commitNumber();} });

        for (int i=0;i<modeRows.length;i++) {
            final String key=CampaignCareerRecord.MODES[i];
            modeRows[i]=hit(key+" matches",() -> {
                if (CampaignCareerRecord.ALL.equals(filter)) filter = "Tournament".equals(key) ? "Tournaments" : key;
                rival=null; tab(true);
            });
            place(modeRows[i],150,648+44*i,750,44);
        }
        streakLink=hit("Overall win streak",() -> {
            if(record.streak==0)return;
            filter=CampaignCareerRecord.ALL; period="Custom"; customLimit=record.streak;
            custom.setText(Integer.toString(customLimit)); rival=null; tab(true);
        });
        place(streakLink,150,793,750,47);
        rivalLink=hit("Matches against biggest nemesis",() -> {rival=sample.nemesis; tab(true);});
        place(rivalLink,150,858,389,159);
        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        list.setOpaque(false); list.setBorder(null);
        list.getAccessibleContext().setAccessibleName("Chronicle editions, newest first");
        list.setCellRenderer((owner,item,index,selected,focus) -> new IssueRow(item,selected,focus));
        scroll.setOpaque(false); scroll.getViewport().setOpaque(false);
        scroll.setBorder(null); scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.getVerticalScrollBar().setUI(new GameScrollBarUI(275));
        place(scroll,129,583,1660,357);
        readEdition=walnut("Read Edition",this::openSelected);
        place(readEdition,1563,971,224,57);
        list.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER,0),"read");
        list.getActionMap().put("read",new AbstractAction(){ public void actionPerformed(ActionEvent e){openSelected();} });
        list.addListSelectionListener(e -> readEdition.setEnabled(list.getSelectedIndex()>=0));
        scroll.getViewport().addChangeListener(e -> repaint());
        refresh();
    }

    private void openSelected() {
        CampaignCareerRecord.Match match=list.getSelectedValue();
        if(match!=null) read.accept(match);
    }
    void focusArchive() {
        list.requestFocusInWindow();
    }

    private static JButton walnut(String label,Runnable action) {
        JButton b=MatchedWalnutArt.action(label,224,57);
        b.addActionListener(e -> action.run()); return b;
    }
    private JButton hit(String label,Runnable action) {
        JButton b=new JButton(); DeckCaseArt.plainButton(b);
        b.getAccessibleContext().setAccessibleName(label); b.addActionListener(e->action.run()); return b;
    }
    private JButton surfaceButton(String text,boolean tab,Runnable action) {
        JButton b=new JButton(text) {
            @Override protected void paintComponent(Graphics raw) {
                Graphics2D g=(Graphics2D)raw.create();
                try {
                    quality(g);
                    boolean hot=ButtonFocus.isHighlighted(this), down=getModel().isPressed();
                    String path;
                    if(tab) path="files/active-deck/Header/Tab - "+(isSelected() ?
                            down?"Selected pressed":hot?"Selected hover":"Selected":hot&&!down?"Hover":"Pressed")+".png";
                    else path="files/album-index/Controls/Toolbar/Select - "+(down?"pressed":hot?"hover":"idle")+".png";
                    if (tab && !isSelected() && hot && !down) {
                        g.setColor(new Color(0xdbe4ce));
                        g.fillRoundRect(1,1,getWidth()-2,getHeight()-2,8,8);
                    }
                    picture(g,path,0,0,getWidth(),getHeight());
                    Font f=GameFonts.font(Font.BOLD,Math.max(10,(int)(26*scale)));
                    label(g,getText(),tab&&!down&&(isSelected()||hot)?INK:CREAM,f,tab?getWidth()/2:(int)(16*scale),
                            getHeight()/2,tab?0:-1,getWidth()-(int)((tab?18:44)*scale));

                } finally {g.dispose();}
            }
        };
        DeckCaseArt.plainButton(b); b.addActionListener(e->action.run()); return b;
    }
    private void choose(JButton anchor,String[] values,String selected,Consumer<String> action) {
        JPopupMenu choices=menuArt.menu(Arrays.asList(values),selected,action,(float)Math.max(14,23*scale));
        choices.show(anchor,0,anchor.getHeight());
    }
    private void pickMode(){choose(mode,CampaignCareerRecord.FILTERS,filter,v->{filter=v;rival=null;refresh();});}
    private void pickWindow(){choose(window,WINDOWS,period,v->{period=v;rival=null;refresh();if("Custom".equals(v)){custom.requestFocusInWindow();custom.selectAll();}});}
    private void commitNumber() {
        if(!"Custom".equals(period))return;
        try {
            int n=Integer.parseInt(custom.getText().trim());
            if(n<=0)throw new NumberFormatException();
            if(n!=customLimit){customLimit=n;refresh();}
        } catch(NumberFormatException ex){Toolkit.getDefaultToolkit().beep();}
        custom.setText(String.valueOf(customLimit));
    }
    private int limit() {
        if(period.equals(WINDOWS[1]))return 10;
        if(period.equals(WINDOWS[2]))return 25;
        if(period.equals(WINDOWS[3]))return 50;
        return period.equals("Custom")?customLimit:0;
    }
    private void tab(boolean log){inArchive=log;if(!log)rival=null;refresh();}
    private void refresh() {
        CampaignCareerRecord.Match selected=list.getSelectedValue();
        sample=record.select(filter,limit());
        issues.clear();
        for (CampaignCareerRecord.Match m : sample.rows) {
            if(rival==null || faced(m,rival)) issues.addElement(m);
        }
        if(!issues.isEmpty()){int i=issues.indexOf(selected);list.setSelectedIndex(Math.max(0,i));list.ensureIndexIsVisible(Math.max(0,i));}
        overview.setSelected(!inArchive);archive.setSelected(inArchive);
        mode.setText(filter);window.setText(period);
        mode.getAccessibleContext().setAccessibleName("Mode: "+filter);
        window.getAccessibleContext().setAccessibleName("Time window: "+period);
        custom.setVisible("Custom".equals(period));
        scroll.setVisible(inArchive&&!issues.isEmpty());readEdition.setVisible(inArchive);
        readEdition.setEnabled(list.getSelectedIndex()>=0);
        for(int i=0;i<3;i++) modeRows[i].setVisible(!inArchive&&sample.byMode.get(CampaignCareerRecord.MODES[i]).played()>0);
        rivalLink.setVisible(!inArchive&&sample.nemesis!=null);
        streakLink.setVisible(!inArchive&&record.streak>0);
        streakLink.setToolTipText("Best recorded overall win streak: "+record.bestStreak);
        getAccessibleContext().setAccessibleDescription((inArchive?"Chronicle Archive":"Career Overview")+" · "+
                filter+" · "+period+" · "+sample.overall.wins+" wins, "+sample.overall.losses+" losses, "+sample.roundCount+" recorded elections");
        doLayout();revalidate();repaint();
    }
    private static boolean faced(CampaignCareerRecord.Match m,String name) {
        for(Object raw:m.rounds){
            List<?> cards=HistoryJson.list(HistoryJson.object(raw).get("opponentCards"));
            if(!cards.isEmpty()&&name.equals(cards.get(0)))return true;
        }
        return false;
    }
    private void place(JComponent c,int x,int y,int width,int height) {
        positions.put(c,new Rectangle(x,y,width,height));add(c);
    }
    @Override public void doLayout() {
        scale=Math.max(.01,Math.min(getWidth()/1888.0,getHeight()/833.0));
        ox=(getWidth()-1888*scale)/2-16*scale;oy=(getHeight()-833*scale)/2-253*scale;
        positions.forEach((c,r)->{
            int width=c==window&&custom.isVisible()?171:r.width;
            int x=(int)Math.round(ox+scale*r.x),y=(int)Math.round(oy+scale*r.y);
            int w=(int)Math.round(ox+scale*(r.x+width))-x,h=(int)Math.round(oy+scale*(r.y+r.height))-y;
            c.setBounds(x,y,w,h);
            if(c==readEdition||c instanceof JButton&&"Back".equals(((JButton)c).getText()))
                if(c.getPreferredSize().width!=w||c.getPreferredSize().height!=h)c.setPreferredSize(new Dimension(w,h));
        });
        custom.setFont(body((int)Math.max(11,25*scale),true));list.setFixedCellHeight(Math.max(18,(int)Math.round(51*scale)));
        scroll.getVerticalScrollBar().setPreferredSize(new Dimension(Math.max(11,(int)Math.round(20*scale)),1));
    }
    private static Font body(int px,boolean bold){return GameFonts.font(bold?Font.BOLD:Font.PLAIN,px);}
    private static void quality(Graphics2D g){
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
    }
    private void picture(Graphics2D g,String path,int x,int y,int w,int h){
        BufferedImage image=art.loadArtwork(path);if(image!=null)g.drawImage(image,x,y,w,h,null);
    }
    private static void label(Graphics2D g,String text,Color ink,Font font,int x,int cy,int align,int room) {
        if(text.isEmpty()||room<=0)return;
        FontMetrics fm=g.getFontMetrics(font);
        if(fm.stringWidth(text)>room) {
            float sz=Math.max(font.getSize2D()*.8f,font.getSize2D()*room/fm.stringWidth(text));
            font=font.deriveFont(sz);fm=g.getFontMetrics(font);
            if(fm.stringWidth(text)>room){
                int n=text.length();while(n>0&&fm.stringWidth(text.substring(0,n)+"…")>room)n=text.offsetByCodePoints(n,-1);
                text=text.substring(0,n)+"…";
            }
        }
        int width=fm.stringWidth(text);
        g.setColor(ink);g.setFont(font);g.drawString(text,align<0?x:align==0?x-width/2:x-width,cy+(fm.getAscent()-fm.getDescent())/2);
    }
    private static void line(Graphics2D g,int x,int y,int end){g.setColor(RULE);g.drawLine(x,y,end,y);}
    @Override protected void paintComponent(Graphics raw){
        super.paintComponent(raw);if(sample==null)return;
        Graphics2D g=(Graphics2D)raw.create();
        try {
            quality(g);g.translate(ox,oy);g.scale(scale,scale);
            picture(g,"files/career-record/Career Record illuminated header.png",99,267,900,75);
            label(g,"Mode",INK,body(23,true),1103,335,-1,310);
            label(g,"Time window",INK,body(23,true),1441,335,-1,370);
            if(custom.isVisible()){
                picture(g,"files/matched-walnut/forms/input.png",1620,352,88,45);
                label(g,"matches",INK,body(23,false),1721,374,-1,95);
            }
            g.translate(64,406);
            picture(g,inArchive?"files/career-record/Archive register sheet.png":"files/album-index/Ledger/Open cream album.png",0,0,1792,654);
            if(inArchive)paintArchive(g);else paintOverview(g);
        }finally{g.dispose();}
    }
    private void paintOverview(Graphics2D g) {
        CampaignCareerRecord.Standing total=sample.overall;
        label(g,"Match record",INK,GameFonts.titleFont(45),86,81,-1,550);
        label(g,total.played()+(total.played()==1?" match":" matches"),MUTED,body(24,false),832,84,1,200);line(g,86,116,835);
        label(g,total.wins+"–"+total.losses,GREEN,GameFonts.titleFont(77),85,166,-1,510);
        label(g,CampaignCareerRecord.percent(total.wins,total.played())+" wins",GREEN,body(34,true),832,169,1,295);
        String[] titles={"MODE","W–L","WIN %","MATCH EARNINGS"};int[] xx={86,475,622,801};
        for(int i=0;i<4;i++)label(g,titles[i],MUTED,body(19,true),xx[i],226,i==0?-1:1,175);
        ImageIcon pin=PoliticalCapitalDisplay.iconAtDiameter(23);if(pin!=null)pin.paintIcon(this,g,808,215);
        line(g,86,245,835);
        for(int i=0;i<3;i++) {
            String key=CampaignCareerRecord.MODES[i];CampaignCareerRecord.Standing row=sample.byMode.get(key);
            boolean active=CampaignCareerRecord.ALL.equals(filter)||filter.equals(key)||filter.equals("Tournaments")&&key.equals("Tournament")||
                    filter.endsWith("Quick Play")&&key.equals("Quick Play");
            int y=265+i*44;
            label(g,i==2?"Tournaments":key,active?INK:MUTED,body(27,true),86,y,-1,251);
            label(g,active?row.wins+"–"+row.losses:"—",INK,body(26,true),475,y,1,142);
            label(g,active?CampaignCareerRecord.percent(row.wins,row.played()):"—",INK,body(25,false),622,y,1,130);
            String money=!active||row.unknownPC&&row.earnings==0?"—":String.format(Locale.US,"%,d",row.earnings)+(row.unknownPC?" known":"");
            label(g,money,INK,body(25,false),829,y,1,186);line(g,86,y+23,835);
        }
        if(record.streak>=3)picture(g,"files/career-record/Streak flame.png",86,400,24,24);
        label(g,"Overall win streak",INK,body(26,true),121,412,-1,320);
        label(g,record.streak+" in a row · Best "+record.bestStreak,new Color(0x913f31),body(24,true),832,412,1,355);
        line(g,86,436,835);
        paintNemesisAndPolicies(g);
        label(g,"How you play",INK,GameFonts.titleFont(45),948,81,-1,730);
        label(g,sample.coveredMatches+" of "+total.played()+(total.played()==1?" match":" matches")+" with round details · "+sample.roundCount+(sample.roundCount==1?" round":" rounds"),MUTED,body(24,false),948,130,-1,750);
        line(g,947,156,1699);
        label(g,"ELECTION FACTOR",MUTED,body(20,true),948,197,-1,376);
        label(g,"HITS / CHANCES",MUTED,body(20,true),1482,197,1,215);
        label(g,"HIT RATE",MUTED,body(20,true),1689,197,1,180);
        for(int i=0;i<CampaignCareerRecord.FACTORS.length;i++){
            int y=i==6?527:246+44*i;
            int chances=sample.roundCount*(i==5?2:1);
            int hits=sample.hits[i];
            Font font=body(28,i==6);line(g,947,y-18,1699);
            label(g,CampaignCareerRecord.FACTORS[i],INK,font,948,y,-1,390);
            label(g,chances==0?"—":hits+" / "+chances,INK,font,1482,y,1,208);
            label(g,CampaignCareerRecord.percent(hits,chances),GREEN,body(28,true),1689,y,1,183);
        }
        line(g,947,550,1699);
        String note=sample.limitedOrder?"Recent window includes identified historical matches only.":
                sample.ties+" rounds tied on key attributes. Side issues count each printed slot.";
        label(g,note,MUTED,body(21,false),948,579,-1,752);
    }
    private void paintNemesisAndPolicies(Graphics2D g) {
        int[] rival = sample.rivals.get(sample.nemesis);
        int textX = rival == null ? 86 : 211;
        int textWidth = 474 - textX;
        if (rival != null) {
            President card = record.candidates.get(sample.nemesis);
            art.paintFace(g,this,card,86,446,114,150);
        }
        label(g,"Biggest nemesis",MUTED,body(23,true),textX,467,-1,textWidth);
        label(g,rival == null ? "No nemesis yet" : sample.nemesis,GREEN,GameFonts.titleFont(33),textX,512,-1,textWidth);
        if (rival == null) {
            label(g,"After three round losses to one candidate.",INK,body(23,false),textX,569,-1,textWidth);
        } else {
            label(g,rival[1]+" round losses",INK,body(24,false),textX,552,-1,textWidth);
            label(g,"in "+rival[0]+" meetings",MUTED,body(22,false),textX,581,-1,textWidth);
        }
        g.setColor(RULE);
        g.drawLine(488,454,488,592);
        label(g,"Most-played policies",MUTED,body(23,true),510,467,-1,325);
        if (sample.topPolicies.isEmpty()) {
            label(g,"No recorded plays yet",INK,body(23,false),510,532,-1,325);
            return;
        }
        for (int i=0; i<sample.topPolicies.size(); i++) {
            Map.Entry<String,Integer> policy=sample.topPolicies.get(i);
            int y=509+35*i;
            label(g,policy.getKey(),INK,body(24,false),510,y,-1,264);
            label(g,"×"+policy.getValue(),GREEN,body(24,true),832,y,1,53);
        }
    }

    private void paintArchive(Graphics2D g) {
        label(g,"Chronicle Archive",INK,GameFonts.titleFont(43),76,97,-1,685);
        label(g,(rival==null?"":rival+" · ")+issues.size()+" editions · Newest first",MUTED,body(23,false),1712,98,1,840);
        line(g,65,127,1725);line(g,65,131,1725);
        int[] xs={82,334,798,950,1057};String[] heads={"DATE","MODE / EVENT","RESULT","SCORE","HEADLINE"};
        for(int i=0;i<5;i++)label(g,heads[i],MUTED,body(21,true),xs[i],155,-1,300);
        line(g,65,176,1725);line(g,65,552,1725);
        if(issues.isEmpty()){
            boolean fresh=record.matches.isEmpty()&&CampaignCareerRecord.ALL.equals(filter)&&limit()==0;
            label(g,fresh?"No editions filed yet":"No editions match these filters",INK,GameFonts.titleFont(36),896,314,0,1400);
            label(g,fresh?"Your first played campaign match will appear here.":"Choose another mode or time window.",MUTED,body(24,false),896,354,0,1300);
        }else{
            int low=Math.max(0,list.getFirstVisibleIndex()),high=Math.max(low,list.getLastVisibleIndex());
            label(g,(low+1)+"–"+(high+1)+" of "+issues.size()+" editions",MUTED,body(23,false),82,589,-1,960);
        }
    }
    private final class IssueRow extends JComponent implements javax.accessibility.Accessible {
        private final CampaignCareerRecord.Match match;
        private final boolean selected,focus;
        IssueRow(CampaignCareerRecord.Match match,boolean selected,boolean focus){
            this.match=match;this.selected=selected;this.focus=focus;
            getAccessibleContext().setAccessibleName(match.event()+" "+match.stage()+", "+match.result()+", "+match.scoreText()+", "+match.headline());
        }
        @Override public javax.accessibility.AccessibleContext getAccessibleContext(){
            if(accessibleContext==null)accessibleContext=new AccessibleJComponent(){};
            return accessibleContext;
        }
        @Override protected void paintComponent(Graphics raw) {
            Graphics2D g=(Graphics2D)raw.create();
            try{
                quality(g);g.scale(scale,scale);
                if(selected){g.setColor(new Color(69,99,80,36));g.fillRect(0,1,1650,50);g.setColor(GREEN);g.fillRect(0,1,focus?6:4,50);}
                Date stamp=new Date(match.time);String stage=match.stage();
                label(g,match.time>0?date.format(stamp):"—",INK,body(24,false),17,17,-1,235);
                if(match.time>0)label(g,time.format(stamp),MUTED,body(18,false),17,38,-1,235);
                label(g,match.event(),INK,body(24,true),269,stage.isEmpty()?25:17,-1,451);
                label(g,stage,MUTED,body(18,false),269,38,-1,451);
                label(g,match.result(),match.won()?GREEN:new Color(0x823e32),body(24,true),733,25,-1,135);
                label(g,match.scoreText(),INK,body(25,false),885,25,-1,93);
                label(g,match.headline(),INK,GameFonts.titleFont(27),992,25,-1,625);line(g,0,50,1630);
            }finally{g.dispose();}
        }
    }
}
