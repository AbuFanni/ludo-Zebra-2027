package View;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.awt.Component;
import java.awt.Container;
import java.util.ArrayList;
import java.util.List;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestReporter;

import Model.HistoryRepository;
import Model.Player;
import Model.PlayerColor;

/**
 * JUnit tests of the layout of the results screen (FR-54): the podium with the places and the
 * buttons must keep their full height whatever the line about saving says (FR-57).
 * <p>
 * The screen is built and laid out with no window, in the window sizes the game uses.
 *
 * @author Waseem Abu Fanna (Zebra) – Iteration 3
 */
class GameOverLayoutTest {

    private static final int PODIUM_HEIGHT = 230;
    private static final int BUTTON_HEIGHT = 50;
    /** The smallest window of the game, and its usual size on a large screen. */
    private static final int[][] WINDOWS = {{900, 640}, {1100, 760}, {1280, 832}};

    private static boolean animateBefore;

    @BeforeAll
    static void noAnimations() {
        animateBefore = SurpriseDialog.animate;
        SurpriseDialog.animate = false;
    }

    @AfterAll
    static void restoreAnimations() {
        SurpriseDialog.animate = animateBefore;
    }

    /** Heights on the laid-out screen: the podium, "new game", "to the menu" and "try again". */
    private static int[] heights(String note, boolean failed, int width, int height) throws Exception {
        final int[] result = new int[4];
        SwingUtilities.invokeAndWait(() -> {
            GameOverPanel panel = new GameOverPanel();
            List<Player> ranking = new ArrayList<Player>();
            ranking.add(new Player("Nour", PlayerColor.RED, 0));
            ranking.add(new Player("Waseem", PlayerColor.GREEN, 1));
            ranking.add(new Player("Nimer", PlayerColor.YELLOW, 2));
            ranking.add(new Player("Mohamed", PlayerColor.BLUE, 3));
            panel.showResults(ranking, "00:42:10", "בינוני", note);
            panel.showSaveStatus(note, failed);
            panel.setSize(width, height);
            for (int pass = 0; pass < 4; pass++) {
                layoutTree(panel);
            }
            result[0] = podium(panel).getHeight();
            result[1] = panel.getNewGameButton().getHeight();
            result[2] = panel.getMenuButton().getHeight();
            result[3] = panel.getRetryButton().isVisible() ? panel.getRetryButton().getHeight() : 0;
        });
        return result;
    }

    private static void layoutTree(Component c) {
        if (c instanceof Container) {
            ((Container) c).doLayout();
            for (Component child : ((Container) c).getComponents()) {
                layoutTree(child);
            }
        }
    }

    private static Component podium(Component c) {
        if ("Podium".equals(c.getClass().getSimpleName())) {
            return c;
        }
        if (c instanceof Container) {
            for (Component child : ((Container) c).getComponents()) {
                Component found = podium(child);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    @Test
    @DisplayName("JU-W13 FR-54: with the line \"saved in the history\" the podium and the buttons have their full height")
    void savedNoteKeepsPodium(TestReporter report) throws Exception {
        for (int[] w : WINDOWS) {
            int[] h = heights("נשמר בהיסטוריה כמשחק מס' 9.", false, w[0], w[1]);
            assertEquals(PODIUM_HEIGHT, h[0], "podium in a window of " + w[0] + "x" + w[1]);
            assertEquals(BUTTON_HEIGHT, h[1], "\"new game\" in a window of " + w[0] + "x" + w[1]);
            assertEquals(BUTTON_HEIGHT, h[2], "\"to the menu\" in a window of " + w[0] + "x" + w[1]);
        }
        report.publishEntry("actual", "podium " + PODIUM_HEIGHT + " px and buttons " + BUTTON_HEIGHT
                + " px in " + WINDOWS.length + " window sizes");
    }

    @Test
    @DisplayName("JU-W14 FR-54, FR-57: with the long save error and \"try again\" the podium and the buttons have their full height")
    void saveErrorKeepsPodium(TestReporter report) throws Exception {
        String error = HistoryRepository.saveErrorMessage(HistoryRepository.DEFAULT_FILE);
        for (int[] w : WINDOWS) {
            int[] h = heights(error, true, w[0], w[1]);
            assertEquals(PODIUM_HEIGHT, h[0], "podium in a window of " + w[0] + "x" + w[1]);
            assertEquals(BUTTON_HEIGHT, h[1], "\"new game\" in a window of " + w[0] + "x" + w[1]);
            assertEquals(BUTTON_HEIGHT, h[3], "\"try again\" in a window of " + w[0] + "x" + w[1]);
        }
        report.publishEntry("actual", "podium " + PODIUM_HEIGHT + " px, buttons " + BUTTON_HEIGHT
                + " px and \"try again\" shown in " + WINDOWS.length + " window sizes");
    }

    @Test
    @DisplayName("JU-W15 FR-54: with no line about saving the podium and the buttons have their full height")
    void noNoteKeepsPodium(TestReporter report) throws Exception {
        for (int[] w : WINDOWS) {
            int[] h = heights("", false, w[0], w[1]);
            assertEquals(PODIUM_HEIGHT, h[0], "podium in a window of " + w[0] + "x" + w[1]);
            assertEquals(BUTTON_HEIGHT, h[1], "\"new game\" in a window of " + w[0] + "x" + w[1]);
        }
        report.publishEntry("actual", "podium " + PODIUM_HEIGHT + " px and buttons " + BUTTON_HEIGHT
                + " px in " + WINDOWS.length + " window sizes");
    }
}
