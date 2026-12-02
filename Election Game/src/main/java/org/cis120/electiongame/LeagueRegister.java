package org.cis120.electiongame;

import java.awt.Color;
import java.awt.Graphics;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import javax.swing.JButton;
import static javax.swing.SwingConstants.*;
import static org.cis120.electiongame.LeaguePage.*;

/** Facing pages for division placement and completed-season records. */
final class LeagueRegister extends LeagueMenu {
    private final LeaguePage leftPage, rightPage;
    private final CampaignMode campaign;
    private final CampaignImageCache images;
    private final List<CampaignLeagueDivision> divisions;
    private final boolean records;
    private final Runnable sound;
    private final Consumer<CampaignLeagueDivision> startTrophy;
    private final JButton[] rows;
    private CampaignLeagueDivision selected;

    LeagueRegister(CampaignMode campaign, CampaignImageCache images, boolean records, CampaignLeagueDivision initial,
            JButton back, Runnable sound, Consumer<CampaignLeagueDivision> switchBook,
            Consumer<CampaignLeagueDivision> startTrophy) {
        this(new LeaguePage(false), new LeaguePage(true), campaign, images, records, initial, back, sound, switchBook, startTrophy);
    }

    private LeagueRegister(LeaguePage left, LeaguePage right, CampaignMode campaign, CampaignImageCache images,
            boolean records, CampaignLeagueDivision initial, JButton back, Runnable sound,
            Consumer<CampaignLeagueDivision> switchBook, Consumer<CampaignLeagueDivision> startTrophy) {
        super(left, right, records ? "Records" : "Divisions");
        this.leftPage = left;
        this.rightPage = right;
        this.campaign = campaign;
        this.images = images;
        this.records = records;
        this.sound = sound;
        this.startTrophy = startTrophy;
        divisions = campaign.getLeagueDivisions();
        divisions.sort(Comparator.comparingInt(CampaignLeagueDivision::getDivisionNumber).reversed());
        rows = new JButton[divisions.size()];
        left.text(records ? "COMPLETED SEASONS" : "COLLECTION PLACEMENT", 100, 44, 500, bold(19), ACCENT, LEFT);
        left.heading(records ? "Career register" : "Division ladder");
        if (records) careerTotals();
        else left.text(owned() + " unique candidates", 485, 88, 307, body(24), MUTED, RIGHT);
        int head = records ? 228 : 148;
        left.text("DIVISION", 102, head, 250, bold(19), MUTED, LEFT);
        if (records) {
            left.text("SEASONS", 416, head, 100, bold(19), MUTED, RIGHT);
            left.text("W–L", 549, head, 108, bold(19), MUTED, RIGHT);
        } else left.text("ENTRY", 428, head, 110, bold(19), MUTED, CENTER);
        left.text(records ? "TITLES" : "STANDING", 638, head, 150, bold(19), MUTED, RIGHT);
        left.rule(99, 792, head + 16);
        for (int i = 0; i < rows.length; i++) addRow(i, head + 17, records ? 55 : 74);
        left.control(back, 99, 553, 230, 55, 26);
        JButton cross = action(records ? "Divisions" : "Records", () -> switchBook.accept(selected));
        left.control(cross, 350, 553, 190, 55, 26);
        if (!divisions.isEmpty()) select(initial != null && divisions.contains(initial) ? initial : divisions.get(0));
    }

    private int owned() { return campaign.getPlayer().getCollectionSize(); }

    private JButton action(String label, Runnable task) {
        JButton b = MatchedWalnutArt.action(label, 240, 54);
        b.addActionListener(e -> { sound.run(); task.run(); });
        return b;
    }

    private void careerTotals() {
        int seasons = 0, wins = 0, losses = 0, titles = 0;
        boolean lowerBound = false;
        for (CampaignLeagueDivision d : divisions) {
            CampaignLeagueRecord r = campaign.getLeagueRecord(d);
            seasons += r.getSeasonsPlayed();
            wins += r.getTotalWins();
            losses += r.getTotalLosses();
            titles += r.getTitles();
            lowerBound |= r.isTitleCountLowerBound();
        }
        leftPage.text(seasons + (seasons == 1 ? " season on file" : " seasons on file"), 540, 88, 252, body(24), MUTED, RIGHT);
        metric(leftPage, 100, 149, 225, "OVERALL RECORD", wins + "–" + losses);
        metric(leftPage, 328, 149, 225, "WIN RATE", wins + losses == 0 ? "—" : percent(wins * 100.0 / (wins + losses)));
        metric(leftPage, 555, 149, 236, "LEAGUE TITLES", titleCount(titles, lowerBound));
        leftPage.rule(100,792,209);
    }

    private static String titleCount(int n, boolean lowerBound) { return n + (lowerBound ? "+" : ""); }
    private static String cpuAccuracy(CampaignLeagueDivision d) { return Math.round(100 * d.getCpuAiDifficulty()) + "%"; }
    private static String percent(double n) { return String.format(Locale.US, "%.1f%%", n); }

    private static void metric(LeaguePage p, int x, int y, int w, String label, String value) {
        p.text(label, x, y, w, bold(19), MUTED, CENTER);
        p.text(value, x, y+38, w, title(34), GREEN, CENTER);
    }

    private void cup(LeaguePage p, CampaignLeagueDivision d, int x, int y, int w, int h) {
        p.illustration(images.getFitted("files/trophy-cabinet/Trophies/" + d.getId() + ".png", w, h), x, y, w, h);
    }

    private String standing(CampaignLeagueDivision d) {
        if (d.equals(campaign.getCurrentLeagueDivision())) return "Current league";
        if (!d.isUnlockedByCollectionSize(owned())) return "Locked · " + (d.getMinimumCollectionSize()-owned()) + " more";
        if (campaign.getLeagueRecord(d).getTitles() > 0) return "Trophy won";
        CampaignLeagueSeason season = campaign.getActiveLeagueSeason();
        if (season != null && season.isTrophyRun() && d.getId().equals(season.getDivisionId()))
            return season.isCompleted() ? "Title run complete" : "Title run in progress";
        return campaign.canStartLeagueTrophyRun(d) ? "Trophy available" : "After this season";
    }

    private void addRow(int i, int start, int h) {
        CampaignLeagueDivision d = divisions.get(i);
        CampaignLeagueRecord r = campaign.getLeagueRecord(d);
        int y = start + h*i, mid = y + h/2;
        String detail;
        if (records) {
            leftPage.text(d.getName(), 108, mid, 298, title(28), INK, LEFT);
            leftPage.text(""+r.getSeasonsPlayed(), 416, mid, 100, bold(25), BODY, RIGHT);
            leftPage.text(r.getSeasonsPlayed()==0 ? "—" : r.getTotalRecordText(), 539, mid, 118, bold(25), BODY, RIGHT);
            leftPage.text(titleCount(r.getTitles(), r.isTitleCountLowerBound()), 682, mid, 105, bold(25), BODY, RIGHT);
            detail = r.getSeasonsPlayed()+" seasons, "+r.getTotalRecordText()+", "+titleCount(r.getTitles(),r.isTitleCountLowerBound())+" titles";
        } else {
            cup(leftPage,d,102,y+9,65,h-18);
            leftPage.text(d.getName(), 172, mid-10, 252, title(27), INK, LEFT);
            String accuracy = "CPU accuracy " + cpuAccuracy(d);
            leftPage.text("Division " + d.getDivisionNumber() + " · " + accuracy, 173, mid+17, 251, body(19), MUTED, LEFT);
            leftPage.text(d.getMinimumCollectionSize()+"+", 428, mid, 110, bold(25), BODY, CENTER);
            String status = standing(d);
            leftPage.text(status, 541, mid, 246, bold(23), d.isUnlockedByCollectionSize(owned()) ? GREEN : MUTED, RIGHT);
            detail = accuracy + ", " + status;
        }
        leftPage.rule(100,792,y+h);
        JButton b = new JButton(d.getName()) {
            @Override protected void paintComponent(Graphics g) {
                if (isSelected() || getModel().isRollover() || ButtonFocus.isKeyboardFocused(this)) {
                    g.setColor(new Color(55,78,62,isSelected()?34:15));
                    g.fillRect(0,0,getWidth(),getHeight());
                    g.setColor(GREEN);
                    g.fillRect(0,0,Math.max(2,getWidth()/180),getHeight());
                }
            }
        };
        DeckCaseArt.plainButton(b);
        b.getAccessibleContext().setAccessibleDescription(detail);
        b.addActionListener(e -> { sound.run(); select(d); });
        leftPage.control(b, 96,y,697,h,22);
        leftPage.setComponentZOrder(b,0);
        rows[i]=b;
    }

    private void select(CampaignLeagueDivision d) {
        selected = d;
        for (int i=0;i<rows.length;i++) rows[i].setSelected(divisions.get(i).equals(d));
        LeaguePage p = rightPage;
        p.clearEntries();
        p.getAccessibleContext().setAccessibleName(d.getName());
        p.text("DIVISION "+d.getDivisionNumber(), 980, 45, 500, bold(20), ACCENT, LEFT);
        p.text(d.getName(), 980, 87, 566, title(48), INK, LEFT);
        cup(p,d,1548,34,127,115);
        if (records) recordPage(d);
        else divisionPage(d);
        p.revalidate(); p.repaint(); leftPage.repaint();
    }

    private void divisionPage(CampaignLeagueDivision d) {
        LeaguePage p = rightPage;
        boolean canPlay = campaign.canStartLeagueTrophyRun(d);
        p.text(canPlay ? "Eligible for a trophy run" : standing(d),980,127,564,bold(26),GREEN,LEFT);
        p.rule(980,1688,162);
        metric(p,980,190,215,"COLLECTION GATE",d.getMinimumCollectionSize()+"+ cards");
        metric(p,1204,190,215,"CPU ACCURACY",cpuAccuracy(d) + " · " + d.getDifficulty());
        metric(p,1436,190,252,"CPU CARD RATING",d.getCpuMinimumRating()+"+");
        p.rule(980,1688,252);
        p.text("Game rewards",980,286,206,title(30),INK,LEFT);
        p.text("Win",1206,286,65,bold(22),BODY,LEFT); p.amount(d.getWinRewardPC(),1275,286,150,24,23);
        p.text("Loss",1442,286,69,bold(22),BODY,LEFT); p.amount(d.getLossRewardPC(),1518,286,160,24,23);
        p.rule(980,1688,316);
        p.text("League Reward Pack",980,351,355,title(33),INK,LEFT);
        p.text(CampaignEconomy.LEAGUE_REWARD_PACK_CARD_COUNT+" candidates · minimum rating",1339,351,349,body(22),MUTED,RIGHT);
        List<CampaignLeagueDivision.RewardTier> tiers = d.getRewardTiers();
        for(int i=0;i<tiers.size();i++) {
            CampaignLeagueDivision.RewardTier tier=tiers.get(i);
            int width=708/tiers.size();
            metric(p,980+i*width,398,width,tier.getWinsRequired()+" WINS",tier.getMinimumRating()+"+");
        }
        p.rule(980,1688,470);
        CampaignLeagueRecord r = campaign.getLeagueRecord(d);
        p.text("Division history",980,506,256,title(28),INK,LEFT);
        String history = r.getSeasonsPlayed()==0 ? "No completed seasons" : r.getSeasonsPlayed()+" seasons · Best "
                +r.getBestWins()+"–"+(d.getSeasonLength()-r.getBestWins())+" · Total "+r.getTotalRecordText();
        p.text(history,1236,506,452,body(22),BODY,RIGHT);
        p.rule(980,1688,536);
        p.text("Win "+CampaignLeagueDivision.THIRD_REWARD_WIN_THRESHOLD+" of "+d.getSeasonLength()+" games to earn the cup.",
                980,581,431,body(24),MUTED,LEFT);
        if(canPlay) p.control(action("Play for Trophy",()->startTrophy.accept(d)),1426,553,262,55,26);
    }

    private void recordPage(CampaignLeagueDivision d) {
        LeaguePage p=rightPage;
        CampaignLeagueRecord r=campaign.getLeagueRecord(d);
        boolean played=r.getSeasonsPlayed()>0;
        boolean eligible=d.isUnlockedByCollectionSize(owned());
        String gate=eligible ? "Collection gate met" : (d.getMinimumCollectionSize()-owned())+" more cards to enter";
        p.text(r.getTitles()>0 ? "League title won  ·  "+gate : gate,980,127,564,bold(24),GREEN,LEFT);
        p.rule(980,1688,162);
        metric(p,980,194,220,"BEST SEASON",played?r.getBestWins()+"–"+(d.getSeasonLength()-r.getBestWins()):"—");
        metric(p,1211,194,220,"LAST SEASON",played?r.getLastResult():"—");
        metric(p,1443,194,245,"TOTAL RECORD",played?r.getTotalRecordText():"—");
        p.rule(980,1688,268);
        p.text("Win percentage",980,300,400,body(27),BODY,LEFT);
        p.text(played?percent(r.getWinPercentage()):"—",1430,300,258,bold(27),GREEN,RIGHT);
        p.rule(980,1688,320);
        p.text("Perfect seasons",980,344,400,body(27),BODY,LEFT);
        p.text(""+r.getPerfectSeasons(),1430,344,258,bold(27),GREEN,RIGHT);
        p.rule(980,1688,367);
        CampaignLeagueDivision.RewardTier tier=played?d.getRewardTierForWins(r.getBestWins()):null;
        int x=980;
        if(tier!=null) {
            p.illustration(images.getFitted("files/store/league-reward-pack.png",110,148),980,384,110,148);
            x+=132;
        }
        p.text("BEST REWARD",x,406,1688-x,bold(20),ACCENT,LEFT);
        p.text(tier==null?"No pack earned yet":d.getName()+" Reward Pack",x,451,1688-x,title(34),INK,LEFT);
        if(tier!=null) p.text(CampaignEconomy.LEAGUE_REWARD_PACK_CARD_COUNT+" candidates rated "+tier.getMinimumRating()+" or higher",
                x,492,1688-x,body(24),BODY,LEFT);
        p.rule(980,1688,543);
        p.text("A league title takes "+CampaignLeagueDivision.THIRD_REWARD_WIN_THRESHOLD+" wins in a "+d.getSeasonLength()+"-game season.",
                980,580,708,body(24),MUTED,LEFT);
    }
}
