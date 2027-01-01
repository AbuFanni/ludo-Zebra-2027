package View;

import static Model.Texts.t;

import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.Timer;

/**
 * The light card in the middle of the dark screens: the menu of the home screen and the admin
 * forms. Its sizes are here, in one place, so that the card is the same rectangle on every screen
 * that uses it, and the screen does not jump when the player goes from one to the other.
 *
 * @author Waseem Abu Fanna (Zebra) – Iteration 3
 */
final class MenuCard {

    /** Width of what is in the card: the buttons of the menu, the fields of a form. */
    static final int COLUMN = 374;
    /** Space between what is in the card and its edge, on each side. */
    static final int PAD = 44;
    /** The smallest logo, in a low window. The logo is half above the card and half on it. */
    private static final int LOGO = 92;
    /** The height of the card with its logo in a low window, and in a high one. */
    private static final int SHORT = 528;
    private static final int TALL = 710;
    private static final Color CREDIT = new Color(255, 255, 255, 150);

    private MenuCard() {
    }

    /**
     * The card takes about two thirds of the height of the window, between its smallest height and
     * its largest.
     *
     * @return how much of the way from the smallest card to the largest suits this window, in percent
     */
    static int room(int windowHeight) {
        double part = (windowHeight * 0.66 - SHORT) / (TALL - SHORT);
        return (int) Math.round(Math.max(0, Math.min(1, part)) * 100);
    }

    /** @return the height of the card together with the half of the logo above it */
    static int height(int room) {
        return SHORT + (TALL - SHORT) * room / 100;
    }

    /** @return the size of the logo */
    static int logo(int room) {
        return (int) Math.round(LOGO + 32 * room / 100.0);
    }

    /** @return the height of the empty space that the logo needs at the top */
    static int top(int room) {
        return (int) Math.round(logo(room) + 12 + 8 * room / 100.0);
    }

    /** An empty space of the given height between two parts of the card. */
    static Box.Filler gap(int height) {
        return new Box.Filler(new Dimension(0, height), new Dimension(0, height), new Dimension(Short.MAX_VALUE, height));
    }

    /** Changes the height of a space, only when it is really another height. */
    static void resize(Box.Filler gap, double height) {
        int h = (int) Math.round(height);
        if (gap.getPreferredSize().height != h) {
            gap.changeShape(new Dimension(0, h), new Dimension(0, h), new Dimension(Short.MAX_VALUE, h));
        }
    }

    /** The two lines about the team, at the bottom of the screen. */
    static JPanel credits() {
        JPanel credits = new JPanel();
        credits.setOpaque(false);
        credits.setLayout(new BoxLayout(credits, BoxLayout.Y_AXIS));
        credits.setBorder(BorderFactory.createEmptyBorder(4, 0, 11, 0));
        for (String line : new String[]{t("נבנה על ידי צוות Zebra"), t("הנדסת תוכנה ואבטחת איכות · אוניברסיטת חיפה")}) {
            JLabel label = UiTheme.label(line, UiTheme.SMALL, CREDIT);
            label.setAlignmentX(Component.CENTER_ALIGNMENT);
            label.setBorder(BorderFactory.createEmptyBorder(0, 0, 3, 0));
            credits.add(label);
        }
        return credits;
    }

    /**
     * @param column the place of what is in the card, with the space for the logo at its top
     * @param logo   the size of the logo; 0 when the card has none
     * @return the body of the card: the column with a margin on each side, from the middle of the logo down
     */
    static Rectangle2D.Double body(Rectangle column, int logo) {
        return new Rectangle2D.Double(column.x - PAD, column.y + logo / 2.0, column.width + 2.0 * PAD,
                column.height - logo / 2.0);
    }

    /**
     * The team logo on the upper edge of the card. A click on it makes it jump: it goes up, leans a
     * little to each side and comes down.
     */
    static final class Logo {

        private static final int JUMP_MILLIS = 450;

        private final JComponent screen;
        private final Timer timer = new Timer(16, e -> tick());
        private long start = -1;

        /** @param screen the screen that shows the logo; it is painted again while the logo jumps */
        Logo(JComponent screen) {
            this.screen = screen;
        }

        /** Starts a jump. With animations turned off the logo stays where it is. */
        void jump() {
            if (SurpriseDialog.animate) {
                start = System.currentTimeMillis();
                timer.start();
            }
        }

        private void tick() {
            if (System.currentTimeMillis() - start >= JUMP_MILLIS) {
                start = -1;
                timer.stop();
            }
            screen.repaint();
        }

        /** @return true when (px, py) is on a logo of this size with its middle at (x, y) */
        static boolean on(double px, double py, double x, double y, int size) {
            return size > 0 && Math.hypot(px - x, py - y) <= size / 2.0;
        }

        /** Paints the logo with its middle at (x, y), at the place of its jump of this moment. */
        void paint(Graphics2D base, double x, double y, int size) {
            double j = start < 0 ? 1 : Math.min(1, (System.currentTimeMillis() - start) / (double) JUMP_MILLIS);
            Graphics2D g = (Graphics2D) base.create();
            g.translate(0, -Math.sin(Math.PI * j) * size * 0.16);
            g.rotate(Math.toRadians(Math.sin(2 * Math.PI * j) * 7), x, y);
            ZebraArt.paintLogo(g, x - size / 2.0, y - size / 2.0, size);
            g.dispose();
        }
    }

    /** Paints the body of the card, with a round place for the logo on its upper edge. */
    static void paintBody(Graphics2D g, Rectangle2D.Double body, int logo) {
        g.setColor(UiTheme.BACKGROUND);
        g.fill(new RoundRectangle2D.Double(body.x, body.y, body.width, body.height, 40, 40));
        if (logo > 0) {
            double tab = logo + 16;
            g.fill(new Ellipse2D.Double(body.x + body.width / 2 - tab / 2, body.y - tab / 2, tab, tab));
        }
    }
}
