package org.cis120.electiongame;

/**
 * Kevin Mani - Campaign Clash
 */

import java.awt.*;
import java.awt.event.*;
import java.awt.event.ActionEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.io.BufferedReader;
import java.io.FileReader;
import java.io.IOException;
import javax.imageio.ImageIO;
import javax.swing.*;
import java.io.BufferedWriter;
import java.io.FileReader;
import java.io.FileWriter;
import java.awt.*;
import java.awt.event.*;
import javax.swing.*;
import java.awt.dnd.*;
import java.awt.datatransfer.*;
import javazoom.jl.decoder.JavaLayerException;
import java.util.LinkedHashMap;
import java.util.function.Consumer;

import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;




/**
 * This class sets up the top-level frame and widgets for the GUI.
 *
 * v7.2 wraps the playable match UI in an internal match screen panel.
 * v9.1 adds a two-choice home screen: Exhibition and Campaign Mode.
 * v9.2 vertically centers the first-level home buttons.
 * v9.3 offsets home-menu buttons slightly downward for better banner spacing.
 * v15.1 routes soundtrack ownership and audio controls through GameAudioManager.
 * Home, Campaign Mode, and playable matches now swap as screens inside the
 * single main Campaign Clash JFrame instead of directly adding/removing match
 * widgets all over the frame.
 */
public class RunElectionGameCombined implements Runnable, CampaignMatchLauncher, CampaignNavigationHost {

    private JFrame frame;
    private BackgroundPanel loadingScreen;
    private JPanel loadingButtonPanel;
    private JButton[] loadingHomeButtons;
    private JPanel aiCardsPanel;
    private WonElectionRack firstElectionRack;
    private WonElectionRack secondElectionRack;
    private JScrollPane userPoliciesScrollPane;
    private JPanel controlPanel;
    private MatchScoreboard statusLabel;
    private CpuTableDeal matchScreenPanel;
    private Component currentBottomMatchComponent;
    private GameplayRailButton handSwitch;

    private boolean activeCampaignMatchMode = false;
    private boolean activeCampaignMatchResultSent = false;
    private CampaignMatchConfig activeCampaignMatchConfig = null;
    private CampaignMatchCallback activeCampaignMatchCallback = null;
    private SoundtrackPlayer soundtrackPlayer = null;
    private RunCampaignMode embeddedCampaignMode = null;
    private JPanel embeddedCampaignPanel = null;
    private CampaignObjectiveSession liveClassicSession;
    private final Map<ObjectiveMatch, CampaignObjectiveSession> pendingClassicObjectives = new LinkedHashMap<>();

	private ElectionGame election = new ElectionGame();
	private boolean starting = true;
	GameBoard board = null;
	UserDeck user_cards;
	UserPolicies up;
	JPanel decks;
	private boolean twoplayermode = false;
	private boolean swapmode = false;
	private String deckSet = "standard";
	private int cumulativeWins = 0;
	private int cumulativeGames = 0;
	private boolean cardInfoMode = false;
	private boolean askToResign = true;
	private int keyboardSelectedIndex = -1;
	private boolean keyboardSelectionActive = false;
	private JLabel highlightedHandCard;
	private static final Color KEYBOARD_SELECTION_COLOR = Color.YELLOW;
	
	
	// Login settings
	private String activeAccount = null;
	private String[] accountSettingsArray = null;
	private BufferedReader reader = null;
	private BufferedReader reader2 = null;
	private String accountSettings = null;
	

	/*
	 * Resource loading
	 *
	 * Old versions used a manual prefix toggle for JAR exports. v11.4 keeps the
	 * legacy prefix variable so the rest of this large file does not need a risky
	 * rewrite, but the prefix is now detected automatically. It checks the two
	 * layouts we actually use:
	 *
	 *   files/...
	 *   resources/files/...
	 *
	 * The helper methods below also try both locations directly, so newer code can
	 * call loadResourceURL("files/foo.PNG") without caring how the project/JAR was
	 * packaged.
	 */
	static String prefix = detectResourcePrefix();

	// Keep recent match art without retaining every scaled card from a long session.
    private static final int MAX_SCALED_ICONS = 128;
    private final Map<String, ImageIcon> scaledImageCache = new LinkedHashMap<String, ImageIcon>(32, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, ImageIcon> eldest) {
            return size() > MAX_SCALED_ICONS;
        }
    };

	// Change this if the screen is wacky
	int cardSize = 275;
	public int screenWidth;

	private static String normalizeResourcePath(String path) {
		if (path == null) {
			return "";
		}
		String normalized = path.trim().replace('\\', '/');
		while (normalized.startsWith("/")) {
			normalized = normalized.substring(1);
		}
		return normalized;
	}

	private static URL loadResourceURLExact(String path) {
		String normalized = normalizeResourcePath(path);
		if (normalized.isEmpty()) {
			return null;
		}

		ClassLoader loader = RunElectionGameCombined.class.getClassLoader();
		URL url = loader.getResource(normalized);
		if (url != null) {
			return url;
		}

		File file = new File(normalized);
		if (file.exists()) {
			try {
				return file.toURI().toURL();
			} catch (Exception e) {
				return null;
			}
		}

		return null;
	}

	private static boolean resourceOrFileExistsExact(String path) {
		return loadResourceURLExact(path) != null;
	}

	private static String detectResourcePrefix() {
		if (resourceOrFileExistsExact("files/loadingscreen.PNG")) {
			return "";
		}
		if (resourceOrFileExistsExact("resources/files/loadingscreen.PNG")) {
			return "resources/";
		}
		return "";
	}

	public static URL loadResourceURL(String path) {
		String normalized = normalizeResourcePath(path);
		URL url = loadResourceURLExact(normalized);
		if (url != null) {
			return url;
		}

		if (normalized.startsWith("resources/")) {
			url = loadResourceURLExact(normalized.substring("resources/".length()));
		} else {
			url = loadResourceURLExact("resources/" + normalized);
		}
		return url;
	}

	public static InputStream loadImage(String path) {
		URL url = loadResourceURL(path);
		if (url == null) {
			return null;
		}
		try {
			return url.openStream();
		} catch (IOException e) {
			return null;
		}
	}

	private static String resolveFilePath(String path) {
		String normalized = normalizeResourcePath(path);
		if (new File(normalized).exists()) {
			return normalized;
		}
		if (normalized.startsWith("resources/")) {
			String withoutResources = normalized.substring("resources/".length());
			if (new File(withoutResources).exists()) {
				return withoutResources;
			}
		} else {
			String withResources = "resources/" + normalized;
			if (new File(withResources).exists()) {
				return withResources;
			}
		}
		return normalized;
	}

    private ImageIcon getScaledResourceIcon(String path, int width, int height) {
        return getScaledIcon(path, width, height, null);
    }

    private ImageIcon getScaledCardIcon(Card card, int width, int height) {
        return card == null
                ? getScaledResourceIcon("files/placeholder.PNG", width, height)
                : getScaledIcon(card.getImageURL(), width, height, card);
    }

    private ImageIcon getScaledIcon(String path, int width, int height, Card card) {
        width = Math.max(1, width);
        height = Math.max(1, height);
        String normalized = normalizeResourcePath(path);
        String size = "|" + width + "x" + height;
        String key = "resource|" + normalized + size;
        ImageIcon cached = scaledImageCache.get(key);
        if (cached != null) {
            return cached;
        }

        URL url = loadResourceURL(normalized);
        if (url == null) {
            // A missing card has its own descriptive face. Keep it separate from a
            // generic missing icon and retry the path if art is later installed.
            key = card == null ? "missing-resource|" + normalized + size
                    : "missing-card|" + card.getClass().getName() + "|" + card.getName() + size;
            cached = scaledImageCache.get(key);
            if (cached != null) {
                return cached;
            }
        }

        ImageIcon result;
        if (url == null && card != null) {
            result = createMissingCardIcon(card, normalized, width, height);
        } else {
            ImageIcon raw = url == null ? null : new ImageIcon(url);
            result = raw == null || raw.getIconWidth() <= 0 || raw.getIconHeight() <= 0
                    ? createMissingImageIcon("Missing image", normalized, width, height)
                    : new ImageIcon(raw.getImage().getScaledInstance(width, height, Image.SCALE_SMOOTH));
        }
        scaledImageCache.put(key, result);
        return result;
    }

	private ImageIcon createMissingCardIcon(Card card, String attemptedPath, int width, int height) {
		String title = card == null ? "Missing Card" : card.getName();
		BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = image.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g.setColor(new Color(238, 232, 214));
		g.fillRect(0, 0, width, height);
		g.setColor(new Color(80, 52, 29));
		g.fillRect(0, 0, width, Math.max(20, height / 7));
		g.setColor(Color.BLACK);
		g.drawRect(0, 0, width - 1, height - 1);

		int margin = Math.max(6, width / 16);
		int y = Math.max(18, height / 14);
		g.setColor(Color.WHITE);
		g.setFont(GameFonts.font(Font.BOLD, Math.max(10, width / 12)));
		y = drawWrappedText(g, title, margin, y, width - 2 * margin, Math.max(12, height / 13));

		g.setColor(Color.BLACK);
		g.setFont(GameFonts.font(Font.BOLD, Math.max(9, width / 15)));
		y = Math.max(y + Math.max(8, height / 20), height / 5);
		y = drawWrappedText(g, "Image missing", margin, y, width - 2 * margin, Math.max(10, height / 15));

		g.setFont(GameFonts.font(Font.PLAIN, Math.max(8, width / 18)));
		if (card instanceof President) {
			President p = (President) card;
			y += Math.max(4, height / 45);
			y = drawWrappedText(g, "EXP " + p.getExp() + "   INF " + p.getInfl(), margin, y,
					width - 2 * margin, Math.max(9, height / 17));
			y = drawWrappedText(g, "POL " + p.getPol() + "   NAM " + p.getNam(), margin, y,
					width - 2 * margin, Math.max(9, height / 17));
			y = drawWrappedText(g, "Region: " + p.getRegion(), margin, y, width - 2 * margin,
					Math.max(9, height / 17));
			y = drawWrappedText(g, "Ideology: " + p.getIdeology(), margin, y, width - 2 * margin,
					Math.max(9, height / 17));
			y = drawWrappedText(g, "Marquee: " + p.getMarquee(), margin, y, width - 2 * margin,
					Math.max(9, height / 17));
		} else {
			y = drawWrappedText(g, attemptedPath, margin, y + 4, width - 2 * margin,
					Math.max(9, height / 17));
		}

		g.dispose();
		return new ImageIcon(image);
	}

	private ImageIcon createMissingImageIcon(String title, String path, int width, int height) {
		BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = image.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g.setColor(new Color(230, 230, 230));
		g.fillRect(0, 0, width, height);
		g.setColor(Color.DARK_GRAY);
		g.drawRect(0, 0, width - 1, height - 1);
		g.setFont(GameFonts.font(Font.BOLD, Math.max(9, width / 12)));
		int y = Math.max(14, height / 5);
		y = drawWrappedText(g, title, Math.max(5, width / 12), y,
				width - 2 * Math.max(5, width / 12), Math.max(10, height / 8));
		g.setFont(GameFonts.font(Font.PLAIN, Math.max(8, width / 16)));
		drawWrappedText(g, path, Math.max(5, width / 12), y + 4,
				width - 2 * Math.max(5, width / 12), Math.max(9, height / 10));
		g.dispose();
		return new ImageIcon(image);
	}

	private int drawWrappedText(Graphics2D g, String text, int x, int y, int maxWidth, int lineHeight) {
		if (text == null) {
			return y;
		}
		String cleaned = text.trim();
		if (cleaned.isEmpty()) {
			return y;
		}

		FontMetrics fm = g.getFontMetrics();
		String[] words = cleaned.split("\\s+");
		String line = "";
		for (int i = 0; i < words.length; i++) {
			String test = line.isEmpty() ? words[i] : line + " " + words[i];
			if (fm.stringWidth(test) <= maxWidth) {
				line = test;
			} else {
				g.drawString(line, x, y);
				y += lineHeight;
				line = words[i];
			}
		}
		if (!line.isEmpty()) {
			g.drawString(line, x, y);
			y += lineHeight;
		}
		return y;
	}
	
	private void printMemoryUsage() {
	    Runtime runtime = Runtime.getRuntime();

	    long totalMemory = runtime.totalMemory();
	    long freeMemory = runtime.freeMemory();
	    long usedMemory = totalMemory - freeMemory;
	    long maxMemory = runtime.maxMemory();

	    System.out.println("---------------------------------------");
	    System.out.println("Used Memory: " + usedMemory / (1024 * 1024) + " MB");
	    System.out.println("Free Memory: " + freeMemory / (1024 * 1024) + " MB");
	    System.out.println("Total Memory: " + totalMemory / (1024 * 1024) + " MB");
	    System.out.println("Max Memory: " + maxMemory / (1024 * 1024) + " MB");
	    System.out.println("---------------------------------------");
	}

	
	// Helper to update all component fonts in a container recursively
	public void updateFonts(Component comp, Font font) {
	    if (comp instanceof JLabel || comp instanceof JButton || comp instanceof JTextField ||
	            comp instanceof JTextArea || comp instanceof JCheckBox || comp instanceof JRadioButton ||
	            comp instanceof JComboBox || comp instanceof JMenu || comp instanceof JMenuItem ||
	            comp instanceof JTabbedPane || comp instanceof JPanel || comp instanceof JScrollBar ||
	            comp instanceof JScrollPane) {
	        comp.setFont(font);
	    }
	    if (comp instanceof Container) {
	        for (Component child : ((Container) comp).getComponents()) {
	            updateFonts(child, font);
	        }
	    }
	}

	
	public void run() {
		GameFonts.installDefaults();
        election.setClassicObjectiveRecorder(this::openClassicObjectiveRecorder);
        election.setLiveRoundRecorder(match -> {
            if (isActiveCampaignMatch() && embeddedCampaignMode != null) {
                embeddedCampaignMode.recordLiveRound(match);
            } else if (!election.isCampaignMatchMode() && liveClassicSession != null) {
                liveClassicSession.record(match, true, goals -> {});
            }
        });
		// Used to track stats
		long startTime = System.nanoTime();

		// Top-level frame in which game components live
	    frame = new JFrame("Campaign Clash");
	    
	    // Get the screen size
	    Dimension fullScreenSize = Toolkit.getDefaultToolkit().getScreenSize();
	    screenWidth = fullScreenSize.width;

	    // Calculate cardSize based on screen width
	    cardSize = (int)(screenWidth / 1920.0 * 275.0);
        GameScrollBarUI.installDefaults(cardSize);
	    
	    /*Check Java Version - Should be 1.8
	    System.out.println("Java version: " + System.getProperty("java.version"));
	    System.out.println("Java home: " + System.getProperty("java.home"));
	    System.out.println("UI scale: " + System.getProperty("sun.java2d.uiScale"));
	    System.out.println("DPI aware: " + System.getProperty("sun.java2d.dpiaware"));
	    */

	    // Create a loading screen panel with the desired background image
	    loadingScreen = new BackgroundPanel(prefix + "files/loadingscreen.PNG");

	    // Set up the layout and add the loading screen to the frame
	    frame.setLayout(new BorderLayout());
	    frame.add(loadingScreen, BorderLayout.CENTER);

	    // Load the original image for the application icon (without scaling)
	    ImageIcon logoIconOriginal = new ImageIcon(getClass().getClassLoader().getResource(prefix + "files/logo.PNG"));

	    // Set the icon image for the frame (works on Windows)
	    frame.setIconImage(logoIconOriginal.getImage());

	    // macOS-specific workaround
	    if (System.getProperty("os.name").toLowerCase().contains("mac")) {
	        try {
	            // Use reflection to access Apple's application-specific API if available
	            Class<?> appClass = Class.forName("com.apple.eawt.Application");
	            Object application = appClass.getDeclaredMethod("getApplication").invoke(null);
	            appClass.getDeclaredMethod("setDockIconImage", Image.class).invoke(application, logoIconOriginal.getImage());
	        } catch (Exception e) {
	            System.err.println("Unable to set macOS dock icon: " + e.getMessage());
	        }
	    }
	    
	    // Initialize the one shared soundtrack used by Exhibition, Campaign Mode,
	    // CustomDialog button sounds, and Campaign matches.
	    SoundtrackPlayer player = GameAudioManager.prepareDefaultSoundtrack(prefix);
	    soundtrackPlayer = player;





	    // Set the frame to be undecorated before making it displayable
	    frame.setUndecorated(true);
	    
        GameCursor.install(frame);

	    //System.setProperty("sun.java2d.uiScale", "1.0");

        JPanel buttonPanel = HomeMenuButton.stack();
        loadingButtonPanel = buttonPanel;
        String[] buttonTitles = {"Exhibition", "Campaign Mode", "Continue", "Edit Account", "1-Player", "2-Players", "Back"};
        JButton[] buttons = new JButton[buttonTitles.length];
        for (int i=0; i<buttonTitles.length; i++) {
            buttons[i] = new HomeMenuButton(buttonTitles[i], () -> player.playSoundEffect("files/playbutton.MP3"));
        }
        loadingHomeButtons = buttons;
        showHomeRootMenu(buttonPanel, buttons);
        loadingScreen.setLayout(new BorderLayout());
        loadingScreen.add(buttonPanel, BorderLayout.CENTER);

        // Size the hidden window and its match controls for the display before the first paint.
        boolean mac = System.getProperty("os.name").toLowerCase().contains("mac");
        Rectangle launchBounds = frame.getGraphicsConfiguration().getBounds();
        frame.setBounds(launchBounds);
        if (!mac) {
            frame.setExtendedState(JFrame.MAXIMIZED_BOTH);
        }
        frame.setBackground(new Color(48, 33, 23));
	    frame.setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
	    frame.addWindowListener(new WindowAdapter() {
	        @Override
	        public void windowClosing(WindowEvent e) {
	            handleMainFrameWindowClosing();
	        }
	    });

		CustomDialog.setGlobalScale(cardSize / 275.0);
	    CustomDialog.setGlobalPlayer(player);
	    CustomDialog.setGlobalFontSize((int)(16.0 * (cardSize / 225.0)));
	    CustomDialog.preloadImages();
	    
	    JComponent glassPane = new JComponent() {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                if (user_cards != null) {
                    user_cards.drawOnGlassPane(g);
                }
                if (up != null) {
                    up.drawOnGlassPane(g);
                }
                if (board != null) {  // Ensure gameBoard is available and call its draw method
                    board.drawOnGlassPane(g);
                }
            }
        };
        frame.setGlassPane(glassPane);
        glassPane.setVisible(true); // Make the glass pane visible
        
        board = new GameBoard(player, glassPane);
        
	    // User Policy Deck, I added a scrollbar since you get 15 policies
	    up = new UserPolicies(player, glassPane);
	    
	    up.preloadPolicyImages();

	    JScrollPane userPolicies = new JScrollPane(up, ScrollPaneConstants.VERTICAL_SCROLLBAR_NEVER,
	            ScrollPaneConstants.HORIZONTAL_SCROLLBAR_ALWAYS);
        userPoliciesScrollPane = userPolicies;
        JScrollBar policyBar = userPolicies.getHorizontalScrollBar();
        policyBar.setBorder(BorderFactory.createEmptyBorder());
        policyBar.setOpaque(false);
        policyBar.setUnitIncrement(100);
        policyBar.getAccessibleContext().setAccessibleName("Policy hand");

        userPolicies.setBorder(null);
        userPolicies.setViewportBorder(null);
        userPolicies.setOpaque(false);
        userPolicies.getViewport().setOpaque(false);
        userPolicies.getViewport().setScrollMode(JViewport.SIMPLE_SCROLL_MODE);

        Dimension policyHandSize = up.getPreferredSize();
        int cardTopGap = ((FlowLayout) up.getLayout()).getVgap();
        int cardAndBarHeight = cardTopGap + up.scaledCardHeight + policyBar.getPreferredSize().height;
        userPolicies.setPreferredSize(new Dimension(policyHandSize.width,
                Math.max(policyHandSize.height, cardAndBarHeight)));

		
	    

        // Initialize user_cards with the glass pane
        user_cards = new UserDeck(player, glassPane);
		user_cards.setPreferredSize(new Dimension((int)(cardSize/225.0*600), (int)(cardSize/225.0*325)));

		
		// Game board/Election Area
        ensureMatchScreenPanel();
        matchScreenPanel.add(board, BorderLayout.CENTER);
		board.setLayout(new GridLayout(1, 7));

		// AI Card Deck, just for visuals
        JPanel ai_cards = new JPanel();
        ai_cards.setOpaque(false);
        aiCardsPanel = ai_cards;
        ensureMatchScreenPanel();
        firstElectionRack = new WonElectionRack(board::zoomCard);
        secondElectionRack = new WonElectionRack(board::zoomCard);
        matchScreenPanel.add(ai_cards, BorderLayout.NORTH);

        setOpponentHandSize(5);

        decks = new JPanel();
        decks.setOpaque(false);
		decks.setPreferredSize(new Dimension((int)(cardSize/225.0*175), (int)(cardSize/225.0*175)));

		// Scale the image for use in the JLabel
		ImageIcon logoIconScaled = new ImageIcon(
		    new ImageIcon(getClass().getClassLoader().getResource(prefix + "files/logo.PNG")).getImage()
		        .getScaledInstance((int) (cardSize / 225.0 * 150), (int) (cardSize / 225.0 * 150), Image.SCALE_SMOOTH)
		);

		// Use the scaled image for the JLabel
		JLabel logoLabel = new JLabel(logoIconScaled);
		

        final MatchScoreboard status = new MatchScoreboard();
        statusLabel = status;
        matchScreenPanel.setScoreboard(status);
        setLabel(status);

		// Keep the score display in its original space below the logo.
		JPanel paddedPanel = new JPanel(new BorderLayout());
		int boardInset = Math.max(1, (int) (10 * cardSize / 275.0));
        int shelfOffset = Math.max(1, Math.round(2f * cardSize / 275));
        paddedPanel.setBorder(new EmptyBorder(boardInset, boardInset + shelfOffset, boardInset, boardInset - shelfOffset));
		paddedPanel.setOpaque(false);
		paddedPanel.add(status, BorderLayout.CENTER);

		// Stack the logo and live scoreboard in the left column.
		decks.add(logoLabel);
		decks.add(paddedPanel);

        ensureMatchScreenPanel();
        matchScreenPanel.add(decks, BorderLayout.WEST);


		decks.setLayout(new GridLayout(2, 1, 0, (int)(cardSize/275.0*10))); // Use 10px vertical gap between components


        JPanel control_panel = new JPanel();
        control_panel.setOpaque(false);
        controlPanel = control_panel;
		
		control_panel.setLayout(new GridBagLayout()); // Set layout after initializing the panel
		
		// GridBagConstraints setup
		GridBagConstraints gbc = new GridBagConstraints();
		gbc.fill = GridBagConstraints.BOTH;
		int insetSize = (int) (cardSize/275.0 * 10.0);
		gbc.insets = new Insets(insetSize, insetSize, insetSize, insetSize); // Padding around buttons

		
		user_cards.setPreferredSize(new Dimension((int)(cardSize/225.0*600), (int)(cardSize/225.0*325)));
		
		// Control Panel Height (to scale buttons)
		int userCardHeight = (int)(cardSize/225.0*325);
		int aiCardHeight = (int) ai_cards.getPreferredSize().getHeight();
		int control_panel_height = launchBounds.height - userCardHeight - aiCardHeight;
		
		
		// Get the exact dimensions of the button
		int buttonWidth = (int)(193.0/275.0*cardSize);
		int buttonHeight = (int)(119.0/697.0*control_panel_height);
				
		final JButton play = new GameplayRailButton("Play", buttonWidth, buttonHeight);
		play.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				// Play the button click sound
		        player.playSoundEffect(prefix + "files/playbutton.MP3");
		        if (activeCampaignMatchResultSent) {
		            return;
		        }
		        (swapmode ? up : user_cards).cancelFan();
		        matchScreenPanel.openingDeal.finish();
		        matchScreenPanel.playerSlide.finish();
		        board.unzoom();
		        clearKeyboardSelection();
		        
				if (election.getActivePinCard() == null || election.getActivePinnedPolicies().get(0) == null
						|| election.getActivePinnedPolicies().get(1) == null) {
					CustomDialog.showCustomDialog(
						    frame,
						    "Error: You haven't played all cards!",  // The error message
						    "files/errortitle.PNG",  // Title of the dialog
						    new String[] { "Ok" },  // Single "Ok" button
						    "error",  // Type indicating it's an error menu
						    0.5,  // Height ratio
						    1  // Width ratio
						);

				} else {
					if (!twoplayermode) {
						matchScreenPanel.finishNow();

						election.getPlayer1().draw(election.getPlayer1PresidentDeck());
						election.getPlayer1().drawPols(election.getPol());

						AI ai = (AI) election.getPlayer2();

						President cpuplay = ai.play(election.getPlayer2PresidentDeck(), election.getElection());

						election.player2PlayCard(cpuplay);
						election.pinAIPolicies(ai.playPolicies(cpuplay, election.getPol()));

					} else {
						if (election.getTurn()) {
							coverLocalHands();
                            election.flipPlayer();
                            setOpponentHandSize(election.getPlayer1().getHand().size());
                            board.draw();
							CustomDialog.showCustomDialog(
								    frame,
								    "Please pass the computer to Player 2.",  // The message
								    "files/roundtitle.PNG",  // Title of the dialog
								    new String[] { "Ok" },  // The three options
								    "settings",  // Type indicating it's a resign menu
								    0.5,  // Height ratio
								    1  // Width ratio
								);
							user_cards.paintCards();
							up.paintCards();
							board.draw();
                            return;
						} else {
							coverLocalHands();
							board.flipUser();
							board.draw();
							CustomDialog.showCustomDialog(
								    frame,
								    "Click 'OK' when both players are ready!",  // The message
								    "files/roundtitle.PNG",  // Title of the dialog
								    new String[] { "Ok" },  // The three options
								    "settings",  // Type indicating it's a resign menu
								    0.5,  // Height ratio
								    1  // Width ratio
								);
							board.flipUser();

							election.getPlayer2().draw(election.getPlayer2PresidentDeck());
							election.getPlayer2().drawPols(election.getPol());

							election.getPlayer1().draw(election.getPlayer1PresidentDeck());
							election.getPlayer1().drawPols(election.getPol());

						}
					}

					showPlayedRoundResult();

					if (isActiveCampaignMatch() && election.getAchievement() != null) {
						CustomDialog.showCustomDialog(frame, election.getAchievement(), "Achievement",
						        new String[] { "Ok" }, "settings", 0.6, 1.0);
					}

					int matchWinner = election.checkWinner();
					if (matchWinner != 0) {
						boolean playerOneWon = matchWinner == 1;
						if (isActiveCampaignMatch()) {
							finishActiveCampaignMatch(false);
							return;
						}
                        Player first = election.getPlayer1();
                        Player second = election.getPlayer2();
                        MatchEdition edition = new MatchEdition(first.getName(), second.getName(), election.aiDifficulty,
                                twoplayermode, first.getWins(), second.getWins(), election.snapshotObjectives());
                        matchScreenPanel.electionCards.finish();
                        setLabel(status);
                        ClassicNewspaperDialog.show(frame, edition,
                                (width, height) -> getScaledCardIcon(edition.decidingCard, width, height));
						if (playerOneWon) {
							cumulativeWins++;
						}
						cumulativeGames++;
						election.reset(deckSet, null, 0.0, 5);
						showRestartedClassicMatch(twoplayermode);
					} else {
						election.player1PlayCard(null);
						election.player2PlayCard(null);
						board.flipCPU();
						board.draw();
                            board.electionSlot.setPending(true);
						if (twoplayermode) {
							passBackToFirstPlayer();
						}
						user_cards.paintCards();
						up.paintCards();
                            dealRoundCards(false);
					}
				}
			}

		});
		gbc.gridx = 0;
		gbc.gridy = 0;
		gbc.weightx = 1.0;
		gbc.weighty = 1.0;
		control_panel.add(play, gbc);

		final JButton reset = new GameplayRailButton("Resign", buttonWidth, buttonHeight);
		reset.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				player.playSoundEffect(prefix + "files/playbutton.MP3");
				if (activeCampaignMatchResultSent) {
					return;
				}
				clearKeyboardSelection();
				if (isActiveCampaignMatch()) {
					confirmForfeitCampaignMatch(false);
					return;
				}
				
				boolean firstPlayerWon = twoplayermode && !election.getTurn();
                if (askToResign) {
                    int choice = CustomDialog.showCustomDialog(frame, "Are you sure you would like to resign?",
                            "files/resigntitle.PNG", new String[] { "Yes (don't ask)", "Yes", "No" },
                            "resign", 0.75, 1);
                    if (choice != 0 && choice != 1) return;
                    if (choice == 0) askToResign = false;
                    String outcome = "You have resigned. ";
                    if (twoplayermode) {
                        String winner = firstPlayerWon ? election.getPlayer1().getName() : election.getPlayer2().getName();
                        outcome = election.getActivePlayer().getName() + " has resigned. " + winner + " wins. ";
                    }
                    CustomDialog.showCustomDialog(frame, outcome + election.finalScore(firstPlayerWon),
                            "files/resigntitle.PNG", new String[] { "Ok" }, "resign", 0.75, 1);
                }
                if (firstPlayerWon) cumulativeWins++;
                cumulativeGames++;
                election.reset(deckSet, null, 0.0, 5);
                showRestartedClassicMatch(firstPlayerWon);
			}
		});
		gbc.gridy = 3;
		control_panel.add(reset, gbc);

		final JButton help = new GameplayRailButton("Help", buttonWidth, buttonHeight);
		help.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				player.playSoundEffect(prefix + "files/playbutton.MP3");

                if (!election.isCampaignMatchMode()) {
                    int choice = CustomDialog.showCustomDialog(frame, "What would you like help with?",
                            "files/helptitle.PNG", new String[] { "Hint", "Instructions" }, "help");
                    if (choice == 0) {
                        CustomDialog.showCustomDialog(frame, election.getHint(), "files/helptitle.PNG",
                                new String[] { "Ok" }, "help");
                    }
                    if (choice != 1) return;
                }

				CustomDialog.showCustomDialog(
					    frame,
					    "Welcome to Campaign Clash! First, I will explain how to play the game in short, and then we'll dive into the details of each card. \n" +
					    "Simply put, each round, there is a certain election chosen. You draw 5 Candidate cards and 15 Policy cards, \n" +
					    "and based on traits or policies desired by the election, you have to play your best combo of these cards. A new election is chosen each round\n" +
					    "and the game is best-of-five.\n" +
					    "Right-click a face-up card to inspect it. Click the enlarged card to return.",
					    "files/helptitle.PNG",  // Title of the dialog
					    new String[] { "Ok" },  // Single "Ok" button
					    "help",  // Type indicating it's a help dialog
					    1.5,  // Height ratio
					    1.5   // Width ratio
					);

				CustomDialog.showCustomDialog(
					    frame,
					    "The first type of card is an ELECTION CARD. There is one for each US election historically. In the 'Context' section, the election will imply what attributes\n" +
					    "to focus on, or what policies are important that year. Each election has 2 'desired attributes' from the President cards,\n" +
					    "1 'main' policy issue, and two 'side' policy issues. The details of scoring will be explained last.\n" +
					    "Finally, each election has a 'swing region', and if your President is from the same region, you receive a bonus.",
					    "files/helptitle.PNG",  // Title of the dialog
					    new String[] { "Ok" },  // Single "Ok" button
					    "help",  // Type indicating it's a help dialog
					    1.5,  // Height ratio
					    1.5   // Width ratio
					);

				CustomDialog.showCustomDialog(
					    frame,
					    "The next type of card is a PRESIDENT CARD. They are a combination of all US presidents, and other prominent political figures. These cards have quite a decent amount of information.\n" +
					    "First, each president has 4 attributes, EXP, INFL, POL, and NAM. Each election year will desire 2 of these attributes, \n" +
					    "and the attributes are rated 1-10, with 5 being average. Here's what they mean: \n" +
					    "Experience (EXP): How long the candidate has been involved in politics, and their highest office.\n" +
					    "Influence (INFL): How well a candidate can convince and sway people, and other personality aspects like leadership, charisma, etc.\n" +
					    "Policy (POL): How well-versed the candidate is in ideas and policy, and their general intelligence.\n" +
					    "Name Recognition (NAM): How well-known the candidate is to the general public, including outside of political life.\n" +
					    "The cards have a little more information. One of them is their home region, giving a bonus if this matches the election's swing region.\n" +
					    "Also, the cards show the candidate's ideology. These are used to get bonuses if the policies played 'match' the candidate's ideology.\n" +
					    "Finally, each candidate also has a 'Marquee Policy', which always gives them a bonus if paired with the candidate.",
					    "files/helptitle.PNG",  // Title of the dialog
					    new String[] { "Ok" },  // Single "Ok" button
					    "help",  // Type indicating it's a help dialog
					    1.5,  // Height ratio
					    1.5   // Width ratio
					);

				CustomDialog.showCustomDialog(
					    frame,
					    "Last, here is the specific breakdown of the scoring for each round: \n" +
					    "First, add the two key attributes of the president card, based on the desired attributes of the election.\n" +
					    "You get 3 points if one of your policies is the main issue, and 2 for either of the side issues.\n" +
					    "For each policy that matches the president's ideology, you get 2 points.\n" +
					    "If you played the president's Marquee Policy, you get 3 points (If marquee is non-ideology, 1 ideology match point is given).\n" +
					    "Finally, you get 3 points if your candidate's region is the same as the swing region.\n" +
					    "Whichever player has the highest round score wins, and best-of-five wins it all.\n" +
					    "In case of a tie, the first tiebreaker is the sum of the candidate's attributes, then just chosen randomly.\n" +
					    "Good luck!",
					    "files/helptitle.PNG",  // Title of the dialog
					    new String[] { "Ok" },  // Single "Ok" button
					    "help",  // Type indicating it's a help dialog
					    1.5,  // Height ratio
					    1.5   // Width ratio
					);
			}
		});
		gbc.gridy = 1;
		control_panel.add(help, gbc);

		// Warm the reverse face before showing the opening hand.
		handSwitch = new GameplayRailButton("Presidents", buttonWidth, buttonHeight);
        setMatchBottomComponent(user_cards);

		handSwitch.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				player.playSoundEffect(prefix + "files/playbutton.MP3");
				switchPlayerHand();
			}
		});




		gbc.gridy = 4;
		control_panel.add(handSwitch, gbc);
		
		final JButton settings = new GameplayRailButton("Settings", buttonWidth, buttonHeight);
		settings.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				player.playSoundEffect(prefix + "files/playbutton.MP3");
				if (isActiveCampaignMatch() || activeCampaignMatchResultSent) {
					showCampaignMatchSettingsMenu();
					return;
				}

				long endTime = System.nanoTime();
				long totalTime = endTime - startTime;
				long totalTimeInSeconds = totalTime / 1000000000;
				long totalTimeMinutes = totalTimeInSeconds / 60;
				long totalTimeSeconds = totalTimeInSeconds % 60;

				int winPct;
				if (cumulativeGames == 0) {
					winPct = 0;
				} else {
					winPct = (int) (Math.round(((float) (cumulativeWins) * 100.0) / cumulativeGames));
				}

				String[] settingOptions = { "Change Your Name", "Change AI Difficulty", "Change Deck",
						"Exit Game", "Home Screen", "Audio" /*, "Rig Deck"*/ };
				int settingToChange = CustomDialog.showCustomDialog(
					    frame,
					    "Stats for " + election.getPlayer1().getName() + " this session: \n" 
					    + "Total play time: " + totalTimeMinutes + " minutes, " + totalTimeSeconds + " seconds. \n" 
					    + "Total wins: " + cumulativeWins + " wins out of " + cumulativeGames + " (" + winPct + "%). \n \n"
					    + "Select one of the settings below to change (may reset game):",
					    prefix + "files/settingstitle.PNG",
					    settingOptions,
					    "settings"
					);

				// Change name
				if (settingToChange == 0) {
				    String playername = election.getActivePlayer().getName();

				    playername = CustomDialog.showInputDialog(frame, "What would you like to change your name to?", "files/settingstitle.PNG");
				    
				    // Check if playername is not empty before updating
				    if (!playername.trim().isEmpty()) {
				        election.nameActivePlayer(playername);
                        WonElectionRack rack = election.getTurn() ? firstElectionRack : secondElectionRack;
                        rack.setOwner(election.getActivePlayer().getName());
				    }
				    
				    setLabel(status);
				    status.repaint();
				}

				// Change Difficulty
				if (settingToChange == 1) {
					String[] diffs = { "Easy", "Medium", "Hard", "Impossible" };
					int diff = CustomDialog.showCustomDialog(
					    frame,
					    "What would you like to change the AI difficulty to?",  // The message
					    prefix + "files/settingstitle.PNG",
					    diffs,  // Options array for difficulty levels
					    "settings"  // Type indicating it's a settings menu
					);
					String difficulty = "Medium";
					switch (diff) {
					case 0:
						difficulty = "Easy";
						break;
					case 1:
						difficulty = "Medium";
						break;
					case 2:
						difficulty = "Hard";
						break;
					case 3:
						difficulty = "Impossible";
						break;
					default:
						difficulty = election.aiDifficulty;
						break;
					}
					election.setAIDifficulty(difficulty);
				}

				// Change Deck
				if (settingToChange == 2) {
					boolean passToFirst = twoplayermode && !election.getTurn();
                    String[] cardDecks = { "Standard", "Expanded", "Full", "Custom" };
					int deck = CustomDialog.showCustomDialog(
					    frame,
					    "Choose the game deck:",  // The message
					    prefix + "files/settingstitle.PNG",
					    cardDecks,  // Options array for deck selection
					    "settings"  // Type indicating it's a settings menu
					);

					if (deck < 0) return;
                    if (deck == 0) {
						election.reset("standard", null, 0.0, 5);
						deckSet = "standard";
					}
					if (deck == 1) {
						election.reset("expanded", null, 0.0, 5);
						deckSet = "expanded";
					}
					if (deck == 2) {
						election.reset("full", null, 0.0, 5);
						deckSet = "full";
					}
					if (deck == 3) {
						try {
							CardData.clearRemembered();

							String[] customTags = { "President","Founding Era",
							        "Jacksonian Era", "Civil War Era", "Reconstruction Era", "Progressive Era",
							        "New Deal Era", "Cold War Era", "Reagan Era", "Modern Era", "Trump Era" };

							List<String> selectedTags = CustomDialog.showCheckboxDialog(frame, "Select tags:", customTags, "files/settingstitle.PNG");


								if (!selectedTags.isEmpty()) {
								    String[] selectedTagsArray = selectedTags.toArray(new String[0]);

								    double minRating = 0.0;
								    try {
								        String input = CustomDialog.showInputDialog(
								            frame,
								            "What would you like the minimum weighted average rating of a card to be?",
								            "files/settingstitle.PNG"
								        );
								        minRating = Double.parseDouble(input);
								    } catch (NumberFormatException er) {
								        minRating = 0.0;
								    }

								    deckSet = "custom";
								    election.reset("custom", selectedTagsArray, minRating, 5);
								} else {
								    CustomDialog.showCustomDialog(
								        frame,
								        "Error: One of your inputs was invalid. Standard deck will be used.",
								        "files/errortitle.PNG",
								        new String[] { "Ok" },
								        "error",
								        0.5,
								        1.0
								    );
								    election.reset("standard", null, 0.0, 5);
								    deckSet = "standard";
								}
						} catch (Exception ex) {
							CustomDialog.showCustomDialog(
								    frame,
								    "Error: One of your inputs was invalid. Standard deck will be used.",  // The error message
								    "files/errortitle.PNG",  // Title of the dialog
								    new String[] { "Ok" },  // Single "Ok" button
								    "error",  // Type indicating it's an error menu
								    0.5,  // Height ratio
								    1.0  // Width ratio
								);
							election.reset("standard", null, 0.0, 5);
							deckSet = "standard";
						}
					}
                    showRestartedClassicMatch(passToFirst);
				}

				
				// Exit Game
				if (settingToChange == 3) {
					// Show a confirm dialog before exiting the game
					int exitChoice = CustomDialog.showCustomDialog(
					    frame,
					    "Are you sure you want to exit Campaign Clash?",  // The message
					    prefix + "files/settingstitle.PNG",
					    new String[] { "Yes", "No" },  // Options for Yes and No
					    "settings"  // Type indicating it's a settings menu
					);

					// Handle the user's choice
					if (exitChoice == 0) {  // Yes was selected
					    frame.dispatchEvent(new WindowEvent(frame, WindowEvent.WINDOW_CLOSING));
					} else {
					    // No was selected, just close the dialog and do nothing
					}

				}

				/*
				// Rig deck (for testing)
				if (settingToChange == 6) {
					String cardtoget = CustomDialog.showInputDialog(frame, "Pick a president to add",
							"files/settingstitle.PNG");
					String electiontoset = CustomDialog.showInputDialog(frame, "Pick an election to set",
							"files/settingstitle.PNG");
					for (President p : CardData.getPresidents("full", null, 0.0)) {
						if (p.getName().equals(cardtoget)) {
							user_cards.rigDeck(p);
						}
					}
					for (Election sampleelection : CardData.getElections()) {
						if (sampleelection.getName().equals(electiontoset)) {
							election.rigElection(sampleelection);
						}
					}
					board.draw();
					user_cards.paintCards();
				}
				*/
				
				// Back to Loading Screen
				if (settingToChange == 4) {
				    // Show confirmation dialog
				    int confirmation = CustomDialog.showCustomDialog(
				        frame, 
				        "Are you sure you'd like to return to the Home Screen?\nCurrent progress will be lost!", 
				        "files/settingstitle.PNG", 
				        new String[] { "Yes", "No" }, 
				        "settings", 
				        1.0, 
				        1.0
				    );

				    if (confirmation == 0) { // "Yes" was selected
                        showMainHomeScreen();
				    } else {
				        // "No" was selected, do nothing and return to the game
				    }
				}
				
				// Audio Settings
				if (settingToChange == 5) {
				    GameAudioManager.showAudioSettingsDialog(
				            frame, prefix + "files/settingstitle.PNG"
				    );
				}

				
				

			}
		});
		gbc.gridy = 2;
		control_panel.add(settings, gbc);
		
		bindButtonShortcut(frame, KeyEvent.VK_ENTER, "pressPlayButton", play);
		bindButtonShortcut(frame, KeyEvent.VK_R, "pressResignButton", reset);
		bindButtonShortcut(frame, KeyEvent.VK_H, "pressHelpButton", help);
		bindButtonShortcut(frame, KeyEvent.VK_S, "pressSettingsButton", settings);
		bindButtonShortcut(frame, KeyEvent.VK_P, "pressSwapButton", handSwitch);
		bindGameKeyboardAction(frame, KeyEvent.VK_LEFT, "selectPreviousCard", new Runnable() {
		    @Override
		    public void run() {
		        moveKeyboardSelection(-1);
		    }
		});
		bindGameKeyboardAction(frame, KeyEvent.VK_RIGHT, "selectNextCard", new Runnable() {
		    @Override
		    public void run() {
		        moveKeyboardSelection(1);
		    }
		});
		bindGameKeyboardAction(frame, KeyEvent.VK_UP, "playSelectedCard", new Runnable() {
		    @Override
		    public void run() {
		        playKeyboardSelectedCard();
		    }
		});
		bindGameKeyboardAction(frame, KeyEvent.VK_DOWN, "recallCardOrClearSelection", new Runnable() {
		    @Override
		    public void run() {
		        recallCardFromBoardOrClearSelection();
		    }
		});
		bindGameKeyboardAction(frame, KeyEvent.VK_ESCAPE, "clearKeyboardCardSelection", new Runnable() {
		    @Override
		    public void run() {
		        clearKeyboardSelection();
		    }
		});
		
		// Loop through all components in the control_panel
		for (Component comp : control_panel.getComponents()) {
		    if (comp instanceof JButton) {
		        JButton button = (JButton) comp;
		        button.setContentAreaFilled(false); // Remove default button background
		        button.setBorderPainted(false);     // Remove button border
		        button.setFocusPainted(false);      // Remove the focus highlight
		    }
		}

		control_panel.setPreferredSize(new Dimension((int)(cardSize/225.0*175), (int)(cardSize/225.0*200)));
		//control_panel.setLayout(new GridLayout(5, 1));
        ensureMatchScreenPanel();
        matchScreenPanel.add(control_panel, BorderLayout.EAST);

		
		// Calculate initial font size based on the initial card size
		//int initialFontSize = (int)(16 * (cardSize / 225.0));
		//Font initialFont = new Font("Dialog", Font.PLAIN, initialFontSize);

		// Update JLabel components recursively within the frame
		//updateFonts(frame, initialFont);

	    //user_cards.hideCards(5);
		
	    
	   
	    

		/******************************************************
		 ********************** START GAME**********************
		 ******************************************************/

		
		/**********
		 * Login *
		 **********/
		
		// First get the active account. Have a check for if activeAccount ends up being
		// null.
		
		try {
			reader = new BufferedReader(new FileReader(resolveFilePath("files/logininfo.TXT")));

			// Read the first line of the file
			activeAccount = reader.readLine();
		} catch (IOException e) {
			// Handle the exception
			e.printStackTrace();
		} finally {
			// Close the file
			try {
				if (reader != null) {
					reader.close();
				}
			} catch (IOException e) {
				// Handle the exception
				e.printStackTrace();
			}
		}

		// Next, get the settings for the active account. Include some sort of check for
		// if the account isn't found.
		reader2 = null;
		accountSettings = null;
		try {
			reader2 = new BufferedReader(new FileReader(resolveFilePath("files/logininfo.TXT")));
			String line;
			while ((line = reader2.readLine()) != null) {
				if (line.startsWith(activeAccount)) {
					accountSettings = line;
				}
			}
		} catch (IOException e) {
			e.printStackTrace();
			accountSettings = null;
		} finally {
			try {
				if (reader2 != null) {
					reader2.close();
				}
			} catch (IOException e) {
				e.printStackTrace();
			}
		}
		accountSettingsArray = accountSettings.split(",");

		// Continue as active account
		buttons[2].addActionListener(new ActionListener() {
		    @Override
		    public void actionPerformed(ActionEvent e) {
				// User continues as active account
					twoplayermode = false;
					election.namePlayer(activeAccount);
					election.namePlayer2("CPU");
					election.setAIDifficulty(accountSettingsArray[1]);
					election.reset(accountSettingsArray[2], null, 0.0, 5);
					deckSet = accountSettingsArray[2];
					// End active account login
					if (starting == false) {
                        // Match panels are shown below by showGameplayPanelsForClassicMatch().
					}
		    		starting = false;
		    		user_cards.paintCards();
		    		board.draw();
		    		setLabel(status);
		    				
                    showGameplayPanelsForClassicMatch();
		    	    
		    		/*
		    		 System.out.println("AI Cards: " + ai_cards.getSize());
		    		    System.out.println("Decks : " + decks.getSize());
		    		    System.out.println("Board: " + board.getSize());
		    		    System.out.println("Control Panel: " + control_panel.getSize());
		    		    System.out.println("User Cards: " + user_cards.getSize());
		    		    System.out.println("Total Frame: " + frame.getSize());
		    		    */
		    }
		});


		// Edit account
		buttons[3].addActionListener(new ActionListener() {
		    @Override
		    public void actionPerformed(ActionEvent e) {
		    	// User changes account. The following functions can be heavily refactored, and
		    	// needs to have way better error handling.
			twoplayermode = false;
			// First, get a list of the account names.
			BufferedReader reader3 = null;
			String[] accountList = null;
			try {
				reader3 = new BufferedReader(new FileReader(resolveFilePath("files/logininfo.TXT")));
				List<String> entries = new ArrayList<>();
				String line;
				int lineNumber = 1;
				while ((line = reader3.readLine()) != null) {
					if (lineNumber >= 3) {
						String[] parts = line.split(",");
						entries.add(parts[0]);
					}
					lineNumber++;
				}
				entries.add(0, "Edit Accounts");
				accountList = entries.toArray(new String[0]);
			} catch (IOException e1) {
				e1.printStackTrace();
			} finally {
				try {
					if (reader3 != null) {
						reader3.close();
					}
				} catch (IOException e1) {
					e1.printStackTrace();
				}
			}
			int loginAccountOption = CustomDialog.showCustomDialog(
			        frame, // The parent container
			        "Welcome back to Campaign Clash! Login below:", // The message
			        prefix + "files/setuptitle.PNG", // The title
			        accountList, // The options (array of account names)
			        "settings", // The type (you can customize this string if needed)
			        1.0, // Height ratio (adjust if needed)
			        1.0  // Width ratio (adjust if needed)
			);
			if (loginAccountOption < 0 || accountList == null) return;
			// Continue as the selected account
			if (loginAccountOption > 0) {
				// First, pull the account settings.
				activeAccount = accountList[loginAccountOption];
				reader2 = null;
				accountSettings = null;
				try {
					reader2 = new BufferedReader(new FileReader(resolveFilePath("files/logininfo.TXT")));
					String line;
					while ((line = reader2.readLine()) != null) {
						if (line.startsWith(activeAccount)) {
							accountSettings = line;
						}
					}
				} catch (IOException e1) {
					e1.printStackTrace();
					accountSettings = null;
				} finally {
					try {
						if (reader2 != null) {
							reader2.close();
						}
					} catch (IOException e1) {
						e1.printStackTrace();
					}
				}
				accountSettingsArray = accountSettings.split(",");
				// Next, change the active account.
				BufferedReader reader4 = null;
				BufferedWriter writer = null;
				try {
					reader4 = new BufferedReader(new FileReader(resolveFilePath("files/logininfo.TXT")));
					List<String> lines = new ArrayList<>();
					String line;
					while ((line = reader4.readLine()) != null) {
						lines.add(line);
					}
					lines.set(0, activeAccount);

					writer = new BufferedWriter(new FileWriter(resolveFilePath("files/logininfo.TXT")));
					for (String modifiedLine : lines) {
						writer.write(modifiedLine);
						writer.newLine();
					}
				} catch (IOException e1) {
					e1.printStackTrace();
				} finally {
					try {
						if (reader4 != null) {
							reader4.close();
						}
						if (writer != null) {
							writer.close();
						}
					} catch (IOException e1) {
						e1.printStackTrace();
					}
				}
				// Finally, start the game.
				election.namePlayer(activeAccount);
				election.namePlayer2("CPU");
				election.setAIDifficulty(accountSettingsArray[1]);
				election.reset(accountSettingsArray[2], null, 0.0, 5);
				deckSet = accountSettingsArray[2];
			}
			// Edit the accounts
			else {
				// First find what choice the user wants to make
				// WIP
				int editAccountOption = CustomDialog.showCustomDialog(
					    frame, 
					    "How would you like to edit the accounts?", 
					    prefix + "files/setuptitle.PNG", 
					    new String[] { "Delete Account", "Edit Account", "New Account" }, 
					    "settings", 
					    1.0, 
					    1.0
					);
				if (editAccountOption < 0) return;
				// Delete Account
				if (editAccountOption == 0) {
					// First, choose which account to delete
					int deleteOption = CustomDialog.showCustomDialog(
						    frame, 
						    "Which account would you like to delete?", 
						    prefix + "files/setuptitle.PNG", 
						    accountList, 
						    "settings", 
						    1.0, 
						    1.0
						);
					if (deleteOption <= 0) return;
					String acctToDelete = accountList[deleteOption];
					// Delete the account. This function doesn't work either, it deletes the first
					// line
					reader = null;
					BufferedWriter writer = null;
					try {
						reader = new BufferedReader(new FileReader(resolveFilePath("files/logininfo.TXT")));
						List<String> lines = new ArrayList<>();
						String line;
						boolean deleted = false;
						while ((line = reader.readLine()) != null) {
							if (!line.startsWith(acctToDelete) || deleted) {
								lines.add(line);
							} else {
								deleted = true;
							}
						}

						writer = new BufferedWriter(new FileWriter(resolveFilePath("files/logininfo.TXT")));
						for (String modifiedLine : lines) {
							writer.write(modifiedLine);
							writer.newLine();
						}
					} catch (IOException e1) {
						e1.printStackTrace();
					} finally {
						try {
							if (reader != null) {
								reader.close();
							}
							if (writer != null) {
								writer.close();
							}
						} catch (IOException e1) {
							e1.printStackTrace();
						}
					}
				} else if (editAccountOption == 1 || editAccountOption == 2) {
					// Choose account to edit
					String newAcctName = null;
					if (editAccountOption == 1) {
						int editOption = CustomDialog.showCustomDialog(
							    frame, 
							    "Which account would you like to edit?", 
							    prefix + "files/setuptitle.PNG", 
							    accountList, 
							    "settings", 
							    1.0, 
							    1.0
							);

						if (editOption <= 0) return;
						newAcctName = accountList[editOption];
					} else {
						// Choose new settings
						// Name
						newAcctName = CustomDialog.showInputDialog(
							    frame, 
							    "What would you like the account name to be?", 
							    prefix + "files/settingstitle.PNG"
							);
					}
					String[] diffs = { "Easy", "Medium", "Hard", "Impossible" };
					int diff = CustomDialog.showCustomDialog(
					    frame,
					    "Choose the difficulty of the AI:",  // The message
					    prefix + "files/setuptitle.PNG",
					    diffs,  // Options array for difficulty levels
					    "settings"  // Type indicating it's a settings menu
					);
					String difficulty = "Medium";
					switch (diff) {
					case 0:
						difficulty = "Easy";
						break;
					case 1:
						difficulty = "Medium";
						break;
					case 2:
						difficulty = "Hard";
						break;
					case 3:
						difficulty = "Impossible";
						break;
					default:
						difficulty = election.aiDifficulty;
						break;
					}
					election.setAIDifficulty(difficulty);
					// Deck choice
					String[] cardDecks = { "Standard", "Expanded", "Full", "Custom"};
					int deck = CustomDialog.showCustomDialog(
					    frame,
					    "Choose the game deck:",  // The message
					    prefix + "files/setuptitle.PNG",
					    cardDecks,  // Options array for deck selection
					    "settings"  // Type indicating it's a settings menu
					);

					if (deck == 0) {
						election.reset("standard", null, 0.0, 5);
						deckSet = "standard";
					}
					if (deck == 1) {
						election.reset("expanded", null, 0.0, 5);
						deckSet = "expanded";
					}
					if (deck == 2) {
						election.reset("full", null, 0.0, 5);
						deckSet = "full";
					}
					if (deck == 3) {
						try {
							CardData.clearRemembered();

							String[] customTags = { "President","Founding Era",
							        "Jacksonian Era", "Civil War Era", "Reconstruction Era", "Progressive Era",
							        "New Deal Era", "Cold War Era", "Reagan Era", "Modern Era", "Trump Era" };

							List<String> selectedTags = CustomDialog.showCheckboxDialog(frame, "Select tags:", customTags, "files/settingstitle.PNG");


								if (!selectedTags.isEmpty()) {
								    String[] selectedTagsArray = selectedTags.toArray(new String[0]);

								    double minRating = 0.0;
								    try {
								        String input = CustomDialog.showInputDialog(
								            frame,
								            "What would you like the minimum weighted average rating of a card to be?",
								            "files/settingstitle.PNG"
								        );
								        minRating = Double.parseDouble(input);
								    } catch (NumberFormatException er) {
								        minRating = 0.0;
								    }

								    deckSet = "custom";
								    election.reset("custom", selectedTagsArray, minRating, 5);
								} else {
								    CustomDialog.showCustomDialog(
								        frame,
								        "Error: One of your inputs was invalid. Standard deck will be used.",
								        "files/errortitle.PNG",
								        new String[] { "Ok" },
								        "error",
								        0.5,
								        1.0
								    );
								    election.reset("standard", null, 0.0, 5);
								    deckSet = "standard";
								}
						} catch (Exception ex) {
							CustomDialog.showCustomDialog(
								    frame,
								    "Error: One of your inputs was invalid. Standard deck will be used.",  // The error message
								    "files/errortitle.PNG",  // Title of the dialog
								    new String[] { "Ok" },  // Single "Ok" button
								    "error",  // Type indicating it's an error menu
								    0.5,  // Height ratio
								    1.0  // Width ratio
								);
							election.reset("standard", null, 0.0, 5);
							deckSet = "standard";
						}
					}
					String deckChoice = (String) cardDecks[deck];
					String acctLine = newAcctName + "," + difficulty + "," + deckChoice;
					// Append the account to the file or edit the account. EDITING DOESNT WORK
					reader = null;
					BufferedWriter writer = null;
					try {
						reader = new BufferedReader(new FileReader(resolveFilePath("files/logininfo.TXT")));
						List<String> lines = new ArrayList<>();
						String line;
						boolean replaced = false;
						while ((line = reader.readLine()) != null) {
							if (!line.startsWith(acctLine.split(",")[0]) || replaced) {
								lines.add(line);
							} else {
								lines.add(acctLine);
								replaced = true;
							}
						}

						if (!replaced) {
							lines.add(acctLine);
						}

						writer = new BufferedWriter(new FileWriter(resolveFilePath("files/logininfo.TXT")));
						for (String modifiedLine : lines) {
							writer.write(modifiedLine);
							writer.newLine();
						}
					} catch (IOException e1) {
						e1.printStackTrace();
					} finally {
						try {
							if (reader != null) {
								reader.close();
							}
							if (writer != null) {
								writer.close();
							}
						} catch (IOException e1) {
							e1.printStackTrace();
						}
					}
					// Now, begin the game.
					CustomDialog.showCustomDialog(
						    frame, 
						    "Account settings updated. You will now begin a new game with the updated account!", 
						    prefix + "files/setuptitle.PNG",
						    new String[] { "Ok" }, 
						    "info", 
						    1.0, 
						    1.0
					);
					// First, change the active account.
					BufferedReader reader4 = null;
					writer = null;
					try {
						reader4 = new BufferedReader(new FileReader(resolveFilePath("files/logininfo.TXT")));
						List<String> lines = new ArrayList<>();
						String line;
						while ((line = reader4.readLine()) != null) {
							lines.add(line);
						}
						lines.set(0, newAcctName);

						writer = new BufferedWriter(new FileWriter(resolveFilePath("files/logininfo.TXT")));
						for (String modifiedLine : lines) {
							writer.write(modifiedLine);
							writer.newLine();
						}
					} catch (IOException e1) {
						e1.printStackTrace();
					} finally {
						try {
							if (reader4 != null) {
								reader4.close();
							}
							if (writer != null) {
								writer.close();
							}
						} catch (IOException e1) {
							e1.printStackTrace();
						}
					}
					// Finally, start the game.
					election.namePlayer(newAcctName);
					election.namePlayer2("CPU");
					election.setAIDifficulty(difficulty);
					election.reset(deckChoice, null, 0.0, 5);
					deckSet = deckChoice;
				}
			}
			if (starting == false) {
                // Match panels are shown below by showGameplayPanelsForClassicMatch().
			}
			starting = false;
    		user_cards.paintCards();
    		board.draw();
    		setLabel(status);
    				
            showGameplayPanelsForClassicMatch();
		}
		    });
		//End edit account
		
		
		/*********************
		 * Normal Guest Login *
		 **********************/
		
		// 1-player mode
		buttons[4].addActionListener(new ActionListener() {
		    @Override
		    public void actionPerformed(ActionEvent e) {					
		    		twoplayermode = false;

		    		// Name Player 1
		    		String playername = "Player 1";
		    		if (twoplayermode) {
		    		    playername = CustomDialog.showInputDialog(
		    		        frame,
		    		        "Hello and welcome to the Campaign Clash! Player 1, please enter your name: ",
		    		        prefix + "files/setuptitle.PNG"
		    		    );
		    		} else {
		    		    playername = CustomDialog.showInputDialog(
		    		        frame,
		    		        "Hello and welcome to the Campaign Clash! Please enter your name: ",
		    		        prefix + "files/setuptitle.PNG"
		    		    );
		    		    election.namePlayer2("CPU");
		    		}
		    		election.namePlayer(playername);

		    		// Name Player 2 or set AI difficulty
		    		if (twoplayermode) {
		    			String player2name = CustomDialog.showInputDialog(
		    				    frame,
		    				    "Player 2, please enter your name: ",
		    				    prefix + "files/setuptitle.PNG"
		    				);
		    			election.namePlayer2(player2name);
		    		} else {
		    			String[] diffs = { "Easy", "Medium", "Hard", "Impossible" };
		    			int diff = CustomDialog.showCustomDialog(
		    			    frame,
		    			    "Choose the difficulty of the AI:",  // The message
		    			    prefix + "files/setuptitle.PNG",
		    			    diffs,  // Options array for difficulty levels
		    			    "settings"  // Type indicating it's a settings menu
		    			);
		    			String difficulty = "Medium";
		    			switch (diff) {
		    			case 0:
		    				difficulty = "Easy";
		    				break;
		    			case 1:
		    				difficulty = "Medium";
		    				break;
		    			case 2:
		    				difficulty = "Hard";
		    				break;
		    			case 3:
		    				difficulty = "Impossible";
		    				break;
		    			default:
		    				difficulty = election.aiDifficulty;
		    				break;
		    			}
		    			election.setAIDifficulty(difficulty);
		    		}

		    		String[] cardDecks = { "Standard", "Expanded", "Full", "Custom" };
		    		int deck = CustomDialog.showCustomDialog(
		    		    frame,
		    		    "Choose the game deck:",  // The message
		    		    prefix + "files/setuptitle.PNG",
		    		    cardDecks,  // Options array for deck selection
		    		    "settings"  // Type indicating it's a settings menu
		    		);

		    		if (deck == 0) {
		    			election.reset("standard", null, 0.0, 5);
		    			deckSet = "standard";
		    		}
		    		if (deck == 1) {
		    			election.reset("expanded", null, 0.0, 5);
		    			deckSet = "expanded";
		    		}
		    		if (deck == 2) {
		    			election.reset("full", null, 0.0, 5);
		    			deckSet = "full";
		    		}
		    		if (deck == 3) {
		    			try {
		    				CardData.clearRemembered();

		    				String[] customTags = { "President","Founding Era",
		    				        "Jacksonian Era", "Civil War Era", "Reconstruction Era", "Progressive Era",
		    				        "New Deal Era", "Cold War Era", "Reagan Era", "Modern Era", "Trump Era" };

		    				List<String> selectedTags = CustomDialog.showCheckboxDialog(frame, "Select tags:", customTags, "files/settingstitle.PNG");


		    					if (!selectedTags.isEmpty()) {
		    					    String[] selectedTagsArray = selectedTags.toArray(new String[0]);

		    					    double minRating = 0.0;
		    					    try {
		    					        String input = CustomDialog.showInputDialog(
		    					            frame,
		    					            "What would you like the minimum weighted average rating of a card to be?",
		    					            "files/settingstitle.PNG"
		    					        );
		    					        minRating = Double.parseDouble(input);
		    					    } catch (NumberFormatException er) {
		    					        minRating = 0.0;
		    					    }

		    					    deckSet = "custom";
		    					    election.reset("custom", selectedTagsArray, minRating, 5);
		    					} else {
		    					    CustomDialog.showCustomDialog(
		    					        frame,
		    					        "Error: One of your inputs was invalid. Standard deck will be used.",
		    					        prefix + "files/errortitle.PNG",
		    					        new String[] { "Ok" },
		    					        "error",
		    					        0.5,
		    					        1.0
		    					    );
		    					    election.reset("standard", null, 0.0, 5);
		    					    deckSet = "standard";
		    					}
		    			} catch (Exception ex) {
		    				CustomDialog.showCustomDialog(
		    					    frame,
		    					    "Error: One of your inputs was invalid. Standard deck will be used.",  // The error message
		    					    "files/errortitle.PNG",  // Title of the dialog
		    					    new String[] { "Ok" },  // Single "Ok" button
		    					    "error",  // Type indicating it's an error menu
		    					    0.5,  // Height ratio
		    					    1.0  // Width ratio
		    					);
		    				election.reset("standard", null, 0.0, 5);
		    				deckSet = "standard";
		    			}
		    		}
		    		if (starting == false) {
                        // Match panels are shown below by showGameplayPanelsForClassicMatch().
					}
		    		starting = false;
		    		user_cards.paintCards();
		    		board.draw();
		    		setLabel(status);
		    				
                    showGameplayPanelsForClassicMatch();
		    }
		});
		
		// Start 2-player mode
		buttons[5].addActionListener(new ActionListener() {
		    @Override
		    public void actionPerformed(ActionEvent e) {
		        twoplayermode = true;
		        // Trigger the dialog or logic for 2-player mode

		    		// Name Player 1
		    		String playername = "Player 1";
		    		if (twoplayermode) {
		    		    playername = CustomDialog.showInputDialog(
		    		        frame,
		    		        "Hello and welcome to the Campaign Clash! Player 1, please enter your name: ",
		    		        prefix + "files/setuptitle.PNG"
		    		    );
		    		} else {
		    		    playername = CustomDialog.showInputDialog(
		    		        frame,
		    		        "Hello and welcome to the Campaign Clash! Please enter your name: ",
		    		        prefix + "files/setuptitle.PNG"
		    		    );
		    		    election.namePlayer2("CPU");
		    		}
		    		election.namePlayer(playername);

		    		// Name Player 2 or set AI difficulty
		    		if (twoplayermode) {
		    			String player2name = CustomDialog.showInputDialog(
		    				    frame,
		    				    "Player 2, please enter your name: ",
		    				    prefix + "files/setuptitle.PNG"
		    				);
		    			election.namePlayer2(player2name);
		    		} else {
		    			String[] diffs = { "Easy", "Medium", "Hard", "Impossible" };
		    			int diff = CustomDialog.showCustomDialog(
		    			    frame,
		    			    "Choose the difficulty of the AI:",  // The message
		    			    prefix + "files/setuptitle.PNG",
		    			    diffs,  // Options array for difficulty levels
		    			    "settings"  // Type indicating it's a settings menu
		    			);
		    			String difficulty = "Medium";
		    			switch (diff) {
		    			case 0:
		    				difficulty = "Easy";
		    				break;
		    			case 1:
		    				difficulty = "Medium";
		    				break;
		    			case 2:
		    				difficulty = "Hard";
		    				break;
		    			case 3:
		    				difficulty = "Impossible";
		    				break;
		    			default:
		    				difficulty = election.aiDifficulty;
		    				break;
		    			}
		    			election.setAIDifficulty(difficulty);
		    		}

		    		String[] cardDecks = { "Standard", "Expanded", "Full", "Custom" };
		    		int deck = CustomDialog.showCustomDialog(
		    		    frame,
		    		    "Choose the game deck:",  // The message
		    		    prefix + "files/setuptitle.PNG",
		    		    cardDecks,  // Options array for deck selection
		    		    "settings"  // Type indicating it's a settings menu
		    		);

		    		if (deck == 0) {
		    			election.reset("standard", null, 0.0, 5);
		    			deckSet = "standard";
		    		}
		    		if (deck == 1) {
		    			election.reset("expanded", null, 0.0, 5);
		    			deckSet = "expanded";
		    		}
		    		if (deck == 2) {
		    			election.reset("full", null, 0.0, 5);
		    			deckSet = "full";
		    		}
		    		if (deck == 3) {
		    			try {
		    				CardData.clearRemembered();

		    				String[] customTags = { "President","Founding Era",
		    				        "Jacksonian Era", "Civil War Era", "Reconstruction Era", "Progressive Era",
		    				        "New Deal Era", "Cold War Era", "Reagan Era", "Modern Era", "Trump Era" };

		    				List<String> selectedTags = CustomDialog.showCheckboxDialog(frame, "Select tags:", customTags, "files/setuptitle.PNG");


		    					if (!selectedTags.isEmpty()) {
		    					    String[] selectedTagsArray = selectedTags.toArray(new String[0]);

		    					    double minRating = 0.0;
		    					    try {
		    					        String input = CustomDialog.showInputDialog(
		    					            frame,
		    					            "What would you like the minimum weighted average rating of a card to be?",
		    					            "files/setuptitle.PNG"
		    					        );
		    					        minRating = Double.parseDouble(input);
		    					    } catch (NumberFormatException er) {
		    					        minRating = 0.0;
		    					    }

		    					    deckSet = "custom";
		    					    election.reset("custom", selectedTagsArray, minRating, 5);
		    					} else {
		    					    CustomDialog.showCustomDialog(
		    					        frame,
		    					        "Error: One of your inputs was invalid. Standard deck will be used.",
		    					        "files/errortitle.PNG",
		    					        new String[] { "Ok" },
		    					        "error",
		    					        0.5,
		    					        1.0
		    					    );
		    					    election.reset("standard", null, 0.0, 5);
		    					    deckSet = "standard";
		    					}
		    			} catch (Exception ex) {
		    				CustomDialog.showCustomDialog(
		    					    frame,
		    					    "Error: One of your inputs was invalid. Standard deck will be used.",  // The error message
		    					    prefix + "files/errortitle.PNG",  // Title of the dialog
		    					    new String[] { "Ok" },  // Single "Ok" button
		    					    "error",  // Type indicating it's an error menu
		    					    0.5,  // Height ratio
		    					    1.0  // Width ratio
		    					);
		    				election.reset("standard", null, 0.0, 5);
		    				deckSet = "standard";
		    			}
		    		}
		    		if (starting == false) {
                        // Match panels are shown below by showGameplayPanelsForClassicMatch().
					}
		    		starting = false;
		    		user_cards.paintCards();
		    		board.draw();
		    		setLabel(status);
		    				
                    showGameplayPanelsForClassicMatch();
		    }
		});

        // Campaign Mode from the main home screen.
        // This opens the Campaign Mode UI with this RunElectionGameCombined instance
        // wired in as the playable-match launcher. In Sim mode, Campaign Mode still
        // uses its own internal simulation path; in Play mode, it calls back into
        // launchCampaignMatch(...) below to start a real playable match.
        buttons[0].addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                showExhibitionHomeMenu(buttonPanel, buttons);
            }
        });

        buttons[1].addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                openCampaignModeFromHome();
            }
        });

        buttons[6].addActionListener(new ActionListener() {
            @Override
            public void actionPerformed(ActionEvent e) {
                showHomeRootMenu(buttonPanel, buttons);
            }
        });

        // Keep the native window clear until Swing has painted the title and its buttons.
        boolean canRevealAfterPaint = frame.getGraphicsConfiguration().getDevice()
                .isWindowTranslucencySupported(GraphicsDevice.WindowTranslucency.TRANSLUCENT);
        if (canRevealAfterPaint) {
            frame.setOpacity(0f);
        }
        frame.setVisible(true);
        // A window manager can adjust maximized bounds when the peer is first shown.
        frame.invalidate();
        frame.validate();
        JRootPane root = frame.getRootPane();
        root.paintImmediately(0, 0, root.getWidth(), root.getHeight());
        Toolkit.getDefaultToolkit().sync();
        if (canRevealAfterPaint) {
            frame.setOpacity(1f);
        }
        frame.requestFocusInWindow();
        player.play();
    }

    private void showHomeRootMenu(JPanel buttonPanel, JButton[] buttons) {
        if (buttonPanel == null || buttons == null || buttons.length < 2) {
            return;
        }
        buttonPanel.removeAll();
        buttonPanel.add(buttons[0]); // Exhibition
        buttonPanel.add(buttons[1]); // Campaign Mode
        buttonPanel.revalidate();
        buttonPanel.repaint();
    }

    private void showExhibitionHomeMenu(JPanel buttonPanel, JButton[] buttons) {
        if (buttonPanel == null || buttons == null || buttons.length < 7) {
            return;
        }
        buttonPanel.removeAll();
        buttonPanel.add(buttons[2]); // Continue
        buttonPanel.add(buttons[3]); // Edit Account
        buttonPanel.add(buttons[4]); // 1-Player
        buttonPanel.add(buttons[5]); // 2-Players
        buttonPanel.add(buttons[6]); // Back
        buttonPanel.revalidate();
        buttonPanel.repaint();
    }


	/*
	 * This is my first inner class used to represent the deck of the user. It does
	 * things like draw the user's cards, and lets the user click on them to place
	 * them.
	 */
	@SuppressWarnings("serial")
	public class UserDeck extends HandFanPanel {

	    private List<President> hand;

	    private int scaledCardWidth;
	    private int scaledCardHeight;
	    private ImageIcon draggedIcon;

	    private SoundtrackPlayer player;

	    private President draggedCard;
	    private Point dragLocation;
	    private int pressedIndex;
	    private Point dragOffset; // Offset between the mouse click and the card's top-left corner

	    public int BOARD_WIDTH = 600;
	    public int BOARD_HEIGHT = (int) (cardSize / 225.0 * 325);

	    private JComponent glassPane;
	    private int pressedButton;
	    private Timer dragTimer;
	    private boolean isDragging;

	    public UserDeck(SoundtrackPlayer player, JComponent glassPane) {
	        setOpaque(false);
	        setFocusable(true);
	        this.hand = election.getActivePlayer().getHand();
	        this.player = player;
	        this.scaledCardWidth = cardSize;
	        this.scaledCardHeight = (int) Math.round(1.32713755 * cardSize);
	        this.glassPane = glassPane;

	        paintCards();

	        addMouseListener(new MouseAdapter() {
	            @Override
	            public void mousePressed(MouseEvent e) {
	                if (draggedCard != null || (!SwingUtilities.isLeftMouseButton(e)
	                        && !SwingUtilities.isRightMouseButton(e))) return;
	                pressedButton = e.getButton();
	                cancelFan();
	                Point initialClick = e.getPoint();
	                for (Component component : getComponents()) {
	                    Rectangle bounds = component.getBounds();
	                    if (bounds.contains(initialClick)) {
	                        pressedIndex = getComponentZOrder(component);
	                        draggedCard = hand.get(pressedIndex);
	                        draggedIcon = getScaledCardIcon(draggedCard, scaledCardWidth, scaledCardHeight);
	                        dragOffset = new Point(initialClick.x - bounds.x, initialClick.y - bounds.y); // Calculate the offset
	                        dragLocation = SwingUtilities.convertPoint(UserDeck.this, e.getPoint(), glassPane);
	                        isDragging = false;

	                        if (SwingUtilities.isRightMouseButton(e)) break;
	                        dragTimer = new Timer(200, ae -> {
	                            isDragging = true;
	                            revalidate();
	                            repaint();
	                            glassPane.setVisible(true);
	                            glassPane.repaint();
	                            remove(component); // Remove the card from the deck view immediately
	                        });
	                        dragTimer.setRepeats(false);
	                        dragTimer.start();
	                        break;
	                    }
	                }
	            }

	            @Override
	            public void mouseReleased(MouseEvent e) {
	                if (draggedCard == null || e.getButton() != pressedButton) return;
	                if (dragTimer != null && dragTimer.isRunning()) {
	                    dragTimer.stop();
	                }

	                if (isDragging && draggedCard != null) {
	                    Point dropPoint = SwingUtilities.convertPoint(UserDeck.this, e.getPoint(), board);
	                    if (board.contains(dropPoint)) {
	                        Rectangle drop = dragBounds(UserDeck.this, e, dragOffset, draggedIcon);
                            playPresidentFromHand(draggedCard, pressedIndex, drop);
                            glassPane.setVisible(false);
                            return;
                        } else {
	                        int dropIndex = calculateDropIndex(e.getPoint());
	                        player.playSoundEffect(prefix + "files/cardplay.MP3");
	                        hand.remove(pressedIndex);
	                        hand.add(dropIndex, draggedCard);
	                    }
	                    draggedCard = null;
	                    dragLocation = null;
	                    glassPane.setVisible(false); // Hide glass pane when not dragging
	                    repaint();
	                    paintCards();
	                } else if (!isDragging && draggedCard != null) {
	                    // Handle normal click functionality here
	                    if (SwingUtilities.isRightMouseButton(e)) {
	                        board.zoomCard(draggedCard); // Right-click for zooming
	                        player.playSoundEffect(prefix + "files/cardplay.MP3");
	                    } else {
	                        playPresidentFromHand(draggedCard, pressedIndex);
	                    }
	                }
	                draggedCard = null;
	                draggedIcon = null;
	                isDragging = false;
	            }
	        });

	        addMouseMotionListener(new MouseMotionAdapter() {
	            @Override
	            public void mouseDragged(MouseEvent e) {
	                if (isDragging && draggedCard != null) {
	                    dragLocation = SwingUtilities.convertPoint(UserDeck.this, e.getPoint(), glassPane);
	                    glassPane.repaint();
	                }
	            }
	        });
	    }

	    private void cancelDrag() {
            if (draggedCard == null) return;
            if (dragTimer != null) dragTimer.stop();
            draggedCard = null;
            draggedIcon = null;
            dragLocation = null;
            isDragging = false;
            glassPane.repaint();
        }

	    @Override
	    public void removeNotify() {
	        cancelDrag();
	        super.removeNotify();
	    }

	    public void paintCards() {
	        cancelDrag();
	        cancelFan();
	        if (!starting) {
	            try {
	                if (this.getComponentCount() > 0) {
	                    this.removeAll();
	                }

	                this.hand = election.getActivePlayer().getHand();

	                for (int i = 0; i < hand.size(); i++) {
	                    President curr = hand.get(i);
	                    ImageIcon img = getScaledCardIcon(curr, scaledCardWidth, scaledCardHeight);
	                    JLabel userCardLabel = new OpeningHandDeal.CardLabel(img);
	                    CardInspection.identify(userCardLabel, curr);
	                    if (cardInfoMode) {
	                        userCardLabel.setText("<html>" + curr.getCardInfo() + "</html>");
	                    }
	                    userCardLabel.setPreferredSize(new Dimension(scaledCardWidth, scaledCardHeight));
	                    this.add(userCardLabel);
	                }

	                if (!swapmode) updateKeyboardHighlight(this);
	                this.revalidate();
	                this.repaint();

	            } catch (NullPointerException e) {
	                StringBuilder message = new StringBuilder("One of the cards has an error, please exit the game. Here is the hand:");
	                for (President card : hand) {
	                    message.append("\n").append(card);
	                }
	                CustomDialog.showCustomDialog(this, message.toString(), "files/errortitle.PNG",
	                        new String[] { "Ok" }, "error");
	            }
	        }
	    }

	    public void reset() {
	        this.removeAll();
	        this.revalidate();
	                this.repaint();
	        hand = election.userHand();
	        paintCards();

	        requestFocusInWindow();
	    }

	    public void hideCards(int cds) {
            cancelDrag();
	        cancelFan();
	        this.removeAll();
	        this.revalidate();
	                this.repaint();

	        for (int i = 0; i < cds; i++) {
	            ImageIcon img = getScaledResourceIcon("files/aicard.PNG", cardSize, (int) Math.round(1.32713755 * cardSize));
	            final JLabel usercd = new JLabel(img);
	            this.add(usercd);
	            usercd.setPreferredSize(new Dimension(cardSize, (int) Math.round(1.32713755 * cardSize)));
	        }
	    }

	    public void rigDeck(President pres) {
	        hand.remove(0);
	        hand.add(pres);
	        paintCards();
	    }

	    @Override
	    public Dimension getPreferredSize() {
	        return new Dimension(BOARD_WIDTH, (int) (cardSize / 225.0 * 325));
	    }

	    public void drawOnGlassPane(Graphics g) {
	        if (isDragging && draggedCard != null && dragLocation != null) {
	            ImageIcon img = draggedIcon;
	            int x = dragLocation.x - dragOffset.x; // Apply the offset here
	            int y = dragLocation.y - dragOffset.y;
	            g.drawImage(img.getImage(), x, y, scaledCardWidth, scaledCardHeight, glassPane);
	        }
	    }
	}

	// This is very similar to the UserDeck, but with some changes geared towards
	// policies
	@SuppressWarnings("serial")
	public class UserPolicies extends HandFanPanel {

	    private List<Policy> hand;

	    private int scaledCardWidth;
	    private int scaledCardHeight;
	    private ImageIcon draggedIcon;

	    private SoundtrackPlayer player;

	    private Policy draggedPolicy;
	    private Point dragLocation;
	    private int pressedIndex;
	    private Point dragOffset;

	    public int BOARD_WIDTH = 3600;
	    public int BOARD_HEIGHT = (int)(cardSize/225.0*325);

	    private JComponent glassPane;
	    private int pressedButton;
	    private Timer dragTimer;
	    private boolean isDragging;

	    public UserPolicies(SoundtrackPlayer player, JComponent glassPane) {
	        setOpaque(false);
	        setFocusable(true);
	        this.hand = election.getActivePlayer().getPolicies();
	        this.player = player;
	        this.scaledCardWidth = cardSize;
	        this.scaledCardHeight = (int) Math.round(1.32713755 * cardSize);
	        this.glassPane = glassPane;

	        paintCards();

	        addMouseListener(new MouseAdapter() {
	            @Override
	            public void mousePressed(MouseEvent e) {
	                if (draggedPolicy != null || (!SwingUtilities.isLeftMouseButton(e)
	                        && !SwingUtilities.isRightMouseButton(e))) return;
	                pressedButton = e.getButton();
	                cancelFan();
	                Point initialClick = e.getPoint();
	                for (Component component : getComponents()) {
	                    Rectangle bounds = component.getBounds();
	                    if (bounds.contains(initialClick)) {
	                        pressedIndex = getComponentZOrder(component);
	                        draggedPolicy = hand.get(pressedIndex);
	                        draggedIcon = getScaledCardIcon(draggedPolicy, scaledCardWidth, scaledCardHeight);
	                        dragOffset = new Point(initialClick.x - bounds.x, initialClick.y - bounds.y);
	                        dragLocation = SwingUtilities.convertPoint(UserPolicies.this, e.getPoint(), glassPane);
	                        isDragging = false;

	                        if (SwingUtilities.isRightMouseButton(e)) break;
	                        dragTimer = new Timer(200, ae -> {
	                            isDragging = true;
	                            revalidate();
	                            repaint();
	                            glassPane.setVisible(true);
	                            glassPane.repaint();
	                            remove(component);
	                        });
	                        dragTimer.setRepeats(false);
	                        dragTimer.start();
	                        break;
	                    }
	                }
	            }

	            @Override
	            public void mouseReleased(MouseEvent e) {
	                if (draggedPolicy == null || e.getButton() != pressedButton) return;
	                if (dragTimer != null && dragTimer.isRunning()) {
	                    dragTimer.stop();
	                }

	                if (isDragging && draggedPolicy != null) {
	                    // Get the bounds for both board and decks panels
	                    Rectangle boardBounds = board.getBounds();
	                    Rectangle decksBounds = decks.getBounds();

	                    // Convert the dropPoint to the parent container's coordinate space
	                    Point boardDropPoint = SwingUtilities.convertPoint(UserPolicies.this, e.getPoint(), board.getParent());
	                    Point decksDropPoint = SwingUtilities.convertPoint(UserPolicies.this, e.getPoint(), decks.getParent());

	                    if (boardBounds.contains(boardDropPoint) || decksBounds.contains(decksDropPoint)) {
	                    	Point dropPoint = SwingUtilities.convertPoint(UserPolicies.this, e.getPoint(), board);
                            int slot = dropPoint.y < board.getHeight() / 2 ? 0 : 1;
                            Rectangle drop = dragBounds(UserPolicies.this, e, dragOffset, draggedIcon);
                            if (!playPolicyFromHand(draggedPolicy, pressedIndex, slot, drop)) paintCards();
                            glassPane.setVisible(false);
                            return;
                        } else {
	                        int dropIndex = calculateDropIndex(e.getPoint());
	                        player.playSoundEffect(prefix + "files/cardplay.MP3");
	                        hand.remove(pressedIndex);
	                        hand.add(dropIndex, draggedPolicy);
	                    }
	                    draggedPolicy = null;
	                    dragLocation = null;
	                    glassPane.setVisible(false);
	                    repaint();
	                    paintCards();
	                } else if (!isDragging && draggedPolicy != null) {
	                    if (SwingUtilities.isRightMouseButton(e)) {
	                        board.zoomCard(draggedPolicy);
	                        player.playSoundEffect(prefix + "files/cardplay.MP3");
	                    } else {
	                        playPolicyFromHand(draggedPolicy, pressedIndex);
	                    }
	                }
	                draggedPolicy = null;
	                draggedIcon = null;
	                isDragging = false;
	            }
	        });

	        addMouseMotionListener(new MouseMotionAdapter() {
	            @Override
	            public void mouseDragged(MouseEvent e) {
	                if (isDragging && draggedPolicy != null) {
	                    dragLocation = SwingUtilities.convertPoint(UserPolicies.this, e.getPoint(), glassPane);
	                    glassPane.repaint();
	                }
	            }
	        });
	    }

	    private void cancelDrag() {
            if (draggedPolicy == null) return;
            if (dragTimer != null) dragTimer.stop();
            draggedPolicy = null;
            draggedIcon = null;
            dragLocation = null;
            isDragging = false;
            glassPane.repaint();
        }

	    @Override
	    public void removeNotify() {
	        cancelDrag();
	        super.removeNotify();
	    }

	    public void paintCards() {
	        cancelDrag();
	        cancelFan();
	        try {
	            if (this.getComponentCount() > 0) {
	                this.removeAll();
	            }

	            this.hand = election.getActivePlayer().getPolicies();

	            for (int i = 0; i < hand.size(); i++) {
	                Policy curr = hand.get(i);
	                ImageIcon img = getScaledCardIcon(curr, scaledCardWidth, scaledCardHeight);
	                JLabel userPolicyLabel = new OpeningHandDeal.CardLabel(img);
	                CardInspection.identify(userPolicyLabel, curr);
	                userPolicyLabel.setPreferredSize(new Dimension(scaledCardWidth, scaledCardHeight));
	                this.add(userPolicyLabel);
	            }

	            if (swapmode) updateKeyboardHighlight(this);
	            this.revalidate();
	                this.repaint();

	        } catch (NullPointerException e) {
	            StringBuilder message = new StringBuilder("One of the policies has an error, please exit the game. Here is the hand:");
	            for (Policy policy : hand) {
	                message.append("\n").append(policy);
	            }
	            CustomDialog.showCustomDialog(this, message.toString(), "files/errortitle.PNG",
	                    new String[] { "Ok" }, "error");
	        }
	    }

	    private void preloadPolicyImages() {
            for (Policy policy : CardData.getPolicies()) {
                getScaledCardIcon(policy, scaledCardWidth, scaledCardHeight);
            }
        }

	    public void reset() {
	        this.removeAll();
	        this.revalidate();
	                this.repaint();
	        hand = election.getPlayer1().getPolicies();
	        paintCards();

	        requestFocusInWindow();
	    }

	    public void hideCards(int count) {
            cancelDrag();
	        cancelFan();
	        this.removeAll();
	        this.revalidate();
	                this.repaint();

	        ImageIcon back = getScaledResourceIcon("files/policy-back.png", cardSize, (int) Math.round(1.32713755 * cardSize));
	        for (int i = 0; i < count; i++) {
	            final JLabel usercd = new JLabel(back);
	            this.add(usercd);
	            usercd.setPreferredSize(new Dimension(cardSize, (int) Math.round(1.32713755 * cardSize)));
	        }
	    }

	    @Override
	    public Dimension getPreferredSize() {
	        return new Dimension(super.getPreferredSize().width, (int)(cardSize/225.0*325));
	    }

	    public void drawOnGlassPane(Graphics g) {
	        if (isDragging && draggedPolicy != null && dragLocation != null) {
	            ImageIcon img = draggedIcon;
	            int x = dragLocation.x - dragOffset.x;
	            int y = dragLocation.y - dragOffset.y;
	            g.drawImage(img.getImage(), x, y, scaledCardWidth, scaledCardHeight, glassPane);
	        }
	    }
	}




    /** Draw the round result around the card without resizing or tinting its face. */
    private static final class RoundWinnerIcon implements Icon {
        private final ImageIcon face;
        private final int radius;

        RoundWinnerIcon(ImageIcon face) {
            this.face = face;
            radius = Math.max(6, Math.min(15, Math.round(face.getIconWidth() * 0.09f)));
        }

        @Override
        public int getIconWidth() {
            return face.getIconWidth();
        }

        @Override
        public int getIconHeight() {
            return face.getIconHeight();
        }

        @Override
        public void paintIcon(Component component, Graphics graphics, int x, int y) {
            final int width = getIconWidth();
            final int height = getIconHeight();
            Graphics2D g = (Graphics2D) graphics.create();
            try {
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                java.awt.geom.RoundRectangle2D edge = new java.awt.geom.RoundRectangle2D.Float(
                        x - 0.5f, y - 0.5f, width, height, 3f, 3f);
                for (int spread = radius; spread > 0; spread--) {
                    int alpha = 8 + 37 * (radius - spread) / radius;
                    g.setColor(new Color(255, 191, 53, alpha));
                    g.setStroke(new BasicStroke(2f * spread));
                    g.draw(edge);
                }
                face.paintIcon(component, g, x, y);
                g.setColor(new Color(255, 220, 124));
                g.setStroke(new BasicStroke(2f));
                g.draw(edge);
                g.setColor(new Color(255, 244, 187));
                g.setStroke(new BasicStroke(1f));
                g.draw(edge);
            } finally {
                g.dispose();
            }
        }
    }

	/// This class represents the main game board in the center of the screen.
		@SuppressWarnings("serial")
		public class GameBoard extends JPanel {
			private boolean cpuPlayed;
			private boolean hideUsers;
		    private SoundtrackPlayer player;
		    private Card zoomedCard = null;
            private OpeningHandDeal.CardLabel electionSlot;
            private final JLabel[] playerSlots = new JLabel[3];
            private final JLabel[] opponentSlots = new JLabel[3];
		    
		    private JComponent glassPane;
		    private Image whiteHouseImage;

			// Game constants
			public static final int BOARD_WIDTH = 600;
			public static final int BOARD_HEIGHT = 250;

			/**
			 * Initializes the game board.
			 */
			public GameBoard(SoundtrackPlayer player, JComponent glassPane) {
				setOpaque(false);
				cpuPlayed = false;
				
				this.player = player;
				this.glassPane = glassPane;

		        // Load the White House image
		        loadWhiteHouseImage();
		        
				draw();

				addMouseListener(new MouseAdapter() {
					@Override
					public void mouseReleased(MouseEvent e) {

						repaint(); // repaints the game board
					}
				});
			}
			
			// Method to load the White House image
		    private void loadWhiteHouseImage() {
		        int scaledWidth = (int) (200 * (cardSize / 275.0));
		        int scaledHeight = (int) (200 * (cardSize / 275.0));
		        whiteHouseImage = getScaledResourceIcon("files/whitehouse.PNG", scaledWidth, scaledHeight).getImage();
		    }
			
			// Flip CPU cards when cards are played
			public void flipCPU() {
				cpuPlayed = !cpuPlayed;
				if (!cpuPlayed) startCpuPlacement();
			}

			public void flipUser() {
				hideUsers = !hideUsers;
			}
			
			// Method to zoom in a card
		    public void zoomCard(Card card) {
		        this.zoomedCard = card;
		        draw();  // Redraw the board to show the zoomed card
		    }

		    public void unzoom() {
		    	if (this.zoomedCard != null) {
			    	this.zoomedCard = null;
			    	draw();
		    	}
		    }
            // Board slots are 0 for candidate, 1 for upper policy and 2 for lower policy.
            private void drawPlacement(HandFanPanel hand, int index, Rectangle drop, int slot,
                    int shiftedFrom, int returnedFrom) {
                PlayerCardSlide slides = matchScreenPanel.playerSlide;
                Rectangle from = drop;
                ImageIcon face = hand == up ? up.draggedIcon : user_cards.draggedIcon;
                if (drop == null && hand.isShowing()) {
                    JLabel source = (JLabel) hand.getComponent(index);
                    from = slides.departFrom(source);
                    face = (ImageIcon) source.getIcon();
                }
                Rectangle shift = shiftedFrom < 0 ? null : slides.departFrom(playerSlots[shiftedFrom]);
                Rectangle outgoing = returnedFrom < 0 ? null : slides.departFrom(playerSlots[returnedFrom]);

                draw();
                if (hand == up) up.paintCards();
                else user_cards.paintCards();
                matchScreenPanel.validate();
                if (outgoing != null) slideToReturnedCard(outgoing, hand);
                if (shift != null) {
                    JLabel other = playerSlots[3 - shiftedFrom];
                    slideIntoSlot(shift, other, (ImageIcon) other.getIcon());
                }
                slideIntoSlot(from, playerSlots[slot], face);
                player.playSoundEffect(prefix + "files/cardplay.MP3");
            }

            private void slideIntoSlot(Rectangle from, JLabel slot, ImageIcon face) {
                if (from == null || slot == null || !slot.isShowing()) return;
                Icon pinned = slot.getIcon();
                ImageIcon placeholder = getScaledResourceIcon("files/placeholder.PNG",
                        pinned.getIconWidth(), pinned.getIconHeight());
                matchScreenPanel.playerSlide.start(from, slot, face, placeholder);
            }

            private void recallCard(int slot) {
                boolean candidate = slot == 0;
                if ((candidate ? election.getActivePinCard() : election.getActivePinnedPolicies().get(slot - 1)) == null) {
                    return;
                }
                unzoom();
                validate();
                JLabel source = playerSlots[slot];
                Rectangle from = source != null && source.isShowing() ? matchScreenPanel.playerSlide.departFrom(source) : null;
                if (candidate) {
                    election.getActivePlayer().add(election.getActivePinCard());
                    election.activePinCard(null);
                } else {
                    election.getActivePlayer().add(election.pinActivePolicy(null, slot - 1));
                }
                draw();
                if (candidate) user_cards.paintCards();
                else up.paintCards();
                if (from != null) slideToReturnedCard(from, candidate ? user_cards : up);
                player.playSoundEffect(prefix + "files/cardplay.MP3");
            }

            private void slideToReturnedCard(Rectangle from, HandFanPanel hand) {
                // Player.add appends. Use that exact label even when another copy is already in hand.
                int last = hand.getComponentCount() - 1;
                JLabel card = (JLabel) hand.getComponent(last);
                if (hand.isShowing()) {
                    matchScreenPanel.validate();
                    if (hand == up) userPoliciesScrollPane.getViewport().doLayout();
                    hand.doLayout();
                    if (hand == up) {
                        hand.scrollRectToVisible(card.getBounds());
                        if (highlightedHandCard != null && !hand.getVisibleRect().contains(highlightedHandCard.getBounds())) {
                            keyboardSelectedIndex = last;
                            updateKeyboardHighlight(hand);
                        }
                    }
                }
                matchScreenPanel.playerSlide.returnToHand(from, card, handSwitch, hand == up);
            }

            private JLabel playedCardLabel(Card card, ImageIcon face, boolean wonRound) {
                JLabel label = new JLabel(wonRound ? new RoundWinnerIcon(face) : face);
                CardInspection.identify(label, card);
                CardInspection.onRightClick(label, () -> zoomCard(card));
                return label;
            }

			// This method basically draws all the cards, the "pinned"
			// cards that the player is about to play along with others
			public void draw() {
                if (matchScreenPanel != null) {
                    matchScreenPanel.playerSlide.finish();
                    matchScreenPanel.electionCards.finish();
                }
                electionSlot = null;
                java.util.Arrays.fill(playerSlots, null);
                java.util.Arrays.fill(opponentSlots, null);
				this.removeAll();
				this.revalidate();
	                this.repaint();

				if (zoomedCard != null) {
					ImageIcon zoomedIcon = inspectionFace(zoomedCard);
                    JLabel zoomedLabel = new JLabel(zoomedIcon);
                    int width = zoomedIcon.getIconWidth(), height = zoomedIcon.getIconHeight();
                    zoomedLabel.setBounds((getWidth() - width) / 2, (getHeight() - height) / 2, width, height);
                    this.add(zoomedLabel);

		            // Add a click listener to unzoom the card
		            zoomedLabel.addMouseListener(new MouseAdapter() {
		                @Override
		                public void mouseReleased(MouseEvent e) {
		                    zoomedCard = null;  // Unzoom the card
		                    player.playSoundEffect(prefix + "files/cardplay.MP3");
		                    draw();  // Redraw the board to restore the normal view
		                }
		            });
		        } else {
		        	
                // The two-player reveal is drawn from Player 2's seat before the turn flips.
                RoundReveal reveal = matchScreenPanel == null ? null : matchScreenPanel.roundReveal;
                boolean announced = reveal != null && reveal.isAnnounced();
                boolean activeWon = announced && election.getLastWinner() == election.getTurn();
                boolean opponentWon = announced && !activeWon;

				// Player 1 played policies
				JPanel userpin = new JPanel();
			    userpin.setOpaque(false); // Make the userpin panel transparent

				if (cardSize == 0) {
					cardSize = 225;
				}

				for (int i = 0; i < 2; i++) {
					if (hideUsers && twoplayermode) {
						ImageIcon usercard = getScaledResourceIcon("files/policy-back.png", (int) (0.355555556 * cardSize), (int) (0.469026549 * cardSize));
						final JLabel label = new JLabel(usercard);
						userpin.add(label);
					} else {
						int pos = i;
						Policy curr = election.getActivePinnedPolicies().get(i);
						if (curr != null) {
							ImageIcon usercard = getScaledCardIcon(curr, (int) (0.355555556 * cardSize), (int) (0.469026549 * cardSize));
							final JLabel label = playedCardLabel(curr, usercard, activeWon);
							playerSlots[pos + 1] = label;

							label.addMouseListener(new MouseAdapter() {
								public void mouseReleased(MouseEvent e) {
									if (SwingUtilities.isLeftMouseButton(e) && playerSlots[pos + 1] == label) recallCard(pos + 1);
								}
							});
							userpin.add(label);
						} else {
							ImageIcon usercard = getScaledResourceIcon("files/placeholder.PNG", (int) (0.355555556 * cardSize), (int) (0.469026549 * cardSize));
							final JLabel label = new JLabel(usercard);
							userpin.add(label);
						}
					}
				}

				userpin.setLayout(new GridLayout(2, 1));
				this.add(userpin);

				/*
				 * Player 1 played president
				 */
				if (hideUsers && twoplayermode) {
					ImageIcon aicard = getScaledResourceIcon("files/aicard.PNG", (int) (0.666666667 * cardSize), (int) (0.884444444 * cardSize));
					final JLabel label = new JLabel(aicard);
					addCandidate(label, true);
				} else if (election.getActivePinCard() != null) {
					ImageIcon usercard = getScaledCardIcon(election.getActivePinCard(), (int) (0.666666667 * cardSize), (int) (0.884444444 * cardSize));
					final JLabel butt = playedCardLabel(election.getActivePinCard(), usercard, activeWon);
					playerSlots[0] = butt;

					addCandidate(butt, true);
					butt.addMouseListener(new MouseAdapter() {

						public void mouseReleased(MouseEvent e) {
							if (SwingUtilities.isLeftMouseButton(e) && playerSlots[0] == butt) recallCard(0);
						}
					});
				} else {
					ImageIcon usercard = getScaledResourceIcon("files/placeholder.PNG", (int) (0.666666667 * cardSize), (int) (0.884444444 * cardSize));
					final JLabel label = new JLabel(usercard);
					addCandidate(label, true);
				}
				
				/*
		         * Current Election Card
		         */
				final int electionCardWidth = (int) (0.888888889 * cardSize);
				final int electionCardHeight = (int) (1.17777778 * cardSize);

		        if (starting) {
		            ImageIcon currelection = getScaledResourceIcon("files/placeholder.PNG", electionCardWidth, electionCardHeight);
		            final JLabel elec = new JLabel(currelection);
		            this.add(elec);
		        } else {
		            final Election displayedElection = election.getElection();
                    ImageIcon currelection = getScaledCardIcon(displayedElection, electionCardWidth, electionCardHeight);
                    electionSlot = new OpeningHandDeal.CardLabel(currelection);
                    final JLabel elec = electionSlot;
                    CardInspection.identify(elec, displayedElection);
		            this.add(elec);

		            // Add mouse listener to toggle zoom
		            elec.addMouseListener(new MouseAdapter() {
		                @Override
		                public void mouseReleased(MouseEvent e) {
		                	player.playSoundEffect(prefix + "files/cardplay.MP3");
		                    zoomCard(displayedElection);
		                }
		            });
		        }
				/*
				 * CPU Pinned Cards
				 */
				JPanel cpupin = new JPanel();
			    cpupin.setOpaque(false); // Make the userpin panel transparent
				    
				if (starting) {
					ImageIcon aicard = getScaledResourceIcon("files/placeholder.PNG", (int) (0.666666667 * cardSize), (int) (0.884444444 * cardSize));
					final JLabel label = new JLabel(aicard);
					addCandidate(label, false);


					for (int i = 0; i < 2; i++) {
						ImageIcon place = getScaledResourceIcon("files/placeholder.PNG", (int) (0.355555556 * cardSize), (int) (0.469026549 * cardSize));
						final JLabel placeLab = new JLabel(place);
						cpupin.add(placeLab);
					}
					cpupin.setLayout(new GridLayout(2, 1));
					this.add(cpupin);

				} else if (!twoplayermode) {
					/*
					 * 1-Player Mode
					 */
					// CPU President
					int candidateWidth = (int) (0.666666667 * cardSize);
					int candidateHeight = (int) (0.884444444 * cardSize);
					if (!cpuPlayed || election.getPlayer2Card() == null) {
						addCandidate(cpuSlot(0, candidateWidth, candidateHeight), false);
					} else {
						addCandidate(playedCardLabel(election.getPlayer2Card(), getScaledCardIcon(election.getPlayer2Card(), candidateWidth, candidateHeight), opponentWon), false);
					}

					int policyWidth = (int) (0.355555556 * cardSize);
					int policyHeight = (int) (0.469026549 * cardSize);
					for (int i = 0; i < 2; i++) {
						Policy card = election.getPinned2().get(i);
						if (!cpuPlayed || card == null) {
							cpupin.add(cpuSlot(i + 1, policyWidth, policyHeight));
						} else {
							opponentSlots[i + 1] = playedCardLabel(card, getScaledCardIcon(card, policyWidth, policyHeight), opponentWon);
                            cpupin.add(opponentSlots[i + 1]);
						}
					}

					cpupin.setLayout(new GridLayout(2, 1));
					this.add(cpupin);
				} else {
					String candidateBack = election.getTurn() ? "files/placeholder.PNG" : "files/aicard.PNG";
					String policyBack = election.getTurn() ? "files/placeholder.PNG" : "files/policy-back.png";
					if (!cpuPlayed || election.getPlayer1Card() == null) {
						ImageIcon aicard = getScaledResourceIcon(candidateBack, (int) (0.666666667 * cardSize), (int) (0.884444444 * cardSize));
						final JLabel label = new JLabel(aicard);
						addCandidate(label, false);
					} else {
						ImageIcon aicard = getScaledCardIcon(election.getPlayer1Card(), (int) (0.666666667 * cardSize), (int) (0.884444444 * cardSize));
						final JLabel label = playedCardLabel(election.getPlayer1Card(), aicard, opponentWon);

						addCandidate(label, false);
					}

					for (Policy curr : election.getPinned1()) {
						if (!cpuPlayed || curr == null) {
							ImageIcon aicard = getScaledResourceIcon(policyBack, (int) (0.355555556 * cardSize), (int) (0.469026549 * cardSize));
							final JLabel label = new JLabel(aicard);
							cpupin.add(label);
						} else {
							ImageIcon aicard = getScaledCardIcon(curr, (int) (0.355555556 * cardSize), (int) (0.469026549 * cardSize));
							final JLabel label = playedCardLabel(curr, aicard, opponentWon);
                            opponentSlots[1 + cpupin.getComponentCount()] = label;
							cpupin.add(label);
						}
					}

					cpupin.setLayout(new GridLayout(2, 1));
					this.add(cpupin);
				}
		        
		        }
				repaint();
			}

            private void addCandidate(JLabel label, boolean near) {
                if (starting) {
                    add(label);
                    return;
                }
                if (!near) opponentSlots[0] = label;
                WonElectionRack rack = near == election.getTurn() ? firstElectionRack : secondElectionRack;
                add(new CandidateColumn(label, rack, near));
            }

			private void startCpuPlacement() {
				if (!starting && !twoplayermode && isShowing()) matchScreenPanel.startRound();
			}

			private JLabel cpuSlot(int slot, int width, int height) {
				DealerTray.Kind back = slot == 0 ? DealerTray.Kind.CANDIDATE : DealerTray.Kind.POLICY;
				return matchScreenPanel.slot(slot, getScaledResourceIcon("files/placeholder.PNG", width, height),
						getScaledResourceIcon("files/" + back.filename, width, height));
			}

			public void reset() {
                matchScreenPanel.electionCards.finish();
                firstElectionRack.reset(election.getPlayer1().getName());
                secondElectionRack.reset(election.getPlayer2().getName());
                zoomedCard = null;
				cpuPlayed = false;
				startCpuPlacement();
				draw();
                if (electionSlot != null) electionSlot.setPending(true);
				repaint();
			}

			public void drawOnGlassPane(Graphics g) {
			    if (whiteHouseImage != null && !starting) {
			        int x = (screenWidth - whiteHouseImage.getWidth(null)) / 2;  // Center by default
			        int y = getHeight() - (int)(85.0 * (cardSize/275.0));  // Default vertical position, below the board

			        // Determine position based on winner
			        if (cpuPlayed && election.getWinner()) {
			            // Player 1 won, align with Player 1's card area
			            x -= board.getWidth()/5; // Adjust X-coordinate for player 1
			        } else if (cpuPlayed) {
			            // CPU won, align with Player 2's card area
			            x += board.getWidth()/5; // Adjust X-coordinate for player 2
			        }
			        //Prolly do this properly?
			        //g.drawImage(whiteHouseImage, x, y, null);
			    }
			}

			/**
			 * Returns the size of the game board.
			 */
			@Override
			public Dimension getPreferredSize() {
				return new Dimension(BOARD_WIDTH, BOARD_HEIGHT);
			}
		}



    private void openCampaignModeFromHome() {
        Runnable openTask = new Runnable() {
            @Override
            public void run() {
                try {
                    embeddedCampaignMode = new RunCampaignMode(
                            RunElectionGameCombined.this,
                            RunElectionGameCombined.this
                    );
                    embeddedCampaignPanel = embeddedCampaignMode.buildEmbeddedPanel(frame);

                    if (embeddedCampaignMode.startEmbeddedCampaignSession()) {
                        showCampaignModeScreen();
                    } else {
                        showMainHomeScreen();
                    }
                } catch (RuntimeException ex) {
                    String message = ex.getMessage();
                    if (message == null || message.trim().isEmpty()) {
                        message = ex.toString();
                    }
                    CustomDialog.showCustomDialog(
                            frame,
                            "Campaign Mode could not be opened.\n" + message,
                            "files/errortitle.PNG",
                            new String[] { "Ok" },
                            "error",
                            0.75,
                            1.15
                    );
                }
            }
        };

        if (SwingUtilities.isEventDispatchThread()) {
            openTask.run();
        } else {
            SwingUtilities.invokeLater(openTask);
        }
    }

    @Override
    public void showMainHomeScreen() {
        Runnable showTask = new Runnable() {
            @Override
            public void run() {
                if (frame == null || loadingScreen == null) {
                    return;
                }
                election.finishClassicObjectives();

                clearKeyboardSelection();
                if (board != null) {
                    board.unzoom();
                }

                // Important: after Campaign Mode has removed the classic panels
                // from the frame, keep starting=false so the existing home-screen
                // Continue / 1-Player / 2-Players handlers re-add the match panels.
                starting = false;
                swapmode = false;
                activeCampaignMatchMode = false;
                activeCampaignMatchResultSent = false;
                activeCampaignMatchConfig = null;
                activeCampaignMatchCallback = null;

                frame.getContentPane().removeAll();
                if (loadingButtonPanel != null && loadingHomeButtons != null) {
                    showHomeRootMenu(loadingButtonPanel, loadingHomeButtons);
                }
                if (loadingButtonPanel != null && loadingButtonPanel.getParent() != loadingScreen) {
                    loadingScreen.add(loadingButtonPanel, BorderLayout.CENTER);
                }
                frame.add(loadingScreen, BorderLayout.CENTER);
                frame.setTitle("Campaign Clash");
                restoreMainFrameVisibility();
            }
        };

        if (SwingUtilities.isEventDispatchThread()) {
            showTask.run();
        } else {
            SwingUtilities.invokeLater(showTask);
        }
    }

    @Override
    public void showCampaignModeScreen() {
        Runnable showTask = new Runnable() {
            @Override
            public void run() {
                if (frame == null) {
                    return;
                }

                if (embeddedCampaignPanel == null) {
                    openCampaignModeFromHome();
                    return;
                }

                clearKeyboardSelection();
                if (board != null) {
                    board.unzoom();
                }

                // Disable gameplay keyboard shortcuts while Campaign Mode is the
                // visible screen. showMainHomeScreen() flips this back for legacy
                // home-screen launch flows.
                starting = true;
                swapmode = false;

                frame.getContentPane().removeAll();
                embeddedCampaignPanel.setVisible(true);
                frame.add(embeddedCampaignPanel, BorderLayout.CENTER);
                frame.validate();
                frame.setTitle("Campaign Clash - Campaign Mode");
                restoreMainFrameVisibility();
            }
        };

        if (SwingUtilities.isEventDispatchThread()) {
            showTask.run();
        } else {
            SwingUtilities.invokeLater(showTask);
        }
    }

    @Override
    public void exitApplication() {
        Runnable exitTask = new Runnable() {
            @Override
            public void run() {
                if (frame != null) {
                    frame.dispatchEvent(new WindowEvent(frame, WindowEvent.WINDOW_CLOSING));
                } else {
                    System.exit(0);
                }
            }
        };

        if (SwingUtilities.isEventDispatchThread()) {
            exitTask.run();
        } else {
            SwingUtilities.invokeLater(exitTask);
        }
    }

    private void restoreMainFrameVisibility() {
        if (frame == null) {
            return;
        }

        if (System.getProperty("os.name").toLowerCase().contains("mac")) {
            Dimension screenSize = Toolkit.getDefaultToolkit().getScreenSize();
            frame.setSize(screenSize.width, screenSize.height);
        } else {
            frame.setExtendedState(JFrame.MAXIMIZED_BOTH);
        }

        if (!frame.isVisible()) {
            frame.setVisible(true);
        }
        frame.revalidate();
        frame.repaint();
        frame.toFront();
        frame.requestFocus();
        frame.requestFocusInWindow();
    }


    @Override
    public void launchCampaignMatch(final CampaignMatchConfig config, final CampaignMatchCallback callback) {
        if (config == null) {
            if (callback != null) {
                callback.onCampaignMatchComplete(CampaignMatchResult.error(null, "Campaign match config was null."));
            }
            return;
        }

        Runnable launchTask = new Runnable() {
            @Override
            public void run() {
                String validationError = config.getValidationError();
                if (validationError != null && !validationError.isEmpty()) {
                    if (callback != null) {
                        callback.onCampaignMatchComplete(CampaignMatchResult.error(config, validationError));
                    }
                    return;
                }

                if (frame == null || board == null || user_cards == null || up == null) {
                    if (callback != null) {
                        callback.onCampaignMatchComplete(CampaignMatchResult.error(
                                config,
                                "Campaign match UI is not initialized yet."
                        ));
                    }
                    return;
                }

                try {
                    activeCampaignMatchMode = true;
                    activeCampaignMatchResultSent = false;
                    activeCampaignMatchConfig = config;
                    activeCampaignMatchCallback = callback;
                    twoplayermode = false;
                    swapmode = false;
                    deckSet = "campaign";
                    clearKeyboardSelection();

                    election.resetForCampaignMatch(config);

                    starting = false;
                    user_cards.reset();
                    up.reset();
                    board.reset();
                    if (statusLabel != null) {
                        setLabel(statusLabel);
                        statusLabel.repaint();
                    }

                    showGameplayPanelsForCampaignMatch();
                } catch (RuntimeException ex) {
                    activeCampaignMatchMode = false;
                    activeCampaignMatchResultSent = false;
                    activeCampaignMatchConfig = null;
                    activeCampaignMatchCallback = null;
                    if (callback != null) {
                        callback.onCampaignMatchComplete(CampaignMatchResult.error(config, ex.getMessage()));
                    }
                }
            }
        };

        if (SwingUtilities.isEventDispatchThread()) {
            launchTask.run();
        } else {
            SwingUtilities.invokeLater(launchTask);
        }
    }

    private boolean isActiveCampaignMatch() {
        return activeCampaignMatchMode && !activeCampaignMatchResultSent
                && activeCampaignMatchConfig != null
                && election != null && election.isCampaignMatchMode();
    }

    private boolean hasCampaignMatchContext() {
        return (activeCampaignMatchMode || activeCampaignMatchResultSent)
                && activeCampaignMatchConfig != null;
    }

    private void finishActiveCampaignMatch(boolean resigned) {
        finishActiveCampaignMatch(resigned, null);
    }

    private void finishActiveCampaignMatch(boolean resigned, String overrideMessage) {
        if (!isActiveCampaignMatch()) {
            return;
        }

        activeCampaignMatchResultSent = true;

        CampaignMatchResult result;
        try {
            result = election.buildCampaignMatchResult(resigned);
            if (overrideMessage != null && !overrideMessage.trim().isEmpty()) {
                result = CampaignMatchResult.builder(activeCampaignMatchConfig)
                        .resultType(resigned ? CampaignMatchResult.RESULT_RESIGNED
                                : CampaignMatchResult.RESULT_COMPLETED)
                        .playerWon(result.didPlayerWin())
                        .resigned(resigned)
                        .playerRoundsWon(result.getPlayerRoundsWon())
                        .cpuRoundsWon(result.getCpuRoundsWon())
                        .finalScoreText(result.getFinalScoreText())
                        .matchLog(result.getMatchLog())
                        .message(overrideMessage)
                        .completedAtMillis(result.getCompletedAtMillis())
                        .cardUsageSummaries(result.getCardUsageSummaries())
                        .objectiveMatch(result.getObjectiveMatch())
                        .build();
            }
        } catch (RuntimeException ex) {
            result = CampaignMatchResult.error(activeCampaignMatchConfig, ex.getMessage());
        }

        CampaignMatchCallback callback = activeCampaignMatchCallback;
        activeCampaignMatchMode = false;
        activeCampaignMatchConfig = null;
        activeCampaignMatchCallback = null;

        // The embedded campaign shares this frame. Leave its table painted until the screen swap.
        if (embeddedCampaignMode == null) {
            hideCampaignMatchFrameAfterResult();
        }

        if (callback != null) {
            callback.onCampaignMatchComplete(result);
        } else {
            CustomDialog.showCustomDialog(
                    frame,
                    "Campaign match finished, but no Campaign Mode callback was registered.\n"
                            + result.getSummaryLine(),
                    "files/errortitle.PNG",
                    new String[] { "Ok" },
                    "error",
                    0.75,
                    1.15
            );
        }
    }

    private void hideCampaignMatchFrameAfterResult() {
        if (frame == null) {
            return;
        }

        clearKeyboardSelection();
        if (board != null) {
            board.unzoom();
        }
        frame.getContentPane().removeAll();
        frame.revalidate();
        frame.repaint();

        if (embeddedCampaignMode == null) {
            frame.setVisible(false);
        }
    }

    private void showCampaignMatchSettingsMenu() {
        String matchTitle = activeCampaignMatchConfig == null
                ? "Campaign Match"
                : activeCampaignMatchConfig.getMatchTitle();

        String[] options;
        if (isActiveCampaignMatch()) {
            options = new String[] { "Audio", "Forfeit and Return", "Forfeit and Exit Game", "Cancel" };
        } else {
            options = new String[] { "Audio", "Return to Campaign Mode", "Cancel" };
        }

        int choice = CustomDialog.showCustomDialog(
                frame,
                "Campaign match mode: " + matchTitle
                        + "\nDeck and difficulty changes are locked during Campaign Mode matches.",
                prefix + "files/settingstitle.PNG",
                options,
                "settings",
                0.95,
                1.15
        );

        if (choice == 0) {
            runCampaignAudioSettingsDialog();
        } else if (isActiveCampaignMatch() && choice == 1) {
            confirmForfeitCampaignMatch(false);
        } else if (isActiveCampaignMatch() && choice == 2) {
            confirmForfeitCampaignMatch(true);
        } else if (!isActiveCampaignMatch() && activeCampaignMatchResultSent && choice == 1) {
            hideCampaignMatchFrameAfterResult();
        }
    }

    private void runCampaignAudioSettingsDialog() {
        GameAudioManager.showAudioSettingsDialog(
                frame, prefix + "files/settingstitle.PNG"
        );
    }

    private void confirmForfeitCampaignMatch(boolean exitAfterForfeit) {
        if (!isActiveCampaignMatch()) {
            if (exitAfterForfeit) {
                System.exit(0);
            }
            return;
        }

        int confirmation = CustomDialog.showCustomDialog(
                frame,
                "Leaving this Campaign Mode match will count as a loss. Continue?",
                MatchedWalnutArt.CONFIRM,
                new String[] { "Forfeit", "Cancel" },
                "resign",
                0.85,
                1.1
        );

        if (confirmation == 0) {
            finishActiveCampaignMatch(true, "Campaign match forfeited/interrupted.");
            if (exitAfterForfeit) {
                System.exit(0);
            }
        }
    }

    private Consumer<ObjectiveMatch> openClassicObjectiveRecorder() {
        CampaignObjectiveSession session = CampaignMode.openClassicObjectives();
        liveClassicSession = session;
        return match -> {
            pendingClassicObjectives.put(match, session);
            retryClassicObjectives();
        };
    }

    private void retryClassicObjectives() {
        // On a write failure retain both the battle and the slot it was played for.
        pendingClassicObjectives.entrySet().removeIf(entry -> entry.getValue().record(entry.getKey()));
    }

    private void handleMainFrameWindowClosing() {
        if (isActiveCampaignMatch()) {
            confirmForfeitCampaignMatch(false);
            return;
        }

        if (hasCampaignMatchContext()) {
            hideCampaignMatchFrameAfterResult();
            return;
        }

        election.finishClassicObjectives();
        retryClassicObjectives();
        if (!pendingClassicObjectives.isEmpty() && CustomDialog.showCustomDialog(frame,
                "Some achievement progress could not be saved. Exit anyway?", MatchedWalnutArt.CONFIRM,
                new String[] { "Yes", "No" }, "error", 0.6, 1.0) != 0) {
            return;
        }
        frame.dispose();
        System.exit(0);
    }

    private void ensureMatchScreenPanel() {
        if (matchScreenPanel == null) {
            // One tabletop spans the actual bounds of all five match regions.
            matchScreenPanel = new CpuTableDeal(prefix + "files/backgroundfull.PNG",
                    () -> GameAudioManager.playSoundEffect(prefix + "files/cardplay.MP3"));
            matchScreenPanel.setLayout(new BorderLayout());
        }
    }

    private void switchPlayerHand() {
        matchScreenPanel.openingDeal.finish();
        matchScreenPanel.playerSlide.finishReturn();
        HandFanPanel oldHand = swapmode ? up : user_cards;
        boolean snap = oldHand.isFanning();
        oldHand.cancelFan();
        if (swapmode) up.cancelDrag();
        else user_cards.cancelDrag();
        List<HandFanPanel.Face> faces = snap ? java.util.Collections.emptyList() : oldHand.visibleFaces();
        clearKeyboardSelection();

        setMatchBottomComponent(swapmode ? user_cards : userPoliciesScrollPane);
        HandFanPanel newHand = swapmode ? up : user_cards;
        if (swapmode) up.paintCards();
        else user_cards.paintCards();
        matchScreenPanel.validate();
        if (!snap) newHand.fanFrom(faces, swapmode);
    }

    private void setMatchBottomComponent(Component bottomComponent) {
        ensureMatchScreenPanel();

        if (currentBottomMatchComponent != null
                && currentBottomMatchComponent.getParent() == matchScreenPanel) {
            matchScreenPanel.remove(currentBottomMatchComponent);
        }

        if (bottomComponent != null) {
            matchScreenPanel.add(bottomComponent, BorderLayout.SOUTH);
        }
        currentBottomMatchComponent = bottomComponent;
        swapmode = bottomComponent == userPoliciesScrollPane;
        handSwitch.setFace(swapmode ? "Presidents" : "Policies");

        matchScreenPanel.revalidate();
        matchScreenPanel.repaint();
    }

    private void showGameplayPanelsForClassicMatch() {
        showGameplayMatchScreen(user_cards);
    }

    private void showGameplayPanelsForCampaignMatch() {
        showGameplayMatchScreen(user_cards);
    }

    private void showGameplayMatchScreen(Component bottomComponent) {
        if (frame == null) {
            return;
        }

        ensureMatchScreenPanel();
        matchScreenPanel.removeAll();

        if (aiCardsPanel != null) {
            matchScreenPanel.add(aiCardsPanel, BorderLayout.NORTH);
        }
        if (decks != null) {
            matchScreenPanel.add(decks, BorderLayout.WEST);
        }
        if (controlPanel != null) {
            matchScreenPanel.add(controlPanel, BorderLayout.EAST);
        }
        if (board != null) {
            matchScreenPanel.add(board, BorderLayout.CENTER);
        }
        currentBottomMatchComponent = null;
        setMatchBottomComponent(bottomComponent);

        frame.getContentPane().removeAll();
        frame.add(matchScreenPanel, BorderLayout.CENTER);
        frame.setTitle(activeCampaignMatchMode
                ? "Campaign Clash - Campaign Match"
                : "Campaign Clash");

        restoreMainFrameVisibility();
        if (board != null) {
            board.reset();
            startOpeningDeal();
        }
    }

    private void coverLocalHands() {
        matchScreenPanel.openingDeal.finish();
        matchScreenPanel.playerSlide.finish();
        clearKeyboardSelection();
        Player seat = election.getActivePlayer();
        user_cards.hideCards(seat.getHand().size());
        up.hideCards(seat.getPolicies().size());
    }

    private void passBackToFirstPlayer() {
        CustomDialog.showCustomDialog(frame, "Please pass the computer to Player 1.",
                "files/roundtitle.PNG", new String[] { "Ok" }, "settings", 0.5, 1);
    }

    private void showRestartedClassicMatch(boolean passToFirst) {
        matchScreenPanel.playerSlide.finish();
        board.reset();
        setLabel(statusLabel);
        if (passToFirst) {
            setOpponentHandSize(election.getPlayer2().getHand().size());
            coverLocalHands();
            passBackToFirstPlayer();
        }
        user_cards.reset();
        up.reset();
        startOpeningDeal();
    }

    private void setOpponentHandSize(int count) {
        if (aiCardsPanel.getComponentCount() == count) return;
        aiCardsPanel.removeAll();
        ImageIcon back = getScaledResourceIcon("files/aicard.PNG", (int) (.266666667 * cardSize),
                (int) (.351111111 * cardSize));
        for (int i = 0; i < count; i++) aiCardsPanel.add(new OpeningHandDeal.CardLabel(back));
        for (int i = 0; i < 3 && count > 0; i++) {
            matchScreenPanel.setHandCard(i, (JLabel) aiCardsPanel.getComponent(Math.max(0, count - 1 - i)));
        }
        aiCardsPanel.revalidate();
        aiCardsPanel.doLayout();
        // The hand is transparent. Repaint the table under the old five-card footprint as well.
        matchScreenPanel.repaint(aiCardsPanel.getBounds());
    }

    private void startOpeningDeal() {
        setOpponentHandSize(election.getPlayer2().getHand().size());
        dealRoundCards(true);
    }

    private void dealRoundCards(boolean opening) {
        if (twoplayermode) setOpponentHandSize(election.getPlayer2().getHand().size());
        frame.validate();
        if (!opening && swapmode && up.getComponentCount() >= 2) {
            // Both draws are appended, even if they duplicate a policy already in the hand.
            int last = up.getComponentCount() - 1;
            Rectangle newCards = up.getComponent(last - 1).getBounds().union(up.getComponent(last).getBounds());
            up.scrollRectToVisible(newCards);
        }
        matchScreenPanel.openingDeal.start(aiCardsPanel, swapmode ? up : user_cards, swapmode,
                election.getPlayer1(), election.getPlayer2(), opening,
                () -> GameAudioManager.playSoundEffect(prefix + "files/cardplay.MP3"));
        matchScreenPanel.electionCards.deal(board.electionSlot);
    }

    private ImageIcon inspectionFace(Card card) {
        return getScaledCardIcon(card, (int) (0.888888889 * cardSize * 1.75),
                (int) (1.17777778 * cardSize * 1.75));
    }

    private void showPlayedRoundResult() {
        RoundInspectionPane inspection = new RoundInspectionPane(frame, this::inspectionFace);
        try {
            int result = revealPlayedRound(inspection);
            if (twoplayermode) election.flipPlayer();
            if (result == 1) {
                CustomDialog.showElectionDetails(frame, election.getMessage(), inspection);
            }
        } finally {
            matchScreenPanel.roundReveal = null;
            matchScreenPanel.repaint();
        }
    }

    private int revealPlayedRound(RoundInspectionPane inspection) {
        Election year = election.getElection();
        President first = election.getPlayer1Card(), second = election.getPlayer2Card();
        ArrayList<Policy> firstPolicies = new ArrayList<>(election.getPinned1());
        ArrayList<Policy> secondPolicies = new ArrayList<>(election.getPinned2());
        RoundScoreBreakdown tally = new RoundScoreBreakdown(year, first, firstPolicies, second, secondPolicies);
        RoundReveal reveal = new RoundReveal(matchScreenPanel, tally, board.playerSlots, board.opponentSlots,
                election.getTurn());
        matchScreenPanel.roundReveal = reveal;
        board.flipCPU();
        board.draw();
        frame.validate();

        return CustomDialog.showElectionReveal(frame, reveal, () -> {
            // Resolve once, on announcement, including a possible coin toss and achievement awards.
            election.playRound(first, firstPolicies, second, secondPolicies);
            board.draw();
            frame.validate();
            Player one = election.getPlayer1(), two = election.getPlayer2();
            statusLabel.animateScores(one.getName(), one.getWins(), two.getName(), two.getWins());
            WonElectionRack winner = election.getLastWinner() ? firstElectionRack : secondElectionRack;
            CardInspection.identify(board.electionSlot, null);
            matchScreenPanel.electionCards.capture(board.electionSlot, year, winner);
            election.finishRound();
            return election.getMessage().split("\n", 2)[0];
        }, inspection);
    }

    private void setLabel(MatchScoreboard scoreboard) {
        Player first = election.getPlayer1();
        Player second = election.getPlayer2();
        scoreboard.setScores(first.getName(), first.getWins(), second.getName(), second.getWins());
    }

	private void bindButtonShortcut(JFrame frame, int keyCode, String actionName, JButton button) {
	    frame.getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(
	            KeyStroke.getKeyStroke(keyCode, 0),
	            actionName
	    );

	    frame.getRootPane().getActionMap().put(actionName, new AbstractAction() {
	        @Override
	        public void actionPerformed(ActionEvent e) {
	            if (shouldTriggerControlButtonFromKey(frame, button)) {
                    if (up.draggedPolicy != null) up.paintCards();
                    if (user_cards.draggedCard != null) user_cards.paintCards();
	                button.doClick(0);
	            }
	        }
	    });
	}

	private void bindGameKeyboardAction(JFrame frame, int keyCode, String actionName, final Runnable action) {
	    KeyStroke key = KeyStroke.getKeyStroke(keyCode, 0);
	    Action binding = new AbstractAction() {
	        @Override
	        public void actionPerformed(ActionEvent e) {
	            if (shouldTriggerGameKeyboardAction(frame) && user_cards.draggedCard == null
                        && up.draggedPolicy == null) action.run();
	        }
	    };
	    JRootPane root = frame.getRootPane();
	    root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(key, actionName);
	    root.getActionMap().put(actionName, binding);

	    // Swing otherwise consumes the arrows as scrollbar commands when this hand has focus.
	    userPoliciesScrollPane.getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(key, actionName);
	    userPoliciesScrollPane.getActionMap().put(actionName, binding);
	    JScrollBar bar = userPoliciesScrollPane.getHorizontalScrollBar();
	    bar.getInputMap(JComponent.WHEN_FOCUSED).put(key, actionName);
	    bar.getActionMap().put(actionName, binding);
	}

	private boolean shouldTriggerControlButtonFromKey(JFrame frame, JButton button) {
	    if (!shouldTriggerGameKeyboardAction(frame)) {
	        return false;
	    }

	    // Don't trigger hidden/disabled buttons.
	    if (button == null || !button.isShowing() || !button.isEnabled()) {
	        return false;
	    }

	    return true;
	}

	private boolean shouldTriggerGameKeyboardAction(JFrame frame) {
	    if (starting || matchScreenPanel == null || !matchScreenPanel.isShowing()) {
	        return false;
	    }

	    // Don't trigger while another Swing window/dialog is active.
	    Window activeWindow = KeyboardFocusManager.getCurrentKeyboardFocusManager().getActiveWindow();
	    if (activeWindow != null && activeWindow != frame) {
	        return false;
	    }

	    // Don't trigger if a CustomDialog/JDialog owned by the main frame is open.
	    for (Window window : frame.getOwnedWindows()) {
	        if (window != null && window.isShowing()) {
	            return false;
	        }
	    }

	    // Don't trigger while typing in an input box.
	    Component focusOwner = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
	    if (focusOwner instanceof javax.swing.text.JTextComponent) {
	        return false;
	    }

	    // Don't trigger while a combo box / dropdown is active.
	    if (focusOwner instanceof JComboBox ||
	            (focusOwner != null && SwingUtilities.getAncestorOfClass(JComboBox.class, focusOwner) != null)) {
	        return false;
	    }

	    // Don't trigger while a Swing popup menu is open.
	    if (MenuSelectionManager.defaultManager().getSelectedPath().length > 0) {
	        return false;
	    }

	    return true;
	}

	private int getVisibleKeyboardHandSize() {
	    if (starting || election == null || election.getActivePlayer() == null) {
	        return 0;
	    }

	    if (swapmode) {
	        return election.getActivePlayer().getPolicies().size();
	    } else {
	        return election.getActivePlayer().getHand().size();
	    }
	}

	private void normalizeKeyboardSelectionForCurrentHand() {
	    if (!keyboardSelectionActive) {
	        keyboardSelectedIndex = -1;
	        return;
	    }

	    int handSize = getVisibleKeyboardHandSize();
	    if (handSize <= 0) {
	        keyboardSelectionActive = false;
	        keyboardSelectedIndex = -1;
	        return;
	    }

	    if (keyboardSelectedIndex < 0) {
	        keyboardSelectedIndex = 0;
	    } else if (keyboardSelectedIndex >= handSize) {
	        keyboardSelectedIndex = handSize - 1;
	    }
	}

	private void updateKeyboardHighlight(HandFanPanel hand) {
	    normalizeKeyboardSelectionForCurrentHand();
	    JLabel selected = null;
	    if (keyboardSelectionActive && hand != null && keyboardSelectedIndex < hand.getComponentCount()) {
	        selected = (JLabel) hand.getComponent(keyboardSelectedIndex);
	    }
	    if (selected != highlightedHandCard) {
	        if (highlightedHandCard != null) highlightedHandCard.setBorder(null);
	        highlightedHandCard = selected;
	        if (selected != null) selected.setBorder(new LineBorder(KEYBOARD_SELECTION_COLOR,
	                Math.max(3, (int) (4 * (cardSize / 275.0)))));
	    }
	    if (selected == null) return;
	    hand.cancelFan();
	    if (hand.isShowing()) {
	        // Pinning a card changes the row width. Lay out the new row before reading its bounds.
	        if (swapmode) userPoliciesScrollPane.getViewport().doLayout();
	        hand.doLayout();
	        if (swapmode) hand.scrollRectToVisible(selected.getBounds());
	    }
	}

	private void moveKeyboardSelection(int direction) {
	    int handSize = getVisibleKeyboardHandSize();

	    if (handSize <= 0) {
	        clearKeyboardSelection();
	        return;
	    }

	    if (!keyboardSelectionActive || keyboardSelectedIndex < 0 || keyboardSelectedIndex >= handSize) {
	        keyboardSelectedIndex = direction < 0 ? handSize - 1 : 0;
	    } else {
	        keyboardSelectedIndex = (keyboardSelectedIndex + direction + handSize) % handSize;
	    }

	    keyboardSelectionActive = true;
	    updateKeyboardHighlight(swapmode ? up : user_cards);
	}

	private void playKeyboardSelectedCard() {
	    if (!keyboardSelectionActive) return;
	    updateKeyboardHighlight(swapmode ? up : user_cards);
	    if (highlightedHandCard == null) return;
	    int index = keyboardSelectedIndex;
	    if (swapmode) playPolicyFromHand(election.getActivePlayer().getPolicies().get(index), index);
	    else playPresidentFromHand(election.getActivePlayer().getHand().get(index), index);
	}

    private Rectangle dragBounds(HandFanPanel hand, MouseEvent release, Point offset, ImageIcon icon) {
        return SwingUtilities.convertRectangle(hand,
                new Rectangle(release.getX() - offset.x, release.getY() - offset.y,
                        icon.getIconWidth(), icon.getIconHeight()), matchScreenPanel);
    }

    private void playPresidentFromHand(President card, int index) {
        playPresidentFromHand(card, index, null);
    }

    private void playPresidentFromHand(President card, int index, Rectangle drop) {
        President previous = election.getActivePinCard();
        Player active = election.getActivePlayer();
        active.getHand().remove(index);
        if (previous != null) active.add(previous);
        election.activePinCard(card);
        board.drawPlacement(user_cards, index, drop, 0, -1, previous == null ? -1 : 0);
    }

    private void playPolicyFromHand(Policy card, int index) {
        List<Policy> pinned = election.getActivePinnedPolicies();
        int slot = pinned.get(0) != null && pinned.get(1) == null ? 1 : 0;
        playPolicyFromHand(card, index, slot, null);
    }

    private boolean playPolicyFromHand(Policy card, int index, int slot, Rectangle drop) {
        int other = 1 - slot;
        List<Policy> pinned = election.getActivePinnedPolicies();
        Policy previous = pinned.get(slot), neighbor = pinned.get(other);
        boolean full = previous != null && neighbor != null;
        if ((neighbor != null && neighbor.sameCategory(card))
                || (previous != null && (drop == null || !full) && previous.sameCategory(card))) {
            CustomDialog.showCustomDialog(board.getParent(),
                    "Error: you can't play the same or opposite policy together!",
                    prefix + "files/errortitle.PNG", new String[]{"Ok"}, "error", 0.5, 1.0);
            return false;
        }

        Player active = election.getActivePlayer();
        active.getPolicies().remove(index);
        int shiftedFrom = -1, returnedFrom = -1;
        if (full && drop == null) {
            // Automatic play rotates upper to lower and returns the old lower card.
            active.add(election.pinActivePolicy(card));
            shiftedFrom = 1;
            returnedFrom = 2;
        } else {
            election.pinActivePolicy(card, slot);
            if (full) {
                active.add(previous);
                returnedFrom = slot + 1;
            } else if (previous != null) {
                election.pinActivePolicy(previous, other);
                shiftedFrom = slot + 1;
            }
        }
        board.drawPlacement(up, index, drop, slot + 1, shiftedFrom, returnedFrom);
        return true;
    }

	private void recallCardFromBoardOrClearSelection() {
	    clearKeyboardSelection();
	    // The lower policy comes back first, as before. Clicking can recall either slot.
	    int slot = 0;
	    if (swapmode || election.getActivePinCard() == null) {
	        slot = election.getActivePinnedPolicies().get(1) != null ? 2 : 1;
	    }
	    board.recallCard(slot);
	}

	private void clearKeyboardSelection() {
	    keyboardSelectionActive = false;
	    keyboardSelectedIndex = -1;
	    if (highlightedHandCard != null) {
	        highlightedHandCard.setBorder(null);
	        highlightedHandCard = null;
	    }
	}
}
