package View;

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
import java.awt.Insets;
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
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ButtonModel;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.Timer;

import Model.PlayerColor;

/**
 * מסך הפתיחה: משחק חדש, היסטוריית משחקים, ניהול שאלות ויציאה (FR-01).
 * <p>
 * The menu is on the side where the text starts. The other side is a dark panel with a small Ludo
 * board, two dice and the team logo. Everything on the screen is drawn in code, with no image files.
 * A click on the dice rolls them, and a click on the logo makes it jump.
 *
 * @author Nour Eldin Khatib (Zebra) – Iteration 1, SDP table 2
 * @author Waseem Abu Fanna (Zebra) – Iteration 3, the new layout of the screen
 */
public class MainMenuPanel extends JPanel {

    private static final long serialVersionUID = 1L;
    /** Width of the buttons and of the text above and under them. */
    private static final int COLUMN = 374;
    private static final String NAME = "Ludo Zebra";

    private final JButton newGameButton = new MenuButton("משחק חדש", MenuButton.Kind.PRIMARY, MenuButton.Glyph.PLAY);
    private final JButton historyButton =
            new MenuButton("היסטוריית משחקים", MenuButton.Kind.SECONDARY, MenuButton.Glyph.CLOCK);
    private final JButton questionsButton =
            new MenuButton("ניהול שאלות", MenuButton.Kind.SECONDARY, MenuButton.Glyph.QUESTION);
    private final JButton exitButton = new MenuButton("יציאה", MenuButton.Kind.EXIT, MenuButton.Glyph.NONE);

    public MainMenuPanel() {
        super(new BorderLayout());
        setBackground(UiTheme.BACKGROUND);

        JPanel menu = new JPanel(new BorderLayout());
        menu.setBackground(UiTheme.BACKGROUND);
        menu.setPreferredSize(new Dimension(COLUMN + 96, 600));
        menu.setBorder(BorderFactory.createEmptyBorder(0, 48, 28, 48));

        JPanel column = new JPanel();
        column.setOpaque(false);
        column.setLayout(new BoxLayout(column, BoxLayout.Y_AXIS));

        stack(column, UiTheme.label(NAME, nameFont(), UiTheme.INK), 10);
        stack(column, new ColourStripe(), 18);
        stack(column, UiTheme.label("לודו עם שאלות בהנדסת תוכנה", UiTheme.SUBTITLE.deriveFont(19f), UiTheme.LINE), 36);

        for (JButton b : new JButton[]{newGameButton, historyButton, questionsButton}) {
            fix(b, COLUMN, 66);
            stack(column, b, 12);
        }
        fix(exitButton, COLUMN, 44);
        stack(column, exitButton, 0);

        // the menu starts near the top, a little lower in a higher window, and the two lines about
        // the team stay at the bottom
        JPanel middle = new JPanel(new BorderLayout()) {
            private static final long serialVersionUID = 1L;

            @Override
            public Insets getInsets() {
                return new Insets(Math.max(28, Math.min(88, (int) Math.round(getHeight() * 0.11))), 0, 0, 0);
            }
        };
        middle.setOpaque(false);
        middle.add(column, BorderLayout.NORTH);

        JPanel credits = new JPanel();
        credits.setOpaque(false);
        credits.setLayout(new BoxLayout(credits, BoxLayout.Y_AXIS));
        stack(credits, UiTheme.label("נבנה על ידי צוות Zebra", UiTheme.SMALL, UiTheme.MUTED), 3);
        stack(credits, UiTheme.label("הנדסת תוכנה ואבטחת איכות · אוניברסיטת חיפה", UiTheme.SMALL, UiTheme.MUTED), 0);

        menu.add(middle, BorderLayout.CENTER);
        menu.add(credits, BorderLayout.SOUTH);

        add(menu, BorderLayout.LINE_START);
        add(new BoardHero(), BorderLayout.CENTER);
    }

    private static void stack(JPanel column, JComponent c, int gapAfter) {
        c.setAlignmentX(Component.RIGHT_ALIGNMENT);
        column.add(c);
        if (gapAfter > 0) {
            column.add(Box.createVerticalStrut(gapAfter));
        }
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

    public JButton getExitButton() {
        return exitButton;
    }

    private static Color[] playerColours() {
        return new Color[]{UiTheme.toAwt(PlayerColor.RED), UiTheme.toAwt(PlayerColor.GREEN),
            UiTheme.toAwt(PlayerColor.YELLOW), UiTheme.toAwt(PlayerColor.BLUE)};
    }

    // ------------------------------------------------------------------ menu

    /** A line of the four player colours, under the name of the game and as wide as it. */
    private static final class ColourStripe extends JComponent {

        private static final long serialVersionUID = 1L;
        private static final int GAP = 6;
        private static final int THICK = 7;

        ColourStripe() {
            fix(this, COLUMN, THICK);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            ZebraArt.smooth(g2);
            Color[] colours = playerColours();
            double part = (getWidth() - (colours.length - 1) * GAP) / (double) colours.length;
            boolean ltr = getComponentOrientation().isLeftToRight();
            for (int i = 0; i < colours.length; i++) {
                // the first colour is on the side where the text starts
                double x = ltr ? i * (part + GAP) : getWidth() - part - i * (part + GAP);
                g2.setColor(colours[i]);
                g2.fill(new RoundRectangle2D.Double(x, 0, part, THICK, THICK, THICK));
            }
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

        enum Glyph { PLAY, CLOCK, QUESTION, NONE }

        private static final int ARC = 18;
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
            double tileX = ltr ? PAD : w - PAD - TILE;
            double tileY = (h - TILE) / 2.0;
            g2.drawString(getText(), (float) (ltr ? tileX + TILE + 16 : tileX - 16 - textWidth), baseline);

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
            g2.fill(new RoundRectangle2D.Double(tileX, tileY, TILE, TILE, 22, 22));
            g2.translate(tileX + (TILE - 24) / 2.0, tileY + (TILE - 24) / 2.0);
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
                case NONE:
                default:
                    break;
            }
        }
    }

    // ------------------------------------------------------------------ picture

    /**
     * The dark side of the screen: faint zebra stripes, a small Ludo board turned a little, two dice
     * and the team logo. The stripes and the board are kept as an image, which is drawn again only
     * when the size of the window changes. The dice and the logo are drawn on top of it: a click on
     * the dice rolls them, and a click on the logo makes it jump.
     */
    private static final class BoardHero extends JPanel {

        private static final long serialVersionUID = 1L;
        private static final int ROLL_MILLIS = 650;
        private static final int JUMP_MILLIS = 450;
        /** While the dice roll, their faces change this often. */
        private static final int FACE_MILLIS = 70;
        private static final double[] DIE_TURN = {12, -10};

        private final Random random = new Random();
        private final int[] faces = {5, 3};
        private transient BufferedImage cache;
        private transient Timer timer;
        private long rollStart = -1;
        private long jumpStart = -1;
        private long lastFace;

        BoardHero() {
            setOpaque(true);
            setBackground(UiTheme.INK);
            setPreferredSize(new Dimension(520, 600));
            MouseAdapter mouse = new MouseAdapter() {
                @Override
                public void mousePressed(MouseEvent e) {
                    if (onDice(e.getX(), e.getY())) {
                        roll();
                    } else if (onLogo(e.getX(), e.getY())) {
                        jump();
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

        // s is the side of the board card; the dice and the logo are placed and sized from it

        private double side() {
            return Math.min(620, Math.min(getWidth(), getHeight()) * 0.6);
        }

        private double midX() {
            return getWidth() / 2.0;
        }

        private double midY() {
            return getHeight() / 2.0 - getHeight() * 0.015;
        }

        private double dieX(int i) {
            return midX() + (i == 0 ? 0.43 : 0.616) * side();
        }

        private double dieY(int i) {
            return midY() - (i == 0 ? 0.70 : 0.597) * side();
        }

        private double logoX() {
            return midX() - 0.463 * side();
        }

        private double logoY() {
            return midY() + 0.44 * side();
        }

        private boolean onDice(int x, int y) {
            double reach = side() * 0.165 * 0.8;
            return Math.hypot(x - dieX(0), y - dieY(0)) <= reach || Math.hypot(x - dieX(1), y - dieY(1)) <= reach;
        }

        private boolean onLogo(int x, int y) {
            return Math.hypot(x - logoX(), y - logoY()) <= side() * 0.395 / 2;
        }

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

        private void jump() {
            if (SurpriseDialog.animate) {
                jumpStart = System.currentTimeMillis();
                run();
            }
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
            if (jumpStart >= 0 && now - jumpStart >= JUMP_MILLIS) {
                jumpStart = -1;
            }
            if (rollStart < 0 && jumpStart < 0) {
                timer.stop();
            }
            repaint();
        }

        /** @return how far an action that started at start has got, from 0 to 1; 1 when it is not running */
        private static double progress(long start, int millis) {
            return start < 0 ? 1 : Math.min(1, (System.currentTimeMillis() - start) / (double) millis);
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            int w = getWidth();
            int h = getHeight();
            if (w <= 0 || h <= 0) {
                return;
            }
            // the image has the pixels of the screen itself, so it stays sharp on a dense display
            double scale = Math.max(1, ((Graphics2D) g).getTransform().getScaleX());
            int pw = (int) Math.ceil(w * scale);
            int ph = (int) Math.ceil(h * scale);
            if (cache == null || cache.getWidth() != pw || cache.getHeight() != ph) {
                cache = render(w, h, pw, ph, scale, side(), midX(), midY());
            }
            g.drawImage(cache, 0, 0, w, h, null);

            Graphics2D g2 = (Graphics2D) g.create();
            ZebraArt.smooth(g2);
            double s = side();

            double t = progress(rollStart, ROLL_MILLIS);
            double die = s * 0.165;
            for (int i = 0; i < 2; i++) {
                // a rolling die goes up and comes down, and turns once while it slows down
                double up = Math.sin(Math.PI * t) * die * 0.45;
                double turn = (1 - t) * (1 - t) * 360 * (i == 0 ? 1 : -1);
                paintDie(g2, dieX(i), dieY(i) - up, die, DIE_TURN[i] + turn, i == 0 ? UiTheme.PAPER : UiTheme.ACCENT,
                        faces[i]);
            }

            double j = progress(jumpStart, JUMP_MILLIS);
            double logo = s * 0.395;
            double lx = logoX() - logo / 2;
            double ly = logoY() - logo / 2;
            for (int i = 10; i >= 1; i--) {
                g2.setColor(new Color(0, 0, 0, 12));
                g2.fill(new Ellipse2D.Double(lx - i * 1.5, ly - i * 1.5 + logo * 0.08, logo + 3 * i, logo + 3 * i));
            }
            g2.translate(0, -Math.sin(Math.PI * j) * logo * 0.16);
            g2.rotate(Math.toRadians(Math.sin(2 * Math.PI * j) * 7), logoX(), logoY());
            // a dark ring keeps the logo apart from the board under it
            double ring = logo * 0.055;
            g2.setColor(UiTheme.INK);
            g2.fill(new Ellipse2D.Double(lx - ring, ly - ring, logo + 2 * ring, logo + 2 * ring));
            ZebraArt.paintLogo(g2, lx, ly, logo);
            g2.dispose();
        }

        /** The stripes and the board, which do not move. */
        private static BufferedImage render(int w, int h, int pw, int ph, double scale, double s, double cx,
                                            double cy) {
            BufferedImage img = new BufferedImage(pw, ph, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = img.createGraphics();
            ZebraArt.smooth(g);
            g.scale(scale, scale);
            g.setColor(UiTheme.INK);
            g.fillRect(0, 0, w, h);
            ZebraArt.paintStripes(g, w, h, Math.max(54, Math.min(w, h) / 8.0), -32, 2027L, new Color(255, 255, 255, 16));

            g.translate(cx, cy);
            g.rotate(Math.toRadians(-8));
            for (int i = 10; i >= 1; i--) {
                double grow = i * s * 0.008;
                g.setColor(new Color(0, 0, 0, 14));
                g.fill(new RoundRectangle2D.Double(-s / 2 - grow, -s / 2 - grow + s * 0.07, s + 2 * grow,
                        s + 2 * grow, s * 0.15 + 2 * grow, s * 0.15 + 2 * grow));
            }
            g.setColor(UiTheme.BOARD_BG);
            g.fill(new RoundRectangle2D.Double(-s / 2, -s / 2, s, s, s * 0.15, s * 0.15));
            double pad = s * 0.037;
            g.translate(-s / 2 + pad, -s / 2 + pad);
            g.scale((s - 2 * pad) / 300.0, (s - 2 * pad) / 300.0);
            paintBoard(g);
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
        private static void paintDie(Graphics2D g, double cx, double cy, double size, double degrees,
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
