package org.cis120.electiongame;

import java.awt.AWTEvent;
import java.awt.Component;
import java.awt.KeyboardFocusManager;
import java.awt.Toolkit;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import javax.swing.AbstractButton;

/** Keyboard navigation uses the artwork's hover face; mouse clicks leave no extra decoration. */
final class ButtonFocus {
    private static boolean navigatingWithKeys;

    static {
        Toolkit.getDefaultToolkit().addAWTEventListener(ButtonFocus::inputChanged,
                AWTEvent.KEY_EVENT_MASK | AWTEvent.MOUSE_EVENT_MASK);
    }

    private ButtonFocus() { }

    static boolean isKeyboardFocused(AbstractButton button) {
        return navigatingWithKeys && button.isFocusOwner();
    }

    static boolean isHighlighted(AbstractButton button) {
        return button.getModel().isRollover() || isKeyboardFocused(button);
    }

    private static void inputChanged(AWTEvent event) {
        boolean usingKeys;
        if (event.getID() == MouseEvent.MOUSE_PRESSED) {
            usingKeys = false;
        } else if (event.getID() == KeyEvent.KEY_PRESSED && ((KeyEvent) event).getKeyCode() == KeyEvent.VK_TAB) {
            usingKeys = true;
        } else {
            return;
        }
        if (navigatingWithKeys == usingKeys) return;
        navigatingWithKeys = usingKeys;
        Component owner = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
        if (owner instanceof AbstractButton && owner.getParent() != null) {
            // Ledger row highlights extend beyond the View button onto the printed page.
            owner.getParent().repaint();
        }
    }
}
