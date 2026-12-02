package org.cis120.electiongame;

import java.awt.Font;
import java.awt.FontFormatException;
import java.awt.GraphicsEnvironment;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.util.Locale;
import javax.swing.UIDefaults;
import javax.swing.UIManager;
import javax.swing.plaf.FontUIResource;
import javax.swing.text.StyleContext;

/** Fonts for live game text, including controls created by Swing itself. */
final class GameFonts {
    private static final String FAMILY = registerFamily();
    private static boolean defaultsInstalled;

    private GameFonts() { }

    static Font font(int style, int size) {
        // Swing keeps the bundled Latin face and supplies missing glyphs such as ★.
        return StyleContext.getDefaultStyleContext().getFont(FAMILY, style, size);
    }

    private static final class TitleFace {
        static final Font FACE = loadTitleFace();
    }

    static Font titleFont(float pixels) {
        return TitleFace.FACE.deriveFont(pixels);
    }

    private static Font loadTitleFace() {
        try (InputStream stream = RunElectionGameCombined.loadImage("files/fonts/alegreya/Alegreya-Bold.ttf")) {
            if (stream != null) {
                return Font.createFont(Font.TRUETYPE_FONT, stream);
            }
        } catch (IOException | FontFormatException e) {
            System.err.println("Could not load the campaign title face: " + e.getMessage());
        }
        return new Font(Font.SERIF, Font.BOLD, 1);
    }

    static void installDefaults() {
        if (defaultsInstalled) {
            return;
        }
        UIDefaults defaults = UIManager.getLookAndFeelDefaults();
        for (Object key : defaults.keySet().toArray()) {
            if (key instanceof String && ((String) key).toLowerCase(Locale.ROOT).endsWith("font")) {
                Font original = UIManager.getFont(key);
                if (original != null) {
                    UIManager.put(key, new FontUIResource(font(original.getStyle(), original.getSize())));
                }
            }
        }
        defaultsInstalled = true;
    }

    private static String registerFamily() {
        try {
            Font regular = loadFace("Regular");
            Font bold = loadFace("Bold");
            GraphicsEnvironment environment = GraphicsEnvironment.getLocalGraphicsEnvironment();
            environment.registerFont(regular);
            environment.registerFont(bold);
            return regular.getFamily(Locale.ROOT);
        } catch (IOException | FontFormatException e) {
            System.err.println("Could not load Alegreya Sans: " + e.getMessage());
            return Font.DIALOG;
        }
    }

    private static Font loadFace(String weight) throws IOException, FontFormatException {
        String path = "files/fonts/alegreya-sans/AlegreyaSans-" + weight + ".ttf";
        URL resource = RunElectionGameCombined.loadResourceURL(path);
        if (resource == null) {
            throw new IOException("Missing " + path);
        }
        try (InputStream stream = resource.openStream()) {
            return Font.createFont(Font.TRUETYPE_FONT, stream);
        }
    }
}
