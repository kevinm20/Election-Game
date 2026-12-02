package org.cis120.electiongame;

import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.regex.Pattern;

/** Permanent objectives in their approved display order. Enum identifiers are persistent save keys. */
public enum CampaignObjective {
    WHIG_HISTORY(40_000, "Whig History", "Win 100 rounds with Whig cards.", 100,
            r -> "Whig".equals(r.round.player.getParty())),
    ONE_HEARTBEAT_AWAY(40_000, "One Heartbeat Away", "Win 20 battle-clinching rounds with a Vice President card.", 20,
            r -> r.clinched && r.playerHas("Vice President")),
    NINE_SEATS_ON_THE_COURT(40_000, "Nine Seats on the Court", "Win a round with nine different SCOTUS cards.", 9,
            r -> r.playerHas("SCOTUS"), r -> r.playerName),
    INK_BY_THE_BARREL(40_000, "Ink by the Barrel", "Use Journalist cards to defeat five different Presidents.", 5,
            r -> r.playerHas("Journalist") && r.round.opponent.hasTag("President"), r -> r.opponentName),
    SIXTEEN_TO_ONE(40_000, "Sixteen to One", "Win 16 rounds playing Inflation with William Jennings Bryan or a Silver Republican.", 16,
            r -> r.played("Inflation") && (r.playerIs("William Jennings Bryan") || r.playerHas("Silver Republican"))),
    THE_UNION_LABEL(40_000, "The Union Label", "Win with five different Labor Leaders while playing Class Unity.", 5,
            r -> r.playerHas("Labor Leader") && r.played("Class Unity"), r -> r.playerName),
    FIRST_LADIES_FIRST(40_000, "First Ladies First", "Win the opening round of a battle with four different First Ladies.", 4,
            r -> r.number == 1 && r.playerHas("First Lady"), r -> r.playerName),
    THE_ALSO_RANS(40_000, "The Also-Rans", "Win a round with 12 different Failed Nominees.", 12,
            r -> r.playerHas("Failed Nominee"), r -> r.playerName),
    ALBANY_MATH(40_000, "Albany Math", "Win rounds with four different people representing Tammany Hall, Bucktail, Barnburner, and Hunker.", 4,
            r -> r.albanyFactions != 0, r -> r.playerName + "|" + r.albanyFactions),
    BACK_OF_THE_BINDER(40_000, "Back of the Binder", "Win a round with 25 different candidates rated 2.0 or lower.", 25,
            r -> r.playerRating <= 200, r -> r.playerName),
    FIFTY_STATE_STRATEGY(100_000, "Fifty-State Strategy", "Win a round with a candidate from each of the 50 printed states.", 50,
            r -> isState(r.round.player.getState()), r -> r.round.player.getState()),

    SHOT_FIRST(20_000, "Shot First", "Defeat Aaron Burr with Alexander Hamilton.", matchup("Alexander Hamilton", "Aaron Burr")),
    SPECIAL_DELIVERY(20_000, "Special Delivery", "Defeat James Madison with William Marbury.", matchup("William Marbury", "James Madison")),
    THE_EIGHTH_DEBATE(20_000, "The Eighth Debate", "Defeat Abraham Lincoln with Stephen A. Douglas.", matchup("Stephen A. Douglas", "Abraham Lincoln")),
    DEWEY_DEFEATS_TRUMAN(20_000, "Dewey Defeats Truman", "Defeat Harry S. Truman with Thomas Dewey.", matchup("Thomas Dewey", "Harry S. Truman")),
    CIVILIAN_CONTROL(20_000, "Civilian Control", "Defeat Douglas MacArthur with Harry S. Truman.", matchup("Harry S. Truman", "Douglas MacArthur")),
    DECLARATION_OF_CONSCIENCE(20_000, "Declaration of Conscience", "Defeat Joseph McCarthy with Margaret Chase Smith.", matchup("Margaret Chase Smith", "Joseph McCarthy")),
    YOURE_SLEEPING_ON_THE_COUCH_TONIGHT(20_000, "You’re Sleeping on the Couch Tonight", "Defeat Gerald Ford with Betty Ford.", matchup("Betty Ford", "Gerald Ford")),
    TAKE_THAT_DAD(20_000, "Take That, Dad", "Defeat his father as John Quincy Adams, George W. Bush, or Robert A. Taft.",
            r -> r.facing("John Quincy Adams", "John Adams") || r.facing("George W. Bush", "George H. W. Bush")
                    || r.facing("Robert A. Taft", "William Howard Taft")),
    THE_SHAME_OF_THE_CITIES(20_000, "The Shame of the Cities", "Defeat a Tammany Hall card with Lincoln Steffens.",
            r -> r.playerIs("Lincoln Steffens") && r.round.opponent.hasTag("Tammany Hall")),
    COUNT_FLORIDA_AGAIN(20_000, "Count Florida Again", "Defeat George W. Bush with Al Gore.", matchup("Al Gore", "George W. Bush")),
    RUN_IT_BACK(20_000, "Run It Back", "Play a round between William McKinley and William Jennings Bryan, from either side.", 1,
            r -> r.facing("William McKinley", "William Jennings Bryan") || r.facing("William Jennings Bryan", "William McKinley"),
            null, false),
    ULTIMATE_SPOILER(20_000, "Ultimate Spoiler", "Defeat Al Gore with Ralph Nader.", matchup("Ralph Nader", "Al Gore")),

    PUBLIUS(40_000, "Publius", "Win a round with each of Alexander Hamilton, James Madison, and John Jay.", 3,
            r -> r.playerIs("Alexander Hamilton") || r.playerIs("James Madison") || r.playerIs("John Jay"), r -> r.playerName),
    I_KILLED_THE_BANK(20_000, "I Killed the Bank", "Win with Andrew Jackson while playing Anti-Central Bank.",
            withPolicy("Andrew Jackson", "Anti-Central Bank")),
    HIS_ACCIDENCY(40_000, "His Accidency", "Clinch with John Tyler after William Henry Harrison lost an earlier round for you.",
            r -> r.clinched && r.playerIs("John Tyler") && r.battle.harrisonLost),
    THE_GREAT_TRIUMVIRATE(100_000, "The Great Triumvirate", "Win a battle with one round win each from Henry Clay, Daniel Webster, and John C. Calhoun.",
            r -> r.clinched && r.battle.winningPeople.containsAll(Arrays.asList("Henry Clay", "Daniel Webster", "John C. Calhoun"))),
    SEWARDS_FOLLY(40_000, "Seward’s Folly", "Win with William H. Seward and win another round with an Alaska card in the same battle.",
            r -> r.battle.sewardWon && "AK".equals(r.round.player.getState()) || r.battle.alaskaWon && r.playerIs("William H. Seward")),
    THE_LONE_LOCOFOCO(20_000, "The Lone Locofoco", "Win with William Leggett while playing Laissez-Faire.",
            withPolicy("William Leggett", "Laissez-Faire")),
    THAT_GIANT_SUCKING_SOUND(40_000, "That Giant Sucking Sound", "Win with Ross Perot playing Tariffs against the opponent’s Free Trade.",
            r -> r.playerIs("Ross Perot") && r.played("Tariffs") && r.opponentPlayed("Free Trade")),
    PLEASE_CLAP(40_000, "Please Clap", "At 2–2, win round five with Jeb Bush.",
            r -> r.clinched && r.number == 5 && r.playerIs("Jeb Bush")),
    A_TARIFF_MAN_THROUGH_AND_THROUGH(20_000, "A Tariff Man Through and Through!", "Win with William McKinley while playing Tariffs.",
            withPolicy("William McKinley", "Tariffs")),

    COMEBACK_KING(100_000, "Comeback King", "Win ten battles after trailing 0–2.", 10, r -> r.clinched && r.battle.trailedZeroTwo),
    GERRYMANDERING(5_000, "Gerrymandering", "Win a battle in which the opponent scored more total points.",
            r -> r.clinched && r.battle.playerPoints < r.battle.opponentPoints),
    A_MANDATE_OF_ONE(40_000, "A Mandate of One", "Win a battle with all three winning rounds decided by one point or a tiebreaker.",
            r -> r.clinched && r.battle.narrowWins == 3),
    OCTOBER_SURPRISE(20_000, "October Surprise", "Win round five with a candidate rated at least 2.0 points below the opposing candidate.",
            r -> r.number == 5 && rating(r.round.opponent) - r.playerRating >= 200),
    WON_ON_POLICY(5_000, "Won on Policy", "Win outright after trailing by four or more points on attributes and region before policies score.",
            r -> r.round.playerScore > r.round.opponentScore
                    && r.round.election.getScore(r.round.opponent) - r.round.election.getScore(r.round.player) >= 4),
    STEAL_THEIR_THUNDER(5_000, "Steal Their Thunder", "Win by playing the opposing candidate’s marquee while they leave it unplayed. The marquees must differ.",
            r -> !r.round.player.getMarquee().equals(r.round.opponent.getMarquee())
                    && r.played(r.round.opponent.getMarquee()) && !r.opponentPlayed(r.round.opponent.getMarquee())),
    READ_THE_ROOM(20_000, "Read the Room", "Win 15 rounds matching the election’s main issue with one policy and a side issue with the other.", 15,
            r -> mainAndSide(r.round.election, r.round.firstPolicy, r.round.secondPolicy)
                    || mainAndSide(r.round.election, r.round.secondPolicy, r.round.firstPolicy)),
    CARPETBAGGER(20_000, "Carpetbagger", "Win ten rounds when only your opponent receives the home-region bonus.", 10,
            r -> r.round.election.getRegion().equals(r.round.opponent.getRegion())
                    && !r.round.election.getRegion().equals(r.round.player.getRegion())),
    BIG_TENT(5_000, "Big Tent", "Win a battle with your three wins supplied by three different parties.",
            r -> r.clinched && r.battle.winningParties.size() == 3),
    DOWN_BALLOT_HERO(40_000, "Down-Ballot Hero", "Clinch five battles with the lowest-rated candidate in your starting deck. Ties count.", 5,
            r -> r.clinched && r.playerRating == r.battle.lowestRating),

    WRONG_GENERAL(20_000, "Wrong General!", "Win the 1788 round with Ulysses S. Grant.", yearWin(1788, "Ulysses S. Grant")),
    A_PERFECTLY_INNOCENT_BARGAIN(40_000, "A Perfectly Innocent Bargain", "Win 1824 with John Quincy Adams and Henry Clay in your starting deck.",
            r -> r.year == 1824 && r.playerIs("John Quincy Adams") && r.battle.clayInDeck),
    HOW_MANY_TIMES(20_000, "How Many Times Do We Have to Teach You This Lesson, Old Man?", "Defeat Henry Clay in any election after 1848.",
            r -> r.year > 1848 && r.opponentName.equals("Henry Clay")),
    WRONG_LINCOLN(20_000, "Wrong Lincoln!", "Win 1860 with Robert Todd Lincoln, Benjamin Lincoln, or Lincoln Steffens.",
            r -> r.year == 1860 && (r.playerIs("Robert Todd Lincoln") || r.playerIs("Benjamin Lincoln") || r.playerIs("Lincoln Steffens"))),
    I_VOTED_ANYWAY(20_000, "I Voted Anyway", "Win the 1872 round with Susan B. Anthony.", yearWin(1872, "Susan B. Anthony")),
    TILDEN_GETS_TO_185(20_000, "Tilden Gets to 185", "Win the 1876 round with Samuel J. Tilden.", yearWin(1876, "Samuel J. Tilden")),
    CONSECUTIVE_TERMS(20_000, "Consecutive Terms", "Win the 1888 round with Grover Cleveland.", yearWin(1888, "Grover Cleveland")),
    IF_AT_FIRST_YOU_DONT_SUCCEED(20_000, "If at First You Don’t Succeed…", "Win 1900 or 1908 with William Jennings Bryan.",
            r -> (r.year == 1900 || r.year == 1908) && r.playerIs("William Jennings Bryan")),
    IT_TAKES_MORE_THAN_THAT(20_000, "It Takes More Than That to Kill a Bull Moose", "Win the 1912 round with Theodore Roosevelt.", yearWin(1912, "Theodore Roosevelt")),
    THE_FRONT_CELL_CAMPAIGN(20_000, "The Front-Cell Campaign", "Win the 1920 round with Eugene Debs.", yearWin(1920, "Eugene Debs")),
    THE_NEW_DEAL_IS_GETTING_OLD(20_000, "The New Deal Is Getting Old", "Win the 1948 round with Franklin D. Roosevelt.", yearWin(1948, "Franklin D. Roosevelt")),
    CAMELOT_LIVES_ON(20_000, "Camelot Lives On", "Win the 1964 round with John F. Kennedy.", yearWin(1964, "John F. Kennedy")),
    THERES_ALWAYS_MINNESOTA(20_000, "There’s Always Minnesota", "Win the 1984 round with any Minnesota card.",
            r -> r.year == 1984 && "MN".equals(r.round.player.getState())),
    HANGING_CHAD(20_000, "Hanging Chad", "Win the 2000 round on a tiebreaker.",
            r -> r.year == 2000 && r.round.playerScore == r.round.opponentScore),

    // Campaign actions are credited by the owner of the transaction that changes the save.
    FIRST_ON_THE_BOARD(20_000, "First on the Board", "Win your first Campaign battle.", 1),
    FILL_THE_TICKET(5_000, "Fill the Ticket", "Save a full ten-card custom Active Deck.", 1),
    GRASSROOTS_ORGANIZATION(20_000, "Grassroots Organization", "Collect 25 distinct cards to qualify for Local League.", 25),
    HOUSE_EXCHANGE(20_000, "House Exchange", "Complete your first duplicate-card Set.", 1),
    COUNTY_RETURNS(20_000, "County Returns", "Finish your first ten-game League season.", 1),
    CUP_OF_THE_PEOPLE(20_000, "Cup of the People", "Win an Era or Tag tournament title.", 1),
    SINGLE_ISSUE_VOTER(20_000, "Single-Issue Voter", "Win a Tag tournament title.", 1),
    ONE_MORE_FOR_THE_CABINET(20_000, "One More for the Cabinet", "Claim an Administration Set.", 1),
    NO_BIG_DONORS(40_000, "No Big Donors", "Win Hard Quick Play with a custom ten-card deck in which every card is rated below 4.0.", 1),
    STRAIGHT_TICKET(40_000, "Straight Ticket", "Finish a League season with a 10–0 record.", 1),
    CABINET_MEETING(100_000, "Cabinet Meeting", "Claim ten different Administration Sets.", 10),
    THE_GRAND_TOUR(100_000, "The Grand Tour", "Win each of the ten original Era tournaments.", 10),
    PRESIDENTIAL_MATERIAL(100_000, "Presidential Material", "Collect 500 distinct cards to qualify for Presidential League.", 500),
    NATIONAL_MANDATE(100_000, "National Mandate", "Finish a Presidential League season with at least nine wins.", 1),
    UNOPPOSED_APPARENTLY(40_000, "Unopposed, Apparently", "Win all three battles of one tournament 3–0.", 1),

    ON_MESSAGE(5_000, "On Message", "Win a round playing your candidate’s marquee policy.",
            r -> r.played(r.round.player.getMarquee())),
    HOME_FIELD_ADVANTAGE(5_000, "Home Field Advantage", "Win a round with a candidate who earns the home-region bonus.",
            RoundContext::inHomeRegion),
    A_CLEAN_SWEEP(5_000, "A Clean Sweep", "Win a battle 3–0.", r -> r.clinched && r.battle.losses == 0),
    MY_POSITION_HAS_ALWAYS_BEEN_CLEAR(5_000, "My Position Has Always Been Clear",
            "Win consecutive rounds of one battle while playing opposite sides of the same policy issue, one side in each round.",
            RoundContext::changedPosition),
    WHISTLE_STOP_TOUR(40_000, "Whistle-Stop Tour", "Win a battle with your three winning candidates earning home bonuses in three different regions.",
            r -> r.clinched && r.battle.winningHomeRegions.size() == 3),
    LEAVE_IT_TO_THE_CANDIDATES(5_000, "Leave It to the Candidates", "Win a round in which neither policy scores any candidate or election points.",
            r -> r.noPolicyPoints(r.round.firstPolicy) && r.noPolicyPoints(r.round.secondPolicy)),
    DRAW_STRAWS(20_000, "Draw Straws", "Win a round tied on both round score and the candidates’ four-attribute totals.",
            r -> r.round.playerScore == r.round.opponentScore
                    && r.round.player.getTieBreaker() == r.round.opponent.getTieBreaker()),
    THE_FULL_GINSBURG(100_000, "The Full Ginsburg", "Win a five-round battle playing a different Journalist card in every round.",
            r -> r.clinched && r.number == 5 && r.battle.journalists.size() == 5),

    THIRD_PARTY_OFFICE(40_000, "Third-Party Office", "Win rounds with 15 different people tagged Minor Party.", 15,
            r -> r.playerHas("Minor Party"), r -> r.playerName),
    THE_COMPLETE_PLATFORM(40_000, "The Complete Platform", "Win a round earning an election issue bonus in each of the 17 policy categories.", 17,
            r -> true) {
        @Override boolean credit(CampaignObjectiveProgress ledger, RoundContext r) {
            boolean first = creditIssue(ledger, r.round.election, r.round.firstPolicy);
            boolean second = creditIssue(ledger, r.round.election, r.round.secondPolicy);
            return first || second;
        }
        private boolean creditIssue(CampaignObjectiveProgress ledger, Election election, Policy policy) {
            return policy != null && !"None".equals(policy.getCategory()) && election.getPolMatch(policy) > 0
                    && ledger.collect(this, policy.getCategory());
        }
    },
    EVERY_ELECTION_IS_THE_MOST_IMPORTANT(100_000, "Every Election Is the Most Important",
            "Win rounds in 50 different U.S. presidential election years.", 50,
            r -> r.year >= 1788 && r.year % 4 == 0, r -> String.valueOf(r.year)),
    ALL_SIX_WAYS(5_000, "All Six Ways", "Win a round on each of the six different election attribute pairs.", 6,
            r -> true, RoundContext::attributePair),
    ACROSS_THE_SPECTRUM(20_000, "Across the Spectrum",
            "Win five rounds each with Conservative, Libertarian, Populist, and Progressive candidates.", 20,
            RoundContext::hasPrintedIdeology) {
        @Override boolean credit(CampaignObjectiveProgress ledger, RoundContext r) {
            String ideology = r.round.player.getIdeology();
            for (int win = 1; win <= 5; win++) {
                if (ledger.collect(this, ideology + "|" + win)) return true;
            }
            return false;
        }
    },
    THE_LOYAL_OPPOSITION(40_000, "The Loyal Opposition", "Win 25 rounds against President cards using candidates with neither the President nor Vice President tag.", 25,
            r -> r.round.opponent.hasTag("President") && !r.playerHas("President") && !r.playerHas("Vice President")),
    THE_STATE_DEPARTMENT_HAS_NOTES(40_000, "The State Department Has Notes", "Win with ten different Secretaries of State, playing their own marquee policies.", 10,
            r -> r.playerHas("Secretary of State") && r.played(r.round.player.getMarquee()), r -> r.playerName),

    LAST_CALL(20_000, "Last Call", "Win a round with Carrie Nation while playing Traditional Morality.",
            withPolicy("Carrie Nation", "Traditional Morality")),
    PASS_THE_BUCK(20_000, "Pass the Buck", "Defeat William “Boss” Tweed with Thomas Nast.", matchup("Thomas Nast", "William Tweed")),
    ONE_VOTE_SHORT(40_000, "One Vote Short", "Defeat Andrew Johnson by exactly one point with Thaddeus Stevens or Benjamin Butler.",
            r -> r.opponentName.equals("Andrew Johnson") && r.round.playerScore - r.round.opponentScore == 1
                    && (r.playerIs("Thaddeus Stevens") || r.playerIs("Benjamin Butler"))),
    THAT_WAS_REALLY_UNCALLED_FOR(20_000, "That Was Really Uncalled For", "Defeat John F. Kennedy with Dan Quayle.",
            matchup("Dan Quayle", "John F. Kennedy")),
    LANDSLIDE_LYNDON(20_000, "Landslide Lyndon", "Win a round by exactly one point with Lyndon B. Johnson.",
            r -> r.playerIs("Lyndon B. Johnson") && r.round.playerScore - r.round.opponentScore == 1),
    THE_SENATOR_MAY_REPLY(20_000, "The Senator May Reply", "Defeat Daniel Webster with Robert Y. Hayne.",
            matchup("Robert Y. Hayne", "Daniel Webster")),
    EVERY_MAN_A_KING(20_000, "Every Man a King", "Win with Huey Long while playing Social Programs.", withPolicy("Huey Long", "Social Programs")),

    THIRTY_SIXTH_BALLOT(100_000, "Thirty-Sixth Ballot", "Defeat Thomas Jefferson with Aaron Burr in the 1800 round.",
            r -> r.year == 1800 && r.facing("Aaron Burr", "Thomas Jefferson")),
    LOG_CABIN_AND_HARD_CIDER(20_000, "Log Cabin and Hard Cider", "Win the 1840 round with William Henry Harrison.", yearWin(1840, "William Henry Harrison")),
    BURN_THIS_LETTER(20_000, "Burn This Letter", "Win the 1884 round with James G. Blaine.", yearWin(1884, "James G. Blaine")),
    MORE_CALIFORNIANS(20_000, "3,421 More Californians", "Win the 1916 round with Charles Evans Hughes.", yearWin(1916, "Charles Evans Hughes")),
    BYAAAAH(40_000, "BYAAAAH!", "After losing a round, win the very next round with Howard Dean in the 2004 election.",
            r -> r.year == 2004 && r.playerIs("Howard Dean") && r.battle.previous != null && !r.battle.previous.won),
    WERE_KEEPING_THE_DOG(40_000, "We’re Keeping the Dog", "Win the 1952 round with Richard Nixon and Dwight Eisenhower in your starting lineup.",
            r -> r.year == 1952 && r.playerIs("Richard Nixon") && r.battle.eisenhowerInDeck),
    THE_TANK_WORKED(40_000, "The Tank Worked", "Win the 1988 round with Michael Dukakis while playing Imperialism.",
            r -> r.year == 1988 && r.playerIs("Michael Dukakis") && r.played("Imperialism"));

    private static final CampaignObjective[] ROUND_OBJECTIVES = Arrays.stream(values())
            .filter(objective -> !objective.isCampaignObjective()).toArray(CampaignObjective[]::new);
    private static final List<String> IDEOLOGIES = Arrays.asList("Conservative", "Libertarian", "Populist", "Progressive");
    private static final List<String> ATTRIBUTES = Arrays.asList("exp", "infl", "pol", "nam");
    private static final Pattern EDITION_YEAR = Pattern.compile(" ['’][0-9]{2}$");
    private static final String[] ALBANY_FACTIONS = { "Tammany Hall", "Bucktail", "Barnburner", "Hunker" };
    private static final Set<String> STATES = new HashSet<>(Arrays.asList(
            ("AL AK AZ AR CA CO CT DE FL GA HI ID IL IN IA KS KY LA ME MD MA MI MN MS MO MT " +
             "NE NV NH NJ NM NY NC ND OH OK OR PA RI SC SD TN TX UT VT VA WA WV WI WY").split(" ")));

    private final String id;
    private final String displayName;
    private final String description;
    private final int target;
    private final int rewardPC;
    private final Predicate<RoundContext> qualifies;
    private final Function<RoundContext, String> member;
    private final boolean requiresWin;

    CampaignObjective(int rewardPC, String name, String description, int target) {
        this(rewardPC, name, description, target, null, null, false);
    }

    CampaignObjective(int rewardPC, String name, String description, Predicate<RoundContext> qualifies) {
        this(rewardPC, name, description, 1, qualifies, null, true);
    }

    CampaignObjective(int rewardPC, String name, String description, int target, Predicate<RoundContext> qualifies) {
        this(rewardPC, name, description, target, qualifies, null, true);
    }

    CampaignObjective(int rewardPC, String name, String description, int target, Predicate<RoundContext> qualifies,
            Function<RoundContext, String> member) {
        this(rewardPC, name, description, target, qualifies, member, true);
    }

    CampaignObjective(int rewardPC, String name, String description, int target, Predicate<RoundContext> qualifies,
            Function<RoundContext, String> member, boolean requiresWin) {
        this.rewardPC = rewardPC;
        this.id = name().toLowerCase(Locale.ROOT);
        this.displayName = name;
        this.description = description;
        this.target = target;
        this.qualifies = qualifies;
        this.member = member;
        this.requiresWin = requiresWin;
    }

    public String getId() { return id; }
    public String getName() { return displayName; }
    public String getDescription() { return description; }
    public int getTarget() { return target; }
    public int getRewardPC() { return rewardPC; }

    public boolean isCampaignObjective() { return qualifies == null; }

    boolean credit(CampaignObjectiveProgress ledger, RoundContext context) {
        return member == null ? ledger.advance(this) : ledger.collect(this, member.apply(context));
    }

    /** Apply resolved rounds in order. The owner handles deduplication and atomic saving of the whole result. */
    static boolean record(CampaignObjectiveProgress ledger, ObjectiveMatch match) {
        Battle battle = new Battle(match.getStartingDeck());
        boolean changed = false;
        List<ObjectiveRound> rounds = match.getRounds();
        for (int index = 0; index < rounds.size(); index++) {
            ObjectiveRound round = rounds.get(index);
            boolean last = index + 1 == rounds.size();
            RoundContext context = new RoundContext(battle, round, index + 1, last && match.isCompleted());
            for (CampaignObjective objective : ROUND_OBJECTIVES) {
                if ((!objective.requiresWin || round.won) && ledger.get(objective) < objective.target
                        && objective.qualifies.test(context)) {
                    changed |= objective.credit(ledger, context);
                }
            }
            battle.previous = round;
            // Keep earlier wins separate for Seward's two distinct rounds.
            if (round.won) {
                battle.sewardWon |= context.playerIs("William H. Seward");
                battle.alaskaWon |= "AK".equals(round.player.getState());
            }
        }
        return changed;
    }

    int distinctProgress(Collection<String> members) {
        if (this != ALBANY_MATH) return members.size();

        // A Tammany Bucktail can occupy either seat, but only one. Combine all evidence
        // for a person first, then retain every assignment reachable with distinct people.
        Map<String, Integer> factionsByPerson = new HashMap<>();
        for (String member : members) {
            int split = member.lastIndexOf('|');
            if (split < 1) continue;
            int mask;
            try {
                mask = Integer.parseInt(member.substring(split + 1));
            } catch (NumberFormatException invalid) {
                continue;
            }
            if (mask <= 0 || mask >= 16) continue;
            factionsByPerson.merge(member.substring(0, split), mask, (a, b) -> a | b);
        }
        boolean[] possible = new boolean[16];
        possible[0] = true;
        int seats = 0;
        for (int factions : factionsByPerson.values()) {
            // Descending order prevents reusing a person in the same pass.
            for (int occupied = 14; occupied >= 0; occupied--) {
                if (!possible[occupied]) continue;
                for (int bit = 1; bit <= 8; bit <<= 1) {
                    if ((factions & bit) != 0 && (occupied & bit) == 0) {
                        int next = occupied | bit;
                        possible[next] = true;
                        seats = Math.max(seats, Integer.bitCount(next));
                    }
                }
            }
        }
        return seats;
    }

    private static Predicate<RoundContext> matchup(String player, String opponent) {
        return r -> r.facing(player, opponent);
    }
    private static Predicate<RoundContext> withPolicy(String player, String policy) {
        return r -> r.playerIs(player) && r.played(policy);
    }
    private static Predicate<RoundContext> yearWin(int year, String player) {
        return r -> r.year == year && r.playerIs(player);
    }
    private static boolean mainAndSide(Election election, Policy main, Policy side) {
        return main != null && side != null && election.getMain().equals(main.getCategory())
                && (election.getSide1().equals(side.getCategory()) || election.getSide2().equals(side.getCategory()));
    }
    private static boolean isState(String printed) {
        return STATES.contains(printed);
    }
    private static int rating(President card) {
        return (int) Math.round(100 * card.getAv());
    }

    private static String person(President card) {
        String name = EDITION_YEAR.matcher(card.getName()).replaceFirst("");
        switch (name) {
            case "Teddy Roosevelt": return "Theodore Roosevelt";
            case "Franklin Roosevelt": return "Franklin D. Roosevelt";
            case "Jeb Bush!": return "Jeb Bush";
            case "Millard Fillmore (Ascended)": return "Millard Fillmore";
            case "Evil George Wallace": return "George Wallace";
            case "Honest Liz Cheney": return "Liz Cheney";
            case "Comrade McCain": return "John McCain";
            case "Anthony Devolder": return "George Santos";
            default: return name;
        }
    }

    private static final class Battle {
        final Set<String> winningPeople = new HashSet<>();
        final Set<String> winningParties = new HashSet<>();
        int lowestRating = Integer.MAX_VALUE;
        final Set<String> winningHomeRegions = new HashSet<>();
        final Set<String> journalists = new HashSet<>();
        ObjectiveRound previous;
        boolean clayInDeck, eisenhowerInDeck;
        int wins, losses, narrowWins, playerPoints, opponentPoints;
        boolean trailedZeroTwo, harrisonLost, sewardWon, alaskaWon;

        Battle(List<President> startingDeck) {
            for (President card : startingDeck) {
                lowestRating = Math.min(lowestRating, rating(card));
                String name = person(card);
                clayInDeck |= "Henry Clay".equals(name);
                eisenhowerInDeck |= "Dwight Eisenhower".equals(name);
            }
        }
    }

    private static final class RoundContext {
        final Battle battle;
        final ObjectiveRound round;
        final int number, year, playerRating, albanyFactions;
        final String playerName, opponentName;
        final boolean clinched;

        RoundContext(Battle battle, ObjectiveRound round, int number, boolean lastOfCompleted) {
            this.battle = battle;
            this.round = round;
            this.number = number;
            this.year = round.election.getYear();
            this.playerName = person(round.player);
            this.opponentName = person(round.opponent);
            this.playerRating = rating(round.player);
            int mask = 0;
            for (int i = 0; i < ALBANY_FACTIONS.length; i++) {
                if (round.player.hasTag(ALBANY_FACTIONS[i])) mask |= 1 << i;
            }
            albanyFactions = mask;
            battle.playerPoints += round.playerScore;
            battle.opponentPoints += round.opponentScore;
            if (playerHas("Journalist")) battle.journalists.add(round.player.getName());
            if (round.won) {
                if (inHomeRegion()) battle.winningHomeRegions.add(round.election.getRegion());
                battle.wins++;
                battle.winningPeople.add(playerName);
                String party = round.player.getParty();
                if (!party.isEmpty()) battle.winningParties.add(party);
                if (round.playerScore - round.opponentScore <= 1) battle.narrowWins++;
            } else {
                battle.losses++;
                battle.trailedZeroTwo |= battle.wins == 0 && battle.losses == 2;
                battle.harrisonLost |= playerIs("William Henry Harrison");
            }
            clinched = lastOfCompleted && round.won && battle.wins == 3 && battle.losses <= 2;
        }

        boolean inHomeRegion() { return round.election.getRegion().equals(round.player.getRegion()); }

        boolean hasPrintedIdeology() { return IDEOLOGIES.contains(round.player.getIdeology()); }

        String attributePair() {
            String first = round.election.getAttrOne();
            String second = round.election.getAttrTwo();
            if (first.equals(second) || !ATTRIBUTES.contains(first) || !ATTRIBUTES.contains(second)) return null;
            return first.compareTo(second) < 0 ? first + "|" + second : second + "|" + first;
        }

        boolean noPolicyPoints(Policy policy) {
            return policy != null && round.player.checkMatch(policy) == 0 && round.election.getPolMatch(policy) == 0;
        }

        boolean changedPosition() {
            ObjectiveRound previous = battle.previous;
            return previous != null && previous.won
                    && (reverses(previous.firstPolicy, round.firstPolicy) || reverses(previous.firstPolicy, round.secondPolicy)
                    || reverses(previous.secondPolicy, round.firstPolicy) || reverses(previous.secondPolicy, round.secondPolicy));
        }

        private static boolean reverses(Policy a, Policy b) {
            return a != null && a.sameCategory(b) && !"None".equals(a.getCategory()) && !a.getName().equals(b.getName());
        }

        boolean playerIs(String name) { return playerName.equals(name); }
        boolean playerHas(String tag) { return round.player.hasTag(tag); }
        boolean facing(String player, String opponent) { return playerIs(player) && opponentName.equals(opponent); }
        boolean played(String name) { return policyNamed(round.firstPolicy, name) || policyNamed(round.secondPolicy, name); }
        boolean opponentPlayed(String name) {
            return policyNamed(round.firstOpponentPolicy, name) || policyNamed(round.secondOpponentPolicy, name);
        }
        private static boolean policyNamed(Policy policy, String name) {
            return policy != null && policy.getName().equals(name);
        }
    }
}
