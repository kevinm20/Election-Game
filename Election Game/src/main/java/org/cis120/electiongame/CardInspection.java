package org.cis120.electiongame;

import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import javax.swing.JComponent;
import javax.swing.SwingUtilities;

/** Adds the secondary mouse action without firing the card's primary action. */
final class CardInspection {
    private CardInspection() {}

    static void onRightClick(JComponent face, Runnable inspect) {
        face.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent event) {
                if (face.isEnabled() && SwingUtilities.isRightMouseButton(event)
                        && event.getClickCount() == 1) inspect.run();
            }
        });
    }

    // Only components currently displaying a face are identified on the results table.
    static void identify(JComponent face, Card card) {
        face.putClientProperty(CardInspection.class, card);
    }

    static Card displayedCard(JComponent face) {
        return (Card) face.getClientProperty(CardInspection.class);
    }
}
