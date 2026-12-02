package org.cis120.electiongame;

/*
 * Elections are a pretty complicated class, with a bunch of features
 */
public class Election extends Card {
    private int year;
    private String region;
    private String att1;
    private String att2;
    private String mainIssue;
    private String side1;
    private String side2;

    public Election(
            int year, String att1, String att2, String region, String main, String side1,
            String side2
    ) {
        this.year = year;
        this.region = region;
        this.att1 = att1;
        this.att2 = att2;
        super.setName(String.valueOf(year));
        this.mainIssue = main;
        this.side1 = side1;
        this.side2 = side2;
    }

    int getYear() {
        return year;
    }

    String getRegion() {
        return region;
    }

    int getPolMatch(Policy policy) {
        return RoundScoreBreakdown.issuePoints(this, policy, 0, null);
    }

    int getScore(President pres) {
        return pres.checkScore(att1, att2, region);
    }

    int getScore(President pres, Policy p1, Policy p2) {
        return RoundScoreBreakdown.score(this, pres, p1, p2, null);
    }

    int getScore(President pres, Policy policy) {
        return getScore(pres) + aiPolicyBonus(pres, policy);
    }

    // The AI gives a matching policy an extra point when choosing its pair.
    int aiPolicyBonus(President pres, Policy policy) {
        int match = pres.checkMatch(policy);
        return match + getPolMatch(policy) + (match > 0 ? 1 : 0);
    }

    boolean getWinner(President user, Policy p1, Policy p2, President cpu, Policy p3, Policy p4) {
        if (user == null || cpu == null) {
            throw new IllegalArgumentException();
        }
        return firstPlayerWins(user, getScore(user, p1, p2), cpu, getScore(cpu, p3, p4));
    }

    boolean getWinner(President user, President cpu) {
        if (user == null || cpu == null) {
            throw new IllegalArgumentException();
        }
        return firstPlayerWins(user, getScore(user), cpu, getScore(cpu));
    }

    boolean firstPlayerWins(President first, int firstScore, President second, int secondScore) {
        if (firstScore != secondScore) {
            return firstScore > secondScore;
        }
        int firstTotal = first.getTieBreaker();
        int secondTotal = second.getTieBreaker();
        if (firstTotal != secondTotal) {
            return firstTotal > secondTotal;
        }
        return Math.random() > .5;
    }

    public String getMain() {
        return mainIssue;
    }

    public String getSide1() {
        return side1;
    }

    public String getSide2() {
        return side2;
    }

    String getAttrOne() {
        String s = att1;
        return s;
    }

    String getAttrTwo() {
        String s = att2;
        return s;
    }

    @Override
    public String getImageURL() {
        return "files/" + String.valueOf(year) + ".PNG";
    }

    @Override
    public String toString() {
        return "Election Year: " + year;
    }
}
