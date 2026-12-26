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
 * The speaker: a click turns all the sounds off or on. It has two waves when the sounds are on, and a
 * cross when they are off. In the game it is next to the clock, and on the other pages it is a round
 * button in the same corner of the window.
 *
 * @author Waseem Abu Fanna (Zebra) – Exercise 7
 */
public final class SoundButton extends JButton {

    private static final long serialVersionUID = 1L;
    private static final int WIDTH = 34;
    private static final int HEIGHT = 28;
    private static final Color OVER = new Color(0xE6E6E0);
    /** The size of the round button that the speaker was drawn for. */
    private static final double ROUND = 32;
    private static final Color EDGE = new Color(255, 255, 255, 90);
    private final boolean round;
    private boolean soundOn = true;

    /** @param round true for the light speaker on a dark circle, which is seen on every background */
    SoundButton(boolean round) {
        this.round = round;
        setFocusPainted(false);
        setContentAreaFilled(false);
        setBorderPainted(false);
        setOpaque(false);
        setRolloverEnabled(true);
        setBorder(BorderFactory.createEmptyBorder());
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setPreferredSize(new Dimension(WIDTH, HEIGHT));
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
        double scale = round ? getHeight() / ROUND : 1;
        g2.scale(scale, scale);
        double w = getWidth() / scale;
        double h = getHeight() / scale;
        double arc = round ? h : 8;
        RoundRectangle2D.Double shape = new RoundRectangle2D.Double(1, 1, w - 2, h - 2, arc, arc);
        boolean over = getModel().isRollover() || getModel().isPressed();
        if (round) {
            g2.setColor(over ? UiTheme.mix(UiTheme.PAPER, UiTheme.INK, 0.25) : UiTheme.INK);
            g2.fill(shape);
            g2.setColor(EDGE);
            g2.draw(shape);
        } else if (over) {
            g2.setColor(OVER);
            g2.fill(shape);
        }
        double x = w / 2 - 10;
        double y = h / 2;
        g2.setColor(round ? soundOn ? UiTheme.PAPER : UiTheme.ACCENT : soundOn ? UiTheme.INK : UiTheme.MUTED);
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
            g2.draw(shape);
        }
        g2.dispose();
    }
}
