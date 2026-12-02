package org.cis120.electiongame;

import java.awt.Color;
import java.awt.Component;
import java.awt.Dialog;
import java.awt.GraphicsDevice;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Window;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.geom.AffineTransform;
import java.awt.geom.Area;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import javax.swing.JDialog;
import javax.swing.JWindow;
import javax.swing.RootPaneContainer;

/** Keeps the game pointer over the blocked board without changing native dialog modality. */
final class ModalCursorBackdrop extends JWindow {
    // The top modal in each game window owns its exposed board, including any older dialog.
    private static final List<ModalCursorBackdrop> active = new ArrayList<>();
    private final JDialog dialog;
    private final List<Window> surfaces = new ArrayList<>();
    private final ComponentAdapter geometry = new ComponentAdapter() {
        @Override public void componentMoved(ComponentEvent e) { updateBounds(); }
        @Override public void componentResized(ComponentEvent e) { updateBounds(); }
        @Override public void componentHidden(ComponentEvent e) { updateBounds(); }
        @Override public void componentShown(ComponentEvent e) { updateBounds(); }
    };

    private ModalCursorBackdrop(JDialog dialog) {
        super(dialog);
        this.dialog = dialog;
        setFocusableWindowState(false);
        setAutoRequestFocus(false);
        setCursor(GameCursor.ARROW);
        getContentPane().setBackground(Color.BLACK);
        // Windows passes mouse input straight through a window with zero opacity.
        setOpacity(1f / 255f);
    }

    static void update(JDialog dialog, Set<Window> gameFrames) {
        ModalCursorBackdrop current = (ModalCursorBackdrop)
                dialog.getRootPane().getClientProperty(ModalCursorBackdrop.class);
        if (!dialog.isShowing()) {
            if (current != null && active.contains(current)) current.dispose();
            return;
        }
        if (!dialog.isModal()) return;
        if (active.contains(current)) {
            current.updateBounds();
            return;
        }
        GraphicsDevice device = dialog.getGraphicsConfiguration().getDevice();
        if (!device.isWindowTranslucencySupported(GraphicsDevice.WindowTranslucency.TRANSLUCENT)
                || !device.isWindowTranslucencySupported(GraphicsDevice.WindowTranslucency.PERPIXEL_TRANSPARENT)) {
            return;
        }

        List<Window> surfaces = new ArrayList<>();
        for (Window window : Window.getWindows()) {
            if (!window.isShowing() || !(window instanceof RootPaneContainer)
                    || !(gameFrames.contains(window) || window instanceof JDialog)) continue;
            Window root = window;
            while (root.getOwner() != null) root = root.getOwner();
            if (!gameFrames.contains(root)) continue;
            if (dialog.getModalityType() == Dialog.ModalityType.DOCUMENT_MODAL
                    && !isOwnedByOrEqual(dialog, root)) continue;
            if (!isOwnedByOrEqual(window, dialog)) surfaces.add(window);
        }
        if (surfaces.isEmpty()) return;
        // AWT re-shows owned windows when their dialog is reused. Reuse the same peer owner.
        if (current == null) {
            current = new ModalCursorBackdrop(dialog);
            dialog.getRootPane().putClientProperty(ModalCursorBackdrop.class, current);
        }
        current.surfaces.addAll(surfaces);
        dialog.addComponentListener(current.geometry);
        for (Window window : surfaces) window.addComponentListener(current.geometry);
        active.add(current);
        refreshActive();
    }

    private static boolean isOwnedByOrEqual(Window window, Window owner) {
        for (Window w = window; w != null; w = w.getOwner()) {
            if (w == owner) return true;
        }
        return false;
    }

    private static void refreshActive() {
        for (ModalCursorBackdrop backdrop : active) backdrop.updateBounds();
    }

    private void updateBounds() {
        if (!dialog.isShowing() || !active.contains(this)) return;
        for (int i = active.indexOf(this) + 1; i < active.size(); i++) {
            ModalCursorBackdrop newer = active.get(i);
            if (newer.dialog.isShowing() && (newer.surfaces.contains(dialog)
                    || isOwnedByOrEqual(newer.dialog, dialog))) {
                if (isVisible()) setVisible(false);
                return;
            }
        }
        Area exposed = new Area();
        for (Window window : surfaces) {
            if (!window.isShowing()) continue;
            Component client = ((RootPaneContainer) window).getRootPane();
            Point origin = client.getLocationOnScreen();
            exposed.add(new Area(new Rectangle(origin, client.getSize())));
        }
        // The dialog and its decorations must keep receiving clicks, including during a drag.
        exposed.subtract(new Area(dialog.getBounds()));
        if (exposed.isEmpty()) {
            setVisible(false);
            return;
        }
        Rectangle bounds = exposed.getBounds();
        exposed.transform(AffineTransform.getTranslateInstance(-bounds.x, -bounds.y));
        setBounds(bounds);
        setShape(exposed);
        if (!isVisible()) setVisible(true);
    }

    @Override
    public void dispose() {
        dialog.removeComponentListener(geometry);
        for (Window window : surfaces) {
            window.removeComponentListener(geometry);
        }
        surfaces.clear();
        boolean removed = active.remove(this);
        super.dispose();
        if (removed) refreshActive();
    }
}
