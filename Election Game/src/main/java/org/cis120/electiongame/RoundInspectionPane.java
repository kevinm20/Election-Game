package org.cis120.electiongame;

import java.awt.Component;
import java.awt.Container;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Image;
import java.awt.SecondaryLoop;
import java.awt.Toolkit;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.function.Function;
import javax.swing.ImageIcon;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;

/** The result plaque owns all match actions. Its table accepts only a read-only face preview. */
final class RoundInspectionPane extends JPanel {
    private final JFrame frame;
    private JDialog result;
    private final JLabel preview = new JLabel();
    private final Function<Card, ImageIcon> zoom;

    RoundInspectionPane(JFrame frame, Function<Card, ImageIcon> zoom) {
        super(null);
        this.frame = frame;
        this.zoom = zoom;
        setOpaque(false);
        setCursor(frame.getCursor());
        preview.setVisible(false);
        add(preview);
        MouseAdapter mouse = new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                if (e.getSource() == preview || SwingUtilities.isLeftMouseButton(e)) {
                    preview.setVisible(false);
                } else if (SwingUtilities.isRightMouseButton(e)) {
                    inspectAt(e.getPoint());
                }
            }
        };
        addMouseListener(mouse);
        addMouseWheelListener(e -> e.consume());
        preview.addMouseListener(mouse);
    }

    private void inspectAt(Point point) {
        Container content = frame.getContentPane();
        Point p = SwingUtilities.convertPoint(this, point, content);
        Component hit = SwingUtilities.getDeepestComponentAt(content, p.x, p.y);
        if (!(hit instanceof JComponent)) return;
        Card card = CardInspection.displayedCard((JComponent) hit);
        if (card == null) return;
        ImageIcon image = zoom.apply(card);
        // Keep the whole face clear of the plaque, including the taller Details page.
        Rectangle cover = result.getBounds();
        Point origin = getLocationOnScreen();
        cover.translate(-origin.x, -origin.y);
        Rectangle table = new Rectangle(getSize());
        cover = cover.intersection(table);
        int right = cover.x + cover.width, bottom = cover.y + cover.height;
        Rectangle[] spaces = { new Rectangle(0, bottom, getWidth(), getHeight() - bottom),
                new Rectangle(0, 0, getWidth(), cover.y), new Rectangle(0, 0, cover.x, getHeight()),
                new Rectangle(right, 0, getWidth() - right, getHeight()) };
        Rectangle best = table;
        double scale = cover.isEmpty() ? 1 : 0;
        for (Rectangle space : spaces) {
            double fit = Math.min(1, Math.min((double) space.width / image.getIconWidth(),
                    (double) space.height / image.getIconHeight()));
            if (fit > scale) { best = space; scale = fit; }
        }
        if (scale <= 0) return;
        int w = Math.max(1, (int) (image.getIconWidth() * scale));
        int h = Math.max(1, (int) (image.getIconHeight() * scale));
        preview.setIcon(scale == 1 ? image : new ImageIcon(image.getImage().getScaledInstance(w, h, Image.SCALE_SMOOTH)));
        preview.setBounds(best.x + (best.width - w) / 2, best.y + (best.height - h) / 2, w, h);
        preview.setVisible(true);
    }

    /** Keep the existing synchronous result flow while allowing a click on the exposed table. */
    void showPlaque(JDialog plaque) {
        Component previousGlass = frame.getGlassPane();
        boolean visible = previousGlass.isVisible();
        SecondaryLoop loop = Toolkit.getDefaultToolkit().getSystemEventQueue().createSecondaryLoop();
        result = plaque;
        plaque.setModal(false);
        plaque.addWindowListener(new WindowAdapter() {
            @Override public void windowClosed(WindowEvent e) { loop.exit(); }
        });
        // Keep the game available to the Windows task switcher. The glass pane
        // handles table clicks, while the result plaque keeps keyboard focus.
        WindowAdapter focusResult = new WindowAdapter() {
            @Override public void windowGainedFocus(WindowEvent e) {
                if (frame.isFocused() && plaque.isShowing()) plaque.requestFocus();
            }
        };
        try {
            frame.setGlassPane(this);
            setVisible(true);
            frame.addWindowFocusListener(focusResult);
            plaque.setVisible(true);
            if (plaque.isShowing()) loop.enter();
        } finally {
            frame.removeWindowFocusListener(focusResult);
            preview.setVisible(false);
            preview.setIcon(null);
            result = null;
            frame.setGlassPane(previousGlass);
            previousGlass.setVisible(visible);
        }
    }
}
