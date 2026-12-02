package org.cis120.electiongame;

import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.Rectangle;
import java.awt.font.FontRenderContext;
import java.awt.font.TextLayout;
import java.awt.geom.Rectangle2D;
import java.net.URL;
import java.text.BreakIterator;
import java.util.Locale;
import javax.swing.ImageIcon;
import javax.swing.JPanel;
import javax.swing.JComponent;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

/** The two live nameplates and number drums on the Counting House counter. */
final class MatchScoreboard extends JPanel {
    private static final int WIDTH = 193;
    private static final int HEIGHT = 223;
    private static final int WINNING_SCORE = 3;
    private static final int NAME_WIDTH = 110;
    private static final int NAME_HEIGHT = 33;
    private static final FontRenderContext MEASURE = new FontRenderContext(null, true, true);
    private static final Color NAME_INK = new Color(0xffe9c8);
    private static final Color WINNER_INK = new Color(0xfff2c8);
    private static final Color SHADOW = new Color(40, 18, 10, 190);
    private static final Color DIGIT_INK = new Color(0x30251a);
    private static final Color WINNER_DIGIT_INK = new Color(0x392705);

    private static final ImageIcon[] FACES = {
        loadFace("scoreboard.PNG"), loadFace("scoreboard-upper-winner.png"),
        loadFace("scoreboard-lower-winner.png")
    };
    private static final ScoreboardMount MOUNT = new ScoreboardMount(loadFace("scoreboard-tavern-ledge.png"), FACES[0]);
    private static final int ROLL_MS = 250;
    private final Timer rollTimer = new Timer(16, e -> tickRoll());
    private int rollingRow = -1;
    private TextLayout outgoingDigit;
    private long rollStarted;

    private final boolean[] shortenedNames = new boolean[2];
    private final String[] names = {"", ""};
    private final TextLayout[][] nameLines = {new TextLayout[0], new TextLayout[0]};
    private final int[] wins = {0, 0};
    private final TextLayout[] digits = {fitDigit(0), fitDigit(0)};
    private int scaledFace = -1;
    private ImageIcon scaledArtwork;

    MatchScoreboard() {
        setOpaque(false);
        getAccessibleContext().setAccessibleName("Match scoreboard");
    }

    private static ImageIcon loadFace(String file) {
        URL url = RunElectionGameCombined.loadResourceURL("files/" + file);
        return url == null ? null : new ImageIcon(url);
    }

    void setScores(String firstName, int firstWins, String secondName, int secondWins) {
        settleRoll();
        updateRow(0, firstName, firstWins);
        updateRow(1, secondName, secondWins);
        String score = names[0] + " " + firstWins + ", " + names[1] + " " + secondWins;
        String finish = firstWins >= WINNING_SCORE ? names[0] : secondWins >= WINNING_SCORE ? names[1] : "";
        getAccessibleContext().setAccessibleDescription(score + (finish.isEmpty() ? "." : ". " + finish + " wins the match."));
        setToolTipText(shortenedNames[0] || shortenedNames[1]
                ? "<html>" + PoliticalCapitalDisplay.htmlText(score) + "</html>" : null);
        repaint();
    }

    void animateScores(String firstName, int firstWins, String secondName, int secondWins) {
        boolean samePlayers = names[0].equals(firstName) && names[1].equals(secondName);
        if (samePlayers && firstWins == wins[0] && secondWins == wins[1]) return;
        int row = -1;
        if (samePlayers && firstWins == wins[0] + 1 && secondWins == wins[1]) row = 0;
        if (samePlayers && secondWins == wins[1] + 1 && firstWins == wins[0]) row = 1;
        TextLayout previous = row == -1 ? null : digits[row];
        setScores(firstName, firstWins, secondName, secondWins);
        if (row != -1) {
            outgoingDigit = previous;
            rollingRow = row;
            rollStarted = System.nanoTime();
            rollTimer.start();
        }
    }

    private double rollProgress() {
        return Math.min(1, (System.nanoTime() - rollStarted) / (ROLL_MS * 1_000_000.0));
    }

    private void tickRoll() {
        if (rollProgress() >= 1) settleRoll();
        repaint();
    }

    private void settleRoll() {
        rollTimer.stop();
        rollingRow = -1;
        outgoingDigit = null;
    }

    @Override public void removeNotify() {
        settleRoll();
        super.removeNotify();
    }

    private void updateRow(int row, String name, int score) {
        String fullName = name == null ? "" : name;
        if (!names[row].equals(fullName)) {
            names[row] = fullName;
            nameLines[row] = fitName(row, fullName.trim().replaceAll("\\s+", " "));
        }
        if (wins[row] != score) {
            wins[row] = score;
            digits[row] = fitDigit(score);
        }
    }

    private static TextLayout line(String text, int size) {
        return new TextLayout(text, GameFonts.titleFont(size), MEASURE);
    }

    private TextLayout[] fitName(int row, String name) {
        shortenedNames[row] = false;
        if (name.isEmpty()) {
            return new TextLayout[0];
        }
        for (int size = 22; size >= 18; size--) {
            TextLayout full = line(name, size);
            if (full.getBounds().getWidth() <= NAME_WIDTH) {
                return new TextLayout[]{full};
            }
        }
        // Prefer two balanced, whole-word lines to shrinking a multi-word name.
        if (name.indexOf(' ') >= 0 && line(name, 14).getAdvance() <= 2 * NAME_WIDTH + 12) {
            for (int size = 18; size >= 14; size--) {
                double bestWidth = Double.POSITIVE_INFINITY;
                TextLayout[] best = null;
                for (int split = name.indexOf(' '); split >= 0; split = name.indexOf(' ', split + 1)) {
                    TextLayout a = line(name.substring(0, split), size);
                    TextLayout b = line(name.substring(split + 1), size);
                    double width = Math.max(a.getBounds().getWidth(), b.getBounds().getWidth());
                    double height = a.getBounds().getHeight() + b.getBounds().getHeight() + 2;
                    if (width <= NAME_WIDTH && height <= NAME_HEIGHT && width < bestWidth) {
                        bestWidth = width;
                        best = new TextLayout[]{a, b};
                    }
                }
                if (best != null) {
                    return best;
                }
            }
        }
        for (int size = 17; size >= 14; size--) {
            TextLayout full = line(name, size);
            if (full.getBounds().getWidth() <= NAME_WIDTH) {
                return new TextLayout[]{full};
            }
        }
        int cut = fittingPrefix(name, "");
        if (cut == 0) {
            shortenedNames[row] = true;
            return new TextLayout[]{line("…", 14)};
        }
        String rest = name.substring(cut).trim();
        TextLayout second = line(rest, 14);
        if (second.getBounds().getWidth() > NAME_WIDTH) {
            shortenedNames[row] = true;
            second = line(rest.substring(0, fittingPrefix(rest, "…")).trim() + "…", 14);
        }
        return new TextLayout[]{line(name.substring(0, cut).trim(), 14), second};
    }

    private static int fittingPrefix(String text, String suffix) {
        BreakIterator characters = BreakIterator.getCharacterInstance(Locale.ROOT);
        characters.setText(text);
        int fits = 0;
        for (int end = characters.next(); end != BreakIterator.DONE; end = characters.next()) {
            if (line(text.substring(0, end) + suffix, 14).getBounds().getWidth() > NAME_WIDTH) {
                break;
            }
            fits = end;
        }
        return fits;
    }

    private static TextLayout fitDigit(int score) {
        int size = score >= WINNING_SCORE ? 37 : 39;
        TextLayout digit = line(String.valueOf(score), size);
        while (size > 1 && (digit.getBounds().getWidth() > 22 || digit.getBounds().getHeight() > 26)) {
            digit = line(String.valueOf(score), --size);
        }
        return digit;
    }

    private Rectangle faceBounds() {
        double scale = Math.min(getWidth() / (double) WIDTH, getHeight() / (double) HEIGHT);
        int width = (int) Math.round(WIDTH * scale);
        int height = (int) Math.round(HEIGHT * scale);
        return new Rectangle((getWidth() - width) / 2, (getHeight() - height) / 2, width, height);
    }

    void paintMount(Graphics graphics, JComponent table) {
        if (SwingUtilities.isDescendingFrom(this, table)) {
            MOUNT.paint(graphics, SwingUtilities.convertRectangle(this, faceBounds(), table));
        }
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Rectangle bounds = faceBounds();
        if (bounds.isEmpty()) return;
        int width = bounds.width, height = bounds.height;
        double progress = rollingRow == -1 ? 1 : rollProgress();
        int face = 0;
        if (progress >= 1) {
            face = wins[0] >= WINNING_SCORE ? 1 : wins[1] >= WINNING_SCORE ? 2 : 0;
        }
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.translate(bounds.x, bounds.y);
            ImageIcon original = FACES[face] == null ? FACES[0] : FACES[face];
            if (original != null) {
                if (scaledArtwork == null || scaledFace != face || scaledArtwork.getIconWidth() != width
                        || scaledArtwork.getIconHeight() != height) {
                    scaledArtwork = new ImageIcon(original.getImage().getScaledInstance(width, height, Image.SCALE_AREA_AVERAGING));
                    scaledFace = face;
                }
                scaledArtwork.paintIcon(this, g, 0, 0);
            }
            g.scale(width / (double) WIDTH, height / (double) HEIGHT);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
            for (int row = 0; row < 2; row++) {
                boolean winner = face == row + 1;
                double centerY = row == 0 ? 86.5 : 137.5;
                paintName(g, nameLines[row], centerY, winner);
                if (row == rollingRow && progress < 1) {
                    paintRoll(g, centerY, progress);
                } else {
                    TextLayout digit = digits[row];
                    drawInk(g, digit, winner ? 148.5 : 150.5,
                            centerY - (winner ? 1.7 : 0) - digit.getBounds().getHeight() / 2,
                            winner ? WINNER_DIGIT_INK : DIGIT_INK);
                }
            }
        } finally {
            g.dispose();
        }
    }

    private void paintRoll(Graphics2D graphics, double centerY, double progress) {
        Graphics2D drum = (Graphics2D) graphics.create();
        try {
            double travel = 33;
            drum.clip(new Rectangle2D.Double(136.5, centerY - travel / 2, 28, travel));
            double shift = travel * progress * progress * (3 - 2 * progress);
            drawInk(drum, outgoingDigit, 150.5, centerY - outgoingDigit.getBounds().getHeight() / 2 - shift, DIGIT_INK);
            TextLayout incoming = digits[rollingRow];
            drawInk(drum, incoming, 150.5, centerY - incoming.getBounds().getHeight() / 2 + travel - shift, DIGIT_INK);
        } finally { drum.dispose(); }
    }

    private static void paintName(Graphics2D g, TextLayout[] lines, double centerY, boolean winner) {
        double height = lines.length > 1 ? 2 : 0;
        for (TextLayout text : lines) {
            height += text.getBounds().getHeight();
        }
        // Exotic glyphs can be taller than the Latin faces in the artwork proof.
        double fit = height > NAME_HEIGHT ? NAME_HEIGHT / height : 1;
        Graphics2D ink = (Graphics2D) g.create();
        try {
            ink.translate(71.5, centerY);
            ink.scale(fit, fit);
            double top = -height / 2;
            for (TextLayout text : lines) {
                drawInk(ink, text, 0, top + .65, SHADOW);
                drawInk(ink, text, 0, top, winner ? WINNER_INK : NAME_INK);
                top += text.getBounds().getHeight() + 2;
            }
        } finally {
            ink.dispose();
        }
    }

    private static void drawInk(Graphics2D g, TextLayout text, double centerX, double top, Color color) {
        Rectangle2D b = text.getBounds();
        g.setColor(color);
        text.draw(g, (float) (centerX - b.getCenterX()), (float) (top - b.getY()));
    }
}
