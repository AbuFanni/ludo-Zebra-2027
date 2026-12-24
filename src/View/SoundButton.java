package View;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.geom.Arc2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;

import javax.swing.BorderFactory;
import javax.swing.JButton;

/**
 * The small speaker next to the clock: a click turns the sounds of the game off or on. The speaker
 * has two waves when the sounds are on, and a cross when they are off.
 *
 * @author Waseem Abu Fanna (Zebra) – Exercise 7
 */
public final class SoundButton extends JButton {

    private static final long serialVersionUID = 1L;
    private static final int WIDTH = 34;
    private static final int HEIGHT = 28;
    private final double scale;
    private final Color on;
    private final Color off;
    private final Color over;
    private boolean soundOn = true;

    /** The button of the game screen. */
    SoundButton() {
        this(1, UiTheme.INK, UiTheme.MUTED, new Color(0xE6E6E0));
    }

    /**
     * @param scale the size, where 1 is the button of the game screen
     * @param on    the colour when the sounds are on
     * @param off   the colour when they are off
     * @param over  the background when the mouse is over the button
     */
    SoundButton(double scale, Color on, Color off, Color over) {
        this.scale = scale;
        this.on = on;
        this.off = off;
        this.over = over;
        setFocusPainted(false);
        setContentAreaFilled(false);
        setBorderPainted(false);
        setOpaque(false);
        setRolloverEnabled(true);
        setBorder(BorderFactory.createEmptyBorder());
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setPreferredSize(new Dimension((int) (WIDTH * scale), (int) (HEIGHT * scale)));
        setMaximumSize(getPreferredSize());
        setSoundOn(true);
    }

    /** Shows if the sounds are on or off. */
    public void setSoundOn(boolean soundOn) {
        this.soundOn = soundOn;
        String text = soundOn ? "השתקת הצלילים" : "הפעלת הצלילים";
        setToolTipText(text);
        getAccessibleContext().setAccessibleName(text);
        repaint();
    }

    public boolean isSoundOn() {
        return soundOn;
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        ZebraArt.smooth(g2);
        g2.scale(scale, scale);
        double w = getWidth() / scale;
        double h = getHeight() / scale;
        if (getModel().isRollover() || getModel().isPressed()) {
            g2.setColor(over);
            g2.fill(new RoundRectangle2D.Double(1, 1, w - 2, h - 2, 8, 8));
        }
        double x = w / 2 - 10;
        double y = h / 2;
        g2.setColor(soundOn ? on : off);
        Path2D.Double speaker = new Path2D.Double();
        speaker.moveTo(x, y - 3);
        speaker.lineTo(x + 4, y - 3);
        speaker.lineTo(x + 9, y - 7.5);
        speaker.lineTo(x + 9, y + 7.5);
        speaker.lineTo(x + 4, y + 3);
        speaker.lineTo(x, y + 3);
        speaker.closePath();
        g2.fill(speaker);
        g2.setStroke(new BasicStroke(1.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        if (soundOn) {
            g2.draw(new Arc2D.Double(x + 6, y - 4, 8, 8, -50, 100, Arc2D.OPEN));
            g2.draw(new Arc2D.Double(x + 3, y - 7.5, 15, 15, -50, 100, Arc2D.OPEN));
        } else {
            g2.draw(new Line2D.Double(x + 12.5, y - 3.5, x + 19.5, y + 3.5));
            g2.draw(new Line2D.Double(x + 19.5, y - 3.5, x + 12.5, y + 3.5));
        }
        if (isFocusOwner()) {
            g2.setColor(UiTheme.ACCENT);
            g2.setStroke(new BasicStroke(2f));
            g2.draw(new RoundRectangle2D.Double(1, 1, w - 2, h - 2, 8, 8));
        }
        g2.dispose();
    }
}
