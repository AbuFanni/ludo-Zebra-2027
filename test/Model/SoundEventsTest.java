package Model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import javax.swing.JButton;
import javax.swing.JPanel;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import Controller.SoundController;
import View.MainFrame;
import View.Song;
import View.Sound;
import View.SoundPlayer;

/**
 * JUnit 5 tests of the sounds of the game (Exercise 7): which sound each event has, and when.
 * JU-W16 to JU-W23, JU-W30 and JU-W31. Nothing is heard: a list writes down what the game asked to play.
 * <p>
 * The class is in {@code test/Model} because it builds the results of the game, and their
 * constructors are package-private.
 *
 * @author Waseem Abu Fanna (Zebra) – Exercise 7
 */
class SoundEventsTest {

    /** Writes down every sound as "NAME+delay". */
    private static final class Notes implements SoundPlayer {
        final List<String> played = new ArrayList<String>();
        private boolean muted;

        @Override
        public void play(Sound sound, int delayMillis) {
            played.add(sound + "+" + delayMillis);
        }

        @Override
        public void setMusic(double volume) {
            played.add("music " + volume);
        }

        @Override
        public void setSong(Song song) {
            played.add("song " + song.name());
        }

        @Override
        public void setVolume(double volume) {
            played.add("volume " + volume);
        }

        @Override
        public void setMuted(boolean muted) {
            this.muted = muted;
        }

        @Override
        public boolean isMuted() {
            return muted;
        }
    }

    private final long[] now = {5000};
    private final Notes notes = new Notes();
    private final SoundController sounds = new SoundController(notes, () -> now[0]);
    private final Player red = new Player("A", PlayerColor.RED, 0);
    private final Player blue = new Player("B", PlayerColor.BLUE, 1);
    private final Pawn pawn = red.getPawns().get(0);
    private final List<Pawn> nobody = Collections.<Pawn>emptyList();
    private final List<Pawn> one = Collections.singletonList(blue.getPawns().get(0));

    private void played(String... expected) {
        assertEquals(Arrays.asList(expected), notes.played);
    }

    private MoveResult moved(List<Pawn> captured, boolean home) {
        return new MoveResult(new Move(pawn, 3, 8, false), captured, home, false, false, false);
    }

    private AnswerResult answered(boolean correct, List<Pawn> captured, boolean home) {
        Question q = DefaultQuestions.all().get(0);
        return new AnswerResult(new AnswerCheck(q, 0, correct), pawn, 8, 9, AnswerResult.Limit.NONE, captured, home,
                false, false, false, null);
    }

    private SurpriseResult surprise(int stepRoll, List<Pawn> captured, boolean home) {
        return new SurpriseResult(SurpriseEvent.MOVE_OPPONENT, pawn, pawn, 8, 9, stepRoll, 0, false,
                AnswerResult.Limit.NONE, captured, home, false, false, false, false, false);
    }

    @Test
    @DisplayName("JU-W16: every roll of a real game plays the dice at once")
    void rollPlaysDice() {
        int[] rolls = {3, 6};
        int[] i = {0};
        Game g = new Game(BoardBuilder.build(Difficulty.EASY, new Random(1)), Arrays.asList(red, blue),
                () -> rolls[i[0]++], () -> 0L);
        g.addListener(sounds);
        g.roll();
        g.roll();
        played("DICE+0", "DICE+0");
    }

    @Test
    @DisplayName("JU-W17: leaving the castle has its own sound, and no step on square 0")
    void leavingTheCastle() {
        sounds.moveStarts(new Move(pawn, Pawn.IN_BASE, 0, false));
        sounds.pawnStepped(0);
        sounds.onMoved(new MoveResult(new Move(pawn, Pawn.IN_BASE, 0, false), nobody, false, false, true, false));
        played("LEAVE+0");
    }

    @Test
    @DisplayName("JU-W18: one step sound for each square, and in a fast move never closer than 100 ms")
    void stepsDoNotCrowd() {
        sounds.moveStarts(new Move(pawn, 0, 5, false));
        for (int k = 1; k <= 5; k++) {
            now[0] += 180;
            sounds.pawnStepped(k);
        }
        played("STEP+0", "STEP+0", "STEP+0", "STEP+0", "STEP+0");
        notes.played.clear();
        for (int k = 1; k <= 30; k++) { // a move of 30 squares: 80 ms for each
            now[0] += 80;
            sounds.pawnStepped(k);
        }
        assertEquals(15, notes.played.size());
    }

    @Test
    @DisplayName("JU-W19: a capture and a pawn that gets home have sounds, a plain move does not")
    void landing() {
        sounds.onMoved(moved(nobody, false));
        played();
        sounds.onMoved(moved(one, false));
        now[0] += 5000;
        sounds.onMoved(moved(nobody, true));
        played("CAPTURE+0", "HOME+0");
    }

    @Test
    @DisplayName("JU-W20: right and wrong answers sound different, and a capture after them waits")
    void answers() {
        sounds.onAnswered(answered(true, one, false));
        now[0] += 5000;
        sounds.onAnswered(answered(false, nobody, false));
        played("CORRECT+0", "CAPTURE+" + Sound.CORRECT.getLeadMillis(), "WRONG+0");
    }

    @Test
    @DisplayName("JU-W21: capture and question at the same moment are heard one after the other")
    void captureThenQuestion() {
        sounds.onMoved(moved(one, false));
        now[0] += 20;
        sounds.questionOpens();
        played("CAPTURE+0", "QUESTION+" + (Sound.CAPTURE.getLeadMillis() - 20));
    }

    @Test
    @DisplayName("JU-W22: a surprise that rolls a die plays the dice, and then the capture")
    void surprises() {
        sounds.surpriseOpens();
        now[0] += 5000;
        sounds.onSurpriseResolved(surprise(4, one, false));
        now[0] += 5000;
        sounds.onSurpriseResolved(surprise(0, nobody, true));
        played("SURPRISE+0", "DICE+0", "CAPTURE+" + Sound.DICE.getLeadMillis(), "HOME+0");
    }

    @Test
    @DisplayName("JU-W30: the music goes on through all the screens, lower in the game, and stops when the window is hidden")
    void musicOnAllScreens() {
        for (String card : new String[]{MainFrame.MENU, MainFrame.SETUP, MainFrame.GAME, MainFrame.GAME_OVER,
                MainFrame.HISTORY, MainFrame.QUESTIONS}) {
            sounds.screenShown(card);
        }
        sounds.windowHidden();
        played("music 1.0", "music 1.0", "music 0.45", "music 1.0", "music 1.0", "music 1.0", "music 0.0");
    }

    @Test
    @DisplayName("JU-W31: a button is heard once when the mouse comes over it, and once for a click")
    void buttons() {
        JButton play = new JButton();
        JButton roll = new JButton();
        JPanel inside = new JPanel();
        inside.add(play);
        JPanel screen = new JPanel();
        screen.add(inside);
        screen.add(roll);
        sounds.addHoverSound(play);
        sounds.addClickSounds(screen, roll);
        play.getModel().setRollover(true);
        play.doClick(0);
        play.getModel().setRollover(false);
        roll.doClick(0);
        played("HOVER+0", "CLICK+0");
    }

    @Test
    @DisplayName("JU-W23: the speaker button turns the sounds off and on")
    void toggle() {
        assertTrue(sounds.isOn());
        assertFalse(sounds.toggle());
        assertTrue(notes.isMuted());
        assertTrue(sounds.toggle());
        assertFalse(notes.isMuted());
    }
}
