package View;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontFormatException;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.font.FontRenderContext;
import java.awt.font.TextAttribute;
import java.awt.font.TextLayout;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.text.AttributedString;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.function.Consumer;
import javax.imageio.ImageIO;

import Model.Board;
import Model.BoardBuilder;
import Model.Difficulty;
import Model.Player;
import Model.PlayerColor;

/**
 * What all the parts of the game screen share: the colours of the printed board, the two fonts, the
 * pictures of the pieces, and a few small painting helpers.
 *
 * @author Waseem Abu Fanna (Zebra) – Exercise 7
 */
final class GameArt {

    static final Color INK = new Color(0x17130F);
    static final Color IVORY = new Color(0xF6EFDF);
    static final Color PAPER = new Color(0xF4ECDB);
    static final Color TILE = new Color(0xFCF7EC);
    static final Color GAP = new Color(0xDACDB3);
    static final Color NIGHT = new Color(0x1B1713);
    static final Color BRASS = new Color(0xC8963E);
    static final Color GOLD = new Color(0xE2B45A);
    private static final Color CLOCK = new Color(0xEADFC9);
    /** The sign of everything that can be used now. */
    static final Color ACTIVE = new Color(0xFFD773);

    /** Suez One for names and titles, and Alef for lines of text. Both are under the Open Font License. */
    static final Font TITLE = load("SuezOne-Regular.ttf");
    static final Font TEXT = load("Alef-Regular.ttf");
    static final Font BOLD = load("Alef-Bold.ttf");

    private static final int MOST_PICTURES = 60;
    private static final Map<String, BufferedImage> PIECES = pieces();
    private static final Map<String, Image> SIZED = new HashMap<String, Image>();

    private GameArt() {
    }

    // ------------------------------------------------------------------ colours

    static Color of(PlayerColor color) {
        switch (color) {
            case GREEN:
                return new Color(0x1E8049);
            case YELLOW:
                return new Color(0xEBAE1E);
            case BLUE:
                return new Color(0x2358B4);
            case RED:
            default:
                return new Color(0xC92A22);
        }
    }

    /** @return the colour of a text over the colour of a player */
    static Color textOn(PlayerColor color) {
        return color == PlayerColor.YELLOW ? INK : IVORY;
    }

    static Color alpha(Color c, int alpha) {
        return new Color(c.getRed(), c.getGreen(), c.getBlue(), alpha);
    }

    // ------------------------------------------------------------------ texts

    private static Font load(String file) {
        try (InputStream in = GameArt.class.getResourceAsStream("/View/fonts/" + file)) {
            if (in != null) {
                return Font.createFont(Font.TRUETYPE_FONT, in);
            }
        } catch (IOException | FontFormatException e) {
            // the font of the other pages is used
        }
        return UiTheme.HEADING;
    }

    /**
     * @return the text in this font. The numbers of the two fonts have different heights, and the fonts do
     *         not know every language, so numbers and other letters (a name in Arabic, for example) are in
     *         the font of the other pages
     */
    static AttributedString written(String text, Font font) {
        AttributedString s = new AttributedString(text);
        s.addAttribute(TextAttribute.FONT, font);
        s.addAttribute(TextAttribute.RUN_DIRECTION, TextAttribute.RUN_DIRECTION_RTL);
        Font other = (font.getFontName().equals(TEXT.getFontName()) ? UiTheme.BODY : UiTheme.HEADING)
                .deriveFont(font.getSize2D() * .94f);
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (Character.isDigit(c) || "()=×−".indexOf(c) >= 0 || !font.canDisplay(c)) {
                s.addAttribute(TextAttribute.FONT, other, i, i + 1);
            }
        }
        return s;
    }

    /** @return one line of text; the sentence goes from right to left, and English words and numbers inside it do not */
    static TextLayout line(String text, Font font, double size) {
        return new TextLayout(written(text.isEmpty() ? " " : text, font.deriveFont((float) size)).getIterator(), context());
    }

    static FontRenderContext context() {
        return new FontRenderContext(null, true, true);
    }

    /** Writes a line around x, and makes it smaller when it is wider than most. */
    static void centered(Graphics2D g, String text, Font font, double size, Color color, double x, double y, double most) {
        TextLayout t = line(text, font, size);
        if (t.getAdvance() > most) {
            t = line(text, font, size * most / t.getAdvance());
        }
        g.setColor(color);
        t.draw(g, (float) (x - t.getAdvance() / 2), (float) y);
    }

    // ------------------------------------------------------------------ pictures

    /** @return a pawn of this colour, with this width in pixels of the screen; null if the picture is missing */
    static Image pawn(PlayerColor color, int width) {
        return sized("pawn_" + color.name().toLowerCase(Locale.ROOT), width);
    }

    static Image pawnShadow(int width) {
        return sized("pawn_shadow", width);
    }

    /** @return the round tray with felt in the colour of the player, or the face of the clock for null */
    static Image tray(PlayerColor color, int width) {
        return sized("tray" + color, width);
    }

    private static Image sized(String name, int width) {
        String key = name + " " + width;
        if (!SIZED.containsKey(key)) {
            if (SIZED.size() >= MOST_PICTURES) {
                SIZED.clear(); // the window got many sizes
            }
            BufferedImage from = PIECES.get(name);
            SIZED.put(key, from == null ? null : shrink(from, Math.max(1, width)));
        }
        return SIZED.get(key);
    }

    /** All the pieces in their full size. The tray has a white felt in its file, and gets its colours here. */
    private static Map<String, BufferedImage> pieces() {
        Map<String, BufferedImage> out = new HashMap<String, BufferedImage>();
        out.put("pawn_shadow", read("pawn_shadow"));
        BufferedImage tray = read("tray");
        for (PlayerColor c : PlayerColor.values()) {
            String pawn = "pawn_" + c.name().toLowerCase(Locale.ROOT);
            out.put(pawn, read(pawn));
            out.put("tray" + c, tray == null ? null : dyed(tray, UiTheme.mix(of(c), Color.BLACK, .82)));
        }
        out.put("tray" + null, tray == null ? null : dyed(tray, CLOCK));
        return out;
    }

    private static BufferedImage read(String name) {
        URL url = GameArt.class.getResource("/View/images/pieces/" + name + ".png");
        try {
            return url == null ? null : ImageIO.read(url);
        } catch (IOException e) {
            return null; // the game goes on without this picture
        }
    }

    /**
     * Reads the fonts and the pieces, and paints one small board, while the menu is on the screen. So the
     * first game opens as fast as the others.
     */
    static void warmUp() {
        Thread t = new Thread(() -> {
            Board board = BoardBuilder.build(Difficulty.EASY, new Random(1));
            Graphics2D g = smooth(new BufferedImage(400, 400, BufferedImage.TYPE_INT_ARGB_PRE).getGraphics());
            new BoardArt(board, Arrays.asList(new Player("A", PlayerColor.RED, 0)), 0, 0, 400).paint(g);
            DieArt.paint(g, 200, 200, 40, DieArt.resting(6, 0), 0, DieArt.Style.STEPS);
            g.dispose();
        }, "game-art");
        t.setDaemon(true);
        t.start();
    }

    /** Halves the picture again and again before the last step, so small pictures stay clean. */
    private static BufferedImage shrink(BufferedImage from, int width) {
        BufferedImage now = from;
        while (now.getWidth() / 2 >= width) {
            now = copy(now, now.getWidth() / 2, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        }
        return copy(now, width, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
    }

    private static BufferedImage copy(BufferedImage from, int width, Object how) {
        BufferedImage to = new BufferedImage(width, width, BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D g = to.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, how);
        g.drawImage(from, 0, 0, width, width, null);
        g.dispose();
        return to;
    }

    /** The part of the tray picture that is felt: a circle with a radius of 2.0 in a picture of 5.6. */
    private static BufferedImage dyed(BufferedImage white, Color felt) {
        int n = white.getWidth();
        int[] pixels = white.getRGB(0, 0, n, n, null, 0, n);
        int[] red = dye(felt.getRed());
        int[] green = dye(felt.getGreen());
        int[] blue = dye(felt.getBlue());
        double radius = n * 2.0 / 5.6;
        for (int i = 0; i < pixels.length; i++) {
            if (Math.hypot(i % n + .5 - n / 2.0, i / n + .5 - n / 2.0) < radius) {
                int p = pixels[i];
                pixels[i] = p & 0xFF000000 | red[p >> 16 & 255] << 16 | green[p >> 8 & 255] << 8 | blue[p & 255];
            }
        }
        BufferedImage out = new BufferedImage(n, n, BufferedImage.TYPE_INT_ARGB);
        out.setRGB(0, 0, n, n, pixels, 0, n);
        return out;
    }

    /** @return for every value of a white cloth, its value when the cloth has this colour */
    private static int[] dye(int colour) {
        int[] out = new int[256];
        for (int i = 0; i < 256; i++) {
            out[i] = (int) Math.round(i * colour / 255.0);
        }
        return out;
    }

    /** Draws a square picture so that the point (atX, atY) of it, from 0 to 1, is on (x, y). */
    static void draw(Graphics2D g, Image image, double x, double y, double atX, double atY, double size) {
        if (image != null) {
            AffineTransform t = AffineTransform.getTranslateInstance(x - atX * size, y - atY * size);
            t.scale(size / image.getWidth(null), size / image.getHeight(null));
            g.drawImage(image, t, null);
        }
    }

    // ------------------------------------------------------------------ painting

    /** @return the graphics with smooth edges; dispose it after the painting */
    static Graphics2D smooth(java.awt.Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        ZebraArt.smooth(g2);
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        return g2;
    }

    static double scale(Graphics2D g) {
        return Math.max(.1, g.getTransform().getScaleX());
    }

    static Ellipse2D circle(double x, double y, double r) {
        return new Ellipse2D.Double(x - r, y - r, 2 * r, 2 * r);
    }

    static RoundRectangle2D box(double x, double y, double w, double h, double round) {
        return new RoundRectangle2D.Double(x, y, w, h, round, round);
    }

    static BasicStroke pen(double width) {
        return new BasicStroke((float) width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
    }

    /** Zebra stripes inside a shape. */
    static void zebra(Graphics2D g, Shape inside, double x, double y, double w, double h, double spacing, double angle,
                      long seed, Color ink) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.clip(inside);
        g2.translate(x, y);
        ZebraArt.paintStripes(g2, w, h, spacing, angle, seed, ink);
        g2.dispose();
    }

    /** "This can be used now": a gold line inside a thick dark line, so it is seen over every colour. */
    static void active(Graphics2D g, Shape shape, double cell) {
        g.setColor(INK);
        g.setStroke(pen(cell * .17));
        g.draw(shape);
        g.setColor(ACTIVE);
        g.setStroke(pen(cell * .075));
        g.draw(shape);
    }

    /** A plate with a soft shadow, zebra stripes and a thin line inside. */
    static void plate(Graphics2D g, double x, double y, double w, double h, Color fill, Color stripes, Color line,
                      double inset, long seed) {
        for (int n = 14; n > 0; n--) {
            g.setColor(new Color(0, 0, 0, n > 7 ? 4 : 9));
            g.fill(box(x - n * .6 + 2, y - n * .6 + 4, w + 1.2 * n, h + 1.2 * n, 10 + n));
        }
        g.setColor(UiTheme.mix(fill, Color.BLACK, .60));
        g.fill(box(x, y + 2.5, w, h, 10));
        Shape top = box(x, y, w, h, 10);
        g.setColor(fill);
        g.fill(top);
        zebra(g, top, x, y, w, h, h * .42, -26, seed, stripes);
        g.setPaint(new GradientPaint(0, (float) y, new Color(255, 255, 255, 40), 0, (float) (y + h), new Color(0, 0, 0, 28)));
        g.fill(top);
        g.setColor(line);
        g.setStroke(new BasicStroke((float) Math.max(1, inset * .3)));
        g.draw(box(x + inset, y + inset, w - 2 * inset, h - 2 * inset, 6));
    }

    /**
     * Something that is painted once and shown many times. It is painted again when its size, the
     * screen or what it shows is changed.
     */
    static final class Print {
        private BufferedImage image;
        private List<Object> of;
        private double scale;

        /** While the window gets another size, the last painting is stretched, because a new one takes longer. */
        void stretch(Graphics2D g, int w, int h) {
            g.drawImage(image, 0, 0, w, h, null);
        }

        boolean isReady() {
            return image != null;
        }

        /** @param scale the pixels of the screen in one unit */
        void draw(Graphics2D g, int w, int h, double scale, Object what, Consumer<Graphics2D> painter) {
            List<Object> now = Arrays.asList(w, h, scale, what);
            if (!now.equals(of)) {
                image = new BufferedImage(Math.max(1, (int) Math.ceil(w * scale)), Math.max(1, (int) Math.ceil(h * scale)),
                        BufferedImage.TYPE_INT_ARGB_PRE);
                Graphics2D g2 = smooth(image.getGraphics());
                g2.scale(scale, scale);
                painter.accept(g2);
                g2.dispose();
                of = now;
                this.scale = scale;
            }
            again(g);
        }

        /** Shows the last painting again, if there is one. */
        void again(Graphics2D g) {
            if (image != null) {
                g.drawImage(image, AffineTransform.getScaleInstance(1 / scale, 1 / scale), null);
            }
        }
    }
}
