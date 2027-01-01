package View;

import static Model.Texts.t;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.ActionEvent;
import java.awt.event.FocusEvent;
import java.awt.event.FocusListener;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.RoundRectangle2D;
import java.util.function.IntConsumer;

import javax.swing.AbstractAction;
import javax.swing.JComponent;
import javax.swing.KeyStroke;

/**
 * A volume from 0 to 100, in steps of 5: a click or a drag on the rail, or the left and right arrow keys.
 * It starts at the side where the text starts, and the number is on the other side. It looks like the
 * colour slider of the new game page.
 *
 * @author Waseem Abu Fanna (Zebra) – Exercise 7
 */
public final class VolumeSlider extends JComponent {

    private static final long serialVersionUID = 1L;
    static final int STEP = 5;
    static final int MAX = 100;
    private static final Color RAIL = new Color(0xE4E4DC);
    /** The place of the number at the end of the slider. */
    private static final int NUMBER = 58;

    private int value = MAX;
    private transient IntConsumer changed = v -> { };
    private transient Runnable released = () -> { };

    VolumeSlider(String name) {
        setFocusable(true);
        setFont(UiTheme.BUTTON.deriveFont(14f));
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setToolTipText(name);
        MouseAdapter mouse = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                requestFocusInWindow();
                choose(valueAt(e.getX()));
            }

            @Override
            public void mouseDragged(MouseEvent e) {
                choose(valueAt(e.getX()));
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                released.run();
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

    private void key(String name, boolean right) {
        getInputMap().put(KeyStroke.getKeyStroke(name), name);
        getActionMap().put(name, new AbstractAction() {
            private static final long serialVersionUID = 1L;

            @Override
            public void actionPerformed(ActionEvent e) {
                choose(value + (right == getComponentOrientation().isLeftToRight() ? STEP : -STEP));
                released.run();
            }
        });
    }

    /** @param changed gets every new value while the player moves the knob */
    public void onChange(IntConsumer changed) {
        this.changed = changed;
    }

    /** @param released is called when the player lets the knob go */
    public void onRelease(Runnable released) {
        this.released = released;
    }

    public int getValue() {
        return value;
    }

    /** Shows a value, without telling the listeners. */
    public void setValue(int value) {
        this.value = Math.max(0, Math.min(MAX, value));
        repaint();
    }

    private void choose(int wanted) {
        int before = value;
        setValue(wanted);
        if (value != before) {
            changed.accept(value);
        }
    }

    private double start() {
        double margin = getHeight() / 2.0 + 4;
        return getComponentOrientation().isLeftToRight() ? margin : getWidth() - margin;
    }

    private double end() {
        return getComponentOrientation().isLeftToRight() ? getWidth() - NUMBER - 18.0 : NUMBER + 18.0;
    }

    private int valueAt(int x) {
        double part = (x - start()) / (end() - start());
        return (int) Math.round(Math.max(0, Math.min(1, part)) * MAX / STEP) * STEP;
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        ZebraArt.smooth(g2);
        double y = getHeight() / 2.0;
        RoundRectangle2D.Double frame = new RoundRectangle2D.Double(1, 1, getWidth() - 2.0, getHeight() - 2.0, 14, 14);
        g2.setColor(UiTheme.PAPER);
        g2.fill(frame);
        g2.setColor(isFocusOwner() ? UiTheme.INK : FormStyle.SOFT_LINE);
        g2.setStroke(new BasicStroke(isFocusOwner() ? 1.8f : 1.2f));
        g2.draw(frame);

        double x = start() + (end() - start()) * value / MAX;
        g2.setStroke(new BasicStroke(5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g2.setColor(RAIL);
        g2.draw(new Line2D.Double(start(), y, end(), y));
        if (value > 0) {
            g2.setColor(UiTheme.ACCENT);
            g2.draw(new Line2D.Double(start(), y, x, y));
        }
        double knob = Math.min(11, y - 6);
        Ellipse2D.Double circle = new Ellipse2D.Double(x - knob, y - knob, 2 * knob, 2 * knob);
        g2.setColor(UiTheme.PAPER);
        g2.fill(circle);
        g2.setColor(UiTheme.INK);
        g2.setStroke(new BasicStroke(1.8f));
        g2.draw(circle);

        String text = value == 0 ? t("כבוי") : value + "%";
        g2.setFont(getFont());
        FontMetrics fm = g2.getFontMetrics();
        g2.setColor(value == 0 ? UiTheme.MUTED : UiTheme.INK);
        double middle = getComponentOrientation().isLeftToRight() ? getWidth() - NUMBER / 2.0 - 2 : NUMBER / 2.0 + 2;
        g2.drawString(text, (float) (middle - fm.stringWidth(text) / 2.0), (float) (y - fm.getHeight() / 2.0 + fm.getAscent()));
        g2.dispose();
    }
}
