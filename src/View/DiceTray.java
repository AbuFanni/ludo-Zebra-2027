package View;

import static Model.Texts.t;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.geom.AffineTransform;
import java.util.Arrays;
import java.util.Random;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.Timer;

import Model.PlayerColor;

/**
 * The round tray with the dice, which is also the button that rolls them. Its felt has the colour of
 * the player whose turn it is. While the game waits for a roll the tray glows and the dice shake a
 * little, so nobody needs a text to know what to do. The white die is the steps, and the black die of
 * the medium and hard levels is the multiplier (FR-15).
 *
 * @author Waseem Abu Fanna (Zebra) – Exercise 7
 */
final class DiceTray extends JButton {

    private static final long serialVersionUID = 1L;
    static final int ROLL_MILLIS = 680;
    /** The place around the tray for the glow and for dice that come in, as a part of the tray. */
    static final double AROUND = .12;
    /** The width of the tray in the units of {@link DieArt}, and the width of its picture. */
    private static final double TRAY = 4.92;
    static final double PICTURE = 5.6 / TRAY;
    private static final double SHAKE_EVERY = 1.5;
    private static final double SHAKE_SECONDS = .62;
    private static final double FADE_SECONDS = .30;

    private final transient Random random = new Random();
    private final transient GameArt.Print resting = new GameArt.Print();
    private final Timer timer = new Timer(15, e -> rollTick());
    private PlayerColor color = PlayerColor.RED;
    private PlayerColor colorBefore = PlayerColor.RED;
    private long colorSince;
    private int steps = 6;
    /** 0 when only the step die was rolled: then it lies alone in the middle. */
    private int multiplier;
    private transient DieArt.Throw stepsThrow;
    private transient DieArt.Throw multiplierThrow;
    private long rollStart;
    private transient Runnable landed;
    private long waitingSince;
    private boolean moving;
    private boolean fromKeyboard;

    DiceTray() {
        setContentAreaFilled(false);
        setBorderPainted(false);
        setFocusPainted(false);
        setOpaque(false);
        setRolloverEnabled(true);
        setBorder(BorderFactory.createEmptyBorder());
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        getAccessibleContext().setAccessibleName(t("הטלת קובייה"));
        addFocusListener(new FocusAdapter() {
            @Override
            public void focusGained(FocusEvent e) {
                fromKeyboard = e.getCause() == FocusEvent.Cause.TRAVERSAL_FORWARD
                        || e.getCause() == FocusEvent.Cause.TRAVERSAL_BACKWARD;
                repaint();
            }

            @Override
            public void focusLost(FocusEvent e) {
                fromKeyboard = false;
                repaint();
            }
        });
    }

    /** @param two true on the levels with a multiplier die */
    void start(boolean two) {
        timer.stop();
        stepsThrow = null;
        steps = 6;
        multiplier = two ? 2 : 0;
        colorSince = 0;
        repaint();
    }

    void setPlayer(PlayerColor player) {
        if (player != color) {
            colorBefore = color;
            color = player;
            colorSince = System.nanoTime();
        }
        repaint();
    }

    PlayerColor getPlayer() {
        return color;
    }

    /** Shows a result at once. @param multiplier 0 when only the step die was rolled */
    void show(int steps, int multiplier) {
        timer.stop();
        stepsThrow = null;
        this.steps = steps;
        this.multiplier = multiplier;
        repaint();
    }

    /** Throws the dice on the tray; every throw looks different. @param landed runs when they lie still */
    void roll(int steps, int multiplier, Runnable landed) {
        show(steps, multiplier);
        boolean two = multiplier > 0;
        stepsThrow = new DieArt.Throw(steps, 10 + random.nextInt(two ? 75 : 160), random);
        multiplierThrow = two ? new DieArt.Throw(multiplier, 95 + random.nextInt(75), random) : null;
        this.landed = landed;
        rollStart = System.nanoTime();
        timer.start();
    }

    boolean isRolling() {
        return stepsThrow != null;
    }

    private void rollTick() {
        if (rolled() >= 1) {
            timer.stop();
            stepsThrow = null;
            waitingSince = System.nanoTime();
            landed.run();
        }
        repaint();
    }

    private double rolled() {
        return (System.nanoTime() - rollStart) / 1e6 / ROLL_MILLIS;
    }

    @Override
    public void setEnabled(boolean enabled) {
        boolean again = enabled && !isEnabled();
        super.setEnabled(enabled);
        setCursor(Cursor.getPredefinedCursor(enabled ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
        if (again) {
            waitingSince = System.nanoTime();
            requestFocusInWindow(); // a button that was off, or a window that was closed, can leave the keyboard nowhere
        }
    }

    /** The next picture of the small movements. @param moving false when the animations are off */
    void tick(boolean moving) {
        boolean changed = moving != this.moving;
        this.moving = moving;
        if (changed || moving && isEnabled() || seconds(colorSince) < FADE_SECONDS + .1) {
            repaint();
        }
    }

    private static double seconds(long since) {
        return (System.nanoTime() - since) / 1e9;
    }

    /** Only the round tray is a button, and not the corners around it. */
    @Override
    public boolean contains(int x, int y) {
        double r = getWidth() / (1 + 2 * AROUND) / 2;
        return Math.hypot(x - getWidth() / 2.0, y - getHeight() / 2.0) <= r;
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = GameArt.smooth(g0);
        double scale = GameArt.scale(g);
        double mid = getWidth() / 2.0;
        double tray = getWidth() / (1 + 2 * AROUND);
        AffineTransform straight = g.getTransform();
        double faded = moving ? Math.min(1, seconds(colorSince) / FADE_SECONDS) : 1;
        if (faded < 1) {
            paintTray(g, colorBefore, mid, tray);
            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) faded));
        }
        paintTray(g, color, mid, tray);
        g.setComposite(AlphaComposite.SrcOver);
        if (isEnabled()) {
            double t = seconds(waitingSince);
            double glow = getModel().isRollover() ? 1 : moving ? .5 - .5 * Math.cos(t * 2 * Math.PI / SHAKE_EVERY) : .7;
            paintGlow(g, mid, tray, glow);
            double shake = t % SHAKE_EVERY / SHAKE_SECONDS;
            if (moving && shake < 1 && !isRolling()) {
                g.translate(mid, mid);
                g.rotate(Math.toRadians(9) * Math.sin(shake * 6 * Math.PI) * (1 - shake));
                double bigger = 1 + .07 * Math.sin(Math.PI * shake);
                g.scale(bigger, bigger);
                g.translate(-mid, -mid);
            }
        }
        if (isRolling()) {
            paintDice(g, mid, tray, rolled());
        } else {
            // dice that lie still are painted once, because they are shown many times
            resting.draw(g, getWidth(), getHeight(), scale, Arrays.asList(steps, multiplier),
                    g2 -> paintDice(g2, mid, tray, 1));
        }
        g.setTransform(straight);
        if (fromKeyboard) {
            g.setColor(GameArt.IVORY);
            g.setStroke(GameArt.pen(2));
            g.draw(GameArt.circle(mid, mid, tray * .39));
        }
        g.dispose();
    }

    private static void paintTray(Graphics2D g, PlayerColor color, double mid, double tray) {
        double size = tray * PICTURE;
        GameArt.draw(g, GameArt.tray(color, (int) Math.round(size * GameArt.scale(g))),
                mid, mid, .5, .5, size);
    }

    private static void paintGlow(Graphics2D g, double mid, double tray, double strength) {
        for (int i = 7; i > 0; i--) {
            g.setColor(new Color(255, 200, 95, (int) (strength * (i == 1 ? 255 : 44))));
            g.setStroke(GameArt.pen(i == 1 ? 3 : i * tray / 80));
            g.draw(GameArt.circle(mid, mid, tray * .508));
        }
    }

    private void paintDice(Graphics2D g, double mid, double tray, double t) {
        double unit = tray / TRAY;
        if (multiplier == 0) {
            paintDie(g, stepsThrow, steps, 17, mid, mid + tray * .055, unit, DieArt.Style.STEPS, t);
            return;
        }
        paintDie(g, stepsThrow, steps, 17, mid + tray * .178, mid - tray * .01, unit * .8, DieArt.Style.STEPS, t);
        paintDie(g, multiplierThrow, multiplier, -14, mid - tray * .17, mid + tray * .10, unit * .8, DieArt.Style.MULTIPLIER, t);
    }

    private void paintDie(Graphics2D g, DieArt.Throw thrown, int value, double turned, double x, double y, double unit,
                          DieArt.Style style, double t) {
        if (thrown == null) {
            DieArt.paint(g, x, y, unit, DieArt.resting(value, Math.toRadians(turned)), 0, style);
        } else {
            thrown.paint(g, x, y, unit, style, t);
        }
    }
}
