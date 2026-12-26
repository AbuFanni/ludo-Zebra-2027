package View;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.concurrent.TimeUnit;

import javax.swing.JLayeredPane;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/**
 * JUnit 5 tests of {@link PageTransition} (Exercise 7): JU-W36 to JU-W42. No window is shown: two simple
 * pages, each a card on the dark background of the game, are painted into a picture.
 *
 * @author Waseem Abu Fanna (Zebra) – Exercise 7
 */
@Timeout(value = 20, unit = TimeUnit.SECONDS)
class PageTransitionTest {

    private static final int W = 400;
    private static final int H = 300;
    private static final Color OLD = new Color(0xD04020);
    private static final Color NEW = new Color(0x2060D0);

    private final CardLayout cards = new CardLayout();
    private final JPanel pages = new JPanel(cards);
    private final JLayeredPane over = new JLayeredPane();
    private final PageTransition transition = new PageTransition(pages);

    PageTransitionTest() {
        pages.add(page(OLD, 100), MainFrame.MENU);
        pages.add(page(NEW, 200), MainFrame.SETUP);
        over.setSize(W, H);
        pages.setBounds(0, 0, W, H);
        over.add(pages, JLayeredPane.DEFAULT_LAYER);
        pages.doLayout();
    }

    private static JPanel page(Color card, int x) {
        return new JPanel() {
            private static final long serialVersionUID = 1L;

            @Override
            protected void paintComponent(Graphics g) {
                BufferedImage art = new BufferedImage(getWidth(), getHeight(), BufferedImage.TYPE_INT_RGB);
                Graphics2D a = art.createGraphics();
                ZebraArt.smooth(a);
                ZebraArt.paintDarkSide(a, getWidth(), getHeight());
                a.dispose();
                g.drawImage(art, 0, 0, null);
                g.setColor(card);
                g.fillRect(x, 100, 100, 100);
            }
        };
    }

    private BufferedImage seen() {
        BufferedImage img = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        for (int i = over.getComponentCount() - 1; i >= 0; i--) {
            Component c = over.getComponent(i);
            if (c.isVisible()) {
                c.paint(g);
            }
        }
        g.dispose();
        return img;
    }

    private void change(String from, String to) {
        transition.begin(from, to, over);
        cards.show(pages, to);
    }

    private static int differences(BufferedImage a, BufferedImage b) {
        int n = 0;
        for (int y = 0; y < H; y++) {
            for (int x = 0; x < W; x++) {
                n += a.getRGB(x, y) != b.getRGB(x, y) ? 1 : 0;
            }
        }
        return n;
    }

    /** Runs the steps on the Swing thread; between them the queue gets empty, so the new page is ready. */
    private static void steps(Runnable... steps) throws Exception {
        for (Runnable step : steps) {
            SwingUtilities.invokeAndWait(step);
        }
    }

    @Test
    @DisplayName("JU-W36: a layer holds only what the page has over the background, at its place")
    void layer() {
        BufferedImage dark = new BufferedImage(50, 40, BufferedImage.TYPE_INT_RGB);
        BufferedImage page = new BufferedImage(50, 40, BufferedImage.TYPE_INT_RGB);
        page.setRGB(10, 5, 0xFF8800);
        page.setRGB(20, 30, 0x0088FF);
        PageTransition.Layer layer = PageTransition.crop(PageTransition.cut(page, dark), 50, 40);
        assertEquals("10 5 11 26", layer.x + " " + layer.y + " " + layer.image.getWidth() + " " + layer.image.getHeight());
        assertEquals(0xFFFF8800, layer.image.getRGB(0, 0));
        assertEquals(0xFF0088FF, layer.image.getRGB(10, 25));
        assertEquals(0, layer.image.getRGB(5, 5));
        assertEquals(1, PageTransition.crop(PageTransition.cut(dark, dark), 50, 40).image.getWidth(), "nothing over the background");
        // a button with the colour of the background, inside a card: it is a part of the card
        for (int y = 8; y < 20; y++) {
            for (int x = 8; x < 30; x++) {
                page.setRGB(x, y, x > 12 && x < 20 && y > 10 && y < 15 ? 0 : 0xFFFFFF);
            }
        }
        layer = PageTransition.crop(PageTransition.cut(page, dark), 50, 40);
        assertEquals(0xFF000000, layer.image.getRGB(15 - layer.x, 12 - layer.y));
        assertEquals(0, layer.image.getRGB(29 - layer.x, 25 - layer.y));
    }

    @Test
    @DisplayName("JU-W42: the last lines that are the same in both pages stay still, and the rest moves")
    void stillPart() {
        BufferedImage dark = new BufferedImage(4, 3, BufferedImage.TYPE_INT_RGB);
        int red = 0xFFFF0000;
        int blue = 0xFF0000FF;
        int[] old = {0, red, 0, 0, red, red, 0, 0, 0, blue, 0, 0};
        int[] next = {0, red, 0, 0, 0, red, 0, 0, 0, blue, 0, 0};
        BufferedImage still = PageTransition.still(dark, old, next);
        assertEquals(blue, still.getRGB(1, 2));
        assertEquals(0xFF000000, still.getRGB(1, 1));
        assertEquals(0xFF000000, still.getRGB(1, 0), "the same, but above a line that is different");
        assertEquals(Arrays.toString(new int[] {0, red, 0, 0, red, red, 0, 0, 0, 0, 0, 0}), Arrays.toString(old));
        assertEquals(Arrays.toString(new int[] {0, red, 0, 0, 0, red, 0, 0, 0, 0, 0, 0}), Arrays.toString(next));
    }

    @Test
    @DisplayName("JU-W37: the change starts exactly at the old page, ends exactly at the new one, and the background is still")
    void oldToNew() throws Exception {
        steps(() -> {
            BufferedImage old = seen();
            change(MainFrame.MENU, MainFrame.SETUP);
            assertEquals(0, differences(old, seen()), "the first picture is the old page");
        }, () -> {
            transition.setProgress(0.25);
            BufferedImage middle = seen();
            assertTrue(transition.isVisible());
            transition.setProgress(1);
            assertFalse(transition.isVisible());
            BufferedImage end = seen();
            assertEquals(NEW.getRGB(), end.getRGB(250, 150));
            for (int y = 0; y < H; y++) {
                for (int x = 0; x < W; x++) {
                    if (y < 85 || y >= 230 || x < 100 || x >= 300) {
                        assertEquals(end.getRGB(x, y), middle.getRGB(x, y), "the background at " + x + "," + y);
                    }
                }
            }
            assertTrue(middle.getRGB(150, 150) != OLD.getRGB() && middle.getRGB(150, 150) != end.getRGB(150, 150));
        });
    }

    @Test
    @DisplayName("JU-W38: the change ends by itself within a second, and the mouse goes to the new page all the time")
    void endsByItself() throws Exception {
        steps(() -> {
            change(MainFrame.MENU, MainFrame.SETUP);
            assertFalse(transition.contains(150, 150));
        });
        long start = System.nanoTime();
        boolean[] running = {true};
        while (running[0]) {
            Thread.sleep(10);
            steps(() -> running[0] = transition.isVisible());
        }
        assertTrue(System.nanoTime() - start < 1e9);
    }

    @Test
    @DisplayName("JU-W39: a second change in the middle of the first starts from what is seen at that moment")
    void inTheMiddle() throws Exception {
        steps(() -> change(MainFrame.MENU, MainFrame.SETUP), () -> {
            transition.setProgress(0.5);
            BufferedImage middle = seen();
            change(MainFrame.SETUP, MainFrame.MENU);
            assertEquals(0, differences(middle, seen()));
        }, () -> {
            transition.setProgress(1);
            assertEquals(OLD.getRGB(), seen().getRGB(150, 150));
        });
    }

    @Test
    @DisplayName("JU-W40: the winners page is seen itself under the old page, because it has its own animation")
    void livePage() throws Exception {
        steps(() -> {
            pages.add(page(Color.WHITE, 150), MainFrame.GAME_OVER);
            pages.doLayout();
            change(MainFrame.MENU, MainFrame.GAME_OVER);
            assertTrue(transition.isOpaque());
        }, () -> {
            assertFalse(transition.isOpaque());
            transition.setProgress(1);
            assertEquals(Color.WHITE.getRGB(), seen().getRGB(200, 150));
        });
    }

    @Test
    @DisplayName("JU-W41: no change is shown when the window is not on the screen; back to an earlier page is a way back")
    void notShown() {
        transition.start(MainFrame.MENU, MainFrame.SETUP);
        assertFalse(transition.isVisible());
        assertEquals(null, transition.getParent());
        assertTrue(PageTransition.level(MainFrame.MENU) < PageTransition.level(MainFrame.HISTORY));
        assertTrue(PageTransition.level(MainFrame.QUESTIONS) < PageTransition.level(MainFrame.ADMIN_QUESTION));
        assertTrue(PageTransition.isDark(MainFrame.QUESTIONS) && !PageTransition.isDark(MainFrame.GAME));
    }
}
