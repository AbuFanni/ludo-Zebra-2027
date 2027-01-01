package View;

import static Model.Texts.t;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.SwingUtilities;
import javax.swing.text.JTextComponent;

import Model.QuestionLevel;

/**
 * Base of the admin form screens (US-11). The form is in the same card as the menu of the home
 * screen, in the same place in the middle of the screen: the team logo, a title, a short
 * explanation, the fields, one error line and the buttons. The screen around it is dark, with a
 * question card on each side.
 * The login screen and the password screen only add their own fields and buttons.
 *
 * @author Waseem Abu Fanna (Zebra) – Iteration 3, US-11
 */
abstract class AdminFormPanel extends JPanel {

    private static final long serialVersionUID = 1L;
    private static final int COLUMN = MenuCard.COLUMN;
    /** The space above the title when the window is too low for the logo. */
    private static final int NO_LOGO = 26;
    /** Width of the fields when the screen does not give one, in a form with many rows. */
    private static final int FIELD_WIDTH = 260;
    private static final Font LABEL_FONT = UiTheme.BUTTON.deriveFont(14f);
    private static final String SHOW = "הצגה";
    private static final String HIDE = "הסתרה";

    /** true: each label is above its field; false: the label is next to the field, for many rows. */
    private final boolean stacked;
    private final JLabel heading = UiTheme.label(" ", UiTheme.TITLE, UiTheme.INK);
    private final JLabel subtitle = UiTheme.label(" ", UiTheme.BODY, UiTheme.MUTED);
    private final JPanel fields = new Block();
    private final JLabel error = UiTheme.label(" ", UiTheme.SMALL, UiTheme.ERROR);
    private final JPanel buttons = new Block();
    private final JPanel column = new JPanel();
    private final JPanel credits = MenuCard.credits();
    private final Box.Filler topGap = MenuCard.gap(104);
    private final Box.Filler headingGap = MenuCard.gap(10);
    private final Box.Filler stripeGap = MenuCard.gap(16);
    private final Box.Filler subtitleGap = MenuCard.gap(22);
    private final Box.Filler fieldsGap = MenuCard.gap(10);
    private final Box.Filler errorGap = MenuCard.gap(14);
    private final Box.Filler buttonGap = MenuCard.gap(10);
    private final Box.Filler bottomGap = MenuCard.gap(26);
    private final List<JPanel> rowPanels = new ArrayList<JPanel>();
    private final List<Box.Filler> rowGaps = new ArrayList<Box.Filler>();
    private final List<JButton> formButtons = new ArrayList<JButton>();
    private final List<JPasswordField> passwordFields = new ArrayList<JPasswordField>();
    private final List<JButton> showButtons = new ArrayList<JButton>();
    private char hiddenChar;
    private int rows;
    private int width = COLUMN;
    /** What the sizes of the form were last fitted to; they are fitted again only when it changes. */
    private String fitted = "";
    private int logo;
    private final transient MenuCard.Logo pawn = new MenuCard.Logo(this);
    private transient BufferedImage cache;
    private transient String cacheKey;

    protected AdminFormPanel(String title) {
        this(title, true);
    }

    /**
     * @param stacked false for a form with many rows: the label is then next to its field, and
     *                the form takes less height
     */
    protected AdminFormPanel(String title, boolean stacked) {
        super(new BorderLayout());
        this.stacked = stacked;
        setBackground(UiTheme.INK);

        heading.setText(title);
        heading.setFont(UiTheme.fitting(heading, UiTheme.TITLE, COLUMN));
        fields.setLayout(stacked ? new BoxLayout(fields, BoxLayout.Y_AXIS) : new GridBagLayout());
        buttons.setLayout(stacked ? new BoxLayout(buttons, BoxLayout.Y_AXIS) : new GridLayout(1, 0, 12, 0));
        column.setOpaque(false);
        column.setLayout(new BoxLayout(column, BoxLayout.Y_AXIS));

        // room for the logo: its upper half is above the card
        column.add(topGap);
        // a short form is in the middle of the height of the card
        column.add(Box.createVerticalGlue());
        stack(heading);
        column.add(headingGap);
        stack(new TitleStripe());
        column.add(stripeGap);
        stack(subtitle);
        column.add(subtitleGap);
        stack(fields);
        column.add(fieldsGap);
        stack(error);
        column.add(errorGap);
        stack(buttons);
        column.add(Box.createVerticalGlue());
        column.add(bottomGap);

        // the card is in the same place as on the home screen: in the middle, above the two lines
        // about the team
        JPanel holder = new JPanel(new GridBagLayout());
        holder.setOpaque(false);
        holder.add(column);
        add(holder, BorderLayout.CENTER);
        add(credits, BorderLayout.SOUTH);

        // a click on the logo makes it jump, as on the home screen
        MouseAdapter mouse = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                if (onLogo(e.getX(), e.getY())) {
                    pawn.jump();
                }
            }

            @Override
            public void mouseMoved(MouseEvent e) {
                setCursor(Cursor.getPredefinedCursor(
                        onLogo(e.getX(), e.getY()) ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
            }
        };
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
    }

    /** The body of the card, in the coordinates of this screen. */
    private Rectangle2D.Double card() {
        return MenuCard.body(SwingUtilities.convertRectangle(column.getParent(), column.getBounds(), this), logo);
    }

    private boolean onLogo(int x, int y) {
        Rectangle2D.Double card = card();
        return MenuCard.Logo.on(x, y, card.x + card.width / 2, card.y, logo);
    }

    private void stack(JComponent c) {
        c.setAlignmentX(Component.CENTER_ALIGNMENT);
        column.add(c);
    }

    private static void fix(JComponent c, int width, int height) {
        Dimension d = new Dimension(width, height);
        c.setPreferredSize(d);
        c.setMinimumSize(d);
        c.setMaximumSize(d);
    }

    /** A part of the form that keeps its own height when the card is higher than the form. */
    private static final class Block extends JPanel {

        private static final long serialVersionUID = 1L;

        Block() {
            setOpaque(false);
        }

        @Override
        public Dimension getMaximumSize() {
            return getPreferredSize();
        }
    }

    /**
     * Fits the form into the card of the home screen. The rows, the buttons and the spaces between
     * them get the largest sizes with which the form is not higher than that card, so the card is
     * the same rectangle on both screens. A form that is too long even with its smallest sizes makes
     * the card higher, and in a window that is too low for it the logo is left out.
     */
    private void fit() {
        int room = MenuCard.room(getHeight());
        int texts = heading.getPreferredSize().height + subtitle.getPreferredSize().height
                + error.getPreferredSize().height;
        String key = getHeight() + ":" + texts + ":" + rows + ":" + formButtons.size() + ":" + width;
        if (key.equals(fitted)) {
            return;
        }
        fitted = key;

        int frame = MenuCard.height(room);
        logo = MenuCard.logo(room);
        MenuCard.resize(topGap, MenuCard.top(room));
        double grow = room / 100.0;
        size(grow);
        while (grow > 0 && measure() > frame) {
            grow = Math.max(0, grow - 0.1);
            size(grow);
        }
        int height = measure();
        if (height > getHeight() - credits.getPreferredSize().height - 8) {
            logo = 0;
            MenuCard.resize(topGap, NO_LOGO);
            height = measure();
            // three passwords and a long text in the smallest window: a little smaller than usual
            for (double less = -0.2; less >= -1 && height > getHeight() - credits.getPreferredSize().height; less -= 0.2) {
                size(less);
                height = measure();
            }
        }
        column.setPreferredSize(new Dimension(width, logo > 0 ? Math.max(frame, height) : height));
        column.invalidate();
    }

    /** Sets the sizes of the rows, the buttons and the spaces; grow is 0 for small and 1 for the largest, and less than 0 only in a window that is too low. */
    private void size(double grow) {
        MenuCard.resize(headingGap, 10 + 4 * grow);
        MenuCard.resize(stripeGap, 16 + 4 * grow);
        MenuCard.resize(subtitleGap, (stacked ? 22 : 14) + 12 * grow);
        MenuCard.resize(fieldsGap, (stacked ? 10 : 6) + 2 * grow);
        MenuCard.resize(errorGap, (stacked ? 14 : 10) + 6 * grow);
        MenuCard.resize(buttonGap, 10 + 4 * grow);
        MenuCard.resize(bottomGap, 26 + 10 * grow);
        for (JPanel row : rowPanels) {
            fix(row, COLUMN, (int) Math.round(44 + 8 * grow));
        }
        for (Box.Filler g : rowGaps) {
            MenuCard.resize(g, 12 + 6 * grow);
        }
        for (int i = 0; i < formButtons.size(); i++) {
            if (stacked) {
                fix(formButtons.get(i), COLUMN, (int) Math.round(i == 0 ? 52 + 8 * grow : 46 + 6 * grow));
            } else {
                // next to each other, together as wide as the form
                int each = (width - 12 * (formButtons.size() - 1)) / formButtons.size();
                formButtons.get(i).setPreferredSize(new Dimension(each, (int) Math.round(48 + 6 * grow)));
            }
        }
    }

    /** @return the height that the form needs with its sizes of now */
    private int measure() {
        fields.invalidate();
        buttons.invalidate();
        column.invalidate();
        return column.getLayout().preferredLayoutSize(column).height;
    }

    /** The sizes of the form follow the height of the window, before the form is put in its place. */
    @Override
    public void doLayout() {
        fit();
        super.doLayout();
    }

    /**
     * Text that breaks into lines inside the width of the form, each line in the middle.
     * Swing counts 1.3 pixels for each unit of the width.
     */
    private String wrapped(String text) {
        return "<html><div style='width:" + (int) (width / 1.3) + "px;text-align:center'>" + text + "</div></html>";
    }

    /** Replaces the title of the form. */
    protected final void setHeading(String text) {
        heading.setText(text);
        heading.setFont(UiTheme.fitting(heading, UiTheme.TITLE, COLUMN));
        repaint();
    }

    /** Sets the explanation under the title. */
    protected final void setSubtitle(String text) {
        subtitle.setText(wrapped(text));
    }

    /** Adds one row: the label and its field. */
    protected final <T extends JComponent> T addField(String labelText, T field) {
        return addField(labelText, field, FIELD_WIDTH);
    }

    /**
     * Adds one row. In a form with many rows the field gets the given width; in a short form every
     * field is as wide as the form.
     */
    protected final <T extends JComponent> T addField(String labelText, T field, int fieldWidth) {
        field.setFont(UiTheme.BODY.deriveFont(16f));
        if (field instanceof JTextComponent) {
            FormStyle.field((JTextComponent) field);
        } else if (field instanceof JComboBox) {
            FormStyle.combo((JComboBox<?>) field);
        }
        JLabel label = UiTheme.label(labelText, stacked ? LABEL_FONT : UiTheme.BODY, UiTheme.TEXT);
        if (stacked) {
            // the label is above its field, and both start on the side where the text starts
            if (rows > 0) {
                Box.Filler between = MenuCard.gap(12);
                rowGaps.add(between);
                fields.add(start(between));
            }
            label.setBorder(BorderFactory.createEmptyBorder(0, 2, 0, 2));
            fields.add(start(label));
            fields.add(start(MenuCard.gap(5)));
            JPanel row = new JPanel(new BorderLayout());
            row.setOpaque(false);
            fix(row, COLUMN, 44);
            row.add(field, BorderLayout.CENTER);
            rowPanels.add(row);
            fields.add(start(row));
        } else {
            field.setPreferredSize(new Dimension(fieldWidth, 38));
            // when a few pixels are missing, GridBagLayout gives every field its minimum size
            field.setMinimumSize(new Dimension(fieldWidth, 30));
            GridBagConstraints c = new GridBagConstraints();
            c.anchor = GridBagConstraints.LINE_START;
            c.gridy = rows;
            c.gridx = 0;
            c.insets = new Insets(4, 0, 4, 12);
            fields.add(label, c);
            c.gridx = 1;
            c.insets = new Insets(4, 0, 4, 0);
            fields.add(field, c);
            // the card grows with its widest row
            width = Math.max(width, fields.getPreferredSize().width);
        }
        rows++;
        return field;
    }

    /** Puts a part of a short form on the side where the text starts. */
    private static JComponent start(JComponent c) {
        c.setAlignmentX(UiTheme.startAlignment());
        return c;
    }

    /**
     * Adds one password row. The password is typed in hidden characters (FR-61); the small eye
     * inside the field shows what was typed, and hides it again. In a form with several passwords
     * the eye of the first one shows and hides all of them together.
     */
    protected final JPasswordField addPasswordField(String labelText) {
        JPasswordField field = addField(labelText, new JPasswordField(18));
        hiddenChar = field.getEchoChar();
        JButton show = FormStyle.eye(field);
        // the eye has no text on the screen; the word is what a screen reader says
        show.setText(t(SHOW));
        show.setToolTipText(t(SHOW));
        show.addActionListener(e -> {
            boolean shown = !isShown(field);
            if (field == passwordFields.get(0)) {
                for (int i = 0; i < passwordFields.size(); i++) {
                    setShown(passwordFields.get(i), showButtons.get(i), shown);
                }
            } else {
                setShown(field, show, shown);
            }
        });
        passwordFields.add(field);
        showButtons.add(show);
        return field;
    }

    /** Hides every password of the screen again. Called whenever the screen is emptied. */
    protected final void hidePasswords() {
        for (int i = 0; i < passwordFields.size(); i++) {
            setShown(passwordFields.get(i), showButtons.get(i), false);
        }
    }

    /** @return true while the typed password of this field can be read on the screen */
    public static boolean isShown(JPasswordField field) {
        return field.getEchoChar() == 0;
    }

    private void setShown(JPasswordField field, JButton button, boolean shown) {
        field.setEchoChar(shown ? (char) 0 : hiddenChar);
        button.setText(t(shown ? HIDE : SHOW));
        button.setToolTipText(t(shown ? HIDE : SHOW));
        button.repaint();
    }

    /** @return the show buttons of the password rows, in the order of the rows */
    public List<JButton> getShowButtons() {
        return new ArrayList<JButton>(showButtons);
    }

    /**
     * Adds the buttons under the fields. In a short form they are one under the other, as wide as
     * the form and the first one higher; in a form with many rows they are next to each other.
     */
    protected final void addButtons(JButton... all) {
        for (JButton b : all) {
            if (stacked) {
                if (!formButtons.isEmpty()) {
                    buttons.add(buttonGap);
                }
                b.setAlignmentX(Component.CENTER_ALIGNMENT);
            }
            formButtons.add(b);
            buttons.add(b);
        }
    }

    /** Shows one error line under the fields. */
    public void showError(String message) {
        error.setText(wrapped(message));
    }

    /** Removes the error line. */
    public void clearError() {
        error.setText(" ");
    }

    /** @return true while an error line is shown */
    public boolean hasError() {
        return !" ".equals(error.getText());
    }

    /** @return the text of the error line, without markup; empty when there is none */
    public String getErrorText() {
        return hasError() ? error.getText().replaceAll("<[^>]+>", "") : "";
    }

    // ------------------------------------------------------------------ form

    /** The line of the four player colours under the title, as wide as the title. */
    private final class TitleStripe extends JComponent {

        private static final long serialVersionUID = 1L;
        private static final int THICK = 6;

        TitleStripe() {
            Dimension d = new Dimension(COLUMN, THICK);
            setPreferredSize(d);
            setMinimumSize(d);
            setMaximumSize(new Dimension(Short.MAX_VALUE, THICK));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            double line = Math.min(getWidth(), heading.getPreferredSize().width);
            ZebraArt.paintColourLine(g2, (getWidth() - line) / 2, 0, line, THICK,
                    getComponentOrientation().isLeftToRight());
            g2.dispose();
        }
    }

    // ------------------------------------------------------------------ picture

    /**
     * The dark background, the two question cards and the body of the card do not move, so they
     * are kept as an image, which is drawn again only when the window or the form changes its size.
     * The logo is drawn on top of it, and the title, the fields and the buttons are components over
     * all of it.
     */
    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) {
            return;
        }
        Rectangle2D.Double card = card();
        // the image has the pixels of the screen itself, so it stays sharp on a dense display
        double scale = Math.max(1, ((Graphics2D) g).getTransform().getScaleX());
        int pw = (int) Math.ceil(w * scale);
        int ph = (int) Math.ceil(h * scale);
        String key = pw + "x" + ph + ":" + card + ":" + logo;
        if (cache == null || !key.equals(cacheKey)) {
            cache = Picture.render(w, h, pw, ph, scale, card, logo);
            cacheKey = key;
        }
        g.drawImage(cache, 0, 0, w, h, null);
        if (logo > 0) {
            pawn.paint((Graphics2D) g, card.x + card.width / 2, card.y, logo);
        }
    }

    /** The drawings of the screen. */
    private static final class Picture {

        private static final double CARD_W = 300;
        private static final double CARD_H = 390;
        private static final Color BAR = new Color(0xDEDED6);

        private Picture() {
        }

        /**
         * @param form the body of the card of the form
         * @param logo the size of the logo, which is drawn later on the upper edge of the card; 0 when it is not shown
         */
        static BufferedImage render(int w, int h, int pw, int ph, double scale, Rectangle2D.Double form, int logo) {
            BufferedImage img = new BufferedImage(pw, ph, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = img.createGraphics();
            ZebraArt.smooth(g);
            g.scale(scale, scale);
            ZebraArt.paintDarkSide(g, w, h);

            // one question card in the middle of each side: an easy one and a hard one
            double sideWidth = form.x;
            double size = Math.max(110, Math.min(560, Math.min(h * 0.52, sideWidth * 0.8 * CARD_H / CARD_W)));
            double unit = size / CARD_H;
            double cy = form.y + form.height / 2;
            card(g, sideWidth / 2, cy, unit, -9, QuestionLevel.EASY, 1);
            card(g, (form.x + form.width + w) / 2, cy, unit, 8, QuestionLevel.HARD, 2);

            MenuCard.paintBody(g, form, logo);
            g.dispose();
            return img;
        }

        /**
         * One question card with its middle at (x, y): the question mark in the colour of the
         * level, two lines of text and four answers, one of them marked as the correct one.
         */
        private static void card(Graphics2D base, double x, double y, double unit, double turn, QuestionLevel level,
                                 int correct) {
            Graphics2D g = (Graphics2D) base.create();
            g.translate(x, y);
            g.rotate(Math.toRadians(turn));
            g.scale(unit, unit);
            g.translate(-CARD_W / 2, -CARD_H / 2);
            for (int i = 10; i >= 1; i--) {
                double grow = i * 2.2;
                g.setColor(new Color(0, 0, 0, 13));
                g.fill(new RoundRectangle2D.Double(-grow, -grow + 18, CARD_W + 2 * grow, CARD_H + 2 * grow,
                        44 + 2 * grow, 44 + 2 * grow));
            }
            g.setColor(UiTheme.BOARD_BG);
            g.fill(new RoundRectangle2D.Double(0, 0, CARD_W, CARD_H, 44, 44));

            Color colour = UiTheme.question(level);
            g.setColor(colour);
            g.fill(new RoundRectangle2D.Double(26, 26, 66, 66, 22, 22));
            g.setColor(UiTheme.INK);
            g.setFont(UiTheme.DISPLAY.deriveFont(42f));
            FontMetrics fm = g.getFontMetrics();
            g.drawString("?", (float) (59 - fm.stringWidth("?") / 2.0), (float) (59 - fm.getHeight() / 2.0 + fm.getAscent()));

            g.setColor(BAR);
            g.fill(new RoundRectangle2D.Double(110, 40, 164, 14, 14, 14));
            g.fill(new RoundRectangle2D.Double(110, 66, 110, 14, 14, 14));

            for (int i = 0; i < 4; i++) {
                double top = 122 + i * 62;
                boolean right = i == correct;
                g.setColor(right ? colour : UiTheme.BACKGROUND);
                g.fill(new RoundRectangle2D.Double(26, top, CARD_W - 52, 48, 20, 20));
                g.setColor(right ? UiTheme.INK : UiTheme.PAPER);
                g.fill(new Ellipse2D.Double(40, top + 12, 24, 24));
                if (right) {
                    Path2D.Double check = new Path2D.Double();
                    check.moveTo(46.5, top + 24.5);
                    check.lineTo(50.5, top + 28.5);
                    check.lineTo(57.5, top + 20);
                    g.setColor(UiTheme.PAPER);
                    g.setStroke(new BasicStroke(2.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                    g.draw(check);
                }
                g.setColor(right ? new Color(18, 18, 18, 110) : BAR);
                g.fill(new RoundRectangle2D.Double(78, top + 18, i % 2 == 0 ? 150 : 110, 12, 12, 12));
            }
            g.dispose();
        }
    }
}
