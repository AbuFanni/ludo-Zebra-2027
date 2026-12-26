package View;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.geom.Ellipse2D;
import javax.swing.BorderFactory;
import javax.swing.JButton;

/**
 * A dark round button with a light sign, in the corner of a page. It is seen on every background.
 *
 * @author Waseem Abu Fanna (Zebra) – Exercise 7
 */
abstract class RoundButton extends JButton {

    private static final long serialVersionUID = 1L;
    /** The size of the button that the signs are drawn for. */
    private static final double SIZE = 32;
    private static final Color EDGE = new Color(255, 255, 255, 90);

    RoundButton() {
        setFocusPainted(false);
        setContentAreaFilled(false);
        setBorderPainted(false);
        setOpaque(false);
        setRolloverEnabled(true);
        setBorder(BorderFactory.createEmptyBorder());
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
    }

    /** @param text what the button does, for the mouse and for a screen reader */
    final void explain(String text) {
        setToolTipText(text);
        getAccessibleContext().setAccessibleName(text);
        repaint();
    }

    /** Paints the sign around (0, 0), in a button of 32 by 32. */
    abstract void paintSign(Graphics2D g);

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        ZebraArt.smooth(g2);
        double scale = getHeight() / SIZE;
        g2.scale(scale, scale);
        double w = getWidth() / scale;
        double h = getHeight() / scale;
        Shape circle = new Ellipse2D.Double(1, 1, w - 2, h - 2);
        boolean over = getModel().isRollover() || getModel().isPressed();
        g2.setColor(over ? UiTheme.mix(UiTheme.PAPER, UiTheme.INK, 0.25) : UiTheme.INK);
        g2.fill(circle);
        g2.setColor(EDGE);
        g2.draw(circle);
        g2.translate(w / 2, h / 2);
        g2.setColor(UiTheme.PAPER);
        g2.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        paintSign(g2);
        g2.translate(-w / 2, -h / 2);
        if (isFocusOwner()) {
            g2.setColor(UiTheme.ACCENT);
            g2.setStroke(new BasicStroke(2f));
            g2.draw(circle);
        }
        g2.dispose();
    }
}
