package org.cis120.electiongame;

import java.awt.Component;
import java.awt.KeyEventDispatcher;
import java.awt.KeyboardFocusManager;
import java.awt.Window;
import java.awt.event.HierarchyEvent;
import java.awt.event.KeyEvent;
import java.util.function.IntConsumer;
import javax.swing.AbstractButton;
import javax.swing.JComponent;
import javax.swing.JLayer;
import javax.swing.MenuSelectionManager;
import javax.swing.SwingUtilities;
import javax.swing.text.JTextComponent;

/** Page arrows belong to the visible campaign book, even when a navigation button has focus. */
final class CampaignPageKeys {
    private CampaignPageKeys() { }

    static void install(JComponent book, IntConsumer turn) {
        KeyboardFocusManager keyboard = KeyboardFocusManager.getCurrentKeyboardFocusManager();
        KeyEventDispatcher arrows = event -> {
            if (event.getID() != KeyEvent.KEY_PRESSED || event.getModifiersEx() != 0 || event.isConsumed())
                return false;
            int key = event.getKeyCode();
            if (key != KeyEvent.VK_LEFT && key != KeyEvent.VK_RIGHT) return false;
            Component focus = keyboard.getFocusOwner();
            Window owner = SwingUtilities.getWindowAncestor(book);
            if (focus == null || owner == null || keyboard.getFocusedWindow() != owner
                    || focus instanceof JTextComponent || MenuSelectionManager.defaultManager().getSelectedPath().length > 0)
                return false;
            // Tab into the Collection spine to move among its five destinations.
            if (focus instanceof AbstractButton && focus.getParent() instanceof CampaignCollectionSpine
                    && ButtonFocus.isKeyboardFocused((AbstractButton) focus)) return false;
            JLayer<?> layer = (JLayer<?>) SwingUtilities.getAncestorOfClass(JLayer.class, book);
            if (layer != null && layer.getGlassPane().isShowing()) return false;
            turn.accept(key == KeyEvent.VK_LEFT ? -1 : 1);
            event.consume();
            return true;
        };
        book.addHierarchyListener(event -> {
            if ((event.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) == 0) return;
            if (book.isShowing()) keyboard.addKeyEventDispatcher(arrows);
            else keyboard.removeKeyEventDispatcher(arrows);
        });
    }
}
