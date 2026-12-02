package org.cis120.electiongame;

import java.awt.*;
import java.awt.font.TextLayout;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.net.URL;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.Function;
import javax.imageio.ImageIO;
import javax.swing.*;

/** Registered artwork and live letterpress for the Campaign Chronicle front page. */
final class CampaignNewspaper extends JPanel {
    private static final int WIDTH=1220, BASE_HEIGHT=509;
    private static final Color INK=new Color(0x262019), RULE=new Color(0xa99a83),
            GOLD=new Color(0x865c18), RED=new Color(0x742e22);
    private static final Map<String,BufferedImage> art=new HashMap<>();
    private final MatchEdition edition;
    private final BiFunction<Integer, Integer, ImageIcon> cardFace;
    private final Function<String,URL> resources;
    private final JButton back,forward,more,rewards;
    private final List<ReturnRow> rows = new ArrayList<>();
    private final int returnsHeight;
    private final String earningsText;
    private final int cardHeight, cardWidth;
    private final List<String> cardNameLines, cardCaptionLines;
    private final List<String> progressionLines, deckLines;
    private List<String> objectiveLines;
    private boolean expanded;
    private final int divider, tableBottom, footer;
    private int actionY, logicalHeight;
    private final int earningsHeight;
    private static final Font NAME=GameFonts.titleFont(17), POLICY=GameFonts.font(Font.PLAIN,14),
            SMALL=GameFonts.font(Font.BOLD,12), DECK=GameFonts.titleFont(16).deriveFont(Font.ITALIC);

    CampaignNewspaper(MatchEdition edition, CampaignImageCache cards, Function<String,URL> resources,
            JButton back, JButton forward, JButton more, JButton rewards) {
        this(edition, (w, h) -> cards.getFitted(edition.decidingCard.getImageURL(), w, h),
                resources, back, forward, more, rewards);
    }

    CampaignNewspaper(MatchEdition edition, BiFunction<Integer, Integer, ImageIcon> cardFace,
            Function<String,URL> resources, JButton back, JButton forward, JButton more, JButton rewards) {
        super(null);
        this.edition=edition;
        this.cardFace=cardFace;
        this.resources=resources;
        this.back=back;
        this.forward=forward;
        this.more=more;
        this.rewards=rewards;
        for (JButton button : new JButton[]{back,forward,more,rewards}) if (button!=null) add(button);
        setOpaque(false);
        deckLines=wrap(edition.subhead, DECK,731);
        divider=Math.max(edition.isClassic() ? 165 : 155,127+18*deckLines.size()+6);
        int minRowTotal = 0;
        for (ObjectiveRound round : edition.rounds) {
            ReturnRow row = new ReturnRow(round);
            rows.add(row);
            minRowTotal += row.height;
        }
        returnsHeight = minRowTotal;
        earningsText = edition.knownEarnings() ? String.format(Locale.US, "%,d", edition.pc) : "—";
        earningsHeight=edition.awards.isEmpty()?80:Math.max(108,90+edition.awards.size()*18);
        if (edition.isClassic()) {
            // Extend the returns through the former campaign footer, with the rematch below the portrait.
            tableBottom = Math.max(divider + 308, divider + 58 + minRowTotal);
            cardHeight = Math.min(202, tableBottom - divider - 104);
        } else {
            tableBottom=edition.rounds.isEmpty() ? divider+earningsHeight+15 : Math.max(403,divider+58+minRowTotal);
            int noticeTop = tableBottom + 3 - earningsHeight;
            cardHeight = Math.min(142, noticeTop - (divider + 7) - 9);
        }
        cardWidth = (int) Math.round(cardHeight * .75);
        if (edition.decidingCard != null) {
            int textWidth = 1136 - (796 + cardWidth + 16);
            cardNameLines = wrap(edition.decidingCard.getName(), cardNameFont(), textWidth);
            int year = edition.last.election.getYear();
            int points = edition.last.won ? edition.last.playerScore : edition.last.opponentScore;
            boolean tied = edition.last.playerScore == edition.last.opponentScore;
            String caption = edition.isClassic() && tied ? "Wins the " + year + " tiebreak at "
                    + points + "\u2013" + points + "." : points + " points in the " + year + " decider.";
            cardCaptionLines = wrap(caption, DECK, textWidth);
        } else {
            cardNameLines = cardCaptionLines = java.util.Collections.emptyList();
        }
        footer=tableBottom+15;
        progressionLines=wrap(edition.consequence,GameFonts.titleFont(16),edition.showsCampaignRecord()?849:1052);
        layoutFooter();
        if(more!=null) more.addActionListener(e -> {
            expanded=!expanded;
            layoutFooter();
            revalidate();
            repaint();
        });
        getAccessibleContext().setAccessibleName("The Campaign Chronicle \u2014 "+edition.headline);
        StringBuilder description=new StringBuilder(edition.masthead+" \u00b7 "+edition.eventLine+". "+edition.subhead
                +" "+edition.playerName+" "+edition.score()+" "+edition.opponentName+". ");
        for(ObjectiveRound r:edition.rounds) {
            description.append(r.election.getYear()).append(": ").append(r.player.getName()).append(", ")
                    .append(policies(r,true)).append(", ").append(r.playerScore).append(" to ").append(r.opponentScore)
                    .append(", ").append(r.opponent.getName()).append(", ").append(policies(r,false))
                    .append(". ").append(r.won ? edition.playerName : edition.opponentName)
                    .append(r.playerScore == r.opponentScore ? " wins the tiebreak. " : " wins. ");
        }
        if (edition.isClassic()) {
            if (edition.decidingCard != null) description.append("Deciding card: ")
                    .append(edition.decidingCard.getName()).append(". ").append(String.join(" ", cardCaptionLines));
        } else {
            description.append(edition.consequence).append(" \u00b7 ").append(edition.knownEarnings() ? Long.toString(edition.pc) : "Unknown").append(" Political Capital \u00b7 ")
                    .append(String.join(", ",edition.awards)).append(" \u00b7 ").append(String.join(", ",edition.objectives));
        }
        getAccessibleContext().setAccessibleDescription(description.toString());
    }

    private Font cardNameFont() {
        return edition.isClassic() ? GameFonts.titleFont(22) : NAME;
    }

    private void layoutFooter() {
        if (edition.isClassic()) {
            actionY = tableBottom - 63;
            logicalHeight = Math.max(BASE_HEIGHT, tableBottom + 36);
            return;
        }
        int count=edition.objectives.size();
        int visible=expanded ? count : Math.min(5,count);
        objectiveLines=wrap(String.join("   \u00b7   ",edition.objectives.subList(0,visible)),GameFonts.titleFont(16),more==null?918:815);
        if(more!=null) more.setText(expanded ? "Show less" : "+"+(count-5)+" more");
        int minAction=edition.rounds.isEmpty() ? 0 : 466;
        actionY=Math.max(minAction,footer+15+objectiveLines.size()*19+progressionLines.size()*18+6);
        logicalHeight=actionY+43;
    }

    private static String policies(ObjectiveRound round,boolean player) {
        Policy a=player?round.firstPolicy:round.firstOpponentPolicy, b=player?round.secondPolicy:round.secondOpponentPolicy;
        if (a==null) return b==null?"":b.getName();
        return b==null?a.getName():a.getName()+" \u00b7 "+b.getName();
    }
    /** The printed columns have fixed page widths even when the whole sheet is scaled. */
    private final class ReturnRow {
        final ObjectiveRound round;
        final List<String> playerName, opponentName, playerPolicies, opponentPolicies;
        final int height;

        ReturnRow(ObjectiveRound round) {
            this.round = round;
            playerName = wrap(round.player.getName(), NAME, 238);
            opponentName = wrap(round.opponent.getName(), NAME, 248);
            playerPolicies = wrap(policies(round, true), POLICY, 238);
            opponentPolicies = wrap(policies(round, false), POLICY, 248);
            height = 18 * Math.max(playerName.size(), opponentName.size())
                    + 15 * Math.max(playerPolicies.size(), opponentPolicies.size()) + 5;
        }
    }

    private List<String> wrap(String text,Font font,int width) {
        List<String> lines=new ArrayList<>();
        FontMetrics metrics=getFontMetrics(font);
        String line="";
        for(String word:text.split(" +")) {
            if (!line.isEmpty() && metrics.stringWidth(line+" "+word)>width) {
                lines.add(line); line=word;
            } else line=line.isEmpty()?word:line+" "+word;
        }
        if(!line.isEmpty()) lines.add(line);
        return lines;
    }
    private static String slug(String text) {
        return text.toLowerCase(Locale.ROOT).replace("!","").replace(' ','-');
    }
    private BufferedImage image(String name) {
        if(!art.containsKey(name)) {
            BufferedImage img=null;
            URL url=resources.apply("files/match-newspaper/"+name+".png");
            try { if(url!=null) img=ImageIO.read(url); }
            catch(IOException ex) { System.err.println("Could not read newspaper art "+name+": "+ex); }
            art.put(name,img);
        }
        return art.get(name);
    }
    private void picture(Graphics2D g,String name,int x,int y,int w,int h) {
        BufferedImage img=image(name);
        if(img!=null) g.drawImage(img,x,y,w,h,null);
    }
    private void lettering(Graphics2D g,String prefix,String text,int anchor,int y,int align) {
        BufferedImage img=image("ink/"+prefix+"-"+slug(text));
        if(img==null) {
            print(g,text,GameFonts.titleFont(prefix.equals("headline")?43:20),anchor,y,620,align);
            return;
        }
        int w=img.getWidth()/2,h=img.getHeight()/2;
        g.drawImage(img,anchor-align*w/2,y-1,w,h,null);
    }
    private static void print(Graphics2D g,String text,Font font,int anchor,int y,int width,int align) {
        if(text.isEmpty())return;
        FontMetrics fm=g.getFontMetrics(font);
        int measured = fm.stringWidth(text);
        if(measured>width) {
            font=font.deriveFont(Math.max(1f,font.getSize2D()*width/measured));
            fm=g.getFontMetrics(font);
            measured = fm.stringWidth(text);
        }
        g.setFont(font);
        g.drawString(text,anchor-align*measured/2,y+fm.getAscent());
    }
    private static void lines(Graphics2D g,List<String> lines,Font font,int anchor,int y,int width,int pitch,int align) {
        for(String s:lines) {print(g,s,font,anchor,y,width,align); y+=pitch;}
    }
    private static void rule(Graphics2D g,int left,int right,int y) {
        g.setColor(RULE);g.drawLine(left,y,right,y);g.setColor(INK);
    }
    private static void diamond(Graphics2D g,int x,int y) {
        g.setColor(GOLD);g.fillPolygon(new int[]{x,x+4,x,x-4},new int[]{y-4,y,y+4,y},4);g.setColor(INK);
    }
    private double scale() {
        return Math.min(getWidth()/(double)WIDTH,getHeight()/(double)logicalHeight);
    }
    @Override public Dimension getPreferredSize() {
        if (edition.isClassic()) return new Dimension(WIDTH,logicalHeight);
        JViewport viewport=(JViewport)SwingUtilities.getAncestorOfClass(JViewport.class,this);
        int w=viewport==null?WIDTH:viewport.getExtentSize().width;
        return new Dimension(1,(int)Math.ceil(Math.min(.95,Math.max(.65,w/(double)WIDTH))*logicalHeight));
    }
    private void place(JButton button,int x,int y,int w,int h) {
        if(button==null)return;
        double s=scale();
        button.setBounds((int)Math.round((getWidth()-WIDTH*s)/2+x*s),(int)Math.round((getHeight()-logicalHeight*s)/2+y*s),
                (int)Math.round(w*s),(int)Math.round(h*s));
        button.setFont(GameFonts.titleFont((float)Math.max(10,h*.45*s)));
    }
    @Override public void doLayout() {
        if (edition.isClassic()) {
            place(forward,848,actionY,236,52);
            return;
        }
        place(back,forward==null?925:742,actionY,211,36);
        place(forward,964,actionY,172,36);
        place(rewards,84,actionY,168,36);
        place(more,1036,footer+5,100,24);
    }
    @Override protected void paintComponent(Graphics graphics) {
        Graphics2D g=(Graphics2D)graphics.create();
        try {
            double s=scale();
            if(s<=0)return;
            g.translate((getWidth()-WIDTH*s)/2,(getHeight()-logicalHeight*s)/2);
            g.scale(s,s);
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            picture(g,"folded-front",0,0,WIDTH,logicalHeight);
            picture(g,"chronicle-masthead",350,8,510,52);
            g.setColor(RED);
            print(g,edition.masthead,GameFonts.titleFont(22).deriveFont(Font.ITALIC),85,12,254,0);
            print(g,edition.eventLine.toUpperCase(Locale.ROOT),SMALL,87,40,251,0);
            lettering(g,"label",edition.isWireEdition()?"Wire Edition":"Final Edition",1136,17,2);
            print(g,edition.distinction.toUpperCase(Locale.ROOT),SMALL,1136,40,254,2);
            rule(g,84,1136,68);rule(g,84,1136,72);
            if (edition.usesHeadlineArt) lettering(g,"headline",edition.headline,84,80,0);
            else print(g,edition.headline,GameFonts.titleFont(43),84,80,731,0);
            lines(g,deckLines,DECK,85,126,731,18,0);
            print(g,edition.wasConceded()?"AT CONCESSION":"FINAL MATCH SCORE",SMALL,990,81,250,1);
            print(g,edition.score(),GameFonts.titleFont(41),985,95,105,1);
            print(g,edition.playerName,NAME,889,115,95,1);
            print(g,edition.opponentName,NAME,1085,115,100,1);
            g.setColor(RULE);g.drawLine(838,81,838,divider-8);
            rule(g,84,1136,divider);
            returns(g);
            rightColumn(g,s);
            rule(g,84,1136,footer);rule(g,84,1136,footer+3);
            if (edition.isClassic()) return;
            int y=footer+9;
            if(!objectiveLines.isEmpty()) {
                lettering(g,"label","Objectives",84,y+1,0);
                lines(g,objectiveLines,GameFonts.titleFont(16),211,y,more==null?918:817,18,0);
                y+=objectiveLines.size()*19+4;
            }
            if(edition.showsCampaignRecord()) lettering(g,"label","Campaign Record",84,y+1,0);
            int left=edition.showsCampaignRecord()?287:84;
            lines(g,progressionLines,GameFonts.titleFont(16),left,y,1136-left,18,0);
            rule(g,84,1136,actionY-4);
        } finally {g.dispose();}
    }

    private void returns(Graphics2D g) {
        if(edition.rounds.isEmpty()) {
            print(g,edition.wasConceded()?"No elections completed.":"Round details unavailable.",
                    DECK,85,divider+30,650,0);
            return;
        }
        lettering(g,"label","Election Returns",84,divider+8,0);
        diamond(g,642,divider+21);
        print(g,"Election winner",DECK,652,divider+10,111,0);
        rule(g,84,764,divider+37);
        int y=divider+41;
        print(g,"YEAR",SMALL,85,y,60,0);
        print(g,edition.playerName.toUpperCase(Locale.ROOT),SMALL,147,y,239,0);
        print(g,"SCORE",SMALL,441,y,85,1);
        print(g,edition.opponentName.toUpperCase(Locale.ROOT),SMALL,516,y,248,0);
        y=divider+58;
        int spare = tableBottom - y - returnsHeight;
        for(int i=0;i<rows.size();i++) {
            ReturnRow row = rows.get(i);
            ObjectiveRound r = row.round;
            int extra=spare/(rows.size()-i);
            spare-=extra;
            int h=row.height+extra, top=y+2+extra/2;
            rule(g,84,764,y);
            print(g,Integer.toString(r.election.getYear()),GameFonts.titleFont(18),85,top,57,0);
            lines(g, row.playerName, NAME, 147, top, 238, 18, 0);
            lines(g, row.opponentName, NAME, 516, top, 248, 18, 0);
            lines(g, row.playerPolicies, POLICY, 147, top + row.playerName.size()*18, 238, 15, 0);
            lines(g, row.opponentPolicies, POLICY, 516, top + row.opponentName.size()*18, 248, 15, 0);
            print(g,r.playerScore+"  \u2013  "+r.opponentScore,GameFonts.titleFont(19),441,top,82,1);
            diamond(g,r.won?393:491,top+11);
            if(r.playerScore==r.opponentScore) print(g,"Tiebreak",GameFonts.titleFont(13).deriveFont(Font.ITALIC),441,top+19,80,1);
            y+=h;
        }
        rule(g,84,764,tableBottom);
    }

    private void drawEarnings(Graphics2D g, int centerX, int centerY) {
        int diameter = 29;
        // The paper scales with the window, on top of any display scaling.
        int devicePixels = Math.max(1, (int) Math.round(diameter * g.getTransform().getScaleX()));
        ImageIcon pin = edition.knownEarnings() ? PoliticalCapitalDisplay.sourceForDrawing(devicePixels) : null;
        String amount = pin == null && edition.knownEarnings() ? earningsText + " PC" : earningsText;
        TextLayout digits = new TextLayout(amount, GameFonts.titleFont(30), g.getFontRenderContext());
        int gap = 6;
        float width = digits.getAdvance() + (pin == null ? 0 : gap + diameter);
        float left = centerX - width / 2;
        digits.draw(g, left, (float) (centerY - digits.getBounds().getCenterY()));
        if (pin != null) {
            int x = Math.round(left + digits.getAdvance()) + gap;
            Graphics2D ink = (Graphics2D) g.create();
            try {
                ink.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                ink.drawImage(pin.getImage(), x, centerY - diameter / 2, diameter, diameter, this);
            } finally {
                ink.dispose();
            }
        }
    }

    private void rightColumn(Graphics2D g,double scale) {
        int bottom=tableBottom+3, notice=bottom-earningsHeight;
        int top=divider+7;
        g.setColor(RULE);g.drawLine(779,top,779,bottom);g.setColor(INK);
        if(edition.decidingCard!=null) {
            int h = cardHeight, w = cardWidth;
            ImageIcon face=cardFace.apply(Math.max(1,(int)((w-4)*scale)),
                    Math.max(1,(int)((h-4)*scale)));
            g.setColor(new Color(0xfbf2de));g.fillRect(796,top,w,h);g.setColor(RULE);g.drawRect(796,top,w,h);
            if(face!=null) {
                int fw=(int)Math.round(face.getIconWidth()/scale),fh=(int)Math.round(face.getIconHeight()/scale);
                g.drawImage(face.getImage(),796+(w-fw)/2,top+(h-fh)/2,fw,fh,null);
            } else {g.setColor(INK);print(g,edition.decidingCard.getName(),NAME,796+w/2,top+h/2-10,w-4,1);}
            int x=796+w+16;
            g.setColor(INK);
            lettering(g,"label","Deciding Card",x,top+4,0);
            rule(g,x,1136,top+32);
            int pitch = edition.isClassic() ? 23 : 18;
            lines(g,cardNameLines,cardNameFont(),x,top+38,1136-x,pitch,0);
            int captionY = edition.isClassic() ? top+48+cardNameLines.size()*pitch : Math.max(top+66,top+h-40);
            lines(g,cardCaptionLines,DECK,x,captionY,1136-x,17,0);
        }
        if (edition.isClassic()) {
            rule(g,796,1136,actionY-12);
            return;
        }
        picture(g,"earnings-notice",796,notice,341,earningsHeight);
        g.setColor(INK);
        lettering(g,"label","Campaign Earnings",966,notice+7,1);
        rule(g,811,1121,notice+30);
        boolean hasAwards = !edition.awards.isEmpty();
        drawEarnings(g, 966, notice + (hasAwards ? 47 : 54));
        if (hasAwards) print(g,edition.breakdown,GameFonts.font(Font.BOLD,14),966,notice+62,308,1);
        int y=notice+80;
        for(String award:edition.awards) {
            print(g,award,GameFonts.titleFont(15),966,y,308,1);y+=18;
        }
    }
}
