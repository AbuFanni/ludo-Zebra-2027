package View;

import static Model.Texts.t;

import java.awt.Graphics2D;
import java.awt.geom.Arc2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;

/**
 * The speaker: a click turns all the sounds off or on. It has two waves when the sounds are on, and a
 * cross when they are off. It is in the same corner of the window on all the pages.
 *
 * @author Waseem Abu Fanna (Zebra) – Exercise 7
 */
public final class SoundButton extends RoundButton {

    private static final long serialVersionUID = 1L;
    private boolean soundOn;

    SoundButton() {
        setSoundOn(true);
    }

    /** Shows if the sounds are on or off. */
    public void setSoundOn(boolean soundOn) {
        this.soundOn = soundOn;
        explain(soundOn ? t("השתקת הצלילים") : t("הפעלת הצלילים"));
    }

    public boolean isSoundOn() {
        return soundOn;
    }

    @Override
    void paintSign(Graphics2D g) {
        if (!soundOn) {
            g.setColor(UiTheme.ACCENT);
        }
        double x = -10;
        Path2D.Double speaker = new Path2D.Double();
        speaker.moveTo(x, -3);
        speaker.lineTo(x + 4, -3);
        speaker.lineTo(x + 9, -7.5);
        speaker.lineTo(x + 9, 7.5);
        speaker.lineTo(x + 4, 3);
        speaker.lineTo(x, 3);
        speaker.closePath();
        g.fill(speaker);
        if (soundOn) {
            g.draw(new Arc2D.Double(x + 6, -4, 8, 8, -50, 100, Arc2D.OPEN));
            g.draw(new Arc2D.Double(x + 3, -7.5, 15, 15, -50, 100, Arc2D.OPEN));
        } else {
            g.draw(new Line2D.Double(x + 12.5, -3.5, x + 19.5, 3.5));
            g.draw(new Line2D.Double(x + 19.5, -3.5, x + 12.5, 3.5));
        }
    }
}
