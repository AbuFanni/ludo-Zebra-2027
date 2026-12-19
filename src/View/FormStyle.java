package View;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.LayoutManager;
import java.awt.Rectangle;
import java.awt.event.FocusEvent;
import java.awt.event.FocusListener;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JPasswordField;
import javax.swing.ListCellRenderer;
import javax.swing.border.AbstractBorder;
import javax.swing.plaf.basic.BasicComboBoxUI;
import javax.swing.text.JTextComponent;

/**
 * The look of the fields of a form: a white field in a thin rounded frame, which gets darker while
 * the field has the focus. Text fields and drop-down lists get the same frame, so a form with both
 * looks like one piece.
 *
 * @author Waseem Abu Fanna (Zebra) – Iteration 3
 */
final class FormStyle {

    private static final Color SOFT_LINE = new Color(0xD5D5CD);

    private FormStyle() {
    }

    /** Gives a text field or a password field the look of the forms. */
    static void field(JTextComponent field) {
        field.setBorder(new Frame(0));
        field.setBackground(UiTheme.PAPER);
        repaintOnFocus(field);
    }

    /**
     * Puts a small eye inside a password field, at the side where its text ends, as login forms do.
     * The eye is crossed out while the password can be read. The caller decides what a click does.
     *
     * @return the button of the eye
     */
    static JButton eye(JPasswordField field) {
        JButton eye = new Eye(field);
        field.setBorder(new Frame(Eye.SIZE + 6));
        // the eye keeps its place at the end of the field, in the middle of its height
        field.setLayout(new LayoutManager() {
            @Override
            public void addLayoutComponent(String name, Component c) {
                // the place of the eye does not depend on a name
            }

            @Override
            public void removeLayoutComponent(Component c) {
                // nothing is kept about the eye
            }

            @Override
            public Dimension preferredLayoutSize(Container parent) {
                return parent.getSize();
            }

            @Override
            public Dimension minimumLayoutSize(Container parent) {
                return new Dimension(0, 0);
            }

            @Override
            public void layoutContainer(Container parent) {
                boolean ltr = parent.getComponentOrientation().isLeftToRight();
                int x = ltr ? parent.getWidth() - Frame.SIDE - Eye.SIZE + 2 : Frame.SIDE - 2;
                eye.setBounds(x, (parent.getHeight() - Eye.SIZE) / 2, Eye.SIZE, Eye.SIZE);
            }
        });
        field.add(eye);
        return eye;
    }

    /** Gives a drop-down list the look of the forms, with its text on the side where it starts. */
    static <E> void combo(JComboBox<E> combo) {
        combo.setUI(new ComboLook());
        combo.setBorder(new Frame(0));
        combo.setBackground(UiTheme.PAPER);
        combo.setForeground(UiTheme.TEXT);
        // the list of a drop-down does not follow the direction of the screen by itself
        ListCellRenderer<? super E> base = combo.getRenderer();
        combo.setRenderer((list, value, index, selected, focus) -> {
            Component c = base.getListCellRendererComponent(list, value, index, selected, focus);
            c.setComponentOrientation(combo.getComponentOrientation());
            return c;
        });
        repaintOnFocus(combo);
    }

    private static void repaintOnFocus(JComponent c) {
        c.addFocusListener(new FocusListener() {
            @Override
            public void focusGained(FocusEvent e) {
                c.repaint();
            }

            @Override
            public void focusLost(FocusEvent e) {
                c.repaint();
            }
        });
    }

    /**
     * The frame of a field. The field itself stays a plain white rectangle, so the frame also
     * covers its four corners with the colour of the screen.
     */
    private static final class Frame extends AbstractBorder {

        private static final long serialVersionUID = 1L;
        private static final int ARC = 14;
        /** Space between the frame and the text, on each side. */
        static final int SIDE = 12;

        /** More space at the side where the text ends, for a small button inside the field. */
        private final int end;

        Frame(int end) {
            this.end = end;
        }

        @Override
        public Insets getBorderInsets(Component c) {
            return getBorderInsets(c, new Insets(0, 0, 0, 0));
        }

        @Override
        public Insets getBorderInsets(Component c, Insets insets) {
            boolean ltr = c.getComponentOrientation().isLeftToRight();
            insets.set(2, SIDE + (ltr ? 0 : end), 2, SIDE + (ltr ? end : 0));
            return insets;
        }

        @Override
        public void paintBorder(Component c, Graphics g, int x, int y, int w, int h) {
            Graphics2D g2 = (Graphics2D) g.create();
            ZebraArt.smooth(g2);
            RoundRectangle2D.Double round = new RoundRectangle2D.Double(x + 1, y + 1, w - 2, h - 2, ARC, ARC);
            Area corners = new Area(new Rectangle2D.Double(x, y, w, h));
            corners.subtract(new Area(round));
            g2.setColor(UiTheme.BACKGROUND);
            g2.fill(corners);
            boolean focus = c.isFocusOwner();
            g2.setColor(focus ? UiTheme.INK : SOFT_LINE);
            g2.setStroke(new BasicStroke(focus ? 1.8f : 1.2f));
            g2.draw(round);
            g2.dispose();
        }
    }

    /** The eye of a password field: open while the password is hidden, crossed out while it can be read. */
    private static final class Eye extends JButton {

        private static final long serialVersionUID = 1L;
        static final int SIZE = 26;

        private final JPasswordField field;

        Eye(JPasswordField field) {
            this.field = field;
            setBorder(BorderFactory.createEmptyBorder());
            setContentAreaFilled(false);
            setFocusPainted(false);
            setOpaque(false);
            setRolloverEnabled(true);
            // the eye is for the mouse; Tab goes from field to field
            setFocusable(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            ZebraArt.smooth(g2);
            g2.translate((getWidth() - 22) / 2.0, (getHeight() - 22) / 2.0);
            g2.setColor(getModel().isRollover() ? UiTheme.INK : UiTheme.MUTED);
            g2.setStroke(new BasicStroke(1.7f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            Path2D.Double lids = new Path2D.Double();
            lids.moveTo(2, 11);
            lids.quadTo(11, 1.5, 20, 11);
            lids.quadTo(11, 20.5, 2, 11);
            lids.closePath();
            g2.draw(lids);
            g2.fill(new Ellipse2D.Double(8.2, 8.2, 5.6, 5.6));
            if (field.getEchoChar() == 0) {
                // a line across the eye, with a thin gap around it in the colour of the field
                g2.setColor(UiTheme.PAPER);
                g2.setStroke(new BasicStroke(4.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g2.draw(new Line2D.Double(4.5, 3.5, 17.5, 18.5));
                g2.setColor(getModel().isRollover() ? UiTheme.INK : UiTheme.MUTED);
                g2.setStroke(new BasicStroke(1.7f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g2.draw(new Line2D.Double(4.5, 3.5, 17.5, 18.5));
            }
            g2.dispose();
        }
    }

    /** A drop-down list without the grey button of the system: only its text and a small arrow. */
    private static final class ComboLook extends BasicComboBoxUI {

        @Override
        protected JButton createArrowButton() {
            JButton arrow = new JButton() {
                private static final long serialVersionUID = 1L;

                @Override
                public void paint(Graphics g) {
                    Graphics2D g2 = (Graphics2D) g.create();
                    ZebraArt.smooth(g2);
                    g2.setColor(UiTheme.PAPER);
                    g2.fillRect(0, 0, getWidth(), getHeight());
                    double cx = getWidth() / 2.0;
                    double cy = getHeight() / 2.0;
                    Path2D.Double v = new Path2D.Double();
                    v.moveTo(cx - 5, cy - 2.5);
                    v.lineTo(cx, cy + 2.5);
                    v.lineTo(cx + 5, cy - 2.5);
                    g2.setColor(UiTheme.MUTED);
                    g2.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                    g2.draw(v);
                    g2.dispose();
                }
            };
            arrow.setBorder(BorderFactory.createEmptyBorder());
            arrow.setFocusable(false);
            return arrow;
        }

        @Override
        public void paintCurrentValueBackground(Graphics g, Rectangle bounds, boolean hasFocus) {
            g.setColor(comboBox.getBackground());
            g.fillRect(bounds.x, bounds.y, bounds.width, bounds.height);
        }

        @Override
        public void paintCurrentValue(Graphics g, Rectangle bounds, boolean hasFocus) {
            // the frame shows the focus, so the text keeps its own colours
            super.paintCurrentValue(g, bounds, false);
        }
    }
}
