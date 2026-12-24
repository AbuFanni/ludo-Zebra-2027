package Controller;

import java.awt.Component;
import java.awt.Container;
import java.util.Arrays;
import java.util.List;
import java.util.function.LongSupplier;
import javax.swing.AbstractButton;
import javax.swing.JComboBox;
import javax.swing.JScrollBar;

import Model.AnswerResult;
import Model.GameListener;
import Model.Move;
import Model.MoveResult;
import Model.Pawn;
import Model.RollResult;
import Model.SurpriseResult;
import View.MainFrame;
import View.Sound;
import View.SoundButton;
import View.SoundPlayer;

/**
 * Decides which sound each event of the game and of the menu has. It is one more {@link GameListener} (Observer), so
 * the rules of the game do not know that there are sounds.
 * <p>
 * Two events can come at the same moment, for example a pawn that captures and lands on a question.
 * Then the second sound waits until the main part of the first one was heard.
 *
 * @author Waseem Abu Fanna (Zebra) – Exercise 7
 */
public final class SoundController implements GameListener {

    /** A long move is shown fast, up to 60 milliseconds a square. The hooves do not come closer than this. */
    static final int STEP_GAP_MILLIS = 100;
    /** How loud the music is during a game. */
    static final double MUSIC_IN_GAME = 0.45;

    private final SoundPlayer player;
    private final LongSupplier millis;
    /** From this time on, a new event is heard at once. */
    private long freeAt = Long.MIN_VALUE;
    private long nextStepAt = Long.MIN_VALUE;

    public SoundController(SoundPlayer player) {
        this(player, () -> System.nanoTime() / 1_000_000L);
    }

    /** @param millis the clock, in milliseconds (a clock of its own in the tests) */
    public SoundController(SoundPlayer player, LongSupplier millis) {
        this.player = player;
        this.millis = millis;
    }

    /** Turns the sounds off or on. @return true if they are on now */
    public boolean toggle() {
        player.setMuted(!player.isMuted());
        return isOn();
    }

    public boolean isOn() {
        return !player.isMuted();
    }

    /** A click on any of the speakers turns the sounds off or on, and all of them show it. */
    public void bindSpeakers(SoundButton... speakers) {
        for (SoundButton speaker : speakers) {
            speaker.addActionListener(e -> {
                boolean on = toggle();
                for (SoundButton s : speakers) {
                    s.setSoundOn(on);
                }
            });
        }
    }

    // ------------------------------------------------------------ the menu

    /**
     * Another screen is shown. The music goes on through all the screens, and in the game it is lower,
     * so the sounds of the game are heard over it.
     */
    public void screenShown(String card) {
        player.setMusic(MainFrame.GAME.equals(card) ? MUSIC_IN_GAME : 1);
    }

    /** No music while the window is hidden. */
    public void windowHidden() {
        player.setMusic(0);
    }

    /** A soft note when the mouse comes over the button. */
    public void addHoverSound(AbstractButton button) {
        boolean[] over = {false};
        button.addChangeListener(e -> {
            boolean now = button.getModel().isRollover();
            if (now && !over[0]) {
                player.play(Sound.HOVER, 0);
            }
            over[0] = now;
        });
    }

    /**
     * Gives a click sound to all the buttons inside a part of the screen, also the deep ones. The
     * speaker and the roll button have sounds of their own, and the arrows of lists have none.
     */
    public void addClickSounds(Container part, Component... without) {
        for (Component c : part.getComponents()) {
            if (Arrays.asList(without).contains(c) || c instanceof SoundButton || c instanceof JScrollBar
                    || c instanceof JComboBox) {
                continue;
            }
            if (c instanceof AbstractButton) {
                ((AbstractButton) c).addActionListener(e -> player.play(Sound.CLICK, 0));
            } else if (c instanceof Container) {
                addClickSounds((Container) c, without);
            }
        }
    }

    public void menuDiceRolled() {
        player.play(Sound.DICE, 0);
    }

    public void logoJumped() {
        player.play(Sound.HOP, 0);
    }

    // ------------------------------------------------------------ from the game screen

    /** A pawn starts to move on the board, before the game makes the move. */
    public void moveStarts(Move move) {
        if (move.getFrom() == Pawn.IN_BASE) {
            event(Sound.LEAVE);
        }
    }

    /**
     * The moving pawn came to a square.
     *
     * @param pathIndex the square on the path of the pawn. Square 0 has no step: a pawn comes to it only
     *                  from the castle, and that has a sound of its own
     */
    public void pawnStepped(int pathIndex) {
        long now = millis.getAsLong();
        if (pathIndex > 0 && now >= nextStepAt) {
            nextStepAt = now + STEP_GAP_MILLIS;
            player.play(Sound.STEP, 0);
        }
    }

    /** The question window opens. */
    public void questionOpens() {
        event(Sound.QUESTION);
    }

    /** The surprise window opens. */
    public void surpriseOpens() {
        event(Sound.SURPRISE);
    }

    // ------------------------------------------------------------ GameListener

    @Override
    public void onRolled(RollResult result) {
        player.play(Sound.DICE, 0); // the answer to a click, so it never waits
    }

    @Override
    public void onMoved(MoveResult result) {
        landed(result.getCaptured(), result.isReachedFinish());
    }

    @Override
    public void onAnswered(AnswerResult result) {
        event(result.getCheck().isCorrect() ? Sound.CORRECT : Sound.WRONG);
        landed(result.getCaptured(), result.isReachedFinish());
    }

    @Override
    public void onSurpriseResolved(SurpriseResult result) {
        if (result.getStepRoll() > 0) {
            event(Sound.DICE);
        }
        landed(result.getCaptured(), result.isReachedFinish());
    }

    private void landed(List<Pawn> captured, boolean home) {
        if (!captured.isEmpty()) {
            event(Sound.CAPTURE);
        }
        if (home) {
            event(Sound.HOME);
        }
    }

    private void event(Sound sound) {
        long now = millis.getAsLong();
        long start = Math.max(now, freeAt);
        freeAt = start + sound.getLeadMillis();
        player.play(sound, (int) (start - now));
    }
}
