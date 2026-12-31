package Model;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.Collections;
import java.util.Random;
import javax.swing.JButton;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import Controller.GameController;
import Controller.SoundController;
import View.GameScreenPanel;
import View.SoundPlayer;

/**
 * JUnit 5 test of the dice on the game screen after a surprise (Exercise 7): JU-W65. It compares pictures of the
 * tray, and no window is shown.
 * <p>
 * The class is in {@code test/Model} because it builds the results of surprises, and their constructor is
 * package-private.
 *
 * @author Waseem Abu Fanna (Zebra) – Exercise 7
 */
class SurpriseDiceTest {

    private final Player red = new Player("A", PlayerColor.RED, 0);
    private final Player blue = new Player("B", PlayerColor.BLUE, 1);

    /** A screen that is not on the display, so a roll is shown at once. */
    private GameScreenPanel screen(Difficulty level) {
        GameScreenPanel screen = new GameScreenPanel();
        screen.setSize(1366, 700);
        screen.doLayout();
        screen.showGame(new Game(BoardBuilder.build(level, new Random(7)), Arrays.asList(red, blue), () -> 1, () -> 0L));
        return screen;
    }

    private SurpriseResult rolled(SurpriseEvent event, int step, int ultraBoost) {
        Pawn moved = event == SurpriseEvent.MOVE_OPPONENT ? blue.getPawns().get(0) : null;
        return new SurpriseResult(event, red.getPawns().get(0), moved, 8, 5, step, ultraBoost, false, AnswerResult.Limit.NONE,
                Collections.<Pawn>emptyList(), false, false, false, false, false, false);
    }

    private static int[] tray(GameScreenPanel screen) {
        JButton tray = screen.getRollButton();
        BufferedImage img = new BufferedImage(tray.getWidth(), tray.getHeight(), BufferedImage.TYPE_INT_ARGB);
        tray.paint(img.createGraphics());
        return img.getRGB(0, 0, img.getWidth(), img.getHeight(), null, 0, img.getWidth());
    }

    @Test
    @DisplayName("JU-W65 FR-46 FR-51: after a surprise the tray shows the dice that the surprise rolled, and no old die")
    void trayAfterSurprise() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            GameScreenPanel hard = screen(Difficulty.HARD);
            GameController controller = new GameController(null, hard, null, null, null, new SoundController(SoundPlayer.silent()));
            hard.showRoll(DiceRoll.withMultiplier(5, 2));
            int[] fiveAndTwo = tray(hard);
            hard.showRoll(DiceRoll.withMultiplier(3, 4));
            assertFalse(Arrays.equals(fiveAndTwo, tray(hard)), "other dice look different");
            controller.onSurpriseResolved(rolled(SurpriseEvent.ULTRA_BOOST, 5, 2));
            assertTrue(Arrays.equals(fiveAndTwo, tray(hard)), "both dice of the UltraBoost");

            GameScreenPanel easy = screen(Difficulty.EASY);
            easy.showRoll(DiceRoll.stepOnly(5));
            controller.onSurpriseResolved(rolled(SurpriseEvent.MOVE_OPPONENT, 5, 0));
            assertTrue(Arrays.equals(tray(easy), tray(hard)), "one die was rolled, so it is alone, as on the easy level");
        });
    }
}
