package View;

import java.awt.AlphaComposite;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsConfiguration;
import java.awt.Toolkit;
import java.awt.event.HierarchyEvent;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.List;

import javax.swing.JComponent;
import javax.swing.JLayeredPane;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

/**
 * The soft change from one page to the next. The real page is changed at once, and this component is
 * over it for a third of a second and shows pictures of the two pages:
 * <ul>
 * <li>between two dark pages the zebra background stays still, the old card fades out and the new one
 * comes in from below, or from above on the way back;</li>
 * <li>to the game and from it, the old page fades out over the new one.</li>
 * </ul>
 * The mouse and the keyboard go to the new page from the first moment, so nobody waits for the change.
 *
 * @author Waseem Abu Fanna (Zebra) – Exercise 7
 */
final class PageTransition extends JComponent {

    private static final long serialVersionUID = 1L;
    static final int MILLIS = 340;
    /** How far the new card moves, in pixels. */
    private static final double WAY = 30;
    /** Over the page, and under the buttons and lists that float over it. */
    private static final Integer LAYER = 50;
    /** Marks a pixel that is the same in the page and in the background; no real pixel is like this. */
    private static final int SAME = 1;
    /** The pages from the first to the deepest: a change to an earlier level is a way back. */
    private static final List<List<String>> LEVELS = Arrays.asList(
            Arrays.asList(MainFrame.MENU),
            Arrays.asList(MainFrame.SETUP, MainFrame.ROOM, MainFrame.HISTORY, MainFrame.SETTINGS, MainFrame.ADMIN_LOGIN),
            Arrays.asList(MainFrame.QUESTIONS, MainFrame.GAME),
            Arrays.asList(MainFrame.ADMIN_PASSWORD, MainFrame.ADMIN_QUESTION, MainFrame.GAME_OVER));

    /** A part of a page: the picture, and its place in the pixels of the screen. */
    static final class Layer {
        final BufferedImage image;
        final int x;
        final int y;

        Layer(BufferedImage image, int x, int y) {
            this.image = image;
            this.x = x;
            this.y = y;
        }
    }

    private final JComponent pages;
    private final transient Timer timer = new Timer(8, e -> tick());
    private transient BufferedImage darkSide;
    /** Under the two layers, and does not move. Null when the real page is seen there. */
    private transient BufferedImage base;
    private transient Layer before;
    private transient Layer after;
    private int direction;
    private double progress;
    private long startNanos;
    /** Changes with every start, so an old start that still waits in the queue does nothing. */
    private int turn;

    /** @param pages the component that holds all the pages */
    PageTransition(JComponent pages) {
        this.pages = pages;
        setVisible(false);
        // the first change is as quick as the others: its background is painted while the menu is still read
        Timer early = new Timer(1200, e -> {
            if (pages.isShowing() && SurpriseDialog.animate) {
                cut(pictureOfPages(), darkSide());
            }
        });
        early.setRepeats(false);
        pages.addHierarchyListener(e -> {
            if ((e.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0 && pages.isShowing()) {
                early.start();
            }
        });
    }

    /** Call it just before the page is changed. Nothing happens when the window is not on the screen. */
    void start(String from, String to) {
        if (SurpriseDialog.animate && pages.isShowing() && !from.equals(to)) {
            begin(from, to, pages.getRootPane().getLayeredPane());
        }
    }

    /** Puts a picture of the old page over the pages. The change itself starts after the new page is ready. */
    void begin(String from, String to, JLayeredPane over) {
        timer.stop();
        BufferedImage old = picture(); // in the middle of another change: the picture of this moment
        if (getParent() != over) {
            over.add(this, LAYER);
        }
        setBounds(SwingUtilities.convertRectangle(pages.getParent(), pages.getBounds(), over));
        show(old, null, null);
        setVisible(true);
        int mine = ++turn;
        SwingUtilities.invokeLater(() -> {
            if (mine == turn) {
                prepare(old, from, to);
                startNanos = System.nanoTime();
                timer.start();
            }
        });
    }

    /** Makes the pictures of the change, when the new page is in its place. */
    private void prepare(BufferedImage old, String from, String to) {
        pages.validate();
        direction = level(to) >= level(from) ? 1 : -1;
        Layer whole = new Layer(old, 0, 0);
        if (MainFrame.GAME_OVER.equals(to)) {
            show(null, whole, null); // this page has its own animation, so the real page is seen
            return;
        }
        BufferedImage next = pictureOfPages();
        if (next.getWidth() != old.getWidth() || next.getHeight() != old.getHeight()) {
            finish();
        } else if (isDark(from) && isDark(to)) {
            int[] a = cut(old, darkSide());
            int[] b = cut(next, darkSide());
            BufferedImage still = still(darkSide(), a, b);
            show(still, crop(a, old.getWidth(), old.getHeight()), crop(b, old.getWidth(), old.getHeight()));
        } else {
            show(next, whole, null);
        }
    }

    private void show(BufferedImage base, Layer before, Layer after) {
        this.base = base;
        this.before = before;
        this.after = after;
        progress = 0;
        setOpaque(base != null); // the page under a full picture is not painted
        repaint();
    }

    private void tick() {
        if (pages.getWidth() != getWidth() || pages.getHeight() != getHeight()) {
            finish(); // the window has a new size
            return;
        }
        setProgress((System.nanoTime() - startNanos) / 1e6 / MILLIS);
    }

    /** @param progress 0 is the old page, 1 is the new page and the end of the change */
    void setProgress(double progress) {
        this.progress = progress;
        if (progress >= 1) {
            finish();
        } else {
            repaint();
        }
    }

    private void finish() {
        timer.stop();
        turn++;
        base = null;
        before = null;
        after = null;
        setVisible(false);
    }

    // ------------------------------------------------------------------ pictures

    static boolean isDark(String page) {
        return !MainFrame.GAME.equals(page) && !MainFrame.GAME_OVER.equals(page);
    }

    static int level(String page) {
        for (int i = 0; i < LEVELS.size(); i++) {
            if (LEVELS.get(i).contains(page)) {
                return i;
            }
        }
        return 0;
    }

    /** @return what is seen now: the page, and this change over it if there is one */
    private BufferedImage picture() {
        BufferedImage img = pictureOfPages();
        if (isVisible()) {
            Graphics2D g = scaled(img);
            paintComponent(g);
            g.dispose();
        }
        return img;
    }

    private BufferedImage pictureOfPages() {
        BufferedImage img = emptyPicture();
        Graphics2D g = scaled(img);
        pages.paint(g);
        g.dispose();
        return img;
    }

    /** The dark background without a card, painted in the same way as in the pages. */
    private BufferedImage darkSide() {
        BufferedImage img = emptyPicture();
        if (darkSide == null || darkSide.getWidth() != img.getWidth() || darkSide.getHeight() != img.getHeight()) {
            BufferedImage art = new BufferedImage(img.getWidth(), img.getHeight(), BufferedImage.TYPE_INT_RGB);
            Graphics2D a = scaled(art);
            ZebraArt.smooth(a);
            ZebraArt.paintDarkSide(a, pages.getWidth(), pages.getHeight());
            a.dispose();
            Graphics2D g = scaled(img);
            g.drawImage(art, 0, 0, pages.getWidth(), pages.getHeight(), null);
            g.dispose();
            darkSide = img;
        }
        return darkSide;
    }

    /** @return a picture with the pixels of the screen itself, so nothing gets blurred during the change */
    private BufferedImage emptyPicture() {
        AffineTransform t = screen();
        return new BufferedImage(Math.max(1, (int) Math.ceil(pages.getWidth() * t.getScaleX())),
                Math.max(1, (int) Math.ceil(pages.getHeight() * t.getScaleY())), BufferedImage.TYPE_INT_RGB);
    }

    private Graphics2D scaled(BufferedImage img) {
        Graphics2D g = img.createGraphics();
        AffineTransform t = screen();
        g.scale(t.getScaleX(), t.getScaleY());
        return g;
    }

    private AffineTransform screen() {
        GraphicsConfiguration c = pages.getGraphicsConfiguration();
        return c == null ? new AffineTransform() : c.getDefaultTransform();
    }

    /**
     * @return the pixels of the page, with 0 where the background is seen. A black button has the colour
     *         of the background, but it is inside a card and so it belongs to the page: background is only
     *         what can be reached from the edge of the picture.
     */
    static int[] cut(BufferedImage page, BufferedImage background) {
        int w = page.getWidth();
        int h = page.getHeight();
        int[] pixels = new int[w * h];
        int[] line = new int[w];
        page.getRaster().getDataElements(0, 0, w, h, pixels);
        for (int y = 0, at = 0; y < h; y++) {
            background.getRaster().getDataElements(0, y, w, 1, line);
            for (int x = 0; x < w; x++, at++) {
                pixels[at] = pixels[at] == line[x] ? SAME : 0xFF000000 | pixels[at];
            }
        }
        clearFromEdges(pixels, w, h);
        for (int y = 0, at = 0; y < h; y++) {
            page.getRaster().getDataElements(0, y, w, 1, line);
            for (int x = 0; x < w; x++, at++) {
                if (pixels[at] == SAME) {
                    pixels[at] = 0xFF000000 | line[x];
                }
            }
        }
        return pixels;
    }

    /**
     * The last lines of the pages, about the team, are the same in both, so they do not move: they are
     * taken out of the moving pixels.
     *
     * @return the background with these lines
     */
    static BufferedImage still(BufferedImage background, int[] old, int[] next) {
        int w = background.getWidth();
        int h = background.getHeight();
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.drawImage(background, 0, 0, null);
        g.dispose();
        int[] line = new int[w];
        for (int y = h - 1; y >= 0 && Arrays.equals(old, y * w, y * w + w, next, y * w, y * w + w); y--) {
            background.getRaster().getDataElements(0, y, w, 1, line);
            for (int x = 0, at = y * w; x < w; x++, at++) {
                line[x] = old[at] == 0 ? line[x] : old[at];
                old[at] = 0;
                next[at] = 0;
            }
            img.getRaster().setDataElements(0, y, w, 1, line);
        }
        return img;
    }

    /** @return the smallest picture that holds all the pixels that are not 0 */
    static Layer crop(int[] pixels, int w, int h) {
        int left = w;
        int right = -1;
        int top = h;
        int bottom = -1;
        for (int y = 0; y < h; y++) {
            int a = y * w;
            int b = a + w - 1;
            while (a <= b && pixels[a] == 0) {
                a++;
            }
            if (a > b) {
                continue;
            }
            while (pixels[b] == 0) {
                b--;
            }
            left = Math.min(left, a - y * w);
            right = Math.max(right, b - y * w);
            top = Math.min(top, y);
            bottom = y;
        }
        if (right < 0) {
            return new Layer(new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB_PRE), 0, 0);
        }
        BufferedImage part = new BufferedImage(right - left + 1, bottom - top + 1, BufferedImage.TYPE_INT_ARGB_PRE);
        int[] line = new int[part.getWidth()];
        for (int y = top; y <= bottom; y++) {
            System.arraycopy(pixels, y * w + left, line, 0, line.length);
            part.getRaster().setDataElements(0, y - top, line.length, 1, line);
        }
        return new Layer(part, left, top);
    }

    /** Clears every pixel that is the SAME and is connected to the edge, one run of a line at a time. */
    private static void clearFromEdges(int[] pixels, int w, int h) {
        int[] stack = new int[1024];
        int size = 0;
        for (int i = 0; i < 2 * (w + h); i++) {
            int seed = i < w ? i : i < 2 * w ? (h - 1) * w + i - w : i < 2 * w + h ? (i - 2 * w) * w : (i - 2 * w - h) * w + w - 1;
            if (pixels[seed] != SAME) {
                continue;
            }
            stack[size++] = seed;
            while (size > 0) {
                int at = stack[--size];
                if (pixels[at] != SAME) {
                    continue;
                }
                int start = at - at % w;
                int from = at;
                int to = at;
                while (from > start && pixels[from - 1] == SAME) {
                    from--;
                }
                while (to < start + w - 1 && pixels[to + 1] == SAME) {
                    to++;
                }
                Arrays.fill(pixels, from, to + 1, 0);
                for (int side = -w; side <= w; side += 2 * w) {
                    if (from + side < 0 || from + side >= pixels.length) {
                        continue;
                    }
                    for (int k = from + side; k <= to + side; k++) {
                        if (pixels[k] == SAME && (k == from + side || pixels[k - 1] != SAME)) {
                            if (size == stack.length) {
                                stack = Arrays.copyOf(stack, size * 2);
                            }
                            stack[size++] = k;
                        }
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------------ painting

    /** Fast at the start and slow at the end. */
    static double ease(double t) {
        double left = 1 - Math.max(0, Math.min(1, t));
        return 1 - left * left * left;
    }

    /** Slow at the start and at the end. */
    static double smooth(double t) {
        double s = Math.max(0, Math.min(1, t));
        return s * s * (3 - 2 * s);
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        AffineTransform t = screen();
        double scale = t.getScaleY();
        g2.scale(1 / t.getScaleX(), 1 / scale); // the pictures already have the pixels of the screen
        if (base != null) {
            g2.drawImage(base, 0, 0, null);
        }
        if (after != null) {
            // the old card is almost gone when the new one gets clear, so the texts are not mixed
            draw(g2, before, 1 - smooth(progress / 0.38), -direction * WAY / 2 * scale * smooth(progress / 0.38));
            draw(g2, after, smooth((progress - 0.05) / 0.45), direction * WAY * scale * (1 - ease((progress - 0.05) / 0.95)));
        } else if (before != null) {
            draw(g2, before, 1 - smooth(progress), 0);
        }
        g2.dispose();
        Toolkit.getDefaultToolkit().sync();
    }

    private static void draw(Graphics2D g, Layer layer, double alpha, double down) {
        if (alpha > 0) {
            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) alpha));
            g.drawImage(layer.image, layer.x, layer.y + (int) Math.round(down), null);
        }
    }

    /** The mouse goes to the page under this component. */
    @Override
    public boolean contains(int x, int y) {
        return false;
    }
}
