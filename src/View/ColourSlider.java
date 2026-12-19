package View;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.event.ActionEvent;
import java.awt.event.FocusEvent;
import java.awt.event.FocusListener;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.RoundRectangle2D;

import javax.swing.AbstractAction;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.KeyStroke;
import javax.swing.Timer;
import javax.swing.ToolTipManager;

import Model.PlayerColor;

/**
 * The colour of one player as a slider: the four colours stand on one rail, and a knob stands on
 * the chosen one. A click on a colour, a drag along the rail, or the left and right arrow keys
 * choose. The knob slides to the new colour and takes its colour on the way, and a soft glow of the
 * colour comes up around it and fades.
 * <p>
 * The choice is kept in a drop-down list that is not on the screen, so the code that reads the
 * list or listens to it does not change.
 *
 * @author Waseem Abu Fanna (Zebra) – Iteration 3
 */
final class ColourSlider extends JComponent {

    private static final long serialVersionUID = 1L;
    private static final int SLIDE_MILLIS = 220;
    private static final int GLOW_MILLIS = 520;
    private static final Color RAIL = new Color(0xE4E4DC);

    private final JComboBox<PlayerColor> box;
    private final Timer timer = new Timer(16, e -> tick());
    /** The stop that the knob stands on, or is on its way to. */
    private int target;
    /** Where the knob was, and its colour, when it started to slide. */
    private double from;
    private Color fromColour;
    /** When the knob started to slide; 0 while nothing moves. */
    private long started;

    ColourSlider(JComboBox<PlayerColor> box) {
        this.box = box;
        target = Math.max(0, box.getSelectedIndex());
        from = target;
        fromColour = colour(target);
        setOpaque(false);
        setFocusable(true);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        // the name of a colour is told when the mouse stands on it
        ToolTipManager.sharedInstance().registerComponent(this);
        box.addActionListener(e -> follow());

        MouseAdapter mouse = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                requestFocusInWindow();
                choose(stopAt(e.getX()));
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                choose(stopAt(e.getX()));
            }
        };
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
        addFocusListener(new FocusListener() {
            @Override
            public void focusGained(FocusEvent e) {
                repaint();
            }

            @Override
            public void focusLost(FocusEvent e) {
                repaint();
            }
        });
        key("LEFT", false);
        key("RIGHT", true);
    }

    /** An arrow key moves the knob one colour to its side of the screen. */
    private void key(String name, boolean right) {
        getInputMap().put(KeyStroke.getKeyStroke(name), name);
        getActionMap().put(name, new AbstractAction() {
            private static final long serialVersionUID = 1L;

            @Override
            public void actionPerformed(ActionEvent e) {
                boolean forward = right == getComponentOrientation().isLeftToRight();
                choose(box.getSelectedIndex() + (forward ? 1 : -1));
            }
        });
    }

    private void choose(int stop) {
        int index = Math.max(0, Math.min(box.getItemCount() - 1, stop));
        if (index != box.getSelectedIndex()) {
            box.setSelectedIndex(index);
        }
    }

    /** The list has a new choice: the knob goes to it. */
    private void follow() {
        int index = box.getSelectedIndex();
        if (index < 0 || index == target) {
            repaint();
            return;
        }
        long now = System.currentTimeMillis();
        if (SurpriseDialog.animate && isShowing()) {
            from = place(now);
            fromColour = knobColour(now);
            started = now;
            timer.start();
        } else {
            from = index;
            fromColour = colour(index);
            started = 0;
        }
        target = index;
        repaint();
    }

    private void tick() {
        if (System.currentTimeMillis() - started >= GLOW_MILLIS) {
            timer.stop();
            started = 0;
            from = target;
            fromColour = colour(target);
        }
        repaint();
    }

    private Color colour(int stop) {
        return UiTheme.toAwt(box.getItemAt(stop));
    }

    /** How far the knob is on its way, from 0 to 1; it slows down before it stops. */
    private double slide(long now) {
        if (started == 0) {
            return 1;
        }
        double k = Math.min(1, (now - started) / (double) SLIDE_MILLIS);
        return 1 - Math.pow(1 - k, 3);
    }

    /** Where the knob is now, counted in stops. */
    private double place(long now) {
        return from + (target - from) * slide(now);
    }

    private Color knobColour(long now) {
        // mix() takes the share of its first colour
        return UiTheme.mix(colour(target), fromColour, slide(now));
    }

    /** The middle of a stop on the rail. The first colour is on the side where the text starts. */
    private double x(double stop) {
        double margin = getHeight() / 2.0 + 4;
        double step = (getWidth() - 2 * margin) / Math.max(1, box.getItemCount() - 1);
        return getComponentOrientation().isLeftToRight() ? margin + stop * step : getWidth() - margin - stop * step;
    }

    /** @return the stop that is nearest to this place on the slider */
    private int stopAt(int px) {
        int best = 0;
        for (int i = 1; i < box.getItemCount(); i++) {
            if (Math.abs(x(i) - px) < Math.abs(x(best) - px)) {
                best = i;
            }
        }
        return best;
    }

    @Override
    public String getToolTipText(MouseEvent e) {
        return box.getItemAt(stopAt(e.getX())).getHebrewName();
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        ZebraArt.smooth(g2);
        long now = System.currentTimeMillis();
        int w = getWidth();
        int h = getHeight();
        double y = h / 2.0;
        double knob = Math.min(15, y - 4);
        double kx = x(place(now));
        Color chosen = colour(target);

        // the field of the slider, with the frame of the other fields of the form
        RoundRectangle2D.Double frame = new RoundRectangle2D.Double(1, 1, w - 2.0, h - 2.0, 14, 14);
        g2.setColor(UiTheme.PAPER);
        g2.fill(frame);
        boolean wrong = FormStyle.wrong(this);
        boolean marked = wrong || isFocusOwner();
        g2.setColor(wrong ? UiTheme.ERROR : isFocusOwner() ? UiTheme.INK : FormStyle.SOFT_LINE);
        g2.setStroke(new BasicStroke(marked ? 1.8f : 1.2f));
        g2.draw(frame);

        // the rail and the four colours on it
        g2.setColor(RAIL);
        g2.setStroke(new BasicStroke(4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.draw(new Line2D.Double(x(0), y, x(box.getItemCount() - 1), y));
        double dot = Math.min(9, y - 10);
        g2.setStroke(new BasicStroke(1f));
        for (int i = 0; i < box.getItemCount(); i++) {
            Ellipse2D.Double circle = new Ellipse2D.Double(x(i) - dot, y - dot, 2 * dot, 2 * dot);
            g2.setColor(colour(i));
            g2.fill(circle);
            g2.setColor(UiTheme.mix(colour(i), UiTheme.INK, 0.2));
            g2.draw(circle);
        }

        double glow = started == 0 ? 1 : Math.min(1, (now - started) / (double) GLOW_MILLIS);
        if (glow < 1) {
            // a soft glow of the new colour around the knob: it comes up and fades, inside the field
            Shape whole = g2.getClip();
            g2.clip(frame);
            double strength = Math.sin(Math.PI * glow);
            for (int ring = 4; ring >= 1; ring--) {
                double r = knob + 2 * ring;
                g2.setColor(new Color(chosen.getRed(), chosen.getGreen(), chosen.getBlue(),
                        (int) Math.round(255 * 0.11 * strength)));
                g2.fill(new Ellipse2D.Double(kx - r, y - r, 2 * r, 2 * r));
            }
            g2.setClip(whole);
        }

        // the knob: white, with the chosen colour in it; the colour grows a little while it slides
        g2.setColor(new Color(0, 0, 0, 30));
        g2.fill(new Ellipse2D.Double(kx - knob - 1, y - knob + 1, 2 * knob + 2, 2 * knob + 2));
        Ellipse2D.Double body = new Ellipse2D.Double(kx - knob, y - knob, 2 * knob, 2 * knob);
        g2.setColor(UiTheme.PAPER);
        g2.fill(body);
        g2.setColor(UiTheme.INK);
        g2.setStroke(new BasicStroke(1.6f));
        g2.draw(body);
        double inner = knob - 5 + 2 * Math.sin(Math.PI * slide(now));
        g2.setColor(knobColour(now));
        g2.fill(new Ellipse2D.Double(kx - inner, y - inner, 2 * inner, 2 * inner));
        g2.dispose();
    }
}
