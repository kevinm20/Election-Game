package org.cis120.electiongame;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.image.BufferedImage;
import java.util.function.BiFunction;
import javax.swing.BorderFactory;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JPanel;

/** Keeps the finished Quick Play table behind the Chronicle until the players ask for a rematch. */
final class ClassicNewspaperDialog {
    private ClassicNewspaperDialog() {}

    static void show(JFrame frame, MatchEdition edition, BiFunction<Integer, Integer, ImageIcon> cardFace) {
        Component table = frame.getContentPane();
        BufferedImage backdrop = new BufferedImage(table.getWidth(), table.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = backdrop.createGraphics();
        try {
            table.printAll(g);
            g.setColor(new Color(0, 0, 0, 156));
            g.fillRect(0, 0, backdrop.getWidth(), backdrop.getHeight());
        } finally {
            g.dispose();
        }

        JDialog dialog = new JDialog(frame, "The Campaign Chronicle", true);
        dialog.setUndecorated(true);
        dialog.setDefaultCloseOperation(JDialog.DO_NOTHING_ON_CLOSE);
        dialog.addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent e) {
                frame.dispatchEvent(new WindowEvent(frame, WindowEvent.WINDOW_CLOSING));
            }
        });
        JPanel page = new JPanel(new BorderLayout()) {
            @Override protected void paintComponent(Graphics graphics) {
                graphics.drawImage(backdrop, 0, 0, getWidth(), getHeight(), null);
            }
        };
        int inset = Math.round(table.getWidth() * .01f);
        page.setBorder(BorderFactory.createEmptyBorder(inset, inset, inset, inset));
        JButton playAgain = MatchedWalnutArt.action("Play Again", table.getWidth(), table.getHeight());
        playAgain.addActionListener(e -> {
            GameAudioManager.playSoundEffect(RunElectionGameCombined.prefix + "files/playbutton.MP3");
            dialog.dispose();
        });
        page.add(new CampaignNewspaper(edition, cardFace, RunElectionGameCombined::loadResourceURL,
                null, playAgain, null, null), BorderLayout.CENTER);
        dialog.setContentPane(page);
        dialog.getRootPane().setDefaultButton(playAgain);
        Point location = table.getLocationOnScreen();
        dialog.setBounds(location.x, location.y, table.getWidth(), table.getHeight());
        dialog.setVisible(true);
    }
}
