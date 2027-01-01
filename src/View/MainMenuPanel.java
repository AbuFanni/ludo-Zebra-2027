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
import java.awt.GridBagLayout;
import java.awt.Shape;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.Random;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ButtonModel;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

import Model.PlayerColor;

/**
 * מסך הפתיחה: משחק חדש, היסטוריית משחקים, ניהול שאלות ויציאה (FR-01).
 * <p>
 * The menu is a card in the middle of the screen: the team logo, the name of the game and the
 * five buttons. The screen around it is dark, with a small Ludo board on one side, and two dice
 * and four pawns on the other. Everything is drawn in code, with no image files. A click on the
 * dice rolls them, and a click on the logo makes it jump.
 *
 * @author Nour Eldin Khatib (Zebra) – Iteration 1, SDP table 2
 * @author Waseem Abu Fanna (Zebra) – Iteration 3, the new layout of the screen
 */
public class MainMenuPanel extends JPanel {

    private static final long serialVersionUID = 1L;
    /** Width of the buttons and of the name above them. */
    private static final int COLUMN = MenuCard.COLUMN;
    private static final String NAME = "Ludo Zebra";
    private static final int ROLL_MILLIS = 650;
    /** While the dice roll, their faces change this often. */
    private static final int FACE_MILLIS = 70;
    private static final double[] DIE_TURN = {12, -10};

    private final JButton newGameButton = new MenuButton(t("משחק חדש"), MenuButton.Kind.PRIMARY, MenuButton.Glyph.PLAY);
    private final JButton historyButton =
            new MenuButton(t("היסטוריית משחקים"), MenuButton.Kind.SECONDARY, MenuButton.Glyph.CLOCK);
    private final JButton questionsButton =
            new MenuButton(t("ניהול שאלות"), MenuButton.Kind.SECONDARY, MenuButton.Glyph.QUESTION);
    private final JButton settingsButton =
            new MenuButton(t("הגדרות"), MenuButton.Kind.SECONDARY, MenuButton.Glyph.SLIDERS);
    private final JButton exitButton = new MenuButton(t("יציאה"), MenuButton.Kind.EXIT, MenuButton.Glyph.NONE);
    private final JLabel name = UiTheme.label(NAME, nameFont(), UiTheme.INK);
    private final JPanel column = new JPanel();
    private final Box.Filler topGap = MenuCard.gap(104);
    private final Box.Filler nameGap = MenuCard.gap(8);
    private final Box.Filler stripeGap = MenuCard.gap(14);
    private final Box.Filler taglineGap = MenuCard.gap(22);
    private final Box.Filler[] buttonGaps = {MenuCard.gap(8), MenuCard.gap(8), MenuCard.gap(8), MenuCard.gap(8)};
    private final Box.Filler bottomGap = MenuCard.gap(20);
    /** How much of the way from the smallest sizes to the largest the menu has now, in percent. */
    private int room = -1;
    private int logo;

    private final Random random = new Random();
    private final int[] faces = {5, 3};
    private transient BufferedImage cache;
    private transient String cacheKey;
    private transient Timer timer;
    private final transient MenuCard.Logo pawn = new MenuCard.Logo(this);
    private long rollStart = -1;
    private long lastFace;
    private transient Runnable diceListener = () -> { };
    private transient Runnable logoListener = () -> { };

    public MainMenuPanel() {
        super(new BorderLayout());
        setBackground(UiTheme.INK);

        column.setOpaque(false);
        column.setLayout(new BoxLayout(column, BoxLayout.Y_AXIS));
        // room for the logo: its upper half is above the card
        column.add(topGap);
        stack(column, name, 0);
        column.add(nameGap);
        stack(column, new ColourStripe(), 0);
        column.add(stripeGap);
        JLabel tagline = UiTheme.label(t("לודו עם שאלות בהנדסת תוכנה"), UiTheme.SUBTITLE.deriveFont(18f), UiTheme.LINE);
        tagline.setFont(UiTheme.fitting(tagline, tagline.getFont(), COLUMN));
        stack(column, tagline, 0);
        column.add(taglineGap);
        JButton[] wide = {newGameButton, historyButton, questionsButton, settingsButton};
        for (int i = 0; i < wide.length; i++) {
            stack(column, wide[i], 0);
            column.add(buttonGaps[i]);
        }
        stack(column, exitButton, 0);
        column.add(bottomGap);
        fit();

        // the card is in the middle of the screen, and the two lines about the team are at the bottom
        JPanel holder = new JPanel(new GridBagLayout());
        holder.setOpaque(false);
        holder.add(column);

        add(holder, BorderLayout.CENTER);
        add(MenuCard.credits(), BorderLayout.SOUTH);

        MouseAdapter mouse = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                if (onDice(e.getX(), e.getY())) {
                    roll();
                    diceListener.run();
                } else if (onLogo(e.getX(), e.getY())) {
                    pawn.jump();
                    logoListener.run();
                }
            }

            @Override
            public void mouseMoved(MouseEvent e) {
                boolean hot = onDice(e.getX(), e.getY()) || onLogo(e.getX(), e.getY());
                setCursor(Cursor.getPredefinedCursor(hot ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
            }
        };
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
    }

    private static void stack(JPanel column, JComponent c, int gapAfter) {
        c.setAlignmentX(Component.CENTER_ALIGNMENT);
        column.add(c);
        if (gapAfter > 0) {
            column.add(Box.createVerticalStrut(gapAfter));
        }
    }

    /**
     * Gives the menu the height of its card, which suits the window: about two thirds of it. In a
     * low window the logo, the buttons and the spaces between them have their smallest sizes, so
     * that everything is seen, and in a high window they grow.
     */
    private void fit() {
        int wanted = MenuCard.room(getHeight());
        if (wanted == room) {
            return;
        }
        room = wanted;
        double k = room / 100.0;
        logo = MenuCard.logo(room);
        MenuCard.resize(topGap, MenuCard.top(room));
        MenuCard.resize(nameGap, 8 + 6 * k);
        MenuCard.resize(stripeGap, 14 + 8 * k);
        MenuCard.resize(taglineGap, 14 + 20 * k);
        for (JButton b : new JButton[]{newGameButton, historyButton, questionsButton, settingsButton}) {
            fix(b, COLUMN, (int) Math.round(50 + 12 * k));
            b.setFont(UiTheme.BUTTON.deriveFont((float) (19 + 3 * k)));
        }
        for (Box.Filler g : buttonGaps) {
            MenuCard.resize(g, 8 + 5 * k);
        }
        fix(exitButton, COLUMN, (int) Math.round(40 + 10 * k));
        MenuCard.resize(bottomGap, 14 + 16 * k);
        column.invalidate();
        // the card has the same height on every screen that uses it, unless the letters of this computer
        // are so high that the last button would stand on its edge
        int needed = column.getLayout().preferredLayoutSize(column).height;
        column.setPreferredSize(new Dimension(COLUMN, Math.max(MenuCard.height(room), needed)));
        column.invalidate();
    }

    /** The sizes of the menu follow the height of the window, before the menu is put in its place. */
    @Override
    public void doLayout() {
        fit();
        super.doLayout();
    }

    private static void fix(JComponent c, int width, int height) {
        Dimension d = new Dimension(width, height);
        c.setPreferredSize(d);
        c.setMinimumSize(d);
        c.setMaximumSize(d);
    }

    /**
     * The font of the name, in the size that makes the name as wide as the buttons under it. The
     * heavy font is wider on some systems, so the size is measured and not fixed.
     */
    private Font nameFont() {
        Font base = UiTheme.DISPLAY.deriveFont(60f);
        double width = Math.max(1, getFontMetrics(base).stringWidth(NAME));
        Font f = base.deriveFont((float) Math.max(40, Math.min(74, 60.0 * COLUMN / width)));
        while (f.getSize2D() > 40 && getFontMetrics(f).stringWidth(NAME) > COLUMN) {
            f = f.deriveFont(f.getSize2D() - 0.5f);
        }
        return f;
    }

    public JButton getNewGameButton() {
        return newGameButton;
    }

    public JButton getHistoryButton() {
        return historyButton;
    }

    public JButton getQuestionsButton() {
        return questionsButton;
    }

    public JButton getSettingsButton() {
        return settingsButton;
    }

    public JButton getExitButton() {
        return exitButton;
    }

    /** @param listener is called when the player rolls the dice of the menu */
    public void setDiceListener(Runnable listener) {
        diceListener = listener;
    }

    /** @param listener is called when the player makes the logo jump */
    public void setLogoListener(Runnable listener) {
        logoListener = listener;
    }

    // ------------------------------------------------------------------ places

    /** The body of the card, in the coordinates of this screen: the menu with a margin on each side. */
    private Rectangle2D.Double card() {
        return MenuCard.body(SwingUtilities.convertRectangle(column.getParent(), column.getBounds(), this), logo);
    }

    /** The side of the board; the dice and the pawns are sized from it too. */
    private double side() {
        return Math.max(120, Math.min(560, Math.min(card().x * 0.8, getHeight() * 0.5)));
    }

    /** The height of the middle of the pictures: the middle of the card with its logo. */
    private double midY() {
        Rectangle2D.Double c = card();
        return c.y + c.height / 2 - logo / 4.0;
    }

    /** The middle of the side of the board. */
    private double boardX() {
        return card().x / 2;
    }

    /** The middle of the side of the dice and the pawns. */
    private double diceX() {
        Rectangle2D.Double c = card();
        return (c.x + c.width + getWidth()) / 2;
    }

    private double dieSize() {
        return side() * 0.3;
    }

    private double dieX(int i) {
        return diceX() + (i == 0 ? -0.19 : 0.17) * side();
    }

    private double dieY(int i) {
        return midY() - (i == 0 ? 0.31 : 0.19) * side();
    }

    private double logoX() {
        Rectangle2D.Double c = card();
        return c.x + c.width / 2;
    }

    private double logoY() {
        return card().y;
    }

    private boolean onDice(int x, int y) {
        double reach = dieSize() * 0.75;
        return Math.hypot(x - dieX(0), y - dieY(0)) <= reach || Math.hypot(x - dieX(1), y - dieY(1)) <= reach;
    }

    private boolean onLogo(int x, int y) {
        return MenuCard.Logo.on(x, y, logoX(), logoY(), logo);
    }

    // ------------------------------------------------------------------ moves

    /** Rolls the two dice: they jump and turn for a moment, and stop on two new faces. */
    private void roll() {
        newFaces();
        if (SurpriseDialog.animate) {
            rollStart = System.currentTimeMillis();
            lastFace = rollStart;
            run();
        }
        repaint();
    }

    private void newFaces() {
        faces[0] = 1 + random.nextInt(6);
        faces[1] = 1 + random.nextInt(6);
    }

    private void run() {
        if (timer == null) {
            timer = new Timer(16, e -> tick());
        }
        if (!timer.isRunning()) {
            timer.start();
        }
    }

    private void tick() {
        long now = System.currentTimeMillis();
        if (rollStart >= 0) {
            if (now - rollStart >= ROLL_MILLIS) {
                rollStart = -1;
            } else if (now - lastFace >= FACE_MILLIS) {
                newFaces();
                lastFace = now;
            }
        }
        if (rollStart < 0) {
            timer.stop();
        }
        repaint();
    }

    /** @return how far an action that started at start has got, from 0 to 1; 1 when it is not running */
    private static double progress(long start, int millis) {
        return start < 0 ? 1 : Math.min(1, (System.currentTimeMillis() - start) / (double) millis);
    }

    /**
     * The dark background, the board, the pawns and the body of the card do not move, so they are
     * kept as an image, which is drawn again only when the size of the window changes. The dice and
     * the logo are drawn on top of it, and the name and the buttons are components over all of it.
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
        double s = side();
        // the image has the pixels of the screen itself, so it stays sharp on a dense display
        double scale = Math.max(1, ((Graphics2D) g).getTransform().getScaleX());
        int pw = (int) Math.ceil(w * scale);
        int ph = (int) Math.ceil(h * scale);
        String key = pw + "x" + ph + ":" + card.x + ":" + card.y + ":" + card.height;
        if (cache == null || !key.equals(cacheKey)) {
            cache = Picture.render(w, h, pw, ph, scale, s, boardX(), diceX(), midY(), card, logo);
            cacheKey = key;
        }
        g.drawImage(cache, 0, 0, w, h, null);

        Graphics2D g2 = (Graphics2D) g.create();
        ZebraArt.smooth(g2);
        double t = progress(rollStart, ROLL_MILLIS);
        double die = dieSize();
        for (int i = 0; i < 2; i++) {
            // a rolling die goes up and comes down, and turns once while it slows down
            double up = Math.sin(Math.PI * t) * die * 0.45;
            double turn = (1 - t) * (1 - t) * 360 * (i == 0 ? 1 : -1);
            Picture.paintDie(g2, dieX(i), dieY(i) - up, die, DIE_TURN[i] + turn,
                    i == 0 ? UiTheme.PAPER : UiTheme.ACCENT, faces[i]);
        }

        pawn.paint(g2, logoX(), logoY(), logo);
        g2.dispose();
    }

    // ------------------------------------------------------------------ menu

    /** A line of the four player colours, under the name of the game and as wide as it. */
    private final class ColourStripe extends JComponent {

        private static final long serialVersionUID = 1L;
        private static final int THICK = 7;

        ColourStripe() {
            fix(this, COLUMN, THICK);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            double line = Math.min(getWidth(), name.getPreferredSize().width);
            ZebraArt.paintColourLine(g2, (getWidth() - line) / 2, 0, line, THICK,
                    getComponentOrientation().isLeftToRight());
            g2.dispose();
        }
    }

    /**
     * A button of the menu, drawn in code: a rounded row with a small icon, the text and an arrow.
     * The exit button is only red text, with a pale red background when the mouse is over it.
     */
    private static final class MenuButton extends JButton {

        private static final long serialVersionUID = 1L;

        enum Kind { PRIMARY, SECONDARY, EXIT }

        enum Glyph { PLAY, CLOCK, QUESTION, SLIDERS, NONE }

        private static final int ARC = 18;
        /** The size of the icon tile that the icons were drawn for. */
        private static final int TILE = 42;
        private static final int PAD = 12;
        private static final Color SOFT_LINE = new Color(0xD5D5CD);
        private static final Color EXIT_OVER = UiTheme.mix(UiTheme.ERROR, UiTheme.BACKGROUND, 0.12);

        private final Kind kind;
        private final Glyph glyph;

        MenuButton(String text, Kind kind, Glyph glyph) {
            super(text);
            this.kind = kind;
            this.glyph = glyph;
            setFont(kind == Kind.EXIT ? UiTheme.BUTTON : UiTheme.BUTTON.deriveFont(19f));
            setFocusPainted(false);
            setContentAreaFilled(false);
            setBorderPainted(false);
            setOpaque(false);
            setRolloverEnabled(true);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            ZebraArt.smooth(g2);
            ButtonModel m = getModel();
            double w = getWidth();
            double h = getHeight();
            boolean over = m.isRollover();
            boolean pressed = m.isPressed();
            RoundRectangle2D.Double shape = new RoundRectangle2D.Double(1.5, 1.5, w - 3, h - 3, ARC, ARC);

            Color text;
            switch (kind) {
                case PRIMARY:
                    g2.setColor(pressed ? Color.BLACK : over ? new Color(0x2B2B2B) : UiTheme.INK);
                    g2.fill(shape);
                    text = UiTheme.PAPER;
                    break;
                case SECONDARY:
                    g2.setColor(pressed ? new Color(0xE9E9E3) : UiTheme.PAPER);
                    g2.fill(shape);
                    g2.setColor(over ? UiTheme.INK : SOFT_LINE);
                    g2.setStroke(new BasicStroke(over ? 1.6f : 1.2f));
                    g2.draw(shape);
                    text = UiTheme.INK;
                    break;
                case EXIT:
                default:
                    if (over || pressed) {
                        g2.setColor(EXIT_OVER);
                        g2.fill(shape);
                    }
                    text = UiTheme.ERROR;
                    break;
            }
            if (isFocusOwner()) {
                g2.setColor(UiTheme.ACCENT);
                g2.setStroke(new BasicStroke(2.5f));
                g2.draw(new RoundRectangle2D.Double(1, 1, w - 2, h - 2, ARC + 2, ARC + 2));
            }

            g2.setFont(getFont());
            FontMetrics fm = g2.getFontMetrics();
            int textWidth = fm.stringWidth(getText());
            float baseline = (float) ((h - fm.getHeight()) / 2.0 + fm.getAscent());
            g2.setColor(text);
            if (kind == Kind.EXIT) {
                g2.drawString(getText(), (float) ((w - textWidth) / 2.0), baseline);
                g2.dispose();
                return;
            }

            boolean ltr = getComponentOrientation().isLeftToRight();
            // the icon grows with the height of the button
            double tile = Math.max(40, Math.min(54, h - 22));
            double tileX = ltr ? PAD : w - PAD - tile;
            double tileY = (h - tile) / 2.0;
            g2.drawString(getText(), (float) (ltr ? tileX + tile + 16 : tileX - 16 - textWidth), baseline);

            // the arrow, on the side where the text ends, pointing to that side
            double ax = ltr ? w - 26 : 26;
            double dir = ltr ? 1 : -1;
            Path2D.Double arrow = new Path2D.Double();
            arrow.moveTo(ax - 3.5 * dir, h / 2 - 7);
            arrow.lineTo(ax + 3.5 * dir, h / 2);
            arrow.lineTo(ax - 3.5 * dir, h / 2 + 7);
            g2.setColor(kind == Kind.PRIMARY ? UiTheme.PAPER : UiTheme.MUTED);
            g2.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.draw(arrow);

            g2.setColor(kind == Kind.PRIMARY ? UiTheme.ACCENT : UiTheme.BACKGROUND);
            g2.fill(new RoundRectangle2D.Double(tileX, tileY, tile, tile, tile * 0.52, tile * 0.52));
            double glyph = tile / TILE;
            g2.translate(tileX + (tile - 24 * glyph) / 2.0, tileY + (tile - 24 * glyph) / 2.0);
            g2.scale(glyph, glyph);
            paintGlyph(g2);
            g2.dispose();
        }

        /** The icon, in a box of 24 by 24. */
        private void paintGlyph(Graphics2D g) {
            g.setColor(UiTheme.INK);
            g.setStroke(new BasicStroke(2.1f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            switch (glyph) {
                case PLAY:
                    Path2D.Double play = new Path2D.Double();
                    play.moveTo(8.5, 5.5);
                    play.lineTo(8.5, 18.5);
                    play.lineTo(19, 12);
                    play.closePath();
                    g.fill(play);
                    g.draw(play);
                    break;
                case CLOCK:
                    g.draw(new Ellipse2D.Double(3.5, 3.5, 17, 17));
                    Path2D.Double hands = new Path2D.Double();
                    hands.moveTo(12, 7.5);
                    hands.lineTo(12, 12);
                    hands.lineTo(15, 14);
                    g.draw(hands);
                    break;
                case QUESTION:
                    g.draw(new RoundRectangle2D.Double(3.5, 3.5, 17, 17, 9, 9));
                    g.setFont(UiTheme.BUTTON.deriveFont(13.5f));
                    FontMetrics fm = g.getFontMetrics();
                    g.drawString("?", (float) (12 - fm.stringWidth("?") / 2.0),
                            (float) (12 - fm.getHeight() / 2.0 + fm.getAscent()));
                    break;
                case SLIDERS:
                    double[] knobs = {15.5, 8.5, 13};
                    for (int i = 0; i < knobs.length; i++) {
                        double y = 5.5 + 6.5 * i;
                        g.draw(new Line2D.Double(4, y, 20, y));
                        g.fill(new Ellipse2D.Double(knobs[i] - 2.8, y - 2.8, 5.6, 5.6));
                    }
                    break;
                case NONE:
                default:
                    break;
            }
        }
    }

    // ------------------------------------------------------------------ picture

    /** The drawings of the screen. */
    private static final class Picture {

        private Picture() {
        }

        /**
         * The part of the screen that does not move: the dark background, the board, the four
         * pawns and the body of the card.
         *
         * @param s      the side of the board
         * @param boardX the middle of the board
         * @param diceX  the middle of the side of the dice, where the pawns stand under them
         * @param cy     the height of the middle of the pictures
         * @param logo   the size of the logo, which sits on the upper edge of the card
         */
        static BufferedImage render(int w, int h, int pw, int ph, double scale, double s, double boardX,
                                    double diceX, double cy, Rectangle2D.Double card, int logo) {
            BufferedImage img = new BufferedImage(pw, ph, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = img.createGraphics();
            ZebraArt.smooth(g);
            g.scale(scale, scale);
            ZebraArt.paintDarkSide(g, w, h);

            Graphics2D b = (Graphics2D) g.create();
            b.translate(boardX, cy);
            b.rotate(Math.toRadians(-8));
            for (int i = 10; i >= 1; i--) {
                double grow = i * s * 0.008;
                b.setColor(new Color(0, 0, 0, 14));
                b.fill(new RoundRectangle2D.Double(-s / 2 - grow, -s / 2 - grow + s * 0.07, s + 2 * grow,
                        s + 2 * grow, s * 0.15 + 2 * grow, s * 0.15 + 2 * grow));
            }
            b.setColor(UiTheme.BOARD_BG);
            b.fill(new RoundRectangle2D.Double(-s / 2, -s / 2, s, s, s * 0.15, s * 0.15));
            double pad = s * 0.037;
            b.translate(-s / 2 + pad, -s / 2 + pad);
            b.scale((s - 2 * pad) / 300.0, (s - 2 * pad) / 300.0);
            paintBoard(b);
            b.dispose();

            // one pawn of each colour, standing in a row under the dice, each turned a little
            PlayerColor[] colours = {PlayerColor.RED, PlayerColor.GREEN, PlayerColor.YELLOW, PlayerColor.BLUE};
            double[] turns = {-7, 4, -3, 8};
            double pawn = s * 0.3;
            for (int i = 0; i < colours.length; i++) {
                double mid = diceX + (i - 1.5) * 0.25 * s;
                double foot = cy + 0.45 * s;
                Graphics2D p = (Graphics2D) g.create();
                p.rotate(Math.toRadians(turns[i]), mid, foot);
                Shape shape = ZebraArt.pawn(mid - 0.39 * pawn, foot - pawn, pawn);
                Color colour = UiTheme.toAwt(colours[i]);
                p.setColor(colour);
                p.fill(shape);
                p.setColor(UiTheme.mix(colour, Color.BLACK, 0.55));
                p.setStroke(new BasicStroke((float) Math.max(1.2, pawn * 0.03), BasicStroke.CAP_ROUND,
                        BasicStroke.JOIN_ROUND));
                p.draw(shape);
                p.dispose();
            }

            MenuCard.paintBody(g, card, logo);
            g.dispose();
            return img;
        }

        /** A small Ludo board in a square of 300 by 300: 15 squares of 20 on each side. */
        private static void paintBoard(Graphics2D g) {
            Color red = UiTheme.toAwt(PlayerColor.RED);
            Color green = UiTheme.toAwt(PlayerColor.GREEN);
            Color yellow = UiTheme.toAwt(PlayerColor.YELLOW);
            Color blue = UiTheme.toAwt(PlayerColor.BLUE);

            g.setColor(UiTheme.PAPER);
            g.fill(new Rectangle2D.Double(120, 0, 60, 300));
            g.fill(new Rectangle2D.Double(0, 120, 300, 60));

            // the home path of each colour, and its first square on the track
            g.setColor(yellow);
            g.fill(new Rectangle2D.Double(140, 20, 20, 100));
            g.fill(new Rectangle2D.Double(160, 20, 20, 20));
            g.setColor(blue);
            g.fill(new Rectangle2D.Double(180, 140, 100, 20));
            g.fill(new Rectangle2D.Double(260, 160, 20, 20));
            g.setColor(red);
            g.fill(new Rectangle2D.Double(140, 180, 20, 100));
            g.fill(new Rectangle2D.Double(120, 260, 20, 20));
            g.setColor(green);
            g.fill(new Rectangle2D.Double(20, 140, 100, 20));
            g.fill(new Rectangle2D.Double(20, 120, 20, 20));

            g.setColor(new Color(18, 18, 18, 60));
            g.setStroke(new BasicStroke(0.8f));
            for (int i = 0; i <= 15; i++) {
                double p = i * 20;
                boolean middle = p >= 120 && p <= 180;
                g.draw(new Line2D.Double(p, middle ? 0 : 120, p, middle ? 300 : 180));
                g.draw(new Line2D.Double(middle ? 0 : 120, p, middle ? 300 : 180, p));
            }

            triangle(g, yellow, 120, 120, 180, 120);
            triangle(g, blue, 180, 120, 180, 180);
            triangle(g, red, 180, 180, 120, 180);
            triangle(g, green, 120, 180, 120, 120);

            yard(g, green, 0, 0);
            yard(g, yellow, 180, 0);
            yard(g, red, 0, 180);
            yard(g, blue, 180, 180);
        }

        /** One of the four triangles of the centre: two corners of the centre square and its middle. */
        private static void triangle(Graphics2D g, Color colour, double x1, double y1, double x2, double y2) {
            Path2D.Double t = new Path2D.Double();
            t.moveTo(x1, y1);
            t.lineTo(x2, y2);
            t.lineTo(150, 150);
            t.closePath();
            g.setColor(colour);
            g.fill(t);
        }

        /** The corner of one player, with the four pawns in it. */
        private static void yard(Graphics2D g, Color colour, double x, double y) {
            g.setColor(colour);
            g.fill(new RoundRectangle2D.Double(x, y, 120, 120, 28, 28));
            g.setColor(UiTheme.PAPER);
            g.fill(new RoundRectangle2D.Double(x + 24, y + 24, 72, 72, 24, 24));
            g.setStroke(new BasicStroke(2f));
            for (int i = 0; i < 4; i++) {
                Ellipse2D.Double pawn = new Ellipse2D.Double(x + 34 + (i % 2) * 30, y + 34 + (i / 2) * 30, 22, 22);
                g.setColor(colour);
                g.fill(pawn);
                g.setColor(UiTheme.INK);
                g.draw(pawn);
            }
        }

        /** A die that shows 1 to 6 points, turned by some degrees around its middle. */
        static void paintDie(Graphics2D g, double cx, double cy, double size, double degrees,
                                     Color colour, int points) {
            AffineTransform old = g.getTransform();
            g.translate(cx, cy);
            g.rotate(Math.toRadians(degrees));
            g.setColor(colour);
            g.fill(new RoundRectangle2D.Double(-size / 2, -size / 2, size, size, size * 0.43, size * 0.43));
            g.setColor(UiTheme.INK);
            double r = size * 0.09;
            double far = size * 0.22;
            // the places of the points: the middle for an odd number, then pairs of opposite corners
            // and, for 6, the two sides
            double[][] pairs = {{-far, -far}, {far, far}, {far, -far}, {-far, far}, {-far, 0}, {far, 0}};
            if (points % 2 == 1) {
                g.fill(new Ellipse2D.Double(-r, -r, 2 * r, 2 * r));
            }
            for (int i = 0; i < points - points % 2; i++) {
                g.fill(new Ellipse2D.Double(pairs[i][0] - r, pairs[i][1] - r, 2 * r, 2 * r));
            }
            g.setTransform(old);
        }
    }
}
