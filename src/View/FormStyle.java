package View;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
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
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JRadioButton;
import javax.swing.JScrollBar;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.ListCellRenderer;
import javax.swing.border.AbstractBorder;
import javax.swing.plaf.basic.BasicComboBoxUI;
import javax.swing.plaf.basic.BasicScrollBarUI;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.JTableHeader;
import javax.swing.table.TableCellRenderer;
import javax.swing.table.TableModel;
import javax.swing.text.JTextComponent;

/**
 * The look of the fields of a form: a white field in a thin rounded frame, which gets darker while
 * the field has the focus. Text fields and drop-down lists get the same frame, so a form with both
 * looks like one piece. The tables of the screens and their scroll bars get their look here too.
 *
 * @author Waseem Abu Fanna (Zebra) – Iteration 3
 */
final class FormStyle {

    static final Color SOFT_LINE = new Color(0xD5D5CD);
    /** The mark of a field that {@link #error} has marked as wrong. */
    private static final String WRONG = "FormStyle.wrong";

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

    /**
     * Gives the frame around a table the look of the forms: a thin line, a white background and a
     * narrow scroll bar without arrows.
     */
    static void scroll(JScrollPane scroll) {
        scroll.setBorder(BorderFactory.createLineBorder(SOFT_LINE));
        scroll.getViewport().setBackground(UiTheme.PAPER);
        scroll.setBackground(UiTheme.PAPER);
        // the header goes on above the scroll bar, on whichever side the bar stands
        for (String corner : new String[]{JScrollPane.UPPER_LEFT_CORNER, JScrollPane.UPPER_RIGHT_CORNER}) {
            JPanel piece = new JPanel();
            piece.setBackground(Table.HEADER);
            piece.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, SOFT_LINE));
            scroll.setCorner(corner, piece);
        }
        for (JScrollBar bar : new JScrollBar[]{scroll.getVerticalScrollBar(), scroll.getHorizontalScrollBar()}) {
            bar.setUI(new ThinBar());
            bar.setPreferredSize(new Dimension(12, 12));
            bar.setUnitIncrement(20);
            bar.setBackground(UiTheme.PAPER);
        }
    }

    /**
     * A table with the look of the forms: high rows without grid lines, every second row a little
     * darker, the chosen row in pale gold, and a flat header.
     */
    static class Table extends JTable {

        private static final long serialVersionUID = 1L;
        private static final Color STRIPE = new Color(0xF7F7F3);
        private static final Color CHOSEN = UiTheme.mix(UiTheme.ACCENT, UiTheme.PAPER, 0.3);
        private static final Color HEADER = new Color(0xE9E9E3);

        Table(TableModel model) {
            super(model);
            setFont(UiTheme.BODY);
            setRowHeight(40);
            setShowGrid(false);
            setIntercellSpacing(new Dimension(0, 0));
            setFillsViewportHeight(true);
            setBackground(UiTheme.PAPER);
            setForeground(UiTheme.TEXT);
            setSelectionBackground(CHOSEN);
            setSelectionForeground(UiTheme.INK);
            JTableHeader header = getTableHeader();
            header.setReorderingAllowed(false);
            header.setPreferredSize(new Dimension(0, 42));
            header.setDefaultRenderer(new DefaultTableCellRenderer() {
                private static final long serialVersionUID = 1L;

                @Override
                public Component getTableCellRendererComponent(JTable t, Object value, boolean selected,
                        boolean focus, int row, int column) {
                    super.getTableCellRendererComponent(t, value, false, false, row, column);
                    setHorizontalAlignment(CENTER);
                    setFont(UiTheme.BUTTON.deriveFont(14f));
                    setForeground(UiTheme.LINE);
                    setBackground(HEADER);
                    setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, SOFT_LINE));
                    return this;
                }
            });
        }

        @Override
        public Component prepareRenderer(TableCellRenderer renderer, int row, int column) {
            Component c = super.prepareRenderer(renderer, row, column);
            c.setBackground(isRowSelected(row) ? CHOSEN : row % 2 == 0 ? UiTheme.PAPER : STRIPE);
            c.setForeground(isRowSelected(row) ? UiTheme.INK : UiTheme.TEXT);
            if (c instanceof JComponent) {
                // space on both sides of the text, and no frame around the cell that has the focus
                ((JComponent) c).setBorder(BorderFactory.createEmptyBorder(0, 12, 0, 12));
            }
            return c;
        }
    }

    /**
     * Shows the choices of a drop-down list spread in one row, as rounded buttons: a click on one
     * chooses it in the list, and the chosen one is dark. The list itself is not put on the screen;
     * it stays the place where the choice is kept, so the code that listens to it does not change.
     *
     * @param dots a small dot of colour before the text of each choice; null in a place for no dot
     */
    static JComponent pills(JComboBox<?> box, Color[] dots) {
        JPanel row = new JPanel();
        row.setOpaque(false);
        row.setLayout(new BoxLayout(row, BoxLayout.LINE_AXIS));
        for (int i = 0; i < box.getItemCount(); i++) {
            if (i > 0) {
                row.add(Box.createHorizontalStrut(8));
            }
            row.add(new Pill(box, i, dots[i]));
        }
        box.addActionListener(e -> row.repaint());
        return row;
    }

    /** Sets the height of the buttons of a row made by {@link #pills}. */
    static void height(JComponent row, int height) {
        for (Component c : row.getComponents()) {
            if (c instanceof Pill) {
                Dimension size = new Dimension(c.getPreferredSize().width, height);
                c.setPreferredSize(size);
                c.setMinimumSize(size);
                c.setMaximumSize(size);
                c.invalidate();
            }
        }
    }

    /**
     * One choice of a group, as a small card with two lines: a title with a dot of colour, and a
     * short explanation under it. It is a radio button, so a group of them keeps one choice; the
     * chosen one is dark.
     */
    static JRadioButton option(String title, String detail, Color dot) {
        return new Option(title, detail, dot);
    }

    /** Marks a field of a form as wrong with a red frame, or takes the mark away. */
    static void error(JComponent field, boolean wrong) {
        field.putClientProperty(WRONG, wrong ? Boolean.TRUE : null);
        field.repaint();
    }

    /** @return true while {@link #error} has marked this field as wrong */
    static boolean wrong(JComponent field) {
        return field.getClientProperty(WRONG) != null;
    }

    /** The choice made by {@link #option}. */
    private static final class Option extends JRadioButton {

        private static final long serialVersionUID = 1L;
        private static final Font TITLE = UiTheme.BUTTON.deriveFont(15f);
        private static final int DOT = 10;
        private static final int DOT_GAP = 8;

        private final String title;
        private final String detail;
        private final Color dot;

        Option(String title, String detail, Color dot) {
            // the whole text is what a screen reader says; the two lines are painted here
            super(title + " – " + detail);
            this.title = title;
            this.detail = detail;
            this.dot = dot;
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setOpaque(false);
            setRolloverEnabled(true);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            ZebraArt.smooth(g2);
            boolean chosen = isSelected();
            RoundRectangle2D.Double shape = new RoundRectangle2D.Double(1, 1, getWidth() - 2.0, getHeight() - 2.0,
                    14, 14);
            g2.setColor(chosen ? UiTheme.INK : getModel().isRollover() ? Table.STRIPE : UiTheme.PAPER);
            g2.fill(shape);
            g2.setColor(chosen || isFocusOwner() ? UiTheme.INK : SOFT_LINE);
            g2.setStroke(new BasicStroke(isFocusOwner() && !chosen ? 1.8f : 1.2f));
            g2.draw(shape);

            FontMetrics top = g2.getFontMetrics(TITLE);
            FontMetrics low = g2.getFontMetrics(UiTheme.SMALL);
            double y = (getHeight() - (top.getHeight() + low.getHeight())) / 2.0;
            boolean ltr = getComponentOrientation().isLeftToRight();
            int text = top.stringWidth(title);
            double start = (getWidth() - (text + DOT + DOT_GAP)) / 2.0;
            // the dot stands before the title: on its right in Hebrew
            Ellipse2D.Double circle = new Ellipse2D.Double(ltr ? start : start + text + DOT_GAP,
                    y + (top.getHeight() - DOT) / 2.0, DOT, DOT);
            g2.setColor(dot);
            g2.fill(circle);
            g2.setColor(UiTheme.mix(dot, UiTheme.INK, 0.25));
            g2.setStroke(new BasicStroke(1f));
            g2.draw(circle);
            g2.setFont(TITLE);
            g2.setColor(chosen ? UiTheme.PAPER : UiTheme.INK);
            g2.drawString(title, (float) (ltr ? start + DOT + DOT_GAP : start), (float) (y + top.getAscent()));
            g2.setFont(UiTheme.SMALL);
            g2.setColor(chosen ? new Color(0xD0D0C8) : UiTheme.MUTED);
            g2.drawString(detail, (float) ((getWidth() - low.stringWidth(detail)) / 2.0),
                    (float) (y + top.getHeight() + low.getAscent()));
            g2.dispose();
        }
    }

    /** One choice of {@link #pills}. */
    private static final class Pill extends JButton {

        private static final long serialVersionUID = 1L;
        private static final int HEIGHT = 40;
        private static final int DOT = 10;
        private static final int DOT_GAP = 8;

        private final JComboBox<?> box;
        private final int index;
        private final Color dot;

        Pill(JComboBox<?> box, int index, Color dot) {
            super(String.valueOf(box.getItemAt(index)));
            this.box = box;
            this.index = index;
            this.dot = dot;
            setFont(UiTheme.BODY);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setFocusPainted(false);
            setOpaque(false);
            setRolloverEnabled(true);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            Dimension size = new Dimension(Math.max(56, content() + 36), HEIGHT);
            setPreferredSize(size);
            setMinimumSize(size);
            setMaximumSize(size);
            addActionListener(e -> box.setSelectedIndex(index));
        }

        /** Width of the text, with the dot when there is one. */
        private int content() {
            return getFontMetrics(getFont()).stringWidth(getText()) + (dot == null ? 0 : DOT + DOT_GAP);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            ZebraArt.smooth(g2);
            boolean chosen = box.getSelectedIndex() == index;
            double h = getHeight() - 1.0;
            RoundRectangle2D.Double shape = new RoundRectangle2D.Double(0.5, 0.5, getWidth() - 1.0, h, h, h);
            g2.setColor(chosen ? UiTheme.INK : getModel().isRollover() ? Table.STRIPE : UiTheme.PAPER);
            g2.fill(shape);
            g2.setColor(chosen || isFocusOwner() ? UiTheme.INK : SOFT_LINE);
            g2.draw(shape);

            g2.setFont(getFont());
            FontMetrics fm = g2.getFontMetrics();
            int text = fm.stringWidth(getText());
            boolean ltr = getComponentOrientation().isLeftToRight();
            double start = (getWidth() - content()) / 2.0;
            // the dot stands before the text: on its right in Hebrew
            double textX = dot == null || !ltr ? start : start + DOT + DOT_GAP;
            if (dot != null) {
                Ellipse2D.Double circle = new Ellipse2D.Double(ltr ? start : start + text + DOT_GAP,
                        (getHeight() - DOT) / 2.0, DOT, DOT);
                g2.setColor(dot);
                g2.fill(circle);
                g2.setColor(UiTheme.mix(dot, UiTheme.INK, 0.25));
                g2.draw(circle);
            }
            g2.setColor(chosen ? UiTheme.PAPER : UiTheme.TEXT);
            g2.drawString(getText(), (float) textX, (float) ((getHeight() - fm.getHeight()) / 2.0 + fm.getAscent()));
            g2.dispose();
        }
    }

    /** Gives a white area that stands in the place of a table the same thin line around it. */
    static void frame(JComponent area) {
        area.setBackground(UiTheme.PAPER);
        area.setBorder(BorderFactory.createLineBorder(SOFT_LINE));
    }

    /**
     * A table cell whose text can stand on a small rounded patch of colour, like the level of a
     * question or of a game. A screen sets {@link #patch} for each cell; null gives a plain cell.
     */
    static class Cell extends DefaultTableCellRenderer {

        private static final long serialVersionUID = 1L;

        /** The colour of the patch behind the text; null for a plain cell. */
        protected Color patch;

        @Override
        protected void paintComponent(Graphics g) {
            if (patch == null) {
                super.paintComponent(g);
                return;
            }
            Graphics2D g2 = (Graphics2D) g.create();
            ZebraArt.smooth(g2);
            g2.setColor(getBackground());
            g2.fillRect(0, 0, getWidth(), getHeight());
            g2.setFont(getFont());
            FontMetrics fm = g2.getFontMetrics();
            double width = fm.stringWidth(getText()) + 24;
            double height = 26;
            g2.setColor(patch);
            g2.fill(new RoundRectangle2D.Double((getWidth() - width) / 2, (getHeight() - height) / 2, width, height,
                    height, height));
            g2.setColor(UiTheme.INK);
            g2.drawString(getText(), (float) ((getWidth() - width) / 2 + 12),
                    (float) ((getHeight() - fm.getHeight()) / 2.0 + fm.getAscent()));
            g2.dispose();
        }
    }

    /** A narrow scroll bar: a rounded grey handle on a white track, with no arrow buttons. */
    private static final class ThinBar extends BasicScrollBarUI {

        @Override
        protected JButton createDecreaseButton(int orientation) {
            return none();
        }

        @Override
        protected JButton createIncreaseButton(int orientation) {
            return none();
        }

        private static JButton none() {
            JButton b = new JButton();
            Dimension zero = new Dimension(0, 0);
            b.setPreferredSize(zero);
            b.setMinimumSize(zero);
            b.setMaximumSize(zero);
            return b;
        }

        @Override
        protected void paintTrack(Graphics g, JComponent c, Rectangle r) {
            g.setColor(UiTheme.PAPER);
            g.fillRect(r.x, r.y, r.width, r.height);
        }

        @Override
        protected void paintThumb(Graphics g, JComponent c, Rectangle r) {
            if (r.isEmpty()) {
                return;
            }
            Graphics2D g2 = (Graphics2D) g.create();
            ZebraArt.smooth(g2);
            g2.setColor(isDragging || isThumbRollover() ? new Color(0xA9A9A1) : new Color(0xCDCDC5));
            g2.fill(new RoundRectangle2D.Double(r.x + 3, r.y + 3, r.width - 6, r.height - 6, 6, 6));
            g2.dispose();
        }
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
            boolean wrong = c instanceof JComponent && ((JComponent) c).getClientProperty(WRONG) != null;
            g2.setColor(wrong ? UiTheme.ERROR : focus ? UiTheme.INK : SOFT_LINE);
            g2.setStroke(new BasicStroke(wrong || focus ? 1.8f : 1.2f));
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
