package View;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.awt.Rectangle;

import javax.swing.AbstractButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import Controller.SoundController;

/**
 * JUnit 5 tests of the speaker on all the pages (Exercise 7): JU-W34 and JU-W35. The window is not shown.
 *
 * @author Waseem Abu Fanna (Zebra) – Exercise 7
 */
class SoundButtonTest {

    private static final String[] PAGES = {MainFrame.MENU, MainFrame.SETUP, MainFrame.HISTORY, MainFrame.SETTINGS, MainFrame.QUESTIONS,
            MainFrame.ADMIN_LOGIN, MainFrame.ADMIN_PASSWORD, MainFrame.ADMIN_QUESTION, MainFrame.GAME_OVER};
    private static final int[][] SIZES = {{900, 612}, {1024, 700}, {1280, 720}, {1280, 832}, {1440, 900}, {1920, 1080}};

    private static void layOut(Component c) {
        if (c instanceof Container) {
            c.doLayout();
            for (Component child : ((Container) c).getComponents()) {
                layOut(child);
            }
        }
    }

    /** Fails if a button, a field, a text or a table of the page is under the speaker. */
    private static void nothingUnder(Container part, SoundButton speaker, String where) {
        for (Component c : part.getComponents()) {
            if (!c.isVisible() || c == speaker) {
                continue;
            }
            if (c instanceof AbstractButton || c instanceof JTextField || c instanceof JLabel || c instanceof JScrollPane) {
                Rectangle r = SwingUtilities.convertRectangle(part, c.getBounds(), speaker.getParent());
                assertTrue(!r.intersects(speaker.getBounds()), where + ": the speaker is over " + c);
            }
            if (c instanceof Container) {
                nothingUnder((Container) c, speaker, where);
            }
        }
    }

    @Test
    @DisplayName("JU-W34: the speaker is seen in the corner of every page, in every window size, and covers nothing")
    void onEveryPage() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            MainFrame frame = new MainFrame();
            SoundButton speaker = frame.getSoundButton();
            JComponent window = frame.getRootPane();
            for (int[] size : SIZES) {
                for (String page : PAGES) {
                    frame.showCard(page);
                    window.setSize(size[0], size[1]);
                    for (int pass = 0; pass < 4; pass++) {
                        layOut(window);
                    }
                    frame.placeSoundButton();
                    String where = page + " " + size[0] + "x" + size[1];
                    assertTrue(speaker.isVisible() && speaker.getX() >= 0 && speaker.getY() >= 0, where);
                    assertTrue(speaker.getWidth() >= 30 && speaker.getX() + speaker.getWidth() <= 60, where);
                    nothingUnder(frame.getContentPane(), speaker, where);
                }
            }
            frame.showCard(MainFrame.GAME);
            assertTrue(!speaker.isVisible() && frame.getGamePanel().getSoundButton().isVisible());
            frame.dispose();
        });
    }

    @Test
    @DisplayName("JU-W35: the speaker of the pages and the speaker of the game always show the same")
    void bothTheSame() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            MainFrame frame = new MainFrame();
            SoundPlayer player = SoundPlayer.silent();
            SoundButton pages = frame.getSoundButton();
            SoundButton game = frame.getGamePanel().getSoundButton();
            new SoundController(player).bindSpeakers(pages, game);
            pages.doClick(0);
            assertEquals("true false false", player.isMuted() + " " + pages.isSoundOn() + " " + game.isSoundOn());
            game.doClick(0);
            assertEquals("false true true", player.isMuted() + " " + pages.isSoundOn() + " " + game.isSoundOn());
            frame.dispose();
        });
    }
}
