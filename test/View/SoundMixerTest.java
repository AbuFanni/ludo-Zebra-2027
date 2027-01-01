package View;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CountDownLatch;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import javax.sound.sampled.SourceDataLine;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import Model.BoardBuilder;
import Model.Difficulty;
import Model.Game;
import Model.Move;
import Model.Player;
import Model.PlayerColor;

/**
 * JUnit 5 tests of {@link SoundMixer} and of the squares that {@link BoardPanel} reports for the step
 * sounds (Exercise 7): JU-W24 to JU-W29, JU-W32, JU-W33 and JU-W66. The mixer runs without speakers, so nothing
 * is heard.
 *
 * @author Waseem Abu Fanna (Zebra) – Exercise 7
 */
@Timeout(value = 10, unit = TimeUnit.SECONDS)
class SoundMixerTest {

    private static final int BYTES = SoundMixer.BLOCK_FRAMES * 4;
    private final SoundMixer mixer = new SoundMixer();

    @BeforeEach
    void load() throws Exception {
        mixer.load();
    }

    /** @return the loudest value in the next block of 10 ms, 0 to 1 */
    private double nextBlock() {
        byte[] block = new byte[BYTES];
        mixer.mix(block);
        int top = 0;
        for (int i = 0; i < block.length; i += 2) {
            top = Math.max(top, Math.abs((short) ((block[i] & 0xFF) | (block[i + 1] << 8))));
        }
        return top / 32768.0;
    }

    @Test
    @DisplayName("JU-W24: every sound file is in the JAR, is heard, is not cut, and ends within 3 seconds")
    void allFiles() {
        for (Sound s : Sound.values()) {
            for (int take = 0; take < s.getTakes(); take++) {
                mixer.play(s, take, 0);
                double top = 0;
                int blocks = 0;
                while (mixer.activeCount() > 0) {
                    top = Math.max(top, nextBlock());
                    blocks++;
                }
                String name = s + " take " + take;
                assertTrue(top > 0.08 && top < 0.98, name + " loudest " + top);
                assertTrue(blocks >= 10 && blocks <= 300, name + " takes " + blocks * 10 + " ms");
            }
        }
    }

    @Test
    @DisplayName("JU-W33: the dice get all their 8 sounds at random, never the same one twice in a row; steps go in order")
    void takes() {
        Set<Integer> heard = new HashSet<Integer>();
        int last = -1;
        for (int i = 0; i < 400; i++) {
            mixer.play(Sound.DICE, 0);
            int take = mixer.lastTake(Sound.DICE);
            assertTrue(take != last, "roll " + i + " is the same as the one before: " + take);
            heard.add(take);
            last = take;
        }
        assertEquals(8, heard.size());
        for (int i = 0; i < 20; i++) {
            mixer.play(Sound.STEP, 0);
            assertEquals(i % 8, mixer.lastTake(Sound.STEP));
        }
    }

    @Test
    @DisplayName("JU-W25: a sound with a delay of 200 ms starts after 200 ms")
    void delay() {
        assertTrue(blocks(0, 0).get(0) > 0, "without a delay it starts at once");
        for (int take = 0; take < Sound.DICE.getTakes(); take++) {
            List<Double> now = blocks(take, 0);
            List<Double> later = blocks(take, 200);
            assertEquals(Collections.nCopies(20, 0.0), later.subList(0, 20), "200 ms of silence, take " + take);
            assertEquals(now, later.subList(20, later.size()), "then the same sound, take " + take);
        }
    }

    /** @return the loudest value of every block of 10 ms, until this dice sound ends */
    private List<Double> blocks(int take, int delayMillis) {
        List<Double> blocks = new ArrayList<Double>();
        mixer.play(Sound.DICE, take, delayMillis);
        while (mixer.activeCount() > 0) {
            blocks.add(nextBlock());
        }
        assertTrue(Collections.max(blocks) > 0.08, "heard, take " + take);
        return blocks;
    }

    @Test
    @DisplayName("JU-W26: many sounds together stay inside the range, and a quiet sound is not changed")
    void manyTogether() {
        for (int i = 0; i < 12; i++) {
            mixer.play(Sound.DICE, 0);
            mixer.play(Sound.CAPTURE, 0);
        }
        while (mixer.activeCount() > 0) {
            assertTrue(nextBlock() <= 1.0);
        }
        assertEquals(0.5, SoundMixer.soft(0.5));
        assertEquals(-0.8, SoundMixer.soft(-0.8));
        assertTrue(SoundMixer.soft(9) <= 1 && SoundMixer.soft(-9) >= -1);
        assertTrue(SoundMixer.soft(1.1) > SoundMixer.soft(1.0));
    }

    @Test
    @DisplayName("JU-W66: when the speakers disappear, the sound thread tries again 10 times a second and not without a pause")
    void speakersDisappear() throws Exception {
        AtomicInteger blocks = new AtomicInteger();
        SourceDataLine gone = (SourceDataLine) Proxy.newProxyInstance(getClass().getClassLoader(),
                new Class<?>[] {SourceDataLine.class}, (line, method, args) -> {
                    blocks.incrementAndGet(); // the only call is write, and it returns at once: nothing was written
                    return 0;
                });
        mixer.setMusic(1);
        Thread sounds = new Thread(() -> {
            try {
                mixer.playOn(gone);
            } catch (InterruptedException e) {
                // the end of the test
            }
        });
        sounds.start();
        Thread.sleep(500);
        sounds.interrupt();
        sounds.join();
        assertTrue(blocks.get() >= 1 && blocks.get() <= 6, blocks + " tries in half a second");
    }

    @Test
    @DisplayName("JU-W27: mute stops the sounds within 10 ms, and nothing plays until it is turned on")
    void mute() {
        mixer.play(Sound.HOME, 0);
        mixer.play(Sound.QUESTION, 900);
        nextBlock();
        mixer.setMuted(true);
        nextBlock();
        assertEquals(0, mixer.activeCount());
        mixer.play(Sound.DICE, 0);
        assertEquals(0, nextBlock());
        mixer.setMuted(false);
        mixer.play(Sound.DICE, 0);
        assertEquals(1, mixer.activeCount());
    }

    @Test
    @DisplayName("JU-W32: the music plays on and on, fades out softly, and stops at once on mute")
    void tune() {
        assertTrue(mixer.isQuiet());
        mixer.setMusic(1);
        for (int second = 0; second < 60; second++) { // the tune is 24 seconds long
            double top = 0;
            for (int i = 0; i < 100; i++) {
                top = Math.max(top, nextBlock());
            }
            assertTrue(top > 0.005 && top < 0.25, "second " + second + ": " + top);
        }
        mixer.setMusic(0);
        nextBlock();
        assertTrue(!mixer.isQuiet());
        for (int i = 0; i < 70; i++) {
            nextBlock();
        }
        assertTrue(mixer.isQuiet());
        mixer.setMusic(1);
        for (int i = 0; i < 100; i++) {
            nextBlock();
        }
        mixer.setMuted(true);
        nextBlock();
        nextBlock();
        assertTrue(mixer.isQuiet());
        assertEquals(0, nextBlock());
    }

    @Test
    @DisplayName("JU-W28: eight steps in a row are eight different files")
    void differentSteps() {
        List<String> heard = new ArrayList<String>();
        for (int i = 0; i < 8; i++) {
            mixer.play(Sound.STEP, 0);
            StringBuilder b = new StringBuilder();
            while (mixer.activeCount() > 0) {
                b.append(nextBlock()).append(' ');
            }
            assertTrue(!heard.contains(b.toString()), "step " + i + " is the same as an earlier one");
            heard.add(b.toString());
        }
    }

    @Test
    @DisplayName("JU-W29: the board reports every square of a move once, in order, before the move is made")
    void squaresOfAMove() throws Exception {
        List<Player> players = Arrays.asList(new Player("A", PlayerColor.RED, 0), new Player("B", PlayerColor.BLUE, 1));
        Game game = new Game(BoardBuilder.build(Difficulty.EASY, new Random(7)), players, () -> 1, () -> 0L);
        List<Integer> squares = new ArrayList<Integer>();
        CountDownLatch done = new CountDownLatch(1);
        SwingUtilities.invokeAndWait(() -> {
            BoardPanel board = new BoardPanel();
            board.setSize(640, 640);
            board.setGame(game);
            board.setStepListener(squares::add);
            board.animateMove(new Move(players.get(0).getPawns().get(0), 2, 7, false), () -> {
                squares.add(-100); // the moment the game makes the move
                done.countDown();
            });
        });
        assertTrue(done.await(5, TimeUnit.SECONDS));
        assertEquals(Arrays.asList(3, 4, 5, 6, 7, -100), squares);
    }
}
