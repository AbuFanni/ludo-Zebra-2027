package View;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.ComponentOrientation;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.MouseEvent;
import java.awt.geom.Line2D;
import java.awt.geom.RoundRectangle2D;
import javax.swing.BorderFactory;
import javax.swing.JTextField;
import javax.swing.text.AbstractDocument;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.DefaultCaret;
import javax.swing.text.DocumentFilter;

/**
 * The field for the code of a room (bonus, Exercise 7): seven boxes of four digits, with the dashes already
 * between them, like the field of a verification code. Inside it is one text field, so typing, deleting,
 * selecting and pasting work as usual. It keeps only the digits, and draws them in the boxes.
 *
 * @author Waseem Abu Fanna (Zebra) – Exercise 7
 */
final class CodeField extends JTextField {

    private static final long serialVersionUID = 1L;
    static final int BOXES = 7;
    static final int IN_BOX = 4;
    private static final int DIGITS = BOXES * IN_BOX;
    /** The space between two boxes, with the dash in its middle. */
    private static final int GAP = 18;
    private static final Font DIGIT = new Font(Font.MONOSPACED, Font.BOLD, 20);
    private static final Color CHOSEN = UiTheme.mix(UiTheme.ACCENT, UiTheme.PAPER, 0.35);

    CodeField() {
        setComponentOrientation(ComponentOrientation.LEFT_TO_RIGHT);
        setOpaque(false);
        setBorder(BorderFactory.createEmptyBorder());
        setFont(DIGIT);
        setPreferredSize(new Dimension(10, 38));
        ((AbstractDocument) getDocument()).setDocumentFilter(new OnlyDigits());
        // the line of the caret is drawn here, in the box; the usual one only keeps its place and blinks
        DefaultCaret caret = new DefaultCaret() {
            private static final long serialVersionUID = 1L;

            @Override
            public void paint(Graphics g) {
                // nothing: see paintComponent
            }

            @Override
            protected void adjustVisibility(java.awt.Rectangle r) {
                // the boxes never scroll
            }

            @Override
            public void setVisible(boolean visible) {
                super.setVisible(visible);
                CodeField.this.repaint();
            }

            @Override
            protected synchronized void damage(java.awt.Rectangle r) {
                CodeField.this.repaint();
            }
        };
        caret.setBlinkRate(500);
        setCaret(caret);
    }

    /** Where the box begins. The boxes fill the whole width. */
    private double left(int box) {
        return box * (boxWidth() + GAP) + 1;
    }

    private double boxWidth() {
        return (getWidth() - 2.0 - (BOXES - 1) * GAP) / BOXES;
    }

    /** The middle of the place of one digit. */
    private double middle(int digit) {
        double inside = boxWidth() - 10;
        return left(digit / IN_BOX) + 5 + inside * (digit % IN_BOX + 0.5) / IN_BOX;
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        ZebraArt.smooth(g2);
        String digits = getText();
        int here = Math.min(getCaretPosition(), DIGITS - 1);
        boolean focus = isFocusOwner();
        boolean wrong = FormStyle.wrong(this);
        for (int b = 0; b < BOXES; b++) {
            RoundRectangle2D.Double box = new RoundRectangle2D.Double(left(b), 1, boxWidth(), getHeight() - 3.0, 12, 12);
            boolean active = focus && here / IN_BOX == b;
            g2.setColor(UiTheme.PAPER);
            g2.fill(box);
            g2.setColor(wrong ? UiTheme.ERROR : active ? UiTheme.INK : FormStyle.SOFT_LINE);
            g2.setStroke(new BasicStroke(wrong || active ? 1.8f : 1.2f));
            g2.draw(box);
            if (b > 0) { // the dash before the box
                double x = left(b) - GAP / 2.0;
                g2.setColor(UiTheme.MUTED);
                g2.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g2.draw(new Line2D.Double(x - 3, getHeight() / 2.0, x + 3, getHeight() / 2.0));
            }
        }
        g2.setFont(DIGIT);
        FontMetrics fm = g2.getFontMetrics();
        int line = (getHeight() - fm.getHeight()) / 2 + fm.getAscent();
        for (int i = 0; i < DIGITS; i++) {
            double x = middle(i);
            if (i >= getSelectionStart() && i < getSelectionEnd()) {
                g2.setColor(CHOSEN);
                g2.fill(new RoundRectangle2D.Double(x - 7, 6, 14, getHeight() - 13.0, 4, 4));
            }
            if (i < digits.length()) {
                String digit = digits.substring(i, i + 1);
                g2.setColor(UiTheme.TEXT);
                g2.drawString(digit, (float) (x - fm.stringWidth(digit) / 2.0), line);
            } else {
                g2.setColor(FormStyle.SOFT_LINE); // an empty place
                g2.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                g2.draw(new Line2D.Double(x - 3, line, x + 3, line));
            }
        }
        if (focus && getCaret().isVisible() && getSelectionStart() == getSelectionEnd() && getCaretPosition() < DIGITS) {
            double x = middle(here) - 7;
            g2.setColor(UiTheme.INK);
            g2.setStroke(new BasicStroke(1.8f));
            g2.draw(new Line2D.Double(x, 9, x, getHeight() - 11.0));
        }
        g2.dispose();
    }

    /** A press puts the caret at the digit that was pressed, or after the last one. */
    @Override
    protected void processMouseEvent(MouseEvent e) {
        if (e.getID() != MouseEvent.MOUSE_PRESSED || e.getClickCount() > 1) {
            if (e.getID() == MouseEvent.MOUSE_PRESSED) {
                selectAll();
            }
            return;
        }
        requestFocusInWindow();
        int place = 0;
        while (place < getText().length() && middle(place) + 6 < e.getX()) {
            place++;
        }
        setCaretPosition(place);
    }

    /** The digits are not where a usual text field thinks, so dragging does not select. */
    @Override
    protected void processMouseMotionEvent(MouseEvent e) {
        // nothing
    }

    /** Lets in only digits, also of an Arabic keyboard, and not more than the code has. */
    private static final class OnlyDigits extends DocumentFilter {

        @Override
        public void insertString(FilterBypass to, int at, String text, AttributeSet style) throws BadLocationException {
            replace(to, at, 0, text, style);
        }

        @Override
        public void replace(FilterBypass to, int at, int length, String text, AttributeSet style)
                throws BadLocationException {
            StringBuilder digits = new StringBuilder();
            int room = DIGITS - (to.getDocument().getLength() - length);
            for (char c : text == null ? new char[0] : text.toCharArray()) {
                int digit = Character.digit(c, 10);
                if (digit >= 0 && digits.length() < room) {
                    digits.append(digit);
                }
            }
            to.replace(at, length, digits.toString(), style);
        }
    }
}
