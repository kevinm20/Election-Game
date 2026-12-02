package org.cis120.electiongame;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.FlowLayout;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.Image;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.Toolkit;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.ByteArrayOutputStream;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.PrintStream;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import javax.swing.BorderFactory;
import javax.swing.ButtonModel;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JComponent;
import javax.swing.JLayer;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JCheckBox;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextPane;
import javax.swing.JTextField;
import javax.swing.JViewport;
import javax.swing.KeyStroke;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.Timer;
import javax.swing.border.EmptyBorder;

/**
 * Swing UI for Campaign Mode.
 *
 * v15.1 cleans up the Campaign Options flow and routes Campaign Mode through
 * the shared GameAudioManager used by the main game shell. v15.2 adds safer
 * save/backup handling, and restores an explicit confirmed Save & Quit action.
 * v15.3 adds acquisition-history persistence in the backend. v15.4 adds
 * persistent Favorites throughout the Collection: right-click actions, a
 * Favorites filter/sort, and clear gold favorite treatment on card tiles.
 * v15.5 adds the card-usage statistics backend. v15.6 displays those personal
 * statistics and collection history directly in Collection card detail. v15.7
 * adds owned-card stat sorting to both View All Cards and Full Filters. v15.8
 * adds a Personal Card Hall of Fame tab with five save-specific card leaders.
 * v15.9 performs the final v15 terminology and navigation cleanup pass.
 * v15.10 replaces the new-campaign console recap with a guided starter-pack
 * reveal sequence directly on the Campaign dashboard. v15.10.2 streamlines
 * Collection card detail navigation, Favorites handling, and layout.
 */
public class RunCampaignMode implements Runnable {

    private static final Comparator<President> PRESIDENT_RATING_ORDER = Comparator.nullsLast(
            Comparator.comparingDouble(President::getAv).reversed()
                    .thenComparing(Comparator.comparingDouble(President::getValue).reversed())
                    .thenComparing(President::getName, String.CASE_INSENSITIVE_ORDER)
    );

    private static final String PREFIX = RunElectionGameCombined.prefix;
    private static final String STATE_TRAIL_COVER = "state-campaign-trail-pack.png";
    private static final String ERA_FAMILY_COVER = "era-prospect-pack.png";
    private static final String TAG_FAMILY_COVER = "tag-prospect-pack.png";
    private static final String COLLECTION_ERA_ALL = "All Eras";
    private static final String COLLECTION_TAG_ALL = "All Tags";
    private static final String COLLECTION_PARTY_ALL = "All Parties";
    private static final String COLLECTION_STATE_ALL = "All States";
    private static final String COLLECTION_REGION_ALL = "All Regions";
    private static final String COLLECTION_IDEOLOGY_ALL = "All Ideologies";
    private static final String COLLECTION_SCOPE_ALL = "All Cards";
    private static final String COLLECTION_SCOPE_ERA = "Era";
    private static final String COLLECTION_SCOPE_TAG = "Tag";
    private static final String COLLECTION_SCOPE_FILTERS = "Full Filters";
    private static final String COLLECTION_SCOPE_PROGRESS = "Progress Dashboard";
    private static final String COLLECTION_OWNERSHIP_OWNED = "Owned";
    private static final String COLLECTION_OWNERSHIP_FAVORITES = "Favorites";
    private static final String COLLECTION_OWNERSHIP_DUPLICATES = "Extra copies";
    private static final String COLLECTION_OWNERSHIP_MISSING = "Missing";
    private static final String COLLECTION_OWNERSHIP_ALL = "All Cards";
    private static final String COLLECTION_SORT_RATING = "Rating";
    private static final String COLLECTION_SORT_ALPHABETICAL = "Alphabetical";

    private static final String COLLECTION_STAT_SORT_NONE = "None";
    private static final String COLLECTION_STAT_SORT_GAMES_USED = "Most Games Used";
    private static final String COLLECTION_STAT_SORT_TIMES_PLAYED = "Most Times Played";
    private static final String COLLECTION_STAT_SORT_TIMES_WON = "Most Times Won";
    private static final String COLLECTION_STAT_SORT_WIN_PERCENTAGE = "Best Win % (Min. 5 Plays)";
    private static final String COLLECTION_STAT_SORT_AVERAGE_SCORE = "Highest Avg. Score";
    private static final String COLLECTION_STAT_SORT_MARQUEE_PLAYS = "Most Marquee Plays";
    private static final String COLLECTION_STAT_SORT_TOURNAMENT_TITLES = "Most Tournament Titles";
    private static final String COLLECTION_STAT_SORT_LEAGUE_GAMES = "Most League Games";
    private static final String COLLECTION_STAT_SORT_RECENTLY_USED = "Recently Used";
    private static final String COLLECTION_STAT_SORT_NEVER_USED = "Never Used";
    private static final String COLLECTION_STAT_SORT_RECENTLY_ACQUIRED = "Recently Acquired";
    private static final String COLLECTION_STAT_SORT_LONGEST_OWNED = "Longest Owned";
    private static final String COLLECTION_STAT_SORT_SOURCE = "Acquisition Source";

    private static final int COLLECTION_WIN_PERCENTAGE_MINIMUM_PLAYS = 5;

    private static final int TAG_TOURNAMENT_REQUIRED_CARDS = 10;
    private static final String PROGRESS_SORT_ELIGIBLE_CLOSE = "Eligible / Close";
    private static final String PROGRESS_SORT_CLOSEST_LOCKED = "Closest Locked";
    private static final String PROGRESS_SORT_PERCENT_OWNED = "% Owned";
    private static final String PROGRESS_SORT_OWNED_COUNT = "Owned Count";
    private static final String PROGRESS_SORT_DECK_STRENGTH = "Deck Strength";
    private static final String PROGRESS_SORT_ALPHABETICAL = "Alphabetical";
    private static final String PROGRESS_SORT_CHRONOLOGICAL = "Chronological Era";
    private static final String PROGRESS_TYPE_BOTH = "Eras + Tags";
    private static final String PROGRESS_TYPE_ERAS = "Eras Only";
    private static final String PROGRESS_TYPE_TAGS = "Tags Only";


    private JFrame frame;
    private JPanel rootPanel;
    private boolean embeddedMode = false;
    private boolean ownsFrame = true;
    private CampaignNavigationHost navigationHost;
    private CampaignMode campaign;
    private CampaignSetsPanel setsPanel;
    private CampaignStorePanel.Art storeArt;
    private final Map<CampaignSection, JButton> navigationButtons = new EnumMap<>(CampaignSection.class);
    private SoundtrackPlayer soundtrackPlayer;

    private int cardSize = 275;

    private CampaignBulletin bulletin;
    private JPanel careerHost;
    private JLayer<JPanel> dashboardLayer;
    private CampaignCareerView careerView;
    private Timer playTimeUiTimer;

    private JPanel displayPanel;
    private JLabel displayTitleLabel;
    private JScrollPane displayScrollPane;
    private CampaignCollectionSpine collectionSpine;
    private CampaignDeckEditor deckEditor;
    private boolean showingActiveDeckCards = false;
    private boolean showingCollectionCards = false;
    private boolean activeDeckEditMode = false;

    private CampaignStarterCase starterCase;
    private int namingSlot;
    private boolean choosingInitialSlot;
    private MatchEdition.Before playableBefore;
    private CampaignPackOpening openingScreen;

    private java.util.List<JButton> actionButtons;
    private boolean actionsEnabled = true;
    private static final String FINISH_FOLLOWS = "campaign.finishFollows";

    private final CampaignImageCache imageCache = new CampaignImageCache(this::findResource);
    private final DeckCaseArt deckArt = new DeckCaseArt(this::findResource, imageCache, this::playButtonSound);
    private final CollectionAlbumArt albumArt = new CollectionAlbumArt(deckArt, this::findResource, "collection-album");
    private final CollectionAlbumArt indexArt = new CollectionAlbumArt(deckArt, this::findResource, "album-index");
    private final CollectionAlbumArt detailArt = new CollectionAlbumArt(deckArt, this::findResource, "collectors-leaf");
    private SwingWorker<Void, Void> collectionLoadWorker;
    private int collectionFirstIndex;
    private boolean collectionSheetOpen;

    private String collectionScopeMode = COLLECTION_SCOPE_PROGRESS;
    private String collectionEraFilterId = COLLECTION_ERA_ALL;
    private String collectionTagFilter = COLLECTION_TAG_ALL;
    private String collectionOwnershipFilter = COLLECTION_OWNERSHIP_OWNED;
    private String collectionSortMode = COLLECTION_SORT_RATING;
    private String collectionStatSortMode = COLLECTION_STAT_SORT_NONE;
    private String collectionNameSearch = "";
    private String collectionFullEraFilter = COLLECTION_ERA_ALL;
    private String collectionFullTagFilter = COLLECTION_TAG_ALL;
    private String collectionFullPartyFilter = COLLECTION_PARTY_ALL;
    private String collectionFullStateFilter = COLLECTION_STATE_ALL;
    private String collectionFullRegionFilter = COLLECTION_REGION_ALL;
    private String collectionFullIdeologyFilter = COLLECTION_IDEOLOGY_ALL;
    private String collectionProgressSortMode = PROGRESS_SORT_ELIGIBLE_CLOSE;
    private String collectionProgressTypeFilter = PROGRESS_TYPE_BOTH;

    private java.util.List<President> activeDeckDraft = new ArrayList<President>();

    private CampaignMatchLauncher campaignMatchLauncher;

    // Normal Campaign Mode should be played manually through the board. This
    // testing switch is kept for economy/balance work and is exposed only from
    // the Campaign Menu, not on the main match/tournament screens.
    private boolean simTestMode = false;

    public RunCampaignMode() {
        this(null, null);
    }

    public RunCampaignMode(CampaignMatchLauncher campaignMatchLauncher) {
        this(campaignMatchLauncher, null);
    }

    public RunCampaignMode(
            CampaignMatchLauncher campaignMatchLauncher, CampaignNavigationHost navigationHost
    ) {
        this.campaignMatchLauncher = campaignMatchLauncher;
        this.navigationHost = navigationHost;
    }

    public void setCampaignMatchLauncher(CampaignMatchLauncher campaignMatchLauncher) {
        this.campaignMatchLauncher = campaignMatchLauncher;
    }

    public void setCampaignNavigationHost(CampaignNavigationHost navigationHost) {
        this.navigationHost = navigationHost;
    }

    /**
     * Builds Campaign Mode as a JPanel for the main one-window Campaign Clash
     * shell. The supplied host frame is used only as the parent for dialogs;
     * this class does not own or dispose it in embedded mode.
     */
    public JPanel buildEmbeddedPanel(JFrame hostFrame) {
        embeddedMode = true;
        ownsFrame = false;
        frame = hostFrame;

        campaign = new CampaignMode();
        initializeUiResources();
        rootPanel = buildRootPanel();
        return rootPanel;
    }

    /** Prepare the first campaign screen before the host replaces its home menu. */
    public boolean startEmbeddedCampaignSession() {
        return embeddedMode && startCampaignSession();
    }

    private boolean startCampaignSession() {
        choosingInitialSlot = true;
        try {
            if (!openStartingCampaign()) return false;
        } finally {
            choosingInitialSlot = false;
        }
        refreshDashboard();
        displayInitialCampaignDashboard();
        startPlayTimeUiTimer();
        return true;
    }

    public JPanel getRootPanel() {
        return rootPanel;
    }

    @Override
    public void run() {
        embeddedMode = false;
        ownsFrame = true;
        campaign = new CampaignMode();
        initializeUiResources();
        buildFrame();
        if (startCampaignSession()) {
            frame.setVisible(true);
        } else {
            frame.dispose();
        }
    }

    /**
     * Sets up shared scale, audio hook, CustomDialog images, and button art.
     */
    private void initializeUiResources() {
        GameFonts.installDefaults();
        Dimension fullScreenSize = Toolkit.getDefaultToolkit().getScreenSize();
        cardSize = (int) (fullScreenSize.width / 1920.0 * 275.0);
        if (cardSize <= 0) {
            cardSize = 275;
        }
        GameScrollBarUI.installDefaults(cardSize);

        soundtrackPlayer = GameAudioManager.initializeDefaultSoundtrack(PREFIX);

        CustomDialog.setGlobalScale(cardSize / 275.0);
        CustomDialog.setGlobalPlayer(soundtrackPlayer);
        CustomDialog.setGlobalFontSize((int) (16.0 * (cardSize / 225.0)));
        CustomDialog.preloadImages();

    }

    private void buildFrame() {
        frame = new JFrame("Campaign Clash - Campaign Mode");
        frame.setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        frame.setMinimumSize(new Dimension(900, 650));
        frame.setLayout(new BorderLayout(10, 10));
        installFrameIconAndCursor();

        rootPanel = buildRootPanel();
        frame.setContentPane(rootPanel);

        frame.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                confirmSaveAndQuit();
            }
        });

        applyFullScreenSizing();
    }

    private JPanel buildRootPanel() {
        JPanel root = new BackgroundPanel("files/campaign-smoked-walnut.png", BackgroundPanel.Scaling.COVER);
        root.setLayout(new BorderLayout());
        root.setBackground(new Color(52, 32, 22));

        root.add(new CampaignRibbon(cardSize), BorderLayout.NORTH);

        JPanel body = new JPanel(new BorderLayout(10, 10));
        body.setOpaque(false);
        body.setBorder(new EmptyBorder(0, 16, 16, 16));

        JPanel center = new JPanel(new BorderLayout(10, 10));
        center.setOpaque(false);
        bulletin = new CampaignBulletin();
        center.add(bulletin, BorderLayout.NORTH);
        bulletin.onOpenRecord(this::openCareerRecord);
        careerView = null;
        center.add(buildDisplayPanel(), BorderLayout.CENTER);
        body.add(center, BorderLayout.CENTER);
        body.add(buildButtonPanel(), BorderLayout.SOUTH);
        root.add(body, BorderLayout.CENTER);
        JPanel screens = new JPanel(new CardLayout());
        dashboardLayer = new JLayer<>(root);
        JPanel overlay = dashboardLayer.getGlassPane();
        overlay.setLayout(new BorderLayout());
        overlay.setBorder(new EmptyBorder(14, 24, 14, 24));
        overlay.setFocusCycleRoot(true);
        // A newspaper covers the campaign controls, including the transparent margins around the paper.
        MouseAdapter blockTable = new MouseAdapter() {};
        overlay.addMouseListener(blockTable);
        overlay.addMouseMotionListener(blockTable);
        overlay.addMouseWheelListener(e -> e.consume());
        screens.add(dashboardLayer, "Dashboard");
        return screens;
    }

    private void openCareerRecord() {
        if (careerView != null || campaign == null || campaign.getPlayer() == null) return;
        CampaignCareerRecord book = new CampaignCareerRecord(campaign);
        careerView = new CampaignCareerView(book, deckArt, indexArt, this::closeCareerRecord,
                match -> openArchivedPaper(new MatchEdition(book, match)));
        careerHost.add(careerView, "Career");
        ((CardLayout) careerHost.getLayout()).show(careerHost, "Career");
        careerView.transferFocus();
        playButtonSound();
    }

    private void closeCareerRecord() {
        if (careerView == null) return;
        closeArchivedPaper();
        ((CardLayout) careerHost.getLayout()).show(careerHost, "Campaign");
        careerHost.remove(careerView);
        careerView = null;
        bulletin.focusRecord();
        careerHost.revalidate();
        careerHost.repaint();
    }

    private void openArchivedPaper(MatchEdition edition) {
        JPanel overlay = dashboardLayer.getGlassPane();
        if (overlay.isVisible()) return;
        JButton back = makeDashboardButton("Back to Archive");
        back.addActionListener(event -> {
            closeArchivedPaper();
            careerView.focusArchive();
        });
        JButton more = edition.objectives.size() <= 5 ? null : makeDashboardButton("More objectives");
        CampaignNewspaper paper = new CampaignNewspaper(edition, imageCache, this::findResource,
                back, null, more, null);
        back.registerKeyboardAction(e -> back.doClick(0), KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0),
                JComponent.WHEN_FOCUSED);
        overlay.add(paper, BorderLayout.CENTER);
        overlay.setVisible(true);
        overlay.revalidate();
        overlay.repaint();
        back.requestFocusInWindow();
    }

    private void closeArchivedPaper() {
        JPanel overlay = dashboardLayer.getGlassPane();
        overlay.setVisible(false);
        overlay.removeAll();
    }

    private JPanel buildDisplayPanel() {
        BackgroundPanel outer = new BackgroundPanel("files/campaign-tavern-card-tray.png", 44, 37);
        outer.setLayout(new BorderLayout());
        outer.setBorder(new EmptyBorder(14, 14, 14, 14) {
            @Override public Insets getBorderInsets(Component tray, Insets insets) {
                if (careerView != null || collectionSpine == null || !collectionSpine.isVisible()) {
                    return super.getBorderInsets(tray, insets);
                }
                // The collection spine and case share the frame inside the tavern tray.
                double scale = tray.getWidth() / 1888.0;
                int side = Math.max(1, (int) Math.round(24 * scale));
                insets.set(0, side, Math.max(1, (int) Math.round(4 * scale)), side);
                return insets;
            }
        });
        outer.setBackground(new Color(200, 206, 179));

        displayTitleLabel = new JLabel("Campaign Dashboard", SwingConstants.CENTER);
        displayTitleLabel.setFont(GameFonts.font(Font.BOLD, Math.max(20, (int) (24 * (cardSize / 275.0)))));
        displayTitleLabel.setForeground(new Color(20, 35, 65));
        displayTitleLabel.setBorder(new EmptyBorder(0, 0, 10, 0));
        collectionSpine = new CampaignCollectionSpine(deckArt,
                () -> navigateRoster(this::displayActiveDeckCards), () -> navigateRoster(this::displayCollectionCards),
                () -> navigateRoster(this::displayPersonalCardHallOfFame), () -> navigateRoster(this::displayTrophyCabinet),
                () -> navigateRoster(this::displayObjectives));
        collectionSpine.setVisible(false);
        JPanel heading = new JPanel(new BorderLayout());
        heading.setOpaque(false);
        heading.add(collectionSpine, BorderLayout.NORTH);
        heading.add(displayTitleLabel, BorderLayout.CENTER);
        JPanel campaignContent = new JPanel(new BorderLayout());
        campaignContent.setOpaque(false);
        campaignContent.add(heading, BorderLayout.NORTH);

        displayPanel = new JPanel(new BorderLayout());
        displayPanel.setOpaque(false);
        displayScrollPane = new JScrollPane(displayPanel);
        displayScrollPane.setBorder(BorderFactory.createEmptyBorder());
        displayScrollPane.getVerticalScrollBar().setUnitIncrement(24);
        displayScrollPane.getHorizontalScrollBar().setUnitIncrement(24);
        displayScrollPane.setOpaque(false);
        displayScrollPane.getViewport().setOpaque(false);
        // Repaint the scrolling cards over the stationary tray lining.
        displayScrollPane.getViewport().setScrollMode(JViewport.SIMPLE_SCROLL_MODE);
        campaignContent.add(displayScrollPane, BorderLayout.CENTER);
        careerHost = new JPanel(new CardLayout());
        careerHost.setOpaque(false);
        careerHost.add(campaignContent, "Campaign");
        outer.add(careerHost, BorderLayout.CENTER);

        return outer;
    }

    private enum CampaignSection {
        QUICK_PLAY, LEAGUE, TOURNAMENTS, STORE, SETS, COLLECTION
    }

    private JPanel buildButtonPanel() {
        actionButtons = new ArrayList<>();
        navigationButtons.clear();
        final int gap = 8;
        JPanel buttonPanel = new JPanel(new GridLayout(1, 0, gap, 0)) {
            @Override
            public Dimension getPreferredSize() {
                Dimension size = super.getPreferredSize();
                Container parent = getParent();
                if (parent != null && parent.getWidth() > 0 && getComponentCount() > 0) {
                    Insets parentInsets = parent.getInsets();
                    Insets insets = getInsets();
                    int available = parent.getWidth() - parentInsets.left - parentInsets.right
                            - insets.left - insets.right;
                    int buttonWidth = Math.max(0, (available - gap * (getComponentCount() - 1)) / getComponentCount());
                    size.height = Math.min(size.height,
                            CampaignNavigationButton.heightForWidth(buttonWidth) + insets.top + insets.bottom);
                }
                return size;
            }
        };
        buttonPanel.setOpaque(false);
        buttonPanel.setBorder(new EmptyBorder(8, 0, 0, 0));
        Map<RailFace, ImageIcon> faces = new EnumMap<>(RailFace.class);
        for (RailFace face : RailFace.values()) {
            URL image = findResource("files/campaign-nav/" + face.fileName + ".png");
            if (image != null) faces.put(face, new ImageIcon(image));
        }
        addNavigationButton(buttonPanel, faces, CampaignSection.QUICK_PLAY, "Quick Play", this::displayMatchOptionsDashboard);
        addNavigationButton(buttonPanel, faces, CampaignSection.LEAGUE, "League", this::displayLeagueDashboard);
        addNavigationButton(buttonPanel, faces, CampaignSection.TOURNAMENTS, "Tournaments", this::displayTournamentsDashboard);
        addNavigationButton(buttonPanel, faces, CampaignSection.STORE, "Store", this::displayStoreDashboard);
        addNavigationButton(buttonPanel, faces, CampaignSection.SETS, "Sets", this::displaySetsDashboard);
        addNavigationButton(buttonPanel, faces, CampaignSection.COLLECTION, "Collection", this::displayActiveDeckCards);
        addNavigationButton(buttonPanel, faces, null, embeddedMode ? "Campaign Menu" : "Save and Quit", this::confirmSaveAndQuit);
        return buttonPanel;
    }

    private void addNavigationButton(JPanel panel, Map<RailFace, ImageIcon> faces, CampaignSection section,
            String label, Runnable action) {
        int width = Math.max(120, Math.round(250 * cardSize / 275f));
        JButton button = new CampaignNavigationButton(label, faces, width);
        button.addActionListener(event -> {
            closeCareerRecord();
            playButtonSound();
            action.run();
        });
        if (section != null) navigationButtons.put(section, button);
        actionButtons.add(button);
        panel.add(button);
    }

    private void selectCampaignSection(CampaignSection section) {
        navigationButtons.forEach((destination, button) -> button.setSelected(destination == section));
    }

    private enum RailFace {
        NORMAL("normal"), HOVER("hover"), PRESSED("pressed"), SELECTED("selected"),
        SELECTED_HOVER("selected-hover"), SELECTED_PRESSED("selected-pressed");

        private final String fileName;

        RailFace(String fileName) {
            this.fileName = fileName;
        }
    }

    /** The six faces share the same bounds, so the hit area stays stable during a press. */
    private static final class CampaignNavigationButton extends JButton {
        private static final Color CREAM = new Color(0xF6E4BA);
        private static final Color DARK = new Color(0x321C11);
        private static final int SOURCE_WIDTH = 500;
        private static final int SOURCE_HEIGHT = 176;
        private final Map<RailFace, ImageIcon> faces;
        private final int preferredWidth;

        CampaignNavigationButton(String name, Map<RailFace, ImageIcon> faces, int preferredWidth) {
            super(name);
            this.faces = faces;
            this.preferredWidth = preferredWidth;
            setPreferredSize(new Dimension(preferredWidth, heightForWidth(preferredWidth)));
            setOpaque(false);
            setBorderPainted(false);
            setContentAreaFilled(false);
            setFocusPainted(false);
            setRequestFocusEnabled(false);
            setRolloverEnabled(true);
            setForeground(CREAM);
            getInputMap(WHEN_FOCUSED).put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0, false), "pressed");
            getInputMap(WHEN_FOCUSED).put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0, true), "released");
        }

        static int heightForWidth(int width) {
            return Math.round(width * SOURCE_HEIGHT / (float) SOURCE_WIDTH);
        }

        private RailFace face(boolean pressed, boolean hovered) {
            if (isSelected()) {
                if (pressed) return RailFace.SELECTED_PRESSED;
                return hovered ? RailFace.SELECTED_HOVER : RailFace.SELECTED;
            }
            if (pressed) return RailFace.PRESSED;
            return hovered ? RailFace.HOVER : RailFace.NORMAL;
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            ButtonModel model = getModel();
            boolean pressed = isEnabled() && model.isPressed() && model.isArmed();
            boolean highlighted = isEnabled() && ButtonFocus.isHighlighted(this);
            ImageIcon artwork = faces.get(face(pressed, highlighted));
            int width = Math.min(preferredWidth, Math.min(getWidth(), getHeight() * SOURCE_WIDTH / SOURCE_HEIGHT));
            int height = heightForWidth(width);
            if (width <= 0 || height <= 0) return;
            int x = (getWidth() - width) / 2;
            int y = (getHeight() - height) / 2;
            Graphics2D g = (Graphics2D) graphics.create();
            try {
                g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                if (artwork != null) {
                    g.drawImage(artwork.getImage(), x, y, width, height, this);
                } else {
                    g.setColor(isSelected() ? new Color(0xD8B56D) : DARK);
                    g.fillRoundRect(x, y, width, height, 10, 10);
                }
                float scale = width / (float) SOURCE_WIDTH;
                Font labelFont = GameFonts.titleFont(Math.max(10f, 52f * scale));
                FontMetrics metrics = g.getFontMetrics(labelFont);
                int labelWidth = Math.round(width * 0.78f);
                while (labelFont.getSize2D() > 8f && metrics.stringWidth(getText()) > labelWidth) {
                    labelFont = labelFont.deriveFont(labelFont.getSize2D() - 0.5f);
                    metrics = g.getFontMetrics(labelFont);
                }
                int centerY = y + Math.round(height * 0.51f);
                int baseline = centerY + (metrics.getAscent() - metrics.getDescent()) / 2
                        + (pressed ? Math.max(1, Math.round(4 * scale)) : 0);
                g.setFont(labelFont);
                g.setColor(isSelected() ? DARK : CREAM);
                g.drawString(getText(), (getWidth() - metrics.stringWidth(getText())) / 2, baseline);
                if (!isEnabled()) {
                    g.setColor(new Color(29, 23, 19, 95));
                    g.fillRoundRect(x + 3, y + height / 10, width - 6, height * 4 / 5, 10, 10);
                }
            } finally {
                g.dispose();
            }
        }
    }

    private boolean openStartingCampaign() {
        boolean tryAutomaticResume = true;
        while (true) {
            campaign.migrateLegacySingleSaveIfNeeded();

            if (campaign.hasAnySaveSlot()) {
                final int defaultSlot = campaign.getDefaultContinueSlot();
                CampaignMode.SaveSlotSummary defaultSummary = campaign.getSaveSlotSummary(defaultSlot);
                if (tryAutomaticResume && defaultSummary.exists() && !defaultSummary.isCorrupt()
                        && !defaultSummary.hasPendingPlayableMatch()) {
                    OperationResult load = captureBooleanOutput(() -> campaign.loadCampaignFromSlot(defaultSlot));
                    if (load.success || offerAutomaticBackupRecovery(defaultSlot, load.output)) return true;
                }
                tryAutomaticResume = false;
                String welcomeName = !defaultSummary.exists()
                        ? "Campaign Manager"
                        : defaultSummary.getPlayerName();

                int choice = showChoiceDialog(
                        "Welcome back, " + PoliticalCapitalDisplay.htmlText(welcomeName) + "!\n\n"
                                + "Continue your active campaign, load another save slot, "
                                + "or start a new campaign.\n\n"
                                + "Current campaign:\n"
                                + slotSummaryHtml(defaultSummary, false)
                                + (defaultSummary.hasPendingPlayableMatch()
                                        ? "\n\nContinuing counts the interrupted match as a forfeit loss." : ""),
                        "files/setuptitle.PNG",
                        new String[] { "Continue Campaign", "Load Campaign", "New Campaign", "Quit" },
                        "settings",
                        1.2,
                        1.55
                );

                if (choice == 0) {
                    OperationResult result = captureBooleanOutput(() -> campaign.loadCampaignFromSlot(defaultSlot));
                    if (result.success || offerAutomaticBackupRecovery(defaultSlot, result.output)) return true;
                } else if (choice == 1) {
                    if (showLoadCampaignDialog(true)) {
                        return true;
                    }
                } else if (choice == 2) {
                    if (showStartNewCampaignSlotDialog()) {
                        return true;
                    }
                } else {
                    return false;
                }
            } else {
                return startNewCampaignFromDialog(1);
            }
        }
    }

    private boolean showStartNewCampaignSlotDialog() {
        List<CampaignMode.SaveSlotSummary> summaries = campaign.getSaveSlotSummaries();
        int choice = showSlotChoices(
                "Choose a save slot for the new campaign.\n\n"
                        + "Starting a new campaign in an occupied slot will overwrite that slot.",
                summaries, "Back", 1.15, 1.85);

        if (choice < 0 || choice >= summaries.size()) {
            return false;
        }

        CampaignMode.SaveSlotSummary selected = summaries.get(choice);
        int slot = selected.getSlotNumber();
        if (selected.exists()) {
            int confirm = showChoiceDialog(
                    slotSummaryHtml(selected, true)
                            + "\n\nThis will permanently overwrite Save Slot " + slot + ". Continue?",
                    MatchedWalnutArt.CONFIRM,
                    new String[] { "Yes, Overwrite", "No" },
                    "settings",
                    1.15,
                    1.45
            );
            if (confirm != 0) {
                return false;
            }
        }

        return startNewCampaignFromDialog(slot);
    }

    private boolean showLoadCampaignDialog(boolean startupMode) {
        while (true) {
            List<CampaignMode.SaveSlotSummary> summaries = campaign.getSaveSlotSummaries();
            int choice = showSlotChoices(
                    "Load Campaign\n\nChoose one of your Campaign Mode save slots.",
                    summaries, startupMode ? "Back" : "Cancel", 1.2, 1.95);

            if (choice < 0 || choice >= summaries.size()) {
                return false;
            }

            CampaignMode.SaveSlotSummary selected = summaries.get(choice);
            int slot = selected.getSlotNumber();

            if (!selected.exists()) {
                int emptyChoice = showChoiceDialog(
                        "Save Slot " + slot + " is empty.\n\nStart a new campaign in this slot?",
                        MatchedWalnutArt.SAVE_LOAD,
                        new String[] { "Start New Campaign", "Back" },
                        "settings",
                        0.95,
                        1.25
                );
                if (emptyChoice == 0) {
                    return startNewCampaignFromDialog(slot);
                }
                continue;
            }

            int action = showChoiceDialog(
                    slotSummaryHtml(selected, true)
                            + (selected.hasPendingPlayableMatch()
                                    ? "\n\nWarning: this save has an abandoned playable match. Continuing will count it as a forfeit loss."
                                    : ""),
                    MatchedWalnutArt.SAVE_LOAD,
                    new String[] { "Continue", "Rename Slot", "Duplicate Slot", "Delete Slot", "Back" },
                    "settings",
                    1.25,
                    1.7
            );

            if (action == 0) {
                OperationResult result = captureBooleanOutput(() -> campaign.loadCampaignFromSlot(slot));
                if (result.success) {
                    return true;
                }

                if (offerAutomaticBackupRecovery(slot, result.output)) {
                    return true;
                }
            } else if (action == 1) {
                renameSaveSlotFromMenu(slot, selected);
            } else if (action == 2) {
                duplicateSaveSlotFromMenu(slot);
            } else if (action == 3) {
                int confirm = showChoiceDialog(
                        "Delete Save Slot " + slot + "?\n\n"
                                + "This deletes the primary save and its automatic rollback backup. "
                                + "Manually exported backups are left untouched.",
                        MatchedWalnutArt.CONFIRM,
                        new String[] { "Yes, Delete", "No" },
                        "error",
                        0.9,
                        1.2
                );
                if (confirm == 0) {
                    boolean deletingOpenCampaign = !startupMode && slot == campaign.getActiveSaveSlot();
                    if (deleteConfirmedSlot(slot, deletingOpenCampaign) && deletingOpenCampaign) {
                        return false;
                    }
                }
            }
        }
    }

    private boolean offerAutomaticBackupRecovery(int slot, String loadFailureOutput) {
        if (campaign == null || !campaign.hasAutomaticBackup(slot)) {
            showShortDialog(
                    "Load Failed",
                    "Could not load Save Slot " + slot + ".\n\n"
                            + safeDialogText(loadFailureOutput, "No automatic backup is available."),
                    true
            );
            return false;
        }

        int recover = showChoiceDialog(
                "Save Slot " + slot + " could not be loaded.\n\n"
                        + "An automatic backup from the previous successful save is available. "
                        + "Restoring it will preserve the failed primary as a separate recovery file.",
                MatchedWalnutArt.SAVE_LOAD,
                new String[] { "Restore Automatic Backup", "Cancel" },
                "error",
                1.1,
                1.45
        );
        if (recover != 0) {
            return false;
        }

        OperationResult restoreResult = captureBooleanOutput(
                () -> campaign.restoreAutomaticBackup(slot)
        );
        if (!restoreResult.success) {
            showShortDialog(
                    "Restore Failed",
                    safeDialogText(
                            restoreResult.output,
                            "The automatic backup could not be restored."
                    ),
                    true
            );
            return false;
        }

        OperationResult reloadResult = captureBooleanOutput(
                () -> campaign.loadCampaignFromSlot(slot)
        );
        if (!reloadResult.success) {
            showShortDialog(
                    "Restore Failed",
                    "The automatic backup was copied into place, but it still could not be loaded.\n\n"
                            + safeDialogText(reloadResult.output, "Unknown load error."),
                    true
            );
            return false;
        }

        showShortDialog(
                MatchedWalnutArt.SAVE_LOAD,
                safeDialogText(
                        restoreResult.output,
                        "The automatic backup was restored successfully."
                ),
                false
        );
        return true;
    }

    private void renameSaveSlotFromMenu(final int slot, CampaignMode.SaveSlotSummary summary) {
        if (summary == null || !summary.exists()) {
            showShortDialog("Rename Failed", "That save slot is empty.", true);
            return;
        }

        String currentName = summary.getPlayerName();
        String newName = promptForCampaignName(
                "Rename Save Slot " + slot + ".\n\nCurrent campaign manager: " + currentName
                        + "\n\nEnter the new campaign manager:",
                MatchedWalnutArt.SAVE_LOAD
        );

        if (newName == null) {
            return;
        }
        newName = newName.trim();
        if (newName.isEmpty()) {
            showShortDialog("Rename Failed", "Campaign manager cannot be blank.", true);
            return;
        }

        final String cleanName = newName;
        OperationResult result = captureBooleanOutput(() -> campaign.renameSaveSlot(slot, cleanName));
        if (result.success) {
            refreshDashboard();
        }
        showShortDialog(
                MatchedWalnutArt.SAVE_LOAD,
                result.success
                        ? "Save Slot " + slot + " renamed to " + cleanName + "."
                        : "Could not rename Save Slot " + slot + ".",
                !result.success
        );
    }

    private void duplicateSaveSlotFromMenu(final int sourceSlot) {
        List<CampaignMode.SaveSlotSummary> summaries = campaign.getSaveSlotSummaries();
        ArrayList<CampaignMode.SaveSlotSummary> destinations = new ArrayList<CampaignMode.SaveSlotSummary>();
        for (CampaignMode.SaveSlotSummary summary : summaries) {
            if (summary != null && summary.getSlotNumber() != sourceSlot) {
                destinations.add(summary);
            }
        }

        if (destinations.isEmpty()) {
            showShortDialog("Duplicate Failed", "There is no other save slot available.", true);
            return;
        }

        int choice = showSlotChoices(
                "Duplicate Save Slot " + sourceSlot + "\n\nChoose a destination slot.",
                destinations, "Back", 1.1, 1.85);

        if (choice < 0 || choice >= destinations.size()) {
            return;
        }

        CampaignMode.SaveSlotSummary destination = destinations.get(choice);
        final int destinationSlot = destination.getSlotNumber();

        if (destination.exists()) {
            int confirm = showChoiceDialog(
                    slotSummaryHtml(destination, true)
                            + "\n\nDuplicating Save Slot " + sourceSlot
                            + " into Save Slot " + destinationSlot
                            + " will permanently overwrite this destination slot. Continue?",
                    MatchedWalnutArt.CONFIRM,
                    new String[] { "Yes, Overwrite", "No" },
                    "settings",
                    1.2,
                    1.55
            );
            if (confirm != 0) {
                return;
            }
        }

        OperationResult result = captureBooleanOutput(
                () -> campaign.duplicateSaveSlot(sourceSlot, destinationSlot)
        );
        showShortDialog(
                MatchedWalnutArt.SAVE_LOAD,
                result.success
                        ? "Save Slot " + sourceSlot + " duplicated into Save Slot "
                                + destinationSlot + "."
                        : "Could not duplicate Save Slot " + sourceSlot + ".",
                !result.success
        );
    }

    /** A blank submitted name and a dismissed form have different meanings during setup. */
    private String promptForCampaignName(String message, String heading) {
        CustomDialog form = new CustomDialog(frame, message, heading, null, "input");
        return form.getSelectedOption() == 0 ? form.getInputText() : null;
    }

    private boolean returnToCampaignAfterNaming;

    private boolean startNewCampaignFromDialog(int selectedSlot) {
        namingSlot = selectedSlot;
        returnToCampaignAfterNaming = !choosingInitialSlot;
        return true;
    }

    private void createGuidedCampaign(String name) {
        if (namingSlot == 0) return;
        CampaignMode candidate = new CampaignMode(name.isEmpty() ? "Player" : name);
        if (!captureBooleanOutput(() -> candidate.startNewCampaign(namingSlot, true)).success) {
            showShortDialog("Campaign creation failed", "Could not save the campaign in slot "
                    + namingSlot + ". Please try again.", true);
            return;
        }
        namingSlot = 0;
        campaign = candidate;
        refreshDashboard();
        displayInitialCampaignDashboard();
    }

    private void displayInitialCampaignDashboard() {
        closePackOpening();
        AchievementNotice.clear(frame);
        playableBefore = null;
        if (namingSlot == 0) {
            campaign.observeAchievements(goals -> AchievementNotice.show(frame, goals));
        }
        if (namingSlot != 0 || campaign.getStarterIntroduction() != null) {
            displayStarterCase();
        } else if (campaign.getPendingTournamentFinish() != null) {
            displayTournamentFinish(campaign.getPendingTournamentFinish());
        } else if (hasCompletedLeagueSeason()) {
            displayLeagueReview();
        } else {
            displayActiveDeckCards();
        }
    }

    private void removeStarterCase() {
        if (starterCase == null) return;
        rootPanel.remove(starterCase);
        starterCase = null;
        ((CardLayout) rootPanel.getLayout()).show(rootPanel, "Dashboard");
    }

    private void displayStarterCase() {
        removeStarterCase();
        leaveRosterScreen();
        StarterIntroduction intro = namingSlot == 0 ? campaign.getStarterIntroduction() : null;
        String manager = intro == null ? "" : campaign.getPlayer().getName();
        starterCase = new CampaignStarterCase(deckArt, imageCache, intro, manager, name -> {
            if (intro == null) createGuidedCampaign(name);
            else if (intro.ready()) finishStarter(intro, true);
            else if (campaign.getStarterIntroduction() == intro) {
                showPackOpenings(Collections.singletonList(intro.packs.get(intro.step)), null, null, null, () -> {
                    if (!campaign.advanceStarter(intro)) {
                        showShortDialog("Starter deck", "Could not save your progress. Your pack is safe to reopen.", true);
                    }
                    displayStarterCase();
                });
            }
        }, () -> {
            if (intro != null) finishStarter(intro, false);
            else {
                namingSlot = 0;
                removeStarterCase();
                if (returnToCampaignAfterNaming) displayInitialCampaignDashboard();
                else returnToMainHomeScreen();
            }
        });
        rootPanel.add(starterCase, "Starter case");
        ((CardLayout) rootPanel.getLayout()).show(rootPanel, "Starter case");
        rootPanel.revalidate();
        rootPanel.repaint();
    }

    private void finishStarter(StarterIntroduction intro, boolean play) {
        if (!campaign.advanceStarter(intro)) {
            showShortDialog("Starter deck", "Could not save your progress. Please try again.", true);
            return;
        }
        campaign.discardPackReveal();
        removeStarterCase();
        refreshDashboard();
        if (play) displayMatchOptionsDashboard();
        else displayActiveDeckCards();
    }

    void recordLiveRound(ObjectiveMatch match) {
        campaign.recordLiveRound(match);
    }

    /** Presents committed openings one at a time. Navigation and inspection never roll new cards. */
    private void showPackOpenings(List<CampaignMode.OpenedPack> packs, String storeCover, CampaignSet set,
            CampaignTournament tournament, Runnable finished) {
        if (packs.isEmpty()) {
            finished.run();
            return;
        }
        CampaignMode.OpenedPack pack = packs.get(0);
        boolean starter = pack.source == CampaignCardRecord.Source.STARTER_DECK;
        boolean last = packs.size() == 1;
        String next = !last ? "Next Pack" : starter ? "Add to Deck" : "Continue";
        String wrapper = storeCover != null ? "files/store/" + storeCover
                : CampaignRewardPacksView.wrapperPath(CampaignRewardPacksView.wrapperName(pack, set));
        String title = CampaignRewardPacksView.packTitle(pack, tournament);
        CampaignMode owner = campaign;
        long revealId = owner.getPackRevealId();
        // Wait until the whole batch has been revealed before offering its duplicate copies.
        JButton sell = last && !starter ? makeQuicksellButton(owner, revealId) : null;
        CampaignPackOpening screen = new CampaignPackOpening(imageCache, title, wrapper,
                pack.cards, pack.duplicates, next, sell, () -> {
                    if (campaign != owner || owner.getPackRevealId() != revealId) return;
                    closePackOpening();
                    if (last) {
                        if (!starter) owner.discardPackReveal(revealId);
                        finished.run();
                    } else {
                        showPackOpenings(packs.subList(1, packs.size()), storeCover, set, tournament, finished);
                    }
                });
        closePackOpening();
        openingScreen = screen;
        rootPanel.add(screen, "Pack opening");
        ((CardLayout) rootPanel.getLayout()).show(rootPanel, "Pack opening");
        rootPanel.revalidate();
        rootPanel.repaint();
        if (starter) screen.openPack();
    }

    private void closePackOpening() {
        if (openingScreen == null) return;
        rootPanel.remove(openingScreen);
        openingScreen = null;
        ((CardLayout) rootPanel.getLayout()).show(rootPanel, "Dashboard");
        rootPanel.revalidate();
        rootPanel.repaint();
    }

    private void displayMatchOptionsDashboard() {
        selectCampaignSection(CampaignSection.QUICK_PLAY);
        leaveRosterScreen();

        if (displayPanel == null) {
            return;
        }

        displayTitleLabel.setText("Quick Play");
        displayPanel.removeAll();
        displayPanel.setLayout(new BorderLayout());
        String subtitle = shouldUsePlayableMatches()
                ? "Choose a difficulty to start a match with your active deck."
                : "Choose a difficulty to simulate a match with your active deck.";
        displayPanel.add(new QuickPlayMenu(subtitle, getMatchModeHelpText(),
                buildMatchPoster("Easy", "Easy AI  ·  Full card pool", "easy.png"),
                buildMatchPoster("Medium", "Medium AI  ·  3.0+ card pool", "medium.png"),
                buildMatchPoster("Hard", "Hard AI  ·  5.0+ card pool", "hard.png")), BorderLayout.CENTER);
        updateDisplayPanel();
    }

    private CampaignMatchPoster buildMatchPoster(String difficulty, String opponent, String illustration) {
        JButton button = makeDashboardButton(getMatchActionVerb() + " " + difficulty);
        button.addActionListener(e -> playCampaignMatchFromUI(difficulty));
        return new CampaignMatchPoster(difficulty, opponent, "files/quick-play/" + illustration,
                campaign.getMatchWinRewardPC(difficulty), campaign.getMatchLossRewardPC(difficulty), button);
    }

    private boolean showingMenu(Class<? extends JPanel> menu) {
        return displayPanel != null && displayPanel.getComponentCount() == 1
                && menu.isInstance(displayPanel.getComponent(0));
    }

    private boolean shouldUsePlayableMatches() {
        return campaignMatchLauncher != null && !simTestMode;
    }

    private String getMatchActionVerb() {
        return shouldUsePlayableMatches() ? "Play" : "Sim";
    }

    private String getMatchModeHelpText() {
        if (shouldUsePlayableMatches()) {
            return "Matches launch the real Campaign Clash board with your active deck.";
        }
        if (simTestMode) {
            return "Sim/Test Mode is ON, so matches use the AI-vs-AI simulation engine.";
        }
        return "Playable matches are available when Campaign Mode is launched from the main Campaign Clash home screen.";
    }

    private String getSimTestMenuLabel() {
        return simTestMode ? "Disable Sim/Test Mode" : "Enable Sim/Test Mode";
    }

    private void toggleSimTestModeFromMenu() {
        simTestMode = !simTestMode;
        String modeText = simTestMode
                ? "Sim/Test Mode is now ON. Match and tournament buttons will simulate results for testing."
                : "Sim/Test Mode is now OFF. Campaign Mode will launch playable matches from the Campaign Clash board.";
        showShortDialog("Campaign Mode", modeText, false);

        if (showingMenu(QuickPlayMenu.class)) {
            displayMatchOptionsDashboard();
        } else if (showingMenu(LeagueMenu.class)) {
            displayLeagueDashboard();
        }
    }

    private JButton makeDashboardButton(String text) {
        JButton button = MatchedWalnutArt.action(text,
                Math.max(190, (int) (220 * (cardSize / 275.0))),
                Math.max(58, (int) (70 * (cardSize / 275.0))));
        button.addActionListener(e -> playButtonSound());
        return button;
    }

    private void hideCampaignWindowForPlayableMatch() {
        if (embeddedMode) {
            if (rootPanel != null) {
                rootPanel.setVisible(false);
            }
            return;
        }

        if (frame == null) {
            return;
        }

        frame.setVisible(false);
    }

    private void restoreCampaignWindowAfterPlayableMatch() {
        if (embeddedMode) {
            if (rootPanel != null) {
                rootPanel.setVisible(true);
            }
            if (navigationHost != null) {
                navigationHost.showCampaignModeScreen();
            }
            return;
        }

        if (frame == null) {
            return;
        }

        if (!frame.isVisible()) {
            frame.setVisible(true);
        }

        applyFullScreenSizing();
        frame.toFront();
        frame.requestFocus();
        frame.requestFocusInWindow();
    }

    private void returnFromPlayableMatch(Runnable showResult) {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(() -> returnFromPlayableMatch(showResult));
            return;
        }
        if (embeddedMode) {
            // Build the paper offscreen, then replace the table with the finished layout.
            try {
                showResult.run();
            } finally {
                restoreCampaignWindowAfterPlayableMatch();
            }
        } else {
            restoreCampaignWindowAfterPlayableMatch();
            showResult.run();
        }
    }

    private void playCampaignMatchFromUI(String difficulty) {
        if (campaign == null || campaign.getPlayer() == null) {
            showShortDialog("No Campaign Loaded", "Start or continue a campaign first.", true);
            return;
        }

        if (campaign.getActiveDeckSize() < campaign.getActiveDeckMaxSize()) {
            showShortDialog(
                    "Active Deck Not Ready",
                    "Your active deck needs " + campaign.getActiveDeckMaxSize()
                            + " cards before you can play a match.\nCurrent active deck: "
                            + campaign.getActiveDeckSize() + "/" + campaign.getActiveDeckMaxSize()
                            + "\nOpen more packs first or complete your custom deck.",
                    true
            );
            return;
        }

        if (shouldUsePlayableMatches()) {
            playPlayableMatchFromUI(difficulty);
        } else {
            playSimulatedMatchFromUI(difficulty);
        }
    }

    private void playPlayableMatchFromUI(final String difficulty) {
        final CampaignMatchConfig config = campaign.buildQuickMatchConfig(difficulty, true);
        String validationError = config.getValidationError();
        if (validationError != null && !validationError.isEmpty()) {
            showShortDialog("Playable Match Error", validationError, true);
            return;
        }

        launchPlayableMatch(config, "match", "Playable Match Error",
                this::displayMatchOptionsDashboard, result -> handlePlayableQuickMatchResult(difficulty, result));
    }

    private void handlePlayableQuickMatchResult(String difficulty, CampaignMatchResult result) {
        OperationResult applyResult = captureMatch(() -> campaign.applyQuickMatchResult(difficulty, result));
        refreshDashboard();
        displayMatchEdition(applyResult, this::displayMatchOptionsDashboard);
        setActionButtonsEnabled(true);
    }

    private void playSimulatedMatchFromUI(String difficulty) {
        setActionButtonsEnabled(false);
        displayMatchProgress(difficulty + " Match", "Simulating " + difficulty + " match...");

        simulateMatch(() -> {
            campaign.playSimulatedMatch(difficulty);
            return true;
        }, this::displayMatchOptionsDashboard,
                "Simulation Error", "Could not simulate match");
    }

    private void displayMatchProgress(String title, String message) {
        leaveRosterScreen();
        if (displayPanel == null) {
            return;
        }
        displayTitleLabel.setText(title);
        displayPanel.removeAll();
        displayPanel.setLayout(new BorderLayout());
        displayPanel.add(makeCenteredDisplayMessage(message), BorderLayout.CENTER);
        updateDisplayPanel();
    }

    private void launchPlayableMatch(CampaignMatchConfig config, String matchKind, String errorTitle,
            Runnable returnToMode, CampaignMatchCallback callback) {
        setActionButtonsEnabled(false);
        OperationResult pending = captureBooleanOutput(() -> campaign.beginPendingPlayableMatch(config));
        if (!pending.success) {
            setActionButtonsEnabled(true);
            returnToMode.run();
            showShortDialog(errorTitle, "Could not save the pending " + matchKind + ". The match was not launched.", true);
            return;
        }

        playableBefore = new MatchEdition.Before(campaign);
        displayMatchProgress(config.getMatchTitle(), "Launching playable " + matchKind
                + "...\nFinish the match on the Campaign Clash board to return here.");
        hideCampaignWindowForPlayableMatch();
        try {
            campaignMatchLauncher.launchCampaignMatch(config, result ->
                    returnFromPlayableMatch(() -> callback.onCampaignMatchComplete(result)));
        } catch (Exception ex) {
            playableBefore = null;
            captureBooleanOutput(() -> campaign.clearPendingPlayableMatch());
            restoreCampaignWindowAfterPlayableMatch();
            setActionButtonsEnabled(true);
            showShortDialog(errorTitle, "Could not launch playable " + matchKind + ":\n" + ex.getMessage(), true);
            returnToMode.run();
        }
    }

    private void simulateMatch(BooleanOperation simulation, Runnable returnToMode,
            String errorTitle, String errorMessage) {
        new SwingWorker<OperationResult, Void>() {
            @Override
            protected OperationResult doInBackground() {
                return captureMatch(simulation);
            }

            @Override
            protected void done() {
                try {
                    OperationResult result = get();
                    refreshDashboard();
                    displayMatchEdition(result, returnToMode);
                } catch (Exception ex) {
                    showShortDialog(errorTitle, errorMessage + ":\n" + ex.getMessage(), true);
                } finally {
                    setActionButtonsEnabled(true);
                }
            }
        }.execute();
    }

    private OperationResult captureMatch(BooleanOperation settle) {
        MatchEdition.Before before = playableBefore != null ? playableBefore : new MatchEdition.Before(campaign);
        campaign.takeSettledMatch();
        OperationResult outcome = captureBooleanOutput(settle);
        CampaignMatchResult settled = campaign.takeSettledMatch();
        MatchEdition published = campaign.takeSettledEdition();
        if (settled != null) outcome.edition = published == null ? new MatchEdition(campaign, before, settled) : published;
        if (!campaign.hasUnsettledResult()) playableBefore = null;
        return outcome;
    }

    private JButton newspaperAction(String label, Runnable run) {
        JButton button = makeDashboardButton(label);
        button.addActionListener(e -> run.run());
        return button;
    }

    private void displayMatchEdition(OperationResult outcome, Runnable returnToMode) {
        if (campaign.hasUnsettledResult()) {
            displaySaveRetry(returnToMode);
            return;
        }
        MatchEdition edition = outcome.edition;
        if (edition == null) {
            returnToMode.run();
            showShortDialog("Match result", outcome.output.trim().isEmpty()
                    ? "No completed result was recorded." : outcome.output.trim(), true);
            return;
        }
        CampaignMatchConfig config = edition.config;
        JButton back, next = null, extra = null;
        CampaignMode owner = campaign;
        long reveal = owner.getPackRevealId();
        // A tournament reward view takes ownership of these existing offers without rolling again.
        final boolean[] viewingRewards = { false };
        CampaignTournamentFinish finish = config.isTournamentMatch() ? owner.getPendingTournamentFinish() : null;
        boolean leagueFinished = config.isLeagueMatch() && hasCompletedLeagueSeason();
        if (finish != null) {
            back = newspaperAction("View Tournament Results", () -> displayTournamentFinish(finish));
        } else if (config.isTournamentMatch()) {
            CampaignTournament tournament = owner.getTournamentById(config.getTournamentId());
            int round = config.getTournamentRound();
            back = newspaperAction("Back to Tournaments", returnToMode);
            List<CampaignMode.OpenedPack> rewards = owner.getOpenedPacks();
            if (edition.result.didPlayerWin() && round < 3) {
                next = newspaperAction(round == 2 ? "Play Final" : "Play Round 2",
                        () -> playTournamentRoundFromUI(tournament, round + 1));
                if (!rewards.isEmpty()) {
                    extra = newspaperAction("View Rewards", () -> {
                        viewingRewards[0] = true;
                        showPackOpenings(rewards, null, null, tournament,
                                () -> displayTournamentRunDashboard(tournament, owner.getNextTournamentRound()));
                    });
                }
            }
        } else if (leagueFinished) {
            back = newspaperAction("View Season Review", this::displayLeagueReview);
        } else if (config.isLeagueMatch()) {
            CampaignLeagueSeason season = campaign.getActiveLeagueSeason();
            back = newspaperAction("Back to League", returnToMode);
            next = newspaperAction("Play Game " + season.getNextGameNumber(), () -> playLeagueGameFromUI(null));
        } else {
            back = newspaperAction("Back to Quick Play",returnToMode);
            next = newspaperAction("Play Again",() -> playCampaignMatchFromUI(config.getDifficulty()));
        }
        JButton more = edition.objectives.size() <= 5 ? null : makeDashboardButton("More objectives");
        CampaignNewspaper paper = new CampaignNewspaper(edition,imageCache,this::findResource,back,next,more,extra);
        paper.putClientProperty(FINISH_FOLLOWS, finish != null || leagueFinished);
        if (config.isTournamentMatch() && finish == null) {
            paper.addHierarchyListener(e -> {
                if ((e.getChangeFlags() & java.awt.event.HierarchyEvent.PARENT_CHANGED)!=0
                        && paper.getParent()==null && !viewingRewards[0] && owner.getPackRevealId()==reveal)
                    owner.discardPackReveal();
            });
        }
        leaveRosterScreen();
        displayPanel.removeAll();
        displayTitleLabel.setText("The Campaign Chronicle");
        displayPanel.setLayout(new BorderLayout());
        displayPanel.add(paper,BorderLayout.CENTER);
        updateDisplayPanel();
    }

    private void displayLeagueDashboard() {
        selectCampaignSection(CampaignSection.LEAGUE);
        leaveRosterScreen();

        if (displayPanel == null) {
            return;
        }

        displayTitleLabel.setText("League");
        displayPanel.removeAll();
        displayPanel.setLayout(new BorderLayout());
        CampaignLeagueSeason season = campaign == null ? null : campaign.getActiveLeagueSeason();
        CampaignLeagueDivision currentDivision = campaign == null ? null : campaign.getCurrentLeagueDivision();

        JButton primaryButton;
        if (hasCompletedLeagueSeason()) {
            displayLeagueReview();
            return;
        } else if (season != null) {
            primaryButton = makeDashboardButton(getMatchActionVerb() + " Next Game");
            primaryButton.addActionListener(e -> playLeagueGameFromUI(null));
        } else {
            primaryButton = makeDashboardButton(getMatchActionVerb() + " Game 1");
            primaryButton.setEnabled(currentDivision != null);
            primaryButton.addActionListener(e -> playLeagueGameFromUI(null));
        }

        LeaguePlacementPage placement = new LeaguePlacementPage(campaign,
                leagueLink("Divisions", this::displayLeagueDivisions),
                leagueLink("Records", this::displayLeagueRecords),
                leagueLink("Collection", this::displayCollectionCards));
        displayPanel.add(new LeagueMenu(placement, new LeagueSeasonPage(campaign, primaryButton)), BorderLayout.CENTER);
        updateDisplayPanel();
    }

    private JButton leagueLink(String caption, Runnable open) {
        JButton link = makeDashboardButton(caption);
        link.addActionListener(e -> open.run());
        return link;
    }

    private void playLeagueGameFromUI(CampaignLeagueDivision trophyDivision) {
        if (campaign == null || campaign.getPlayer() == null) {
            showShortDialog("No Campaign Loaded", "Start or continue a campaign first.", true);
            return;
        }
        boolean playable = shouldUsePlayableMatches();
        if (playable && campaignMatchLauncher == null) {
            showShortDialog(
                    "Playable Match Unavailable",
                    "Playable league games require Campaign Mode to be launched from the main Campaign Clash shell.\n"
                            + "Use Sim/Test Mode for now, or launch Campaign Mode from the main Campaign Clash home screen.",
                    true
            );
            return;
        }
        if (trophyDivision != null || !campaign.hasActiveLeagueSeason()) {
            OperationResult result = captureBooleanOutput(() -> trophyDivision == null
                    ? campaign.startLeagueSeason() : campaign.startLeagueTrophyRun(trophyDivision));
            refreshDashboard();
            if (!result.success) {
                displayLeagueDashboard();
                showShortDialog("League Unavailable", result.output == null || result.output.trim().isEmpty()
                        ? "Could not start League season." : result.output.trim(), true);
                return;
            }
        }
        if (campaign.getActiveLeagueSeason().isCompleted()) {
            showShortDialog("Season Complete", "Claim your League reward before starting another season.", false);
            return;
        }
        if (playable) {
            playPlayableLeagueGameFromUI();
        } else {
            playSimulatedLeagueGameFromUI();
        }
    }

    private void playPlayableLeagueGameFromUI() {
        final CampaignMatchConfig config;
        try {
            config = campaign.buildLeagueMatchConfig(true);
        } catch (Exception ex) {
            displayLeagueDashboard();
            showShortDialog("League Error", "Could not build league game:\n" + ex.getMessage(), true);
            return;
        }

        String validationError = config.getValidationError();
        if (validationError != null && !validationError.isEmpty()) {
            displayLeagueDashboard();
            showShortDialog("Playable League Error", validationError, true);
            return;
        }

        launchPlayableMatch(config, "League game", "Playable League Error",
                this::displayLeagueDashboard, this::handlePlayableLeagueGameResult);
    }

    private void handlePlayableLeagueGameResult(CampaignMatchResult result) {
        OperationResult applyResult = captureMatch(() -> campaign.applyLeagueMatchResult(result));
        refreshDashboard();
        displayMatchEdition(applyResult, this::displayLeagueDashboard);
        setActionButtonsEnabled(true);
    }

    private void playSimulatedLeagueGameFromUI() {
        setActionButtonsEnabled(false);
        displayMatchProgress("League Game", "Playing League game...");

        simulateMatch(() -> campaign.playLeagueGame(false), this::displayLeagueDashboard,
                "League Error", "Could not run League game");
    }

    private boolean hasCompletedLeagueSeason() {
        CampaignLeagueSeason season = campaign == null ? null : campaign.getActiveLeagueSeason();
        return season != null && season.isCompleted();
    }

    private void displayLeagueReview() {
        CampaignLeagueSeason season = campaign.getActiveLeagueSeason();
        CampaignLeagueDivision division = campaign.getActiveLeagueSeasonDivision();
        if (season == null || division == null) return;
        selectCampaignSection(CampaignSection.LEAGUE);
        boolean earnedPack = campaign.getLeagueSeasonRewardTier(season, division) != null;
        JButton claim = newspaperAction(earnedPack ? "Claim & Open Pack" : "Back to League", () -> {
            if (campaign.getActiveLeagueSeason() == season) claimLeagueRewardFromUI();
        });
        displayFinishReview("League Season Review", CampaignFinishReview.league(
                season, division, season.getGameScores(), season.getEarnedPC(), claim));
    }

    private void displayFinishReview(String title, CampaignFinishReview review) {
        leaveRosterScreen();
        displayTitleLabel.setText(title);
        displayPanel.removeAll();
        displayPanel.setLayout(new BorderLayout());
        displayPanel.add(review, BorderLayout.CENTER);
        updateDisplayPanel();
    }

    private void claimLeagueRewardFromUI() {
        if (campaign == null || campaign.getPlayer() == null) {
            showShortDialog("No Campaign Loaded", "Start or continue a campaign first.", true);
            return;
        }
        CampaignLeagueSeason season = campaign.getActiveLeagueSeason();
        if (season == null) {
            showShortDialog("No Active Season", "There is no completed League season to claim.", true);
            return;
        }
        if (!season.isCompleted()) {
            showShortDialog("Season Incomplete", "Finish all " + season.getSeasonLength()
                    + " League games before claiming your final reward.", true);
            return;
        }

        OperationResult result = captureBooleanOutput(() -> campaign.claimLeagueSeasonReward());
        refreshDashboard();
        if (!result.success) {
            displayLeagueReview();
            showShortDialog("League Reward Error", result.output == null ? "Could not claim reward." : result.output.trim(), true);
            return;
        }
        showPackOpenings(campaign.getOpenedPacks(), null, null, null, this::displayLeagueDashboard);
    }

    private void displayLeagueDivisions() {
        displayLeagueRegister(false, campaign.getCurrentLeagueDivision());
    }

    private void displayLeagueRecords() {
        displayLeagueRegister(true, campaign.getCurrentLeagueDivision());
    }

    private void displayLeagueRegister(boolean records, CampaignLeagueDivision selected) {
        leaveRosterScreen();
        if (displayPanel == null) return;
        displayTitleLabel.setText(records ? "League Records" : "League Divisions");
        displayPanel.removeAll();
        displayPanel.setLayout(new BorderLayout());
        displayPanel.add(new LeagueRegister(campaign, imageCache, records, selected,
                leagueLink("Back to League", this::displayLeagueDashboard), this::playButtonSound,
                division -> displayLeagueRegister(!records, division), this::playLeagueGameFromUI), BorderLayout.CENTER);
        updateDisplayPanel();
    }

    private void displayTournamentsDashboard() {
        selectCampaignSection(CampaignSection.TOURNAMENTS);
        if (campaign != null && campaign.hasUnsettledTournamentRound()) {
            displayUnsettledTournamentRound();
            return;
        }
        if (campaign != null && campaign.getPendingTournamentFinish() != null) {
            displayTournamentFinish(campaign.getPendingTournamentFinish());
            return;
        }
        leaveRosterScreen();

        if (displayPanel == null) {
            return;
        }

        displayTitleLabel.setText("Tournaments");
        displayPanel.removeAll();
        displayPanel.setLayout(new BorderLayout());

        CampaignTournament activeTournament = campaign == null ? null : campaign.getActiveTournament();
        List<TournamentTile> tiles = new ArrayList<>();
        if (campaign != null) {
            for (CampaignTournament tournament : campaign.getActiveCampaignTournaments()) {
                tiles.add(buildTournamentTile(tournament, activeTournament));
            }
        }
        JButton refresh = tournamentButton("Refresh Rotation", this::displayTournamentsDashboard);
        JButton resume = activeTournament != null ? tournamentButton("Continue Current Run",
                () -> playTournamentFromUI(activeTournament)) : null;
        displayPanel.add(new TournamentMenu(campaign, tiles, refresh, resume,
                this::displayTournamentsDashboard), BorderLayout.CENTER);
        updateDisplayPanel();
    }

    private TournamentTile buildTournamentTile(CampaignTournament tournament, CampaignTournament activeTournament) {
        boolean hasRun = activeTournament != null;
        boolean current = tournament.equals(activeTournament);
        boolean active = campaign.isTournamentActive(tournament);
        boolean eligible = campaign.canEnterTournament(tournament);
        String action;
        if (current) {
            action = "Continue Run";
        } else if (hasRun) {
            action = "Current Run Active";
        } else if (!active) {
            action = "Rotated Out";
        } else {
            action = eligible ? "Enter" : "Locked";
        }

        JButton enter = tournamentButton(action, () -> playTournamentFromUI(tournament));
        enter.setEnabled(current || (!hasRun && active && eligible));
        if (!enter.isEnabled()) {
            String reason;
            if (hasRun) {
                reason = "Finish your current tournament run before entering another.";
            } else if (!active) {
                reason = "This cup can be entered when it returns to rotation.";
            } else {
                int missing = tournament.getRequiredCards() - campaign.getOwnedCountForTournament(tournament);
                reason = "Collect " + missing + " more eligible " + (missing == 1 ? "card." : "cards.");
            }
            enter.setToolTipText(reason);
            enter.getAccessibleContext().setAccessibleDescription(reason);
        }
        JButton cards = tournamentButton("View Cards", () -> displayTournamentCollectionView(tournament));
        double strength = current || eligible ? getTournamentDeckStrengthForDisplay(tournament) : 0;
        return new TournamentTile(campaign, tournament, current, enter, cards, strength);
    }

    private JButton tournamentButton(String caption, Runnable action) {
        JButton button = makeDashboardButton(caption);
        button.addActionListener(e -> action.run());
        return button;
    }

    private void displayTournamentCollectionView(CampaignTournament tournament) {
        if (campaign == null || tournament == null) {
            return;
        }

        collectionFirstIndex = 0;
        collectionSheetOpen = false;
        collectionNameSearch = "";
        collectionOwnershipFilter = COLLECTION_OWNERSHIP_OWNED;
        if (tournament.isEraTournament()) {
            collectionScopeMode = COLLECTION_SCOPE_ERA;
            collectionEraFilterId = tournament.getId();
        } else if (tournament.isTagTournament()) {
            collectionScopeMode = COLLECTION_SCOPE_TAG;
            collectionTagFilter = tournament.getScopeName();
        } else {
            collectionScopeMode = COLLECTION_SCOPE_ALL;
        }
        displayCollectionCards();
    }

    private void playTournamentFromUI(CampaignTournament tournament) {
        if (campaign == null || campaign.getPlayer() == null) {
            showShortDialog("No Campaign Loaded", "Start or continue a campaign first.", true);
            return;
        }
        if (tournament == null) {
            showShortDialog("Tournament Error", "That tournament does not exist.", true);
            return;
        }

        CampaignTournament activeTournament = campaign.getActiveTournament();
        if (activeTournament != null) {
            if (activeTournament.equals(tournament)) {
                displayTournamentRunDashboard(activeTournament, campaign.getNextTournamentRound());
            } else {
                showShortDialog(
                        "Current Run Active",
                        "Finish your current " + activeTournament.getTournamentName()
                                + " run before starting another tournament.",
                        true
                );
            }
            return;
        }

        if (!campaign.isTournamentActive(tournament)) {
            showShortDialog(
                    "Tournament Rotated Out",
                    tournament.getTournamentName() + " is not active right now.\n\n"
                            + "Active eras: " + campaign.getActiveEraNamesText()
                            + "\nNext rotation: " + campaign.getTournamentRotationCountdownText(),
                    true
            );
            return;
        }
        if (!campaign.canEnterTournament(tournament)) {
            showShortDialog(
                    "Tournament Locked",
                    campaign.getTournamentEligibilityText(tournament),
                    true
            );
            return;
        }

        if (campaign.isTournamentRotationClose()) {
            showShortDialog(
                    "Rotation Soon",
                    "The tournament rotation changes in " + campaign.getTournamentRotationCountdownText()
                            + ".\n\nStarting now is safe: this tournament run will stay locked in until you finish, lose, or forfeit it.",
                    false
            );
        }

        // Entering the tournament screen is now only a preview. The run is not
        // locked, and the attempt is not recorded, until the player actually
        // clicks Play/Sim for Round 1.
        displayTournamentRunDashboard(tournament, 1);
    }

    private void displayTournamentRunDashboard(CampaignTournament tournament, int nextRound) {
        if (campaign.hasUnsettledTournamentRound()) {
            displayUnsettledTournamentRound();
            return;
        }
        leaveRosterScreen();

        if (displayPanel == null) {
            return;
        }

        displayTitleLabel.setText(tournament.getTournamentName());
        displayPanel.removeAll();
        displayPanel.setLayout(new BorderLayout());
        List<President> deck = new ArrayList<>(getTournamentDeckForDisplay(tournament));
        deck.sort(PRESIDENT_RATING_ORDER);
        JButton back = tournamentButton("Back to Tournaments", this::displayTournamentsDashboard);
        JButton play = tournamentButton(getMatchActionVerb() + " Round " + nextRound,
                () -> playTournamentRoundFromUI(tournament, nextRound));
        displayPanel.add(new TournamentProgramPanel(campaign, tournament, nextRound, deck,
                calculateSortedDeckStrength(deck), deckArt, back, play, this::inspectWorkspaceCard), BorderLayout.CENTER);
        updateDisplayPanel();
    }

    private boolean hasStartedTournamentRun(CampaignTournament tournament) {
        return campaign != null && tournament != null && tournament.equals(campaign.getActiveTournament());
    }

    private List<President> getTournamentDeckForDisplay(CampaignTournament tournament) {
        if (hasStartedTournamentRun(tournament)) {
            return campaign.getLockedTournamentDeck();
        }
        return campaign == null || tournament == null
                ? new ArrayList<President>()
                : campaign.getTournamentActiveDeck(tournament);
    }

    private double getTournamentDeckStrengthForDisplay(CampaignTournament tournament) {
        return calculateDeckStrength(getTournamentDeckForDisplay(tournament));
    }

    private void playTournamentRoundFromUI(CampaignTournament tournament, int roundNumber) {
        if (campaign == null || campaign.getPlayer() == null) {
            showShortDialog("No Campaign Loaded", "Start or continue a campaign first.", true);
            return;
        }
        CampaignTournament active = campaign.getActiveTournament();
        if (tournament == null || (active != null && !active.equals(tournament))
                || roundNumber != campaign.getNextTournamentRound()) {
            displayTournamentsDashboard();
            return;
        }
        if (active == null && !campaign.isTournamentActive(tournament)) {
            showShortDialog("Tournament Rotated Out", tournament.getTournamentName() + " has rotated out.", true);
            displayTournamentsDashboard();
            return;
        }
        if (active == null && !campaign.canEnterTournament(tournament)) {
            showShortDialog("Tournament Locked", campaign.getTournamentEligibilityText(tournament), true);
            return;
        }
        if (shouldUsePlayableMatches()) {
            playPlayableTournamentRoundFromUI(tournament, roundNumber);
        } else {
            playSimulatedTournamentRoundFromUI(tournament, roundNumber);
        }
    }

    private void playPlayableTournamentRoundFromUI(final CampaignTournament tournament, final int roundNumber) {
        if (campaignMatchLauncher == null) {
            showShortDialog(
                    "Playable Match Unavailable",
                    "Playable tournament rounds require Campaign Mode to be launched from the main Campaign Clash shell.\n"
                            + "Use Sim/Test Mode for now, or launch Campaign Mode from the main Campaign Clash home screen.",
                    true
            );
            return;
        }
        final CampaignMatchConfig config;
        try {
            config = campaign.buildTournamentRoundConfig(tournament, roundNumber, null, true);
        } catch (Exception ex) {
            showShortDialog("Tournament Error", "Could not build playable round:\n" + ex.getMessage(), true);
            return;
        }

        String validationError = config.getValidationError();
        if (validationError != null && !validationError.isEmpty()) {
            showShortDialog("Playable Round Error", validationError, true);
            return;
        }

        launchPlayableMatch(config, "tournament round", "Playable Round Error",
                () -> displayTournamentRunDashboard(tournament, roundNumber), result -> handlePlayableTournamentRoundResult(tournament, roundNumber, result));
    }

    private void handlePlayableTournamentRoundResult(
            CampaignTournament tournament, int roundNumber, CampaignMatchResult result
    ) {
        OperationResult applyResult = captureMatch(
                () -> campaign.applyTournamentRoundResult(tournament, roundNumber, result)
        );
        refreshDashboard();
        displayMatchEdition(applyResult, this::displayTournamentsDashboard);
        setActionButtonsEnabled(true);
    }

    private void playSimulatedTournamentRoundFromUI(CampaignTournament tournament, int roundNumber) {
        setActionButtonsEnabled(false);
        displayMatchProgress(tournament.getTournamentName() + " - Round " + roundNumber,
                "Playing Round " + roundNumber + " of " + tournament.getTournamentName() + "...");

        simulateMatch(() -> campaign.playTournamentRound(tournament, roundNumber), this::displayTournamentsDashboard,
                "Tournament Error", "Could not run tournament round");
    }

    private void displayTournamentFinish(CampaignTournamentFinish finish) {
        if (finish != campaign.getPendingTournamentFinish()) return;
        selectCampaignSection(CampaignSection.TOURNAMENTS);
        List<CampaignMode.OpenedPack> packs = finish.getFinalPacks();
        JButton back = newspaperAction("Back to Tournaments", () -> {
            if (dismissTournamentFinish(finish)) {
                campaign.discardPackReveal();
                displayTournamentsDashboard();
            }
        });
        JButton reveal = packs.isEmpty() ? null : newspaperAction(
                packs.size() == 1 ? "Reveal Pack" : "Reveal " + packs.size() + " Packs", () -> {
                    if (!campaign.prepareTournamentFinishReveal(finish)) return;
                    showPackOpenings(packs, null, null, finish.getTournament(), () -> {
                        if (dismissTournamentFinish(finish)) {
                            displayTournamentsDashboard();
                        }
                    });
                });
        displayFinishReview("Tournament Results", CampaignFinishReview.tournament(finish, back, reveal));
    }

    private boolean dismissTournamentFinish(CampaignTournamentFinish finish) {
        if (finish != campaign.getPendingTournamentFinish()) return false;
        if (campaign.dismissTournamentFinish(finish)) return true;
        showShortDialog("Tournament Results", "Your finish could not be saved. Please try again.", true);
        return false;
    }

    private void displayUnsettledTournamentRound() {
        displaySaveRetry(this::displayTournamentsDashboard);
    }

    private void displaySaveRetry(Runnable returnToMode) {
        leaveRosterScreen();
        displayTitleLabel.setText("Save match result");
        displayPanel.removeAll();
        displayPanel.setLayout(new BorderLayout(12, 12));
        displayPanel.add(makeCenteredDisplayMessage(
                "Your result could not be saved. Keep the game open and retry to record this match."
        ), BorderLayout.CENTER);
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.CENTER));
        actions.setOpaque(false);
        JButton retry = makeDashboardButton("Retry saving round");
        retry.addActionListener(e -> {
            OperationResult outcome = captureMatch(campaign::retryUnsettledResult);
            refreshDashboard();
            displayMatchEdition(outcome, returnToMode);
        });
        actions.add(retry);
        displayPanel.add(actions, BorderLayout.SOUTH);
        updateDisplayPanel();
    }

    private void displayTrophyCabinet() {
        selectCampaignSection(CampaignSection.COLLECTION);
        leaveRosterScreen();
        if (displayPanel == null) return;

        displayTitleLabel.setText("Trophy Cabinet");
        displayPanel.removeAll();
        displayPanel.setLayout(new BorderLayout());
        showRosterHeader("Trophy Cabinet");

        displayPanel.add(new CampaignTrophyCabinet(deckArt, campaign, this::playButtonSound), BorderLayout.CENTER);
        updateDisplayPanel();
    }

    private void displayObjectives() {
        selectCampaignSection(CampaignSection.COLLECTION);
        leaveRosterScreen();
        CampaignObjectiveProgress progress = campaign.getPlayer().getObjectiveProgress();
        displayTitleLabel.setText("Objectives");
        displayPanel.removeAll();
        displayPanel.setLayout(new BorderLayout(0, 6));
        showRosterHeader("Objectives");
        displayPanel.add(new CampaignObjectivesPanel(deckArt, progress, this::playButtonSound, objective -> {
            playButtonSound();
            if (!campaign.collectObjectiveReward(objective)) {
                showShortDialog("Collect Reward", "Could not save this reward claim. Please try again.", true);
                return false;
            }
            refreshDashboard();
            return true;
        }), BorderLayout.CENTER);
        updateDisplayPanel();
    }

    private void displayStoreDashboard() {
        if (campaign == null || displayPanel == null) return;
        List<CampaignStorePanel.Entry> entries = new ArrayList<>();
        entries.add(storePack(CampaignEconomy.CAMPAIGN_TRAIL_PACK, campaign.getCampaignTrailPack(),
                "campaign-trail-pack.png"));
        entries.add(storePack(CampaignEconomy.STANDARD_PACK, campaign.getStandardPack(), "standard-pack.png"));
        entries.add(storePack(CampaignEconomy.ELITE_PACK, campaign.getElitePack(), "elite-pack.png"));
        entries.add(storePack(CampaignEconomy.FILLER_PACK, campaign.getFillerPack(), "filler-pack.png"));
        entries.add(storePack(CampaignEconomy.STAR_PACK, campaign.getStarPack(), "star-pack.png"));
        entries.add(storeFamily(CampaignEconomy.ERA_PROSPECT_PACK, ERA_FAMILY_COVER, null,
                "Choose Era", this::displayEraProspectDashboard));
        entries.add(storeFamily(CampaignEconomy.TAG_PROSPECT_PACK, TAG_FAMILY_COVER, "Most tags",
                "Choose Tag", this::displayTagProspectDashboard));
        entries.add(storeFamily(CampaignEconomy.STATE_CAMPAIGN_TRAIL_PACK, STATE_TRAIL_COVER, null,
                "Choose State", this::displayStateCampaignTrailDashboard));
        entries.add(storeFamily(CampaignEconomy.IDEOLOGY_STAR_PACK, "star-pack.png", null,
                "Choose Ideology", this::displayIdeologyStarDashboard));
        showStoreScreen("Store", "", entries, null);
    }

    private CampaignStorePanel.Entry storePack(CampaignEconomy.PackDefinition definition,
            CampaignPack pack, String art) {
        return new CampaignStorePanel.Entry(definition.getDisplayName(), art, definition.getCardCount(),
                definition.getMinRating(), definition.getMaxRating(), null, pack.getCost(), "",
                "Open Pack", pack.hasEligibleCards(),
                () -> openStorePackFromUI(definition.getDisplayName(), art, pack, this::displayStoreDashboard,
                        () -> campaign.buyPack(definition.getDisplayName(), pack)));
    }

    private CampaignStorePanel.Entry storeFamily(CampaignEconomy.PackDefinition definition,
            String art, String priceLabel, String action, Runnable choose) {
        return new CampaignStorePanel.Entry(definition.getDisplayName(), art, definition.getCardCount(),
                definition.getMinRating(), definition.getMaxRating(), priceLabel, definition.getCostPC(), "",
                action, true, choose);
    }

    private void showStoreScreen(String heading, String note, List<CampaignStorePanel.Entry> entries,
            Runnable back) {
        showStoreScreen(heading, note, entries, back, Collections.emptyList());
    }

    private void showStoreScreen(String heading, String note, List<CampaignStorePanel.Entry> entries,
            Runnable back, List<String> jumpChoices) {
        if (displayPanel == null || campaign == null || campaign.getPlayer() == null) return;
        selectCampaignSection(CampaignSection.STORE);
        leaveRosterScreen();
        displayTitleLabel.setText(heading);
        if (storeArt == null) storeArt = new CampaignStorePanel.Art(this::findResource, imageCache);
        displayPanel.removeAll();
        displayPanel.setLayout(new BorderLayout());
        displayPanel.add(new CampaignStorePanel(storeArt, heading, note, entries,
                () -> campaign.getPlayer().getPC(), back, jumpChoices, this::playButtonSound), BorderLayout.CENTER);
        updateDisplayPanel();
    }


    private void displayEraProspectDashboard() {
        List<CampaignStorePanel.Entry> entries = new ArrayList<>();
        for (CampaignTournament tournament : campaign.getActiveEraTournaments()) {
            CampaignPack pack = campaign.getEraProspectPack(tournament);
            String name = campaign.getEraProspectPackName(tournament);
            entries.add(buildScopedPackEntry(name, prospectStoreCover(tournament), pack,
                    CampaignEconomy.ERA_PROSPECT_PACK, tournamentPackDetail(tournament),
                    this::displayEraProspectDashboard, () -> campaign.buyEraProspectPack(tournament)));
        }
        showStoreScreen("Era Prospect Packs",
                "Choose an active era. Next rotation in " + campaign.getTournamentRotationCountdownText() + ".",
                entries, this::displayStoreDashboard);
    }

    private void displayTagProspectDashboard() {
        List<CampaignStorePanel.Entry> entries = new ArrayList<>();
        for (CampaignTournament tournament : campaign.getActiveTagTournaments()) {
            CampaignPack pack = campaign.getTagProspectPack(tournament);
            if (pack != null) {
                String name = campaign.getTagProspectPackName(tournament);
                entries.add(buildScopedPackEntry(name, prospectStoreCover(tournament), pack,
                        CampaignEconomy.TAG_PROSPECT_PACK, tournamentPackDetail(tournament),
                        this::displayTagProspectDashboard, () -> campaign.buyTagProspectPack(tournament)));
            }
        }
        showStoreScreen("Tag Prospect Packs",
                "Choose an active tag. Next rotation in " + campaign.getTournamentRotationCountdownText() + ".",
                entries, this::displayStoreDashboard);
    }

    private String tournamentPackDetail(CampaignTournament tournament) {
        return campaign.getOwnedCountForTournament(tournament) + " / " + tournament.getRequiredCards()
                + " owned for tournament entry";
    }

    private void displayStateCampaignTrailDashboard() {
        List<CampaignStorePanel.Entry> entries = new ArrayList<>();
        List<String> states = campaign.getAvailableStatePackStates();
        for (String state : states) {
            CampaignPack pack = campaign.getStateCampaignTrailPack(state);
            String name = campaign.getStateCampaignTrailPackName(state);
            entries.add(buildScopedPackEntry(name, STATE_TRAIL_COVER, pack,
                    CampaignEconomy.STATE_CAMPAIGN_TRAIL_PACK, eligiblePackDetail(pack),
                    this::displayStateCampaignTrailDashboard, () -> campaign.buyStateCampaignTrailPack(state)));
        }
        showStoreScreen("State Campaign Trail Packs", "Choose a state to see its Campaign Trail Pack.",
                entries, this::displayStoreDashboard, states);
    }

    private void displayIdeologyStarDashboard() {
        List<CampaignStorePanel.Entry> entries = new ArrayList<>();
        for (String ideology : campaign.getAvailableIdeologyPackIdeologies()) {
            CampaignPack pack = campaign.getIdeologyStarPack(ideology);
            String name = campaign.getIdeologyStarPackName(ideology);
            entries.add(buildScopedPackEntry(name, ideologyStoreCover(ideology), pack,
                    CampaignEconomy.IDEOLOGY_STAR_PACK, eligiblePackDetail(pack),
                    this::displayIdeologyStarDashboard, () -> campaign.buyIdeologyStarPack(ideology)));
        }
        showStoreScreen("Ideology Star Packs", "Choose an ideology to see its Star Pack.",
                entries, this::displayStoreDashboard);
    }

    private String prospectStoreCover(CampaignTournament tournament) {
        String scope = tournament.getScopeName().toLowerCase(Locale.ROOT).replace(' ', '-');
        String file = scope + "-prospect-pack.png";
        if (findResource("files/store/" + file) != null) {
            return file;
        }
        return tournament.isEraTournament() ? ERA_FAMILY_COVER : TAG_FAMILY_COVER;
    }

    private static String ideologyStoreCover(String ideology) {
        switch (ideology.toLowerCase(Locale.ROOT)) {
            case "conservative":
                return "conservative-star-pack.png";
            case "libertarian":
                return "libertarian-star-pack.png";
            case "populist":
                return "populist-star-pack.png";
            case "progressive":
                return "progressive-star-pack.png";
            default:
                return "star-pack.png";
        }
    }

    private static String eligiblePackDetail(CampaignPack pack) {
        int count = pack.eligibleCards().size();
        return count + (count == 1 ? " eligible candidate" : " eligible candidates");
    }

    private CampaignStorePanel.Entry buildScopedPackEntry(
            String name, String cover, CampaignPack pack, CampaignEconomy.PackDefinition definition,
            String detail, Runnable rebuildShelf, PackPurchase purchase
    ) {
        int candidateCount = Math.min(pack.cardCount(), pack.eligibleCards().size());
        return new CampaignStorePanel.Entry(name, cover, candidateCount,
                definition.getMinRating(), definition.getMaxRating(), null, pack.getCost(), detail,
                "Open Pack", pack.hasEligibleCards(), () -> openStorePackFromUI(name, cover, pack, rebuildShelf, purchase));
    }

    private void openStorePackFromUI(String packName, String cover, CampaignPack pack, Runnable rebuildShelf,
            PackPurchase purchase) {
        if (campaign == null || campaign.getPlayer() == null) {
            showShortDialog("No Campaign Loaded", "Start or continue a campaign first.", true);
            return;
        }
        if (pack == null) {
            showShortDialog("Pack Error", "That pack does not exist.", true);
            return;
        }
        if (campaign.getPlayer().getPC() < pack.getCost()) {
            showPackShortfall(packName, pack.getCost(), campaign.getPlayer().getPC());
            return;
        }

        OperationResult result = captureBooleanOutput(() -> purchase.buy());
        refreshDashboard();

        if (!result.success) {
            showShortDialog(
                    "Pack Error",
                    result.output == null || result.output.trim().isEmpty()
                            ? "Could not open " + packName + "."
                            : result.output.trim(),
                    true
            );
            return;
        }

        CampaignStorePanel previous = showingMenu(CampaignStorePanel.class)
                ? (CampaignStorePanel) displayPanel.getComponent(0) : null;
        showPackOpenings(campaign.getOpenedPacks(), cover, null, null, () -> {
            rebuildShelf.run();
            if (previous != null && showingMenu(CampaignStorePanel.class)) {
                ((CampaignStorePanel) displayPanel.getComponent(0)).restoreBrowsingFrom(previous);
            }
        });
    }

    private interface PackPurchase {
        boolean buy();
    }

    private void displaySetsDashboard() {
        if (campaign == null || campaign.getPlayer() == null || displayPanel == null) {
            return;
        }
        selectCampaignSection(CampaignSection.SETS);
        leaveRosterScreen();
        displayTitleLabel.setText("Sets");
        displayPanel.removeAll();
        displayPanel.setLayout(new BorderLayout());
        if (setsPanel == null || !setsPanel.showsPlayer(campaign.getPlayer())) {
            setsPanel = new CampaignSetsPanel(campaign, this::redeemSetFromUI, this::displayDuplicateInventory,
                    imageCache, this::playButtonSound, this::inspectWorkspaceCard);
        } else {
            setsPanel.refreshFromCollection();
        }
        displayPanel.add(setsPanel, BorderLayout.CENTER);
        updateDisplayPanel();
    }

    private void redeemSetFromUI(CampaignSet set, List<President> selection) {
        OperationResult result = captureBooleanOutput(() -> campaign.redeemSet(set, selection));
        refreshDashboard();
        if (!result.success) {
            showShortDialog("Set unavailable", result.output.trim().isEmpty()
                    ? "Your collection changed. Review this set and try again." : result.output.trim(), true);
            displaySetsDashboard();
            return;
        }
        setsPanel.clearRedeemedSelection();
        showPackOpenings(campaign.getOpenedPacks(), null, set, null, this::displaySetsDashboard);
    }

    private JButton makeQuicksellButton(CampaignMode owner, long revealId) {
        int offerCount = owner.getPendingQuicksellCount();
        if (offerCount == 0) {
            return null;
        }
        JButton sell = makeDashboardButton("Quicksell duplicates (" + offerCount + ")");
        sell.setToolTipText("Choose which copies to sell. Leave this screen to keep them for Sets.");
        sell.addActionListener(e -> {
            if (campaign != owner || owner.getPackRevealId() != revealId) return;
            List<CampaignMode.QuicksellOffer> current = owner.getPendingQuicksellOffers();
            if (current.isEmpty()) {
                sell.setEnabled(false);
                return;
            }
            double scale = cardSize / 275.0;
            Font font = GameFonts.font(Font.PLAIN, Math.max(12, (int) Math.round(19 * scale)));
            JPanel choices = new JPanel(new GridLayout(0, 1, 0, 4));
            choices.setOpaque(false);
            List<JCheckBox> checks = new ArrayList<JCheckBox>();
            for (CampaignMode.QuicksellOffer offer : current) {
                String name = offer.getPresident().getName();
                JCheckBox check = new JCheckBox();
                MatchedWalnutArt.styleCheckBox(check, scale);
                check.setFont(font);
                check.setSelected(true);
                check.setText("<html>" + escapeHtml(name) + " &nbsp;·&nbsp; "
                        + PoliticalCapitalDisplay.html(offer.getValuePC(), check.getFont().getSize()) + "</html>");
                check.getAccessibleContext().setAccessibleName(name + " · " + CampaignMode.formatPC(offer.getValuePC()));
                checks.add(check);
                choices.add(check);
            }
            JLabel proceeds = new JLabel();
            JLabel totalCaption = new JLabel("Selected value: ");
            totalCaption.setLabelFor(proceeds);
            JPanel totalRow = new JPanel(new FlowLayout(FlowLayout.LEADING, 0, 0));
            totalRow.setOpaque(false);
            totalCaption.setFont(font);
            proceeds.setFont(font.deriveFont(Font.BOLD));
            totalRow.add(totalCaption);
            totalRow.add(proceeds);
            Runnable updateTotal = () -> {
                long total = 0;
                for (int i = 0; i < checks.size(); i++) {
                    if (checks.get(i).isSelected()) {
                        total += current.get(i).getValuePC();
                    }
                }
                PoliticalCapitalDisplay.setAmount(proceeds, total);
            };
            for (JCheckBox check : checks) {
                check.addItemListener(item -> updateTotal.run());
            }
            updateTotal.run();
            JPanel prompt = new JPanel(new BorderLayout(0, 8));
            prompt.setOpaque(false);
            JPanel listBody = new JPanel(new BorderLayout());
            listBody.setOpaque(false);
            listBody.add(choices, BorderLayout.NORTH);
            JScrollPane list = new JScrollPane(listBody);
            list.setBorder(BorderFactory.createEmptyBorder());
            list.setOpaque(false);
            list.getViewport().setOpaque(false);
            list.getVerticalScrollBar().setUnitIncrement(font.getSize() + 4);
            prompt.add(list, BorderLayout.CENTER);
            prompt.add(totalRow, BorderLayout.SOUTH);
            if (CustomDialog.showContentDialog(frame, "Keep unchecked copies for Sets.",
                    "Quicksell duplicates", prompt, new String[] { "Quicksell selected", "Cancel" }, 1) != 0) {
                return;
            }
            List<Integer> ids = new ArrayList<Integer>();
            for (int i = 0; i < checks.size(); i++) {
                if (checks.get(i).isSelected()) {
                    ids.add(current.get(i).getId());
                }
            }
            if (ids.isEmpty()) {
                return;
            }
            OperationResult result = captureBooleanOutput(() -> owner.quicksellPendingDuplicates(revealId, ids));
            if (!result.success) {
                showShortDialog("Quicksell unavailable", result.output.trim().isEmpty()
                        ? "These offers are no longer available." : result.output.trim(), true);
            }
            refreshDashboard();
            int remaining = owner.getPendingQuicksellCount();
            sell.setText(remaining == 0 ? "Quicksell complete" : "Quicksell duplicates (" + remaining + ")");
            sell.setEnabled(remaining > 0);
        });
        return sell;
    }

    private void showCollection() {
        CampaignPlayer player = campaign.getPlayer();
        String text = player == null ? "No campaign loaded." : player.getCollectionSummary();
        showLongTextDialog("Collection", text);
    }

    private void showActiveDeck() {
        CampaignPlayer player = campaign.getPlayer();
        String text = player == null ? "No campaign loaded." : player.getActiveDeckSummary();
        showLongTextDialog("Active Deck", text);
    }

    private void displayActiveDeckCards() {
        selectCampaignSection(CampaignSection.COLLECTION);
        showingActiveDeckCards = true;
        showingCollectionCards = false;
        activeDeckEditMode = false;
        refreshActiveDeckCards();
    }

    private void displayActiveDeckEditorCards() {
        deckEditor = null;
        selectCampaignSection(CampaignSection.COLLECTION);
        showingActiveDeckCards = true;
        showingCollectionCards = false;
        activeDeckEditMode = true;
        resetActiveDeckDraftFromCampaign();
        refreshActiveDeckCards();
    }

    private void displayCollectionCards() {
        deckEditor = null;
        selectCampaignSection(CampaignSection.COLLECTION);
        showingActiveDeckCards = false;
        showingCollectionCards = true;
        refreshCollectionCards();
    }

    private void displayDuplicateInventory() {
        collectionFirstIndex = 0;
        collectionSheetOpen = false;
        collectionScopeMode = COLLECTION_SCOPE_ALL;
        collectionNameSearch = "";
        collectionOwnershipFilter = COLLECTION_OWNERSHIP_DUPLICATES;
        collectionStatSortMode = COLLECTION_STAT_SORT_NONE;
        displayCollectionCards();
    }

    private void refreshCollectionCards() {
        if (displayPanel == null) {
            return;
        }

        cancelCollectionLoadWorker();

        displayPanel.removeAll();
        displayPanel.setLayout(new BorderLayout());

        if (campaign == null || campaign.getPlayer() == null) {
            displayTitleLabel.setText("Collection");
            displayPanel.add(makeCenteredDisplayMessage("No campaign loaded."), BorderLayout.CENTER);
            updateDisplayPanel();
            return;
        }

        showRosterHeader("Collection");
        CampaignPlayer player = campaign.getPlayer();
        if (COLLECTION_SCOPE_PROGRESS.equals(collectionScopeMode)) {
            displayCollectionProgressDashboard(player);
            return;
        }

        List<CollectionAlbumView.Card> cards = new ArrayList<>();
        for (CollectionCardItem item : buildFilteredCollectionCards(player, getSelectedCollectionScope())) {
            President card = item.getPresident();
            boolean owned = item.isOwned();
            cards.add(new CollectionAlbumView.Card(card, owned, owned && player.isCardFavorite(card),
                    owned ? player.getDuplicateCount(card) : 0));
        }
        displayTitleLabel.setText("Collection");
        CollectionAlbumView album = new CollectionAlbumView(albumArt, cards, new AlbumControls(),
                collectionSheetOpen, collectionFirstIndex);
        displayPanel.add(album, BorderLayout.CENTER);
        updateDisplayPanel();
    }

    private final class AlbumControls implements CollectionAlbumView.Controls {
        @Override public String value(String key) {
            switch (key) {
                case "View": return collectionScopeMode;
                case "Ownership": return collectionOwnershipFilter;
                case "Sort": return collectionSortMode;
                case "Stat Sort": return isCollectionStatSortAvailable() ? collectionStatSortMode : "";
                case "Era scope": return getCollectionEraFilterLabel();
                case "Tag scope": return collectionTagFilter;
                case "Era": return collectionFullEraFilter;
                case "Tag": return collectionFullTagFilter;
                case "Party": return collectionFullPartyFilter;
                case "State": return collectionFullStateFilter;
                case "Region": return collectionFullRegionFilter;
                case "Ideology": return collectionFullIdeologyFilter;
                case "Search": return collectionNameSearch;
                default: return "";
            }
        }

        @Override public String[] options(String key) {
            switch (key) {
                case "View": return new String[]{COLLECTION_SCOPE_PROGRESS, COLLECTION_SCOPE_ALL,
                        COLLECTION_SCOPE_ERA, COLLECTION_SCOPE_TAG, COLLECTION_SCOPE_FILTERS};
                case "Ownership": return new String[]{COLLECTION_OWNERSHIP_OWNED, COLLECTION_OWNERSHIP_FAVORITES,
                        COLLECTION_OWNERSHIP_DUPLICATES, COLLECTION_OWNERSHIP_MISSING, COLLECTION_OWNERSHIP_ALL};
                case "Sort": return new String[]{COLLECTION_SORT_RATING, COLLECTION_SORT_ALPHABETICAL};
                case "Stat Sort": return isCollectionStatSortAvailable() ? getCollectionStatSortLabels() : new String[0];
                case "Era scope": return getCollectionEraFilterLabels();
                case "Tag scope": return getCollectionTagFilterLabels();
                case "Era": return getFullFilterEraLabels();
                case "Tag": return getFullFilterTagLabels();
                case "Party": return getCandidateFieldFilterLabels(COLLECTION_PARTY_ALL, "party");
                case "State": return getCandidateFieldFilterLabels(COLLECTION_STATE_ALL, "state");
                case "Region": return getCandidateFieldFilterLabels(COLLECTION_REGION_ALL, "region");
                case "Ideology": return getCandidateFieldFilterLabels(COLLECTION_IDEOLOGY_ALL, "ideology");
                default: return new String[0];
            }
        }

        @Override public void change(String key, String value) {
            if (!"Sheet".equals(key)) collectionFirstIndex = 0;
            switch (key) {
                case "View":
                    collectionScopeMode = value;
                    collectionSheetOpen = COLLECTION_SCOPE_FILTERS.equals(value);
                    break;
                case "Era scope":
                    collectionScopeMode = COLLECTION_SCOPE_ERA;
                    collectionEraFilterId = getCollectionEraIdForLabel(value);
                    collectionSheetOpen = false;
                    break;
                case "Tag scope":
                    collectionScopeMode = COLLECTION_SCOPE_TAG;
                    collectionTagFilter = value;
                    collectionSheetOpen = false;
                    break;
                case "Ownership": collectionOwnershipFilter = value; break;
                case "Sort":
                    collectionSortMode = value;
                    collectionStatSortMode = COLLECTION_STAT_SORT_NONE;
                    break;
                case "Stat Sort": collectionStatSortMode = value; break;
                case "Era": collectionFullEraFilter = value; break;
                case "Tag": collectionFullTagFilter = value; break;
                case "Party": collectionFullPartyFilter = value; break;
                case "State": collectionFullStateFilter = value; break;
                case "Region": collectionFullRegionFilter = value; break;
                case "Ideology": collectionFullIdeologyFilter = value; break;
                case "Search": collectionNameSearch = value.trim(); break;
                case "Clear Filters": resetFullCollectionFilters(); break;
                case "Sheet":
                    collectionSheetOpen = "open".equals(value);
                    if (collectionSheetOpen) collectionScopeMode = COLLECTION_SCOPE_FILTERS;
                    break;
                default: return;
            }
            refreshCollectionCards();
            if ("Sheet".equals(key) && displayPanel.getComponentCount() > 0
                    && displayPanel.getComponent(0) instanceof CollectionAlbumView) {
                CollectionAlbumView album = (CollectionAlbumView) displayPanel.getComponent(0);
                SwingUtilities.invokeLater(collectionSheetOpen ? album::focusSheet : album::focusFiltersButton);
            }
        }

        @Override public void page(int firstIndex, boolean sheetOpen) {
            collectionFirstIndex = firstIndex;
            collectionSheetOpen = sheetOpen;
        }

        @Override public void detail(President card, boolean owned) {
            displayCollectionCardZoom(card, owned);
        }

        @Override public void load(CollectionAlbumView album, List<CollectionAlbumView.Card> visible,
                int maxWidth, int height) {
            if (album.getParent() != displayPanel) return;
            cancelCollectionLoadWorker();
            if (visible.isEmpty()) return;
            final java.awt.image.BufferedImage tones = albumArt.image("Album/Missing tones.png");
            final List<CollectionAlbumView.Card> upcoming = album.nextPageCards();
            collectionLoadWorker = new SwingWorker<Void, Void>() {
                private ImageIcon loadFace(CollectionAlbumView.Card item) {
                    return imageCache.getAlbumFace(item.president.getImageURL(), maxWidth, height,
                            item.owned ? null : tones);
                }

                @Override protected Void doInBackground() {
                    List<ImageIcon> icons = new ArrayList<>(visible.size());
                    for (CollectionAlbumView.Card item : visible) {
                        if (isCancelled()) return null;
                        icons.add(loadFace(item));
                    }
                    SwingUtilities.invokeLater(() -> {
                        if (collectionLoadWorker == this && album.getParent() == displayPanel) {
                            album.setFaces(visible, icons);
                        }
                    });
                    // Warm only the following spread; navigation cancels outstanding work.
                    for (CollectionAlbumView.Card item : upcoming) {
                        if (isCancelled()) break;
                        loadFace(item);
                    }
                    return null;
                }

                @Override protected void done() {
                    if (collectionLoadWorker != this || album.getParent() != displayPanel) return;
                    collectionLoadWorker = null;
                    try {
                        get();
                    } catch (InterruptedException ex) {
                        Thread.currentThread().interrupt();
                    } catch (java.util.concurrent.ExecutionException ex) {
                        System.err.println("Could not load collection page: " + ex.getCause());
                    }
                }
            };
            collectionLoadWorker.execute();
        }
    }

    private void browseAllCollectionCards() {
        playButtonSound();
        resetFullCollectionFilters();
        collectionOwnershipFilter = COLLECTION_OWNERSHIP_OWNED;
        collectionStatSortMode = COLLECTION_STAT_SORT_NONE;
        collectionScopeMode = COLLECTION_SCOPE_ALL;
        collectionFirstIndex = 0;
        collectionSheetOpen = false;
        displayCollectionCards();
    }

    private void displayCollectionProgressDashboard(CampaignPlayer player) {
        displayTitleLabel.setText("Collection Progress Dashboard");
        List<CollectionProgressRow> rows = buildCollectionProgressRows(player);
        sortCollectionProgressRows(rows);
        AlbumControls controls = new AlbumControls();
        CollectionAlbumIndex index = new CollectionAlbumIndex(indexArt, rows, collectionProgressTypeFilter,
                collectionProgressSortMode, value -> controls.change("View", value),
                value -> { collectionProgressTypeFilter = value; refreshCollectionCards(); },
                value -> { collectionProgressSortMode = value; refreshCollectionCards(); },
                this::openCollectionProgressRow, this::browseAllCollectionCards);
        displayPanel.add(index, BorderLayout.CENTER);
        updateDisplayPanel();
    }



    private List<CollectionProgressRow> buildCollectionProgressRows(CampaignPlayer player) {
        List<CollectionProgressRow> rows = new ArrayList<>();
        if (campaign == null || player == null) {
            return rows;
        }

        Set<String> ownedNames = getOwnedPresidentNames(player);
        List<CampaignTournament> eras = campaign.getEraTournaments();
        if (shouldShowEraProgressRows()) {
            for (CampaignTournament tournament : eras) {
                if (tournament != null) {
                    rows.add(buildProgressRow(COLLECTION_SCOPE_ERA, tournament.getScopeName(),
                            tournament.getId(), tournament.getRequiredCards(),
                            campaign.getPresidentsForTournament(tournament), ownedNames));
                }
            }
        }

        if (shouldShowTagProgressRows()) {
            for (Map.Entry<String, List<President>> group : collectionTagGroups(eras).entrySet()) {
                if (group.getValue().size() >= TAG_TOURNAMENT_REQUIRED_CARDS) {
                    String tag = group.getKey();
                    rows.add(buildProgressRow(COLLECTION_SCOPE_TAG, tag, tag,
                            TAG_TOURNAMENT_REQUIRED_CARDS, group.getValue(), ownedNames));
                }
            }
        }
        return rows;
    }

    private CollectionProgressRow buildProgressRow(String scopeType, String displayName,
            String scopeKey, int required, List<President> candidates, Set<String> ownedNames) {
        List<President> owned = ownedCandidates(candidates, ownedNames);
        double strength = strongestOwnedDeckStrength(owned, required);
        return new CollectionProgressRow(scopeType, displayName, scopeKey,
                owned.size(), candidates.size(), required, strength);
    }

    private boolean shouldShowEraProgressRows() {
        return PROGRESS_TYPE_BOTH.equals(collectionProgressTypeFilter)
                || PROGRESS_TYPE_ERAS.equals(collectionProgressTypeFilter);
    }

    private boolean shouldShowTagProgressRows() {
        return PROGRESS_TYPE_BOTH.equals(collectionProgressTypeFilter)
                || PROGRESS_TYPE_TAGS.equals(collectionProgressTypeFilter);
    }

    private void openCollectionProgressRow(CollectionProgressRow progressRow) {
        if (progressRow == null) {
            return;
        }

        collectionFirstIndex = 0;
        collectionSheetOpen = false;
        collectionNameSearch = "";
        collectionOwnershipFilter = COLLECTION_OWNERSHIP_OWNED;
        if (COLLECTION_SCOPE_ERA.equals(progressRow.getScopeType())) {
            collectionScopeMode = COLLECTION_SCOPE_ERA;
            collectionEraFilterId = progressRow.getScopeKey();
        } else if (COLLECTION_SCOPE_TAG.equals(progressRow.getScopeType())) {
            collectionScopeMode = COLLECTION_SCOPE_TAG;
            collectionTagFilter = progressRow.getScopeKey();
        }
        displayCollectionCards();
    }

    private List<President> ownedCandidates(List<President> candidates, Set<String> ownedNames) {
        List<President> owned = new ArrayList<>();
        for (President president : candidates) {
            if (president != null && ownedNames.contains(president.getName())) {
                owned.add(president);
            }
        }
        return owned;
    }

    // The input is a fresh selection, so ranking it cannot reorder the player's collection.
    private double strongestOwnedDeckStrength(List<President> owned, int required) {
        if (required <= 0 || owned.size() < required) {
            return 0.0;
        }
        owned.sort(PRESIDENT_RATING_ORDER);
        return calculateSortedDeckStrength(owned.subList(0, required));
    }

    private void sortCollectionProgressRows(List<CollectionProgressRow> rows) {
        if (rows == null) {
            return;
        }
        Collections.sort(rows, new Comparator<CollectionProgressRow>() {
            @Override
            public int compare(CollectionProgressRow r1, CollectionProgressRow r2) {
                if (r1 == null && r2 == null) {
                    return 0;
                }
                if (r1 == null) {
                    return 1;
                }
                if (r2 == null) {
                    return -1;
                }

                if (PROGRESS_SORT_CLOSEST_LOCKED.equals(collectionProgressSortMode)) {
                    int lockedCompare = Boolean.compare(r1.isEligible(), r2.isEligible());
                    if (lockedCompare != 0) {
                        return lockedCompare;
                    }
                    int neededCompare = Integer.compare(r1.getNeeded(), r2.getNeeded());
                    if (neededCompare != 0) {
                        return neededCompare;
                    }
                    return r1.getDisplayName().compareToIgnoreCase(r2.getDisplayName());
                }

                if (PROGRESS_SORT_PERCENT_OWNED.equals(collectionProgressSortMode)) {
                    int pctCompare = Double.compare(r2.getOwnedPct(), r1.getOwnedPct());
                    if (pctCompare != 0) {
                        return pctCompare;
                    }
                    return r1.getDisplayName().compareToIgnoreCase(r2.getDisplayName());
                }

                if (PROGRESS_SORT_OWNED_COUNT.equals(collectionProgressSortMode)) {
                    int ownedCompare = Integer.compare(r2.getOwned(), r1.getOwned());
                    if (ownedCompare != 0) {
                        return ownedCompare;
                    }
                    return r1.getDisplayName().compareToIgnoreCase(r2.getDisplayName());
                }

                if (PROGRESS_SORT_DECK_STRENGTH.equals(collectionProgressSortMode)) {
                    int strengthCompare = Double.compare(r2.getDeckStrength(), r1.getDeckStrength());
                    if (strengthCompare != 0) {
                        return strengthCompare;
                    }
                    return r1.getDisplayName().compareToIgnoreCase(r2.getDisplayName());
                }

                if (PROGRESS_SORT_ALPHABETICAL.equals(collectionProgressSortMode)) {
                    int typeCompare = r1.getTypeLabel().compareToIgnoreCase(r2.getTypeLabel());
                    if (typeCompare != 0) {
                        return typeCompare;
                    }
                    return r1.getDisplayName().compareToIgnoreCase(r2.getDisplayName());
                }

                if (PROGRESS_SORT_CHRONOLOGICAL.equals(collectionProgressSortMode)) {
                    int eraCompare = Integer.compare(getEraChronologyIndex(r1), getEraChronologyIndex(r2));
                    if (eraCompare != 0) {
                        return eraCompare;
                    }
                    int typeCompare = r1.getTypeLabel().compareToIgnoreCase(r2.getTypeLabel());
                    if (typeCompare != 0) {
                        return typeCompare;
                    }
                    return r1.getDisplayName().compareToIgnoreCase(r2.getDisplayName());
                }

                int eligibleCompare = Boolean.compare(r2.isEligible(), r1.isEligible());
                if (eligibleCompare != 0) {
                    return eligibleCompare;
                }
                if (r1.isEligible() && r2.isEligible()) {
                    int strengthCompare = Double.compare(r2.getDeckStrength(), r1.getDeckStrength());
                    if (strengthCompare != 0) {
                        return strengthCompare;
                    }
                }
                int neededCompare = Integer.compare(r1.getNeeded(), r2.getNeeded());
                if (neededCompare != 0) {
                    return neededCompare;
                }
                return r1.getDisplayName().compareToIgnoreCase(r2.getDisplayName());
            }
        });
    }

    private int getEraChronologyIndex(CollectionProgressRow row) {
        if (row == null || !COLLECTION_SCOPE_ERA.equals(row.getScopeType())) {
            return Integer.MAX_VALUE;
        }
        if (campaign == null) {
            return Integer.MAX_VALUE - 1;
        }

        List<CampaignTournament> tournaments = campaign.getEraTournaments();
        for (int i = 0; i < tournaments.size(); i++) {
            CampaignTournament tournament = tournaments.get(i);
            if (tournament == null) {
                continue;
            }
            if (safeEqualsIgnoreCase(row.getScopeKey(), tournament.getId())
                    || safeEqualsIgnoreCase(row.getDisplayName(), tournament.getScopeName())) {
                return i;
            }
        }
        return Integer.MAX_VALUE - 1;
    }

    private boolean safeEqualsIgnoreCase(String a, String b) {
        if (a == null || b == null) {
            return false;
        }
        return a.equalsIgnoreCase(b);
    }

    private List<CollectionCardItem> buildFilteredCollectionCards(
            CampaignPlayer player, CollectionScope scope
    ) {
        ArrayList<CollectionCardItem> filteredCards = new ArrayList<CollectionCardItem>();
        if (player == null || campaign == null || scope == null) {
            return filteredCards;
        }

        Set<String> ownedNames = getOwnedPresidentNames(player);
        List<President> candidates = scope.getCandidates();

        for (President president : candidates) {
            if (president == null) {
                continue;
            }
            if (isCollectionNameSearchActive() && !matchesCollectionNameSearch(president)) {
                continue;
            }

            boolean owned = ownedNames.contains(president.getName());
            if (COLLECTION_OWNERSHIP_OWNED.equals(collectionOwnershipFilter) && !owned) {
                continue;
            }
            if (COLLECTION_OWNERSHIP_DUPLICATES.equals(collectionOwnershipFilter)
                    && (!owned || player.getDuplicateCount(president) == 0)) {
                continue;
            }
            if (COLLECTION_OWNERSHIP_FAVORITES.equals(collectionOwnershipFilter)
                    && (!owned || !player.isCardFavorite(president))) {
                continue;
            }
            if (COLLECTION_OWNERSHIP_MISSING.equals(collectionOwnershipFilter) && owned) {
                continue;
            }
            filteredCards.add(new CollectionCardItem(president, owned));
        }

        Collections.sort(filteredCards, collectionCardItemComparator(player));
        return filteredCards;
    }

    private Comparator<CollectionCardItem> collectionCardItemComparator(CampaignPlayer player) {
        final boolean statSortActive = isCollectionStatSortActive();
        final Map<String, CampaignCardRecord> recordLookup = statSortActive
                ? buildCollectionCardRecordLookup(player) : Collections.emptyMap();

        return new Comparator<CollectionCardItem>() {
            @Override
            public int compare(CollectionCardItem c1, CollectionCardItem c2) {
                President p1 = c1 == null ? null : c1.getPresident();
                President p2 = c2 == null ? null : c2.getPresident();

                if (statSortActive) {
                    CampaignCardRecord r1 = getCollectionCardRecord(recordLookup, p1);
                    CampaignCardRecord r2 = getCollectionCardRecord(recordLookup, p2);
                    int statCompare = compareCollectionCardStats(r1, r2);
                    if (statCompare != 0) {
                        return statCompare;
                    }
                }

                return compareCollectionCardsByBaseSort(c1, c2, p1, p2, player);
            }
        };
    }

    private int compareCollectionCardsByBaseSort(
            CollectionCardItem c1, CollectionCardItem c2,
            President p1, President p2, CampaignPlayer player
    ) {
        if (COLLECTION_SORT_ALPHABETICAL.equals(collectionSortMode)) {
            String name1 = p1 == null || p1.getName() == null ? "" : p1.getName();
            String name2 = p2 == null || p2.getName() == null ? "" : p2.getName();
            return name1.compareToIgnoreCase(name2);
        }

        boolean favorite1 = c1 != null && c1.isOwned()
                && player != null && player.isCardFavorite(p1);
        boolean favorite2 = c2 != null && c2.isOwned()
                && player != null && player.isCardFavorite(p2);
        if (favorite1 != favorite2) {
            return favorite1 ? -1 : 1;
        }

        return PRESIDENT_RATING_ORDER.compare(p1, p2);
    }

    private Map<String, CampaignCardRecord> buildCollectionCardRecordLookup(CampaignPlayer player) {
        HashMap<String, CampaignCardRecord> lookup = new HashMap<String, CampaignCardRecord>();
        if (player == null) {
            return lookup;
        }

        for (CampaignCardRecord record : player.getCardRecords()) {
            if (record != null && record.getCardName() != null) {
                lookup.put(collectionCardRecordKey(record.getCardName()), record);
            }
        }
        return lookup;
    }

    private CampaignCardRecord getCollectionCardRecord(
            Map<String, CampaignCardRecord> lookup, President president
    ) {
        if (lookup == null || president == null || president.getName() == null) {
            return null;
        }
        return lookup.get(collectionCardRecordKey(president.getName()));
    }

    private String collectionCardRecordKey(String cardName) {
        if (cardName == null) {
            return "";
        }
        return cardName.trim().toLowerCase(Locale.ROOT);
    }

    private boolean isCollectionStatSortAvailable() {
        if (!COLLECTION_OWNERSHIP_OWNED.equals(collectionOwnershipFilter)
                && !COLLECTION_OWNERSHIP_DUPLICATES.equals(collectionOwnershipFilter)) {
            return false;
        }
        return COLLECTION_SCOPE_ALL.equals(collectionScopeMode)
                || COLLECTION_SCOPE_FILTERS.equals(collectionScopeMode);
    }

    private boolean isCollectionStatSortActive() {
        return isCollectionStatSortAvailable()
                && !COLLECTION_STAT_SORT_NONE.equals(collectionStatSortMode);
    }

    private int compareCollectionCardStats(CampaignCardRecord r1, CampaignCardRecord r2) {
        if (COLLECTION_STAT_SORT_GAMES_USED.equals(collectionStatSortMode)) {
            return compareIntsDescending(getGamesUsed(r1), getGamesUsed(r2));
        }

        if (COLLECTION_STAT_SORT_TIMES_PLAYED.equals(collectionStatSortMode)) {
            return compareIntsDescending(getTimesPlayed(r1), getTimesPlayed(r2));
        }

        if (COLLECTION_STAT_SORT_TIMES_WON.equals(collectionStatSortMode)) {
            int winCompare = compareIntsDescending(getTimesWon(r1), getTimesWon(r2));
            if (winCompare != 0) {
                return winCompare;
            }
            return compareIntsDescending(getTimesPlayed(r1), getTimesPlayed(r2));
        }

        if (COLLECTION_STAT_SORT_WIN_PERCENTAGE.equals(collectionStatSortMode)) {
            boolean eligible1 = getTimesPlayed(r1) >= COLLECTION_WIN_PERCENTAGE_MINIMUM_PLAYS;
            boolean eligible2 = getTimesPlayed(r2) >= COLLECTION_WIN_PERCENTAGE_MINIMUM_PLAYS;
            if (eligible1 != eligible2) {
                return eligible1 ? -1 : 1;
            }
            if (eligible1) {
                int percentageCompare = Double.compare(
                        getPlayWinPercentage(r2), getPlayWinPercentage(r1)
                );
                if (percentageCompare != 0) {
                    return percentageCompare;
                }
            }
            return compareIntsDescending(getTimesPlayed(r1), getTimesPlayed(r2));
        }

        if (COLLECTION_STAT_SORT_AVERAGE_SCORE.equals(collectionStatSortMode)) {
            boolean played1 = getTimesPlayed(r1) > 0;
            boolean played2 = getTimesPlayed(r2) > 0;
            if (played1 != played2) {
                return played1 ? -1 : 1;
            }
            if (played1) {
                int averageCompare = Double.compare(getAverageScore(r2), getAverageScore(r1));
                if (averageCompare != 0) {
                    return averageCompare;
                }
            }
            return compareIntsDescending(getTimesPlayed(r1), getTimesPlayed(r2));
        }

        if (COLLECTION_STAT_SORT_MARQUEE_PLAYS.equals(collectionStatSortMode)) {
            int marqueeCompare = compareIntsDescending(getMarqueePlays(r1), getMarqueePlays(r2));
            if (marqueeCompare != 0) {
                return marqueeCompare;
            }
            return compareIntsDescending(getTimesPlayed(r1), getTimesPlayed(r2));
        }

        if (COLLECTION_STAT_SORT_TOURNAMENT_TITLES.equals(collectionStatSortMode)) {
            int titleCompare = compareIntsDescending(
                    getTournamentTitlesWhenUsed(r1), getTournamentTitlesWhenUsed(r2)
            );
            if (titleCompare != 0) {
                return titleCompare;
            }
            return compareIntsDescending(getTournamentGamesUsed(r1), getTournamentGamesUsed(r2));
        }

        if (COLLECTION_STAT_SORT_LEAGUE_GAMES.equals(collectionStatSortMode)) {
            int leagueCompare = compareIntsDescending(
                    getLeagueGamesUsed(r1), getLeagueGamesUsed(r2)
            );
            if (leagueCompare != 0) {
                return leagueCompare;
            }
            return compareIntsDescending(getLeagueSeasonsUsed(r1), getLeagueSeasonsUsed(r2));
        }

        if (COLLECTION_STAT_SORT_RECENTLY_USED.equals(collectionStatSortMode)) {
            int campaignTimeCompare = compareKnownLongs(
                    getLastUsedCampaignMillis(r1), getLastUsedCampaignMillis(r2), true
            );
            if (campaignTimeCompare != 0) {
                return campaignTimeCompare;
            }
            return compareKnownLongs(
                    getLastUsedEpochMillis(r1), getLastUsedEpochMillis(r2), true
            );
        }

        if (COLLECTION_STAT_SORT_NEVER_USED.equals(collectionStatSortMode)) {
            boolean neverUsed1 = getTimesPlayed(r1) == 0;
            boolean neverUsed2 = getTimesPlayed(r2) == 0;
            if (neverUsed1 != neverUsed2) {
                return neverUsed1 ? -1 : 1;
            }
            return 0;
        }

        if (COLLECTION_STAT_SORT_RECENTLY_ACQUIRED.equals(collectionStatSortMode)) {
            int campaignTimeCompare = compareKnownLongs(
                    getFirstAcquiredCampaignMillis(r1), getFirstAcquiredCampaignMillis(r2), true
            );
            if (campaignTimeCompare != 0) {
                return campaignTimeCompare;
            }
            return compareKnownLongs(
                    getFirstAcquiredEpochMillis(r1), getFirstAcquiredEpochMillis(r2), true
            );
        }

        if (COLLECTION_STAT_SORT_LONGEST_OWNED.equals(collectionStatSortMode)) {
            int campaignTimeCompare = compareKnownLongs(
                    getFirstAcquiredCampaignMillis(r1), getFirstAcquiredCampaignMillis(r2), false
            );
            if (campaignTimeCompare != 0) {
                return campaignTimeCompare;
            }
            return compareKnownLongs(
                    getFirstAcquiredEpochMillis(r1), getFirstAcquiredEpochMillis(r2), false
            );
        }

        if (COLLECTION_STAT_SORT_SOURCE.equals(collectionStatSortMode)) {
            String source1 = getAcquisitionSourceName(r1);
            String source2 = getAcquisitionSourceName(r2);
            return source1.compareToIgnoreCase(source2);
        }

        return 0;
    }

    private int compareIntsDescending(int value1, int value2) {
        return Integer.compare(value2, value1);
    }

    private int compareKnownLongs(long value1, long value2, boolean descending) {
        boolean known1 = value1 >= 0L;
        boolean known2 = value2 >= 0L;
        if (known1 != known2) {
            return known1 ? -1 : 1;
        }
        if (!known1) {
            return 0;
        }
        return descending ? Long.compare(value2, value1) : Long.compare(value1, value2);
    }

    private int getGamesUsed(CampaignCardRecord record) {
        return record == null ? 0 : record.getGamesUsed();
    }

    private int getTournamentGamesUsed(CampaignCardRecord record) {
        return record == null ? 0 : record.getTournamentGamesUsed();
    }

    private int getLeagueGamesUsed(CampaignCardRecord record) {
        return record == null ? 0 : record.getLeagueGamesUsed();
    }

    private int getLeagueSeasonsUsed(CampaignCardRecord record) {
        return record == null ? 0 : record.getLeagueSeasonsUsed();
    }

    private int getTimesPlayed(CampaignCardRecord record) {
        return record == null ? 0 : record.getTimesPlayed();
    }

    private int getTimesWon(CampaignCardRecord record) {
        return record == null ? 0 : record.getTimesWon();
    }

    private double getPlayWinPercentage(CampaignCardRecord record) {
        return record == null ? 0.0 : record.getPlayWinPercentage();
    }

    private double getAverageScore(CampaignCardRecord record) {
        return record == null ? 0.0 : record.getAverageScore();
    }

    private int getMarqueePlays(CampaignCardRecord record) {
        return record == null ? 0 : record.getMarqueePlays();
    }

    private int getTournamentTitlesWhenUsed(CampaignCardRecord record) {
        return record == null ? 0 : record.getTournamentTitlesWhenUsed();
    }

    private long getLastUsedCampaignMillis(CampaignCardRecord record) {
        return record == null ? CampaignCardRecord.UNKNOWN_TIME : record.getLastUsedCampaignMillis();
    }

    private long getLastUsedEpochMillis(CampaignCardRecord record) {
        return record == null ? CampaignCardRecord.UNKNOWN_TIME : record.getLastUsedEpochMillis();
    }

    private long getFirstAcquiredCampaignMillis(CampaignCardRecord record) {
        return record == null ? CampaignCardRecord.UNKNOWN_TIME : record.getFirstAcquiredCampaignMillis();
    }

    private long getFirstAcquiredEpochMillis(CampaignCardRecord record) {
        return record == null ? CampaignCardRecord.UNKNOWN_TIME : record.getFirstAcquiredEpochMillis();
    }

    private String getAcquisitionSourceName(CampaignCardRecord record) {
        if (record == null || record.getFirstAcquiredSourceDisplayName() == null) {
            return "Unknown";
        }
        return record.getFirstAcquiredSourceDisplayName();
    }

    private Set<String> getOwnedPresidentNames(CampaignPlayer player) {
        HashSet<String> ownedNames = new HashSet<String>();
        if (player == null) {
            return ownedNames;
        }

        for (President president : player.getPresidentCollection()) {
            if (president != null && president.getName() != null) {
                ownedNames.add(president.getName());
            }
        }
        return ownedNames;
    }

    private CollectionScope getSelectedCollectionScope() {
        if (campaign == null) {
            return new CollectionScope(COLLECTION_SCOPE_ALL, COLLECTION_SCOPE_ALL, new ArrayList<President>());
        }

        if (COLLECTION_SCOPE_ERA.equals(collectionScopeMode)) {
            CampaignTournament tournament = getSelectedCollectionEraTournament();
            if (tournament != null) {
                return new CollectionScope(
                        COLLECTION_SCOPE_ERA,
                        tournament.getScopeName(),
                        campaign.getPresidentsForTournament(tournament),
                        tournament
                );
            }
        }

        if (COLLECTION_SCOPE_TAG.equals(collectionScopeMode)) {
            String tag = collectionTagFilter;
            if (tag != null && !tag.trim().isEmpty() && !COLLECTION_TAG_ALL.equals(tag)) {
                ArrayList<President> taggedCards = new ArrayList<President>();
                for (President president : campaign.getAllPresidents()) {
                    if (president != null && president.hasTag(tag)) {
                        taggedCards.add(president);
                    }
                }
                Collections.sort(taggedCards, PRESIDENT_RATING_ORDER);
                return new CollectionScope(COLLECTION_SCOPE_TAG, tag, taggedCards);
            }
            return new CollectionScope(COLLECTION_SCOPE_TAG, COLLECTION_TAG_ALL, campaign.getAllPresidents());
        }

        if (COLLECTION_SCOPE_FILTERS.equals(collectionScopeMode)) {
            ArrayList<President> filteredCards = new ArrayList<President>();
            for (President president : campaign.getAllPresidents()) {
                if (matchesFullCollectionFilters(president)) {
                    filteredCards.add(president);
                }
            }
            Collections.sort(filteredCards, PRESIDENT_RATING_ORDER);
            return new CollectionScope(
                    COLLECTION_SCOPE_FILTERS, buildFullFilterDisplayName(), filteredCards
            );
        }

        return new CollectionScope(COLLECTION_SCOPE_ALL, COLLECTION_SCOPE_ALL, campaign.getAllPresidents());
    }

    private boolean matchesFullCollectionFilters(President president) {
        if (president == null) {
            return false;
        }

        if (!matchesCollectionTextFilter(president.getEra(), collectionFullEraFilter, COLLECTION_ERA_ALL)) {
            return false;
        }
        if (!COLLECTION_TAG_ALL.equals(collectionFullTagFilter) && !president.hasTag(collectionFullTagFilter)) {
            return false;
        }
        if (!matchesCollectionTextFilter(president.getParty(), collectionFullPartyFilter, COLLECTION_PARTY_ALL)) {
            return false;
        }
        if (!matchesCollectionTextFilter(president.getState(), collectionFullStateFilter, COLLECTION_STATE_ALL)) {
            return false;
        }
        if (!matchesCollectionTextFilter(president.getRegion(), collectionFullRegionFilter, COLLECTION_REGION_ALL)) {
            return false;
        }
        if (!matchesCollectionTextFilter(
                president.getIdeology(), collectionFullIdeologyFilter, COLLECTION_IDEOLOGY_ALL
        )) {
            return false;
        }
        return true;
    }

    private boolean matchesCollectionTextFilter(String value, String selectedFilter, String allFilter) {
        if (selectedFilter == null || selectedFilter.trim().isEmpty() || allFilter.equals(selectedFilter)) {
            return true;
        }
        return value != null && selectedFilter.equalsIgnoreCase(value.trim());
    }

    private String buildFullFilterDisplayName() {
        ArrayList<String> parts = new ArrayList<String>();
        addFilterDisplayPart(parts, "Era", collectionFullEraFilter, COLLECTION_ERA_ALL);
        addFilterDisplayPart(parts, "Tag", collectionFullTagFilter, COLLECTION_TAG_ALL);
        addFilterDisplayPart(parts, "Party", collectionFullPartyFilter, COLLECTION_PARTY_ALL);
        addFilterDisplayPart(parts, "State", collectionFullStateFilter, COLLECTION_STATE_ALL);
        addFilterDisplayPart(parts, "Region", collectionFullRegionFilter, COLLECTION_REGION_ALL);
        addFilterDisplayPart(parts, "Ideology", collectionFullIdeologyFilter, COLLECTION_IDEOLOGY_ALL);

        if (parts.isEmpty()) {
            return "Full Filters";
        }
        return "Filters: " + joinStrings(parts, ", ");
    }

    private String joinStrings(List<String> values, String separator) {
        if (values == null || values.isEmpty()) {
            return "";
        }
        StringBuilder builder = new StringBuilder();
        for (int i = 0; i < values.size(); i++) {
            if (i > 0) {
                builder.append(separator);
            }
            builder.append(values.get(i));
        }
        return builder.toString();
    }

    private void addFilterDisplayPart(ArrayList<String> parts, String label, String value, String allValue) {
        if (value != null && !value.trim().isEmpty() && !allValue.equals(value)) {
            parts.add(label + "=" + value);
        }
    }

    private String[] getFullFilterEraLabels() {
        return getCandidateFieldFilterLabels(COLLECTION_ERA_ALL, "era");
    }

    private String[] getFullFilterTagLabels() {
        return getCollectionTagFilterLabels();
    }

    private String[] getCandidateFieldFilterLabels(String allLabel, String fieldName) {
        ArrayList<String> labels = new ArrayList<String>();
        labels.add(allLabel);

        ArrayList<String> values = new ArrayList<String>();
        HashSet<String> seen = new HashSet<String>();
        if (campaign != null) {
            for (President president : campaign.getAllPresidents()) {
                String value = getCandidateFieldValue(president, fieldName);
                if (value == null || value.trim().isEmpty()) {
                    continue;
                }
                String cleaned = value.trim();
                String key = cleaned.toLowerCase();
                if (!seen.contains(key)) {
                    values.add(cleaned);
                    seen.add(key);
                }
            }
        }

        Collections.sort(values, String.CASE_INSENSITIVE_ORDER);
        labels.addAll(values);
        return labels.toArray(new String[labels.size()]);
    }

    private String getCandidateFieldValue(President president, String fieldName) {
        if (president == null || fieldName == null) {
            return "";
        }
        if ("era".equals(fieldName)) {
            return president.getEra();
        }
        if ("party".equals(fieldName)) {
            return president.getParty();
        }
        if ("state".equals(fieldName)) {
            return president.getState();
        }
        if ("region".equals(fieldName)) {
            return president.getRegion();
        }
        if ("ideology".equals(fieldName)) {
            return president.getIdeology();
        }
        return "";
    }

    private String[] getCollectionStatSortLabels() {
        return new String[] {
                COLLECTION_STAT_SORT_NONE,
                COLLECTION_STAT_SORT_GAMES_USED,
                COLLECTION_STAT_SORT_TIMES_PLAYED,
                COLLECTION_STAT_SORT_TIMES_WON,
                COLLECTION_STAT_SORT_WIN_PERCENTAGE,
                COLLECTION_STAT_SORT_AVERAGE_SCORE,
                COLLECTION_STAT_SORT_MARQUEE_PLAYS,
                COLLECTION_STAT_SORT_TOURNAMENT_TITLES,
                COLLECTION_STAT_SORT_LEAGUE_GAMES,
                COLLECTION_STAT_SORT_RECENTLY_USED,
                COLLECTION_STAT_SORT_NEVER_USED,
                COLLECTION_STAT_SORT_RECENTLY_ACQUIRED,
                COLLECTION_STAT_SORT_LONGEST_OWNED,
                COLLECTION_STAT_SORT_SOURCE
        };
    }

    private boolean isCollectionNameSearchActive() {
        return collectionNameSearch != null
                && !collectionNameSearch.trim().isEmpty();
    }

    private boolean matchesCollectionNameSearch(President president) {
        if (president == null || president.getName() == null) {
            return false;
        }
        String query = collectionNameSearch == null
                ? ""
                : collectionNameSearch.trim().toLowerCase(Locale.ROOT);
        return query.isEmpty()
                || president.getName().toLowerCase(Locale.ROOT).contains(query);
    }

    private void resetFullCollectionFilters() {
        collectionFullEraFilter = COLLECTION_ERA_ALL;
        collectionFullTagFilter = COLLECTION_TAG_ALL;
        collectionFullPartyFilter = COLLECTION_PARTY_ALL;
        collectionFullStateFilter = COLLECTION_STATE_ALL;
        collectionFullRegionFilter = COLLECTION_REGION_ALL;
        collectionFullIdeologyFilter = COLLECTION_IDEOLOGY_ALL;
        collectionNameSearch = "";
    }

    private String[] getCollectionEraFilterLabels() {
        ArrayList<String> labels = new ArrayList<String>();
        labels.add(COLLECTION_ERA_ALL);
        if (campaign != null) {
            for (CampaignTournament tournament : campaign.getEraTournaments()) {
                labels.add(tournament.getScopeName());
            }
        }
        return labels.toArray(new String[labels.size()]);
    }

    private String[] getCollectionTagFilterLabels() {
        ArrayList<String> labels = new ArrayList<String>();
        labels.add(COLLECTION_TAG_ALL);
        if (campaign != null) {
            labels.addAll(collectionTagGroups(campaign.getEraTournaments()).keySet());
        }
        return labels.toArray(new String[labels.size()]);
    }

    private Map<String, List<President>> collectionTagGroups(List<CampaignTournament> eras) {
        Set<String> eraNames = new HashSet<>();
        for (CampaignTournament era : eras) {
            if (era != null) {
                eraNames.add(era.getScopeName().toLowerCase(Locale.US));
            }
        }

        Map<String, List<President>> byTagKey = new HashMap<>();
        for (President candidate : campaign.getAllPresidents()) {
            if (candidate != null) {
                for (String key : candidate.getTagSet()) {
                    byTagKey.computeIfAbsent(key, unused -> new ArrayList<>()).add(candidate);
                }
            }
        }

        // The catalog supplies the display spelling and sort order. Campaign scopes omit era tags.
        Map<String, List<President>> groups = new LinkedHashMap<>();
        for (String tag : CardData.getAllTags()) {
            String key = tag.toLowerCase(Locale.US);
            List<President> candidates = byTagKey.get(key);
            if (candidates != null && !tag.endsWith(" Era") && !eraNames.contains(key)) {
                groups.put(tag, candidates);
            }
        }
        return groups;
    }

    private String getCollectionEraFilterLabel() {
        if (COLLECTION_ERA_ALL.equals(collectionEraFilterId) || campaign == null) {
            return COLLECTION_ERA_ALL;
        }

        CampaignTournament tournament = campaign.getTournamentById(collectionEraFilterId);
        return tournament == null ? COLLECTION_ERA_ALL : tournament.getScopeName();
    }

    private String getCollectionEraIdForLabel(String label) {
        if (label == null || COLLECTION_ERA_ALL.equals(label) || campaign == null) {
            return COLLECTION_ERA_ALL;
        }

        for (CampaignTournament tournament : campaign.getEraTournaments()) {
            if (label.equals(tournament.getScopeName())) {
                return tournament.getId();
            }
        }
        return COLLECTION_ERA_ALL;
    }

    private CampaignTournament getSelectedCollectionEraTournament() {
        if (campaign == null || COLLECTION_ERA_ALL.equals(collectionEraFilterId)) {
            return null;
        }
        CampaignTournament tournament = campaign.getTournamentById(collectionEraFilterId);
        if (tournament == null) {
            collectionEraFilterId = COLLECTION_ERA_ALL;
        }
        return tournament;
    }

    private void cancelCollectionLoadWorker() {
        SwingWorker<?, ?> worker = collectionLoadWorker;
        collectionLoadWorker = null;
        if (worker != null && !worker.isDone()) {
            worker.cancel(true);
        }
    }

    private void leaveRosterScreen() {
        if (collectionSpine != null) collectionSpine.setVisible(false);
        deckEditor = null;
        cancelCollectionLoadWorker();
        showingActiveDeckCards = false;
        showingCollectionCards = false;
    }

    private void navigateRoster(Runnable destination) {
        playButtonSound();
        destination.run();
    }

    private void refreshObjectiveBadge() {
        if (collectionSpine == null) return;
        CampaignPlayer player = campaign == null ? null : campaign.getPlayer();
        collectionSpine.setReadyRewards(player == null ? 0 : player.getObjectiveProgress().readyRewardCount());
    }

    private void showRosterHeader(String selected) {
        refreshObjectiveBadge();
        collectionSpine.select(selected);
        collectionSpine.setVisible(true);
    }

    private void displayPersonalCardHallOfFame() {
        selectCampaignSection(CampaignSection.COLLECTION);
        leaveRosterScreen();

        if (displayPanel == null) {
            return;
        }

        displayTitleLabel.setText("Personal Card Hall of Fame");
        displayPanel.removeAll();
        displayPanel.setLayout(new BorderLayout());

        showRosterHeader("Hall of Fame");
        CampaignPlayer player = campaign == null ? null : campaign.getPlayer();
        displayPanel.add(new CampaignHallOfFameView(deckArt, imageCache,
                buildPersonalCardHallOfFameSlots(player),
                card -> displayCollectionCardZoom(card, true, "Hall of Fame", this::displayPersonalCardHallOfFame)), BorderLayout.CENTER);
        updateDisplayPanel();
    }

    private List<CampaignHallOfFameView.Slot> buildPersonalCardHallOfFameSlots(CampaignPlayer player) {
        List<CampaignHallOfFameView.Slot> slots = new ArrayList<>(5);
        List<President> ownedCards = player == null
                ? new ArrayList<President>()
                : player.getPresidentCollection();

        President highestRated = null;
        President oldestCard = null;
        CampaignCardRecord oldestRecord = null;
        President mostUsed = null;
        CampaignCardRecord mostUsedRecord = null;
        President highestAverageScore = null;
        CampaignCardRecord highestAverageScoreRecord = null;
        President highestWinPct = null;
        CampaignCardRecord highestWinPctRecord = null;

        for (President president : ownedCards) {
            if (president == null) {
                continue;
            }

            if (highestRated == null
                    || president.getAv() > highestRated.getAv()
                    || (Double.compare(president.getAv(), highestRated.getAv()) == 0
                    && comparePresidentNames(president, highestRated) < 0)) {
                highestRated = president;
            }

            CampaignCardRecord record = player.getCardRecord(president);
            if (record == null) {
                continue;
            }

            if (hasKnownFirstAcquisitionTime(record)
                    && (oldestRecord == null
                    || compareFirstAcquisition(record, oldestRecord) < 0
                    || (compareFirstAcquisition(record, oldestRecord) == 0
                    && comparePresidentNames(president, oldestCard) < 0))) {
                oldestCard = president;
                oldestRecord = record;
            }

            if (record.getTimesPlayed() > 0
                    && (mostUsedRecord == null
                    || record.getTimesPlayed() > mostUsedRecord.getTimesPlayed()
                    || (record.getTimesPlayed() == mostUsedRecord.getTimesPlayed()
                    && compareHallOfFameTieBreak(president, mostUsed, record, mostUsedRecord) < 0))) {
                mostUsed = president;
                mostUsedRecord = record;
            }

            if (record.getTimesPlayed() > 0
                    && (highestAverageScoreRecord == null
                    || record.getAverageScore() > highestAverageScoreRecord.getAverageScore()
                    || (Double.compare(
                            record.getAverageScore(), highestAverageScoreRecord.getAverageScore()
                    ) == 0 && compareHallOfFameTieBreak(
                            president, highestAverageScore, record, highestAverageScoreRecord
                    ) < 0))) {
                highestAverageScore = president;
                highestAverageScoreRecord = record;
            }

            if (record.getTimesPlayed() >= 5
                    && (highestWinPctRecord == null
                    || record.getPlayWinPercentage() > highestWinPctRecord.getPlayWinPercentage()
                    || (Double.compare(
                            record.getPlayWinPercentage(), highestWinPctRecord.getPlayWinPercentage()
                    ) == 0 && compareHallOfFameTieBreak(
                            president, highestWinPct, record, highestWinPctRecord
                    ) < 0))) {
                highestWinPct = president;
                highestWinPctRecord = record;
            }
        }

        slots.add(new CampaignHallOfFameView.Slot(
                "Highest Rated Card",
                highestRated,
                highestRated == null
                        ? "No owned cards yet"
                        : String.format(Locale.ROOT, "%.2f rating", highestRated.getAv())
        ));
        slots.add(new CampaignHallOfFameView.Slot(
                "Oldest Card",
                oldestCard,
                oldestRecord == null
                        ? "No known acquisition date"
                        : buildOldestCardHallOfFameText(oldestRecord)
        ));
        slots.add(new CampaignHallOfFameView.Slot(
                "Most Used Card",
                mostUsed,
                mostUsedRecord == null
                        ? "No cards played yet"
                        : mostUsedRecord.getTimesPlayed()
                                + (mostUsedRecord.getTimesPlayed() == 1 ? " play" : " plays")
        ));
        slots.add(new CampaignHallOfFameView.Slot(
                "Highest Average Score",
                highestAverageScore,
                highestAverageScoreRecord == null
                        ? "No scored plays yet"
                        : String.format(Locale.ROOT, "%.1f average", highestAverageScoreRecord.getAverageScore())
                                + " · " + highestAverageScoreRecord.getTimesPlayed()
                                + (highestAverageScoreRecord.getTimesPlayed() == 1 ? " play" : " plays")
        ));
        slots.add(new CampaignHallOfFameView.Slot(
                "Highest Win %",
                highestWinPct,
                highestWinPctRecord == null
                        ? "One card needs 5 plays"
                        : String.format(Locale.ROOT, "%.1f%%", highestWinPctRecord.getPlayWinPercentage())
                                + " · " + highestWinPctRecord.getPlayRecordText()
        ));
        return slots;
    }

    private int comparePresidentNames(President p1, President p2) {
        String name1 = p1 == null || p1.getName() == null ? "" : p1.getName();
        String name2 = p2 == null || p2.getName() == null ? "" : p2.getName();
        return name1.compareToIgnoreCase(name2);
    }

    private int compareHallOfFameTieBreak(
            President candidate, President current,
            CampaignCardRecord candidateRecord, CampaignCardRecord currentRecord
    ) {
        int candidatePlays = candidateRecord == null ? 0 : candidateRecord.getTimesPlayed();
        int currentPlays = currentRecord == null ? 0 : currentRecord.getTimesPlayed();
        if (candidatePlays != currentPlays) {
            return currentPlays - candidatePlays;
        }

        double candidateRating = candidate == null ? 0.0 : candidate.getAv();
        double currentRating = current == null ? 0.0 : current.getAv();
        int ratingCompare = Double.compare(currentRating, candidateRating);
        if (ratingCompare != 0) {
            return ratingCompare;
        }
        return comparePresidentNames(candidate, current);
    }

    private boolean hasKnownFirstAcquisitionTime(CampaignCardRecord record) {
        return record != null
                && (record.getFirstAcquiredCampaignMillis() >= 0L
                || record.getFirstAcquiredEpochMillis() >= 0L);
    }

    private int compareFirstAcquisition(
            CampaignCardRecord first, CampaignCardRecord second
    ) {
        if (first == null) {
            return second == null ? 0 : 1;
        }
        if (second == null) {
            return -1;
        }

        long firstCampaign = first.getFirstAcquiredCampaignMillis();
        long secondCampaign = second.getFirstAcquiredCampaignMillis();
        if (firstCampaign >= 0L && secondCampaign >= 0L) {
            return Long.compare(firstCampaign, secondCampaign);
        }
        if (firstCampaign >= 0L) {
            return -1;
        }
        if (secondCampaign >= 0L) {
            return 1;
        }

        return Long.compare(
                first.getFirstAcquiredEpochMillis(), second.getFirstAcquiredEpochMillis()
        );
    }

    private String buildOldestCardHallOfFameText(CampaignCardRecord record) {
        long elapsed = record.getFirstAcquiredCampaignMillis();
        String time = elapsed < 0 ? formatCardRecordDate(record.getFirstAcquiredEpochMillis())
                : elapsed < 60000L ? "Campaign start" : CampaignPlayer.formatPlayTime(elapsed) + " in";
        return time + " · " + record.getFirstAcquiredSourceDisplayName();
    }

    private void refreshActiveDeckCards() {
        if (displayPanel == null) return;
        if (activeDeckEditMode && deckEditor != null && deckEditor.getParent() == displayPanel) {
            deckEditor.updateDraft(activeDeckDraft, calculateDeckStrength(activeDeckDraft));
            return;
        }

        cancelCollectionLoadWorker();
        displayPanel.removeAll();
        displayPanel.setLayout(new BorderLayout());
        displayTitleLabel.setText("Active Deck");
        showRosterHeader("Active Deck");
        if (campaign == null || campaign.getPlayer() == null) {
            displayPanel.add(makeCenteredDisplayMessage("No campaign loaded."), BorderLayout.CENTER);
        } else if (activeDeckEditMode) {
            ensureActiveDeckDraftInitialized();
            List<President> owned = campaign.getPlayer().getPresidentCollection();
            owned.sort(PRESIDENT_RATING_ORDER);
            deckEditor = new CampaignDeckEditor(deckArt, owned, activeDeckDraft, campaign.getActiveDeckMaxSize(),
                    calculateDeckStrength(activeDeckDraft), this::displayActiveDeckCards, this::setAutoBestActiveDeckFromUI,
                    this::autoBuildBestActiveDeckDraft, this::clearActiveDeckDraft, this::saveCustomActiveDeckDraft,
                    this::addPresidentToActiveDeckDraft, this::removePresidentFromActiveDeckDraft, this::inspectWorkspaceCard);
            displayPanel.add(deckEditor, BorderLayout.CENTER);
        } else {
            deckEditor = null;
            displayPanel.add(new CampaignActiveDeckView(deckArt, campaign.getActiveDeck(),
                    campaign.getActiveDeckModeLabel(), campaign.getActiveDeckMaxSize(), campaign.getActiveDeckStrength(),
                    this::displayActiveDeckEditorCards, card -> displayCollectionCardZoom(card, true,
                            "Active Deck", this::displayActiveDeckCards)), BorderLayout.CENTER);
        }
        updateDisplayPanel();
    }

    private void resetActiveDeckDraftFromCampaign() {
        if (campaign == null) {
            activeDeckDraft = new ArrayList<President>();
            return;
        }
        activeDeckDraft = new ArrayList<President>(campaign.getActiveDeck());
    }

    private void ensureActiveDeckDraftInitialized() {
        if (activeDeckDraft == null) {
            activeDeckDraft = new ArrayList<President>();
        }
    }

    private boolean isPresidentInActiveDeckDraft(President president) {
        if (president == null || activeDeckDraft == null) {
            return false;
        }
        for (President draftCard : activeDeckDraft) {
            if (draftCard != null && draftCard.getName().equalsIgnoreCase(president.getName())) {
                return true;
            }
        }
        return false;
    }

    private void addPresidentToActiveDeckDraft(President president) {
        if (president == null || campaign == null) {
            return;
        }
        ensureActiveDeckDraftInitialized();
        if (isPresidentInActiveDeckDraft(president)) {
            return;
        }
        if (activeDeckDraft.size() >= campaign.getActiveDeckMaxSize()) {
            showShortDialog(
                    "Deck Full",
                    "Your custom Active Deck draft already has " + campaign.getActiveDeckMaxSize()
                            + " cards. Remove someone first.",
                    true
            );
            return;
        }
        activeDeckDraft.add(president);
        refreshActiveDeckCards();
    }

    private void removePresidentFromActiveDeckDraft(President president) {
        if (president == null || activeDeckDraft == null) {
            return;
        }
        for (int i = activeDeckDraft.size() - 1; i >= 0; i--) {
            President draftCard = activeDeckDraft.get(i);
            if (draftCard != null && draftCard.getName().equalsIgnoreCase(president.getName())) {
                activeDeckDraft.remove(i);
            }
        }
        refreshActiveDeckCards();
    }

    private void autoBuildBestActiveDeckDraft() {
        if (campaign == null) {
            return;
        }
        activeDeckDraft = new ArrayList<President>(campaign.getBestOwnedPresidents(campaign.getActiveDeckMaxSize()));
        refreshActiveDeckCards();
    }

    private void clearActiveDeckDraft() {
        activeDeckDraft = new ArrayList<President>();
        refreshActiveDeckCards();
    }

    private void setAutoBestActiveDeckFromUI() {
        if (campaign == null) {
            return;
        }
        OperationResult result = captureBooleanOutput(() -> campaign.setActiveDeckAutoMode());
        refreshDashboard();
        resetActiveDeckDraftFromCampaign();
        refreshActiveDeckCards();
        showShortDialog(
                result.success ? "Auto-Best Enabled" : "Deck Save Failed",
                result.success
                        ? "Quick matches will use your best 10 owned cards automatically."
                        : "Could not save Auto-Best deck mode.",
                !result.success
        );
    }

    private void saveCustomActiveDeckDraft() {
        if (campaign == null) {
            return;
        }
        ensureActiveDeckDraftInitialized();
        if (activeDeckDraft.size() != campaign.getActiveDeckMaxSize()) {
            showShortDialog(
                    "Custom Deck Incomplete",
                    "A custom Active Deck needs exactly " + campaign.getActiveDeckMaxSize()
                            + " cards. Current draft: " + activeDeckDraft.size()
                            + "/" + campaign.getActiveDeckMaxSize() + ".",
                    true
            );
            return;
        }

        final List<President> savedDraft = new ArrayList<President>(activeDeckDraft);
        OperationResult result = captureBooleanOutput(() -> campaign.setCustomActiveDeck(savedDraft));
        refreshDashboard();
        resetActiveDeckDraftFromCampaign();
        refreshActiveDeckCards();
        showShortDialog(
                result.success ? "Custom Deck Saved" : "Deck Save Failed",
                result.success
                        ? "Quick matches will use this custom Active Deck. Tournament decks remain auto-built by era."
                        : "Could not save that custom Active Deck.",
                !result.success
        );
    }

    private double calculateDeckStrength(List<President> deck) {
        if (deck == null || deck.isEmpty()) {
            return 0.0;
        }

        List<President> sortedDeck = new ArrayList<President>(deck);
        Collections.sort(sortedDeck, PRESIDENT_RATING_ORDER);
        return calculateSortedDeckStrength(sortedDeck);
    }

    private double calculateSortedDeckStrength(List<President> sortedDeck) {
        int topCount = Math.min(5, sortedDeck.size());
        double topFiveTotal = 0.0;
        for (int i = 0; i < topCount; i++) {
            topFiveTotal += sortedDeck.get(i).getAv();
        }

        double fullTotal = 0.0;
        for (President president : sortedDeck) {
            if (president != null) {
                fullTotal += president.getAv();
            }
        }

        double topFiveAverage = topCount == 0 ? 0.0 : topFiveTotal / topCount;
        double fullAverage = sortedDeck.isEmpty() ? 0.0 : fullTotal / sortedDeck.size();
        return (0.30 * topFiveAverage) + (0.70 * fullAverage);
    }

    private JLabel makeCenteredDisplayMessage(String message) {
        JLabel label = new JLabel("", SwingConstants.CENTER);
        setCenteredDisplayMessage(label, message);
        label.setFont(GameFonts.font(Font.BOLD, Math.max(18, (int) (22 * (cardSize / 275.0)))));
        label.setForeground(new Color(90, 80, 65));
        return label;
    }

    private void setCenteredDisplayMessage(JLabel label, String message) {
        if (label == null) {
            return;
        }
        String safeMessage = escapeHtml(message == null ? "" : message).replace("\n", "<br>");
        label.setText("<html><center>" + safeMessage + "</center></html>");
    }

    private boolean isCollectionCardFavorite(President president) {
        return campaign != null && president != null && campaign.isCardFavorite(president);
    }

    private void setCollectionCardFavorite(President president, boolean favorite, String tab, Runnable back) {
        if (campaign == null || campaign.getPlayer() == null || president == null
                || !campaign.getPlayer().ownsPresident(president)) {
            showShortDialog(
                    "Favorites",
                    "Only cards currently in your collection can be favorited.",
                    true
            );
            return;
        }

        if (!campaign.setCardFavorite(president, favorite)) {
            showShortDialog(
                    "Favorites",
                    "The favorite status could not be changed for "
                            + president.getName() + ".",
                    true
            );
            return;
        }

        OperationResult saveResult = captureBooleanOutput(() -> campaign.saveCampaign());
        if (!saveResult.success) {
            showShortDialog(
                    "Favorite Save Failed",
                    "The card was updated in memory, but the campaign could not be saved.\n\n"
                            + safeDialogText(saveResult.output, "Unknown save error."),
                    true
            );
        }

        displayCollectionCardZoom(president, true, tab, back);
    }

    /** Reattach the same workspace so inspecting a card leaves its draft, filters and viewport intact. */
    private void inspectWorkspaceCard(President card) {
        Component workspace = displayPanel.getComponent(0);
        String title = displayTitleLabel.getText();
        boolean editingDeck = workspace == deckEditor;
        java.awt.Point scroll = displayScrollPane.getViewport().getViewPosition();
        displayCollectionCardZoom(card, campaign.getPlayer().ownsPresident(card), editingDeck ? "Active Deck" : null, () -> {
            displayPanel.removeAll();
            displayPanel.add(workspace, BorderLayout.CENTER);
            displayTitleLabel.setText(title);
            showingActiveDeckCards = editingDeck;
            updateDisplayPanel();
            SwingUtilities.invokeLater(() -> {
                if (workspace.getParent() == displayPanel) displayScrollPane.getViewport().setViewPosition(scroll);
            });
        });
    }

    private void displayCollectionCardZoom(President president, boolean owned) {
        displayCollectionCardZoom(president, owned, "Collection", this::displayCollectionCards);
    }

    private void displayCollectionCardZoom(President president, boolean owned, String tab, Runnable back) {
        if (displayPanel == null || president == null || campaign == null || campaign.getPlayer() == null) {
            return;
        }

        cancelCollectionLoadWorker();
        showingActiveDeckCards = false;
        showingCollectionCards = false;
        if (tab != null) showRosterHeader(tab);
        displayTitleLabel.setText("Card Detail - " + president.getName());

        CampaignCardRecord record = campaign.getCardRecord(president);
        boolean favorite = owned && isCollectionCardFavorite(president);
        int duplicates = owned ? campaign.getPlayer().getDuplicateCount(president) : 0;
        String acquiredOn = record == null ? "" : formatCardRecordDate(record.getFirstAcquiredEpochMillis());
        displayPanel.removeAll();
        displayPanel.setLayout(new BorderLayout());
        displayPanel.add(new CampaignCardDetailView(detailArt, imageCache, president, record, owned,
                favorite, duplicates, acquiredOn, campaign.getTotalPlayTimeMillis(),
                () -> setCollectionCardFavorite(president, !favorite, tab, back), back), BorderLayout.CENTER);
        updateDisplayPanel();
    }

    private String formatCardRecordDate(long epochMillis) {
        if (epochMillis < 0L) {
            return "Unknown";
        }
        java.text.SimpleDateFormat formatter =
                new java.text.SimpleDateFormat("MMM d, yyyy 'at' h:mm a");
        return formatter.format(new java.util.Date(epochMillis));
    }

    private String blankToDash(String text) {
        if (text == null || text.trim().isEmpty()) {
            return "—";
        }
        return text.trim();
    }

    private String buildTagsText(President president) {
        if (president == null || president.getTags() == null || president.getTags().length == 0) {
            return "—";
        }
        return String.join(", ", president.getTags());
    }

    private void updateDisplayPanel() {
        // The spine replaces roster titles. Duplicate Inventory keeps its live count.
        String title = displayTitleLabel.getText();
        boolean rosterCaption = !collectionSpine.isVisible()
                || title.startsWith("Duplicate Inventory -");
        updateNavigationAvailability();
        displayTitleLabel.setVisible(rosterCaption && !showingMenu(QuickPlayMenu.class) && !showingMenu(LeagueMenu.class)
                && !showingMenu(TournamentMenu.class) && !showingMenu(TournamentProgramPanel.class)
                && !showingMenu(CampaignFinishReview.class) && !showingMenu(CampaignSetsPanel.class)
                && !showingMenu(CampaignStorePanel.class) && !showingMenu(CampaignNewspaper.class));
        displayPanel.revalidate();
        displayPanel.repaint();
        if (displayScrollPane != null) {
            SwingUtilities.invokeLater(() -> displayScrollPane.getVerticalScrollBar().setValue(0));
        }
    }

    private String escapeHtml(String text) {
        if (text == null) {
            return "";
        }
        return text.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;");
    }

    private void saveCampaignFromUI() {
        OperationResult result = captureBooleanOutput(() -> campaign.saveCampaign());
        refreshDashboard();
        showShortDialog(MatchedWalnutArt.SAVE_LOAD,
                result.output == null || result.output.trim().isEmpty()
                        ? "Campaign saved."
                        : result.output.trim(),
                !result.success);
    }

    private void exportCampaignBackupFromUI() {
        if (campaign == null || campaign.getPlayer() == null) {
            return;
        }

        // First commit the current in-memory state through the safe-save path.
        OperationResult saveResult = captureBooleanOutput(() -> campaign.saveCampaign());
        if (!saveResult.success) {
            showShortDialog(
                    "Backup Failed",
                    "The campaign could not be saved, so no backup was exported.\n\n"
                            + safeDialogText(saveResult.output, "Unknown save error."),
                    true
            );
            return;
        }

        OperationResult backupResult = captureBooleanOutput(
                () -> campaign.exportActiveSaveBackup()
        );
        refreshDashboard();
        showShortDialog(
                MatchedWalnutArt.SAVE_LOAD,
                safeDialogText(
                        backupResult.output,
                        backupResult.success
                                ? "Campaign backup exported."
                                : "The backup could not be exported."
                ),
                !backupResult.success
        );
    }

    private String safeDialogText(String text, String fallback) {
        if (text == null || text.trim().isEmpty()) {
            return fallback == null ? "" : fallback;
        }
        return text.trim();
    }

    private void changeCampaignPlayerNameFromUI() {
        if (campaign == null || campaign.getPlayer() == null) {
            return;
        }

        String currentName = campaign.getPlayer().getName();
        String newName = promptForCampaignName(
                "Current campaign manager: " + currentName + "\n\nEnter the new campaign manager:",
                "files/settingstitle.PNG"
        );

        if (newName == null) {
            return;
        }
        newName = newName.trim();
        if (newName.isEmpty()) {
            showShortDialog("Campaign Manager Not Changed", "Campaign manager cannot be blank.", true);
            return;
        }

        campaign.getPlayer().setName(newName);
        OperationResult result = captureBooleanOutput(() -> campaign.saveCampaign());
        refreshDashboard();
        showShortDialog(
                result.success ? "Campaign Manager Changed" : "Campaign Manager Changed, Save Failed",
                result.success
                        ? "Campaign manager changed to " + newName + "."
                        : "Campaign manager changed to " + newName + ", but the save failed.",
                !result.success
        );
    }

    private void confirmSaveAndQuit() {
        if (namingSlot != 0 && !returnToCampaignAfterNaming) {
            returnToMainHomeScreen();
            return;
        }
        if (campaign != null && campaign.hasUnsettledResult()) {
            showShortDialog("Save match result", "Retry saving the completed match before leaving Campaign Mode.", true);
            return;
        }
        int choice = showChoiceDialog(
                "Campaign Options",
                "files/settingstitle.PNG",
                new String[] {
                        "Save / Load",
                        "Audio",
                        getSimTestMenuLabel(),
                        "Return to Main Menu",
                        "Save & Quit",
                        "Resume Campaign"
                },
                "settings",
                1.0,
                1.60
        );

        if (choice == 0) {
            showCampaignSaveMenu();
        } else if (choice == 1) {
            GameAudioManager.showAudioSettingsDialog(
                    frame, PREFIX + "files/settingstitle.PNG"
            );
        } else if (choice == 2) {
            toggleSimTestModeFromMenu();
        } else if (choice == 3) {
            confirmReturnToMainMenu();
        } else if (choice == 4) {
            confirmSaveAndExitApplication();
        }
        // Choice 5, X, and Escape all resume the campaign.
    }

    private void confirmSaveAndExitApplication() {
        int choice = showChoiceDialog(
                "Are you sure you want to exit Campaign Clash?\n\n"
                        + "Your current campaign will be saved before the game closes.",
                "files/settingstitle.PNG",
                new String[] { "Save & Quit", "Cancel" },
                "settings",
                0.95,
                1.20
        );

        if (choice != 0) {
            return;
        }

        if (saveCampaignBeforeNavigation()) {
            exitFullApplication();
        }
    }

    private void showCampaignSaveMenu() {
        while (true) {
            int choice = showChoiceDialog(
                    "Campaign Save Management",
                    MatchedWalnutArt.SAVE_LOAD,
                    new String[] {
                            "Save Now",
                            "Load Campaign",
                            "Export Backup",
                            "Change Campaign Manager",
                            "Delete Campaign",
                            "New Campaign",
                            "Back"
                    },
                    "settings",
                    1.05,
                    1.55
            );

            if (choice == 0) {
                saveCampaignFromUI();
            } else if (choice == 1) {
                loadCampaignFromMenu();
                return;
            } else if (choice == 2) {
                exportCampaignBackupFromUI();
            } else if (choice == 3) {
                changeCampaignPlayerNameFromUI();
            } else if (choice == 4) {
                if (deleteCurrentCampaignFromUI()) {
                    return;
                }
            } else if (choice == 5) {
                if (saveCampaignBeforeNavigation() && showStartNewCampaignSlotDialog()) {
                    displayInitialCampaignDashboard();
                    return;
                }
            } else {
                return;
            }
        }
    }

    private boolean deleteCurrentCampaignFromUI() {
        if (campaign == null || campaign.getPlayer() == null) {
            return false;
        }

        final int activeSlot = campaign.getActiveSaveSlot();
        String campaignName = campaign.getPlayer().getName();
        int confirm = showChoiceDialog(
                "Delete " + campaignName + " from Save Slot " + activeSlot + "?\n\n"
                        + "This permanently deletes the campaign save, collection, trophies, "
                        + "League history, all other saved progress, and the slot's automatic rollback "
                        + "backup. Manually exported backups are left untouched.",
                MatchedWalnutArt.CONFIRM,
                new String[] { "Delete Campaign", "Cancel" },
                "error",
                1.05,
                1.45
        );

        if (confirm != 0) {
            return false;
        }

        return deleteConfirmedSlot(activeSlot, true);
    }

    private boolean deleteConfirmedSlot(int slot, boolean leaveCampaign) {
        OperationResult result = captureBooleanOutput(() -> campaign.deleteSaveSlot(slot));
        String message = result.success
                ? "Save Slot " + slot + " deleted." + (leaveCampaign ? " Returning to the main menu." : "")
                : "Could not delete Save Slot " + slot + ".";
        showShortDialog(MatchedWalnutArt.SAVE_LOAD, message, !result.success);
        if (result.success && leaveCampaign) returnToMainHomeScreen();
        return result.success;
    }

    private void confirmReturnToMainMenu() {
        int choice = showChoiceDialog(
                "Return to the Campaign Clash main menu?",
                "files/settingstitle.PNG",
                new String[] { "Save and Return", "Cancel" },
                "settings",
                0.95,
                1.15
        );

        if (choice == 0) {
            if (saveCampaignBeforeNavigation()) {
                returnToMainHomeScreen();
            }
        }
    }

    private void loadCampaignFromMenu() {
        if (!saveCampaignBeforeNavigation()) {
            return;
        }

        boolean loaded = showLoadCampaignDialog(false);
        if (loaded) {
            refreshDashboard();
            // Existing saves open on the Active Deck, while a newly created save
            // must preserve the guided starter-pack reveal prepared by
            // startNewCampaignFromDialog().
            displayInitialCampaignDashboard();
        }
    }

    private boolean saveCampaignBeforeNavigation() {
        OperationResult result = captureBooleanOutput(() -> campaign.saveCampaign());
        if (result.success) {
            return true;
        }

        int continueAnyway = showChoiceDialog(
                "Save failed. Continue anyway?",
                MatchedWalnutArt.CONFIRM,
                new String[] { "Yes", "No" },
                "error",
                0.85,
                1.0
        );
        return continueAnyway == 0;
    }

    private boolean confirmNavigationWithoutSaving(boolean returningHome) {
        String destination = returningHome ? "return to the Campaign Clash home screen" : "quit the game";
        int confirm = showChoiceDialog(
                "Continue without saving and " + destination + "?",
                MatchedWalnutArt.CONFIRM,
                new String[] { "Yes", "No" },
                "settings",
                0.9,
                1.2
        );
        return confirm == 0;
    }

    private void returnToMainHomeScreen() {
        leaveRosterScreen();
        stopPlayTimeUiTimer(true);
        if (navigationHost != null) {
            navigationHost.showMainHomeScreen();
            return;
        }
        if (ownsFrame && frame != null) {
            frame.dispose();
        }
    }

    private void exitFullApplication() {
        leaveRosterScreen();
        stopPlayTimeUiTimer(true);
        if (navigationHost != null) {
            navigationHost.exitApplication();
            return;
        }
        if (ownsFrame && frame != null) {
            frame.dispose();
        }
    }

    private void startPlayTimeUiTimer() {
        stopPlayTimeUiTimer(false);
        playTimeUiTimer = new Timer(60000, e -> {
            if (campaign != null) {
                campaign.flushPlayTimeToPlayer();
            }
            refreshPlayTimeLabel();
        });
        playTimeUiTimer.setInitialDelay(60000);
        playTimeUiTimer.start();
        refreshPlayTimeLabel();
    }

    private void stopPlayTimeUiTimer(boolean flushTime) {
        if (flushTime && campaign != null) {
            campaign.flushPlayTimeToPlayer();
        }
        if (playTimeUiTimer != null) {
            playTimeUiTimer.stop();
            playTimeUiTimer = null;
        }
    }

    private void refreshPlayTimeLabel() {
        if (bulletin != null) {
            bulletin.setPlayTime(campaign == null || campaign.getPlayer() == null
                    ? "" : campaign.getFormattedPlayTime());
        }
    }

    private void refreshDashboard() {
        refreshObjectiveBadge();
        if (campaign == null || campaign.getPlayer() == null) {
            bulletin.clearStats();
            return;
        }

        CampaignPlayer player = campaign.getPlayer();
        int totalPresidents = campaign.getTotalPresidentCount();
        int ownedPresidents = player.getCollectionSize();
        double completionPct = totalPresidents == 0 ? 0.0 : ownedPresidents * 100.0 / totalPresidents;

        String collection = ownedPresidents + "/" + totalPresidents
                + " (" + String.format("%.1f", completionPct) + "%)";
        bulletin.showStats(player.getName(), player.getRecordSummary(),
                String.format("%.2f", campaign.getActiveDeckStrength()), player.getPC(), collection);
        refreshPlayTimeLabel();

        if (showingActiveDeckCards) {
            refreshActiveDeckCards();
        } else if (showingCollectionCards) {
            refreshCollectionCards();
        }
    }

    /**
     * Scrollable text windows stay as simple JDialogs because CustomDialog's
     * message label is not meant for huge collection/deck lists.
     */
    private void showLongTextDialog(String title, String text) {
        JDialog dialog = new JDialog(frame, title, true);
        dialog.setLayout(new BorderLayout(10, 10));
        dialog.setSize(Math.max(760, (int) (850 * (cardSize / 275.0))),
                Math.max(520, (int) (600 * (cardSize / 275.0))));
        dialog.setLocationRelativeTo(frame);

        Font font = GameFonts.font(Font.PLAIN, Math.max(13, (int) (14 * (cardSize / 275.0))));
        JTextPane textArea = PoliticalCapitalDisplay.receipt(text == null || text.isEmpty() ? "(No output)" : text, font);
        textArea.setBackground(new Color(255, 253, 245));
        textArea.setBorder(new EmptyBorder(10, 10, 10, 10));

        JScrollPane scrollPane = new JScrollPane(textArea);
        scrollPane.setBorder(BorderFactory.createLineBorder(new Color(180, 160, 120), 2));
        dialog.add(scrollPane, BorderLayout.CENTER);

        JButton okButton = MatchedWalnutArt.action("Ok", 130, 42);
        okButton.addActionListener(e -> dialog.dispose());
        JPanel buttonPanel = new JPanel();
        buttonPanel.setBackground(new Color(244, 239, 225));
        buttonPanel.add(okButton);
        dialog.add(buttonPanel, BorderLayout.SOUTH);

        installDialogIcon(dialog);
        dialog.setVisible(true);
    }

    private static String slotSummaryHtml(CampaignMode.SaveSlotSummary summary, boolean detailed) {
        String manager = PoliticalCapitalDisplay.htmlText(summary.getPlayerName());
        String pending = PoliticalCapitalDisplay.htmlText(summary.getPendingMatchTitle());
        String balance = PoliticalCapitalDisplay.html(summary.getPC(), CustomDialog.getDialogFontSize());
        return detailed ? summary.getDetailedSummary(manager, pending, balance)
                : summary.getOneLineSummary(manager, pending, balance);
    }

    private int showSlotChoices(String message, List<CampaignMode.SaveSlotSummary> slots,
            String cancel, double heightRatio, double widthRatio) {
        String[] options = new String[slots.size() + 1];
        String[] fullNames = new String[options.length];
        for (int i = 0; i < slots.size(); i++) {
            CampaignMode.SaveSlotSummary slot = slots.get(i);
            if (slot.exists() && !slot.isCorrupt()) {
                options[i] = slotOptionHtml(slot);
                fullNames[i] = slot.getOneLineSummary(slot.getPlayerName(), slot.getPendingMatchTitle(),
                        String.format(Locale.US, "%,d Political Capital", slot.getPC()));
            } else {
                options[i] = slot.getOneLineSummary();
            }
        }
        options[slots.size()] = cancel;
        CustomDialog dialog = new CustomDialog(frame, message, MatchedWalnutArt.SAVE_LOAD, options,
                "settings", heightRatio, widthRatio, 0, fullNames);
        return dialog.getSelectedOption();
    }

    private static String slotOptionHtml(CampaignMode.SaveSlotSummary slot) {
        int size = CustomDialog.getSlotFontSize();
        String heading = "Slot " + slot.getSlotNumber() + (slot.hasPendingPlayableMatch() ? " · Pending" : "")
                + ": " + slot.getPlayerName();
        java.awt.FontMetrics metrics = new JLabel().getFontMetrics(GameFonts.font(Font.BOLD, size));
        int width = CustomDialog.getSlotCaptionWidth();
        if (metrics.stringWidth(heading) > width) {
            int end = 0;
            int available = width - metrics.stringWidth("…");
            while (end < heading.length()) {
                int next = heading.offsetByCodePoints(end, 1);
                if (metrics.stringWidth(heading.substring(0, next)) > available) {
                    break;
                }
                end = next;
            }
            heading = heading.substring(0, end) + "…";
        }
        String record = slot.getWins() + "-" + slot.getLosses() + " · "
                + slot.getCardsOwned() + "/" + slot.getTotalCards() + " cards · ";
        ImageIcon pin = PoliticalCapitalDisplay.icon(size);
        String digits = String.format(Locale.US, "%,d", slot.getPC());
        int balanceWidth = metrics.stringWidth(digits + " ")
                + (pin == null ? metrics.stringWidth("PC") : pin.getIconWidth());
        String context = metrics.stringWidth(record) + balanceWidth <= width ? record : "";
        return "<html><center>" + PoliticalCapitalDisplay.htmlText(heading) + "<br>" + context
                + PoliticalCapitalDisplay.html(slot.getPC(), size) + "</center></html>";
    }

    private void showPackShortfall(String packName, int cost, int balance) {
        int size = CustomDialog.getDialogFontSize();
        showShortDialog("Not Enough Political Capital",
                "You need " + PoliticalCapitalDisplay.html((long) cost - balance, size)
                        + " more to open " + PoliticalCapitalDisplay.htmlText(packName)
                        + ".\nCost: " + PoliticalCapitalDisplay.html(cost, size)
                        + "\nCurrent balance: " + PoliticalCapitalDisplay.html(balance, size), true);
    }

    private void showShortDialog(String title, String message, boolean error) {
        String heading = MatchedWalnutArt.SAVE_LOAD.equals(title) ? title : "Settings";
        CustomDialog.showCustomDialog(
                frame,
                message,
                error ? "Error" : heading,
                new String[] { "Ok" },
                error ? "error" : "settings",
                0.85,
                1.15
        );
    }

    private int showChoiceDialog(
            String message, String titlePath, String[] options, String type,
            double heightRatio, double widthRatio
    ) {
        return CustomDialog.showCustomDialog(
                frame,
                message,
                titlePath,
                options,
                type,
                heightRatio,
                widthRatio
        );
    }

    private OperationResult captureBooleanOutput(BooleanOperation operation) {
        PrintStream originalOut = System.out;
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        PrintStream capture = new PrintStream(buffer);

        boolean success = false;
        try {
            System.setOut(capture);
            success = operation.run();
        } catch (RuntimeException e) {
            e.printStackTrace(capture);
            success = false;
        } finally {
            capture.flush();
            System.setOut(originalOut);
        }

        return new OperationResult(success, buffer.toString());
    }

    private void setActionButtonsEnabled(boolean enabled) {
        actionsEnabled = enabled;
        updateNavigationAvailability();
    }

    private void updateNavigationAvailability() {
        boolean reviewing = showingMenu(CampaignFinishReview.class) || (showingMenu(CampaignNewspaper.class)
                && Boolean.TRUE.equals(((JPanel) displayPanel.getComponent(0)).getClientProperty(FINISH_FOLLOWS)));
        if (bulletin != null) bulletin.setRecordAvailable(actionsEnabled && !reviewing && namingSlot == 0
                && campaign != null && campaign.getPlayer() != null && campaign.getStarterIntroduction() == null
                && !campaign.hasUnsettledResult());
        if (actionButtons == null) return;
        for (JButton button : actionButtons) {
            button.setEnabled(actionsEnabled && (campaign == null || !campaign.hasUnsettledResult()) && (!reviewing || !navigationButtons.containsValue(button)));
        }
    }

    private boolean saveFileExists() {
        return campaign != null && campaign.hasAnySaveSlot();
    }

    private void installFrameIconAndCursor() {
        installDialogIcon(frame);
        GameCursor.install(frame);
    }

    private void installDialogIcon(java.awt.Window window) {
        try {
            URL logoUrl = getClass().getClassLoader().getResource(PREFIX + "files/logo.PNG");
            if (logoUrl != null) {
                Image logoImage = new ImageIcon(logoUrl).getImage();
                if (window instanceof JFrame) {
                    ((JFrame) window).setIconImage(logoImage);
                } else if (window instanceof JDialog) {
                    ((JDialog) window).setIconImage(logoImage);
                }
            }
        } catch (Exception ignored) {
            // Icon is cosmetic; keep running if it fails.
        }
    }

    private void applyFullScreenSizing() {
        Dimension screenSize = Toolkit.getDefaultToolkit().getScreenSize();
        frame.setSize(screenSize.width, screenSize.height);
        frame.setLocationRelativeTo(null);

        if (!System.getProperty("os.name").toLowerCase().contains("mac")) {
            frame.setExtendedState(JFrame.MAXIMIZED_BOTH);
        }
    }

    private URL findResource(String path) {
        if (path == null || path.trim().isEmpty()) {
            return null;
        }

        String cleanPath = path.startsWith("/") ? path.substring(1) : path;
        String prefixedPath = PREFIX + cleanPath;

        URL url = getClass().getClassLoader().getResource(prefixedPath);
        if (url != null) {
            return url;
        }

        url = getClass().getClassLoader().getResource(cleanPath);
        if (url != null) {
            return url;
        }

        return getClass().getResource("/" + cleanPath);
    }

    private void playButtonSound() {
        GameAudioManager.playSoundEffect(PREFIX + "files/playbutton.MP3");
    }

    private interface BooleanOperation {
        boolean run();
    }

    private static class OperationResult {
        private MatchEdition edition;
        private final boolean success;
        private final String output;

        private OperationResult(boolean success, String output) {
            this.success = success;
            this.output = output == null ? "" : output;
        }
    }

    static final class CollectionProgressRow {
        private final String scopeType;
        private final String displayName;
        private final String scopeKey;
        private final int owned;
        private final int total;
        private final int required;
        private final double deckStrength;

        private CollectionProgressRow(
                String scopeType, String displayName, String scopeKey, int owned, int total,
                int required, double deckStrength
        ) {
            this.scopeType = scopeType == null ? "" : scopeType;
            this.displayName = displayName == null ? "" : displayName;
            this.scopeKey = scopeKey == null ? this.displayName : scopeKey;
            this.owned = Math.max(0, owned);
            this.total = Math.max(0, total);
            this.required = Math.max(0, required);
            this.deckStrength = Math.max(0.0, deckStrength);
        }

        String getScopeType() {
            return scopeType;
        }

        String getScopeKey() {
            return scopeKey;
        }

        String getDisplayName() {
            return displayName;
        }

        int getOwned() {
            return owned;
        }

        int getTotal() {
            return total;
        }

        double getDeckStrength() {
            return deckStrength;
        }

        int getRequired() { return required; }

        int getNeeded() {
            return Math.max(0, required - owned);
        }

        boolean isEligible() {
            return owned >= required && required > 0;
        }

        double getOwnedPct() {
            return total == 0 ? 0.0 : owned * 100.0 / total;
        }

        String getTypeLabel() {
            if (COLLECTION_SCOPE_ERA.equals(scopeType)) {
                return "Era";
            }
            if (COLLECTION_SCOPE_TAG.equals(scopeType)) {
                return "Tag";
            }
            return scopeType;
        }

        String getStatusText() {
            if (isEligible()) {
                return "Eligible";
            }
            return "Need " + getNeeded();
        }

        String getStrengthText() {
            if (!isEligible()) {
                return "—";
            }
            return String.format("%.2f", deckStrength);
        }
    }

    private static class CollectionScope {
        private final String scopeType;
        private final String displayName;
        private final List<President> candidates;
        private final CampaignTournament tournament;

        private CollectionScope(String scopeType, String displayName, List<President> candidates) {
            this(scopeType, displayName, candidates, null);
        }

        private CollectionScope(
                String scopeType, String displayName, List<President> candidates, CampaignTournament tournament
        ) {
            this.scopeType = scopeType == null ? COLLECTION_SCOPE_ALL : scopeType;
            this.displayName = displayName == null ? COLLECTION_SCOPE_ALL : displayName;
            this.candidates = candidates == null
                    ? new ArrayList<President>()
                    : new ArrayList<President>(candidates);
            this.tournament = tournament;
        }

        private String getScopeType() {
            return scopeType;
        }

        private String getDisplayName() {
            return displayName;
        }

        private List<President> getCandidates() {
            return new ArrayList<President>(candidates);
        }

        private CampaignTournament getTournament() {
            return tournament;
        }
    }

    private static class CollectionCardItem {
        private final President president;
        private final boolean owned;

        private CollectionCardItem(President president, boolean owned) {
            this.president = president;
            this.owned = owned;
        }

        private President getPresident() {
            return president;
        }

        private boolean isOwned() {
            return owned;
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(new RunCampaignMode());
    }
}
