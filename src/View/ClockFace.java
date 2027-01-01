package View;

import static Model.Texts.t;

import java.awt.BasicStroke;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.font.TextLayout;
import java.awt.geom.AffineTransform;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import javax.swing.JPanel;

import Model.PlayerColor;

/**
 * The clock of the game: HH:MM:SS (FR-13), and a small red hand that shows the seconds.
 *
 * @author Waseem Abu Fanna (Zebra) – Exercise 7
 */
final class ClockFace extends JPanel {

    private static final long serialVersionUID = 1L;

    private final transient GameArt.Print face = new GameArt.Print();
    private String time = "00:00:00";

    ClockFace() {
        setOpaque(false);
        setTime(time);
    }

    /** @param time HH:MM:SS */
    void setTime(String time) {
        this.time = time;
        getAccessibleContext().setAccessibleName(t("זמן המשחק {0}", time));
        repaint();
    }

    String getTime() {
        return time;
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = GameArt.smooth(g0);
        double mid = getWidth() / 2.0;
        double r = getWidth() / DiceTray.PICTURE * .385;
        face.draw(g, getWidth(), getHeight(), GameArt.scale(g), "face", g2 -> paintFace(g2, mid, r));

        AffineTransform old = g.getTransform();
        g.translate(mid, mid);
        g.rotate(Integer.parseInt(time.substring(time.length() - 2)) * Math.PI / 30);
        Path2D.Double hand = new Path2D.Double();
        hand.moveTo(0, -r * .97);
        hand.lineTo(-r * .055, -r * .74);
        hand.lineTo(r * .055, -r * .74);
        hand.closePath();
        g.setColor(GameArt.of(PlayerColor.RED));
        g.fill(hand);
        g.setTransform(old);
        paintDigits(g, mid, mid + r * .31, r * .35);
        g.dispose();
    }

    private void paintFace(Graphics2D g, double mid, double r) {
        GameArt.draw(g, GameArt.tray(null, (int) Math.round(getWidth() * GameArt.scale(g))), mid, mid, .5, .5, getWidth());
        for (int i = 0; i < 60; i++) {
            double a = i * Math.PI / 30;
            boolean big = i % 5 == 0;
            double from = r * (big ? .86 : .92);
            g.setColor(GameArt.alpha(GameArt.INK, big ? 235 : 130));
            g.setStroke(new BasicStroke((float) (r * (big ? .030 : .012)), BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER));
            g.draw(new Line2D.Double(mid + from * Math.sin(a), mid - from * Math.cos(a), mid + r * .97 * Math.sin(a),
                    mid - r * .97 * Math.cos(a)));
        }
        ZebraArt.paintLogo(g, mid - r * .22, mid - r * .56, r * .44);
    }

    /** Every digit has the same width, so the time does not jump from side to side. */
    private void paintDigits(Graphics2D g, double mid, double y, double size) {
        Font font = UiTheme.HEADING.deriveFont((float) size);
        double digit = 0;
        for (char c = '0'; c <= '9'; c++) {
            digit = Math.max(digit, new TextLayout(String.valueOf(c), font, GameArt.context()).getAdvance());
        }
        double colon = digit * .56;
        double x = mid;
        for (char c : time.toCharArray()) {
            x -= (c == ':' ? colon : digit) / 2;
        }
        g.setColor(GameArt.INK);
        for (char c : time.toCharArray()) {
            double w = c == ':' ? colon : digit;
            TextLayout t = new TextLayout(String.valueOf(c), font, GameArt.context());
            t.draw(g, (float) (x + (w - t.getAdvance()) / 2), (float) y);
            x += w;
        }
    }
}
