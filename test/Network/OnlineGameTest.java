package Network;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.Predicate;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import Model.Difficulty;
import Model.Game;

/**
 * JUnit 5 tests of a game over Wi-Fi (Exercise 7): JU-W75 to JU-W81. Whole games are played over real
 * connections, and all the computers have to see the same boards from the first roll to the last.
 *
 * @author Waseem Abu Fanna (Zebra) – Exercise 7
 */
class OnlineGameTest {

    private List<Computer> all = new ArrayList<Computer>();

    private static boolean over(Computer c) {
        return c.online.getGame().isOver();
    }

    @AfterEach
    void leave() throws Exception {
        for (Computer c : all) {
            Computer.run(c.room::close);
        }
    }

    /** @return how many of the computers say this */
    private int count(Predicate<Computer> what) throws Exception {
        return Computer.swing(() -> (int) all.stream().filter(what).count());
    }

    /** Everybody plays until this is true on all the computers. */
    private void play(Random random, Predicate<Computer> until) throws Exception {
        long end = System.nanoTime() + 60_000_000_000L;
        while (count(until) < all.size()) {
            assertTrue(System.nanoTime() < end, "the game does not go on");
            assertTrue(count(c -> c.online.isMyTurn()) <= 1, "two players can act at the same time");
            for (Computer c : all) {
                assertNull(c.reason, c.name);
                Computer.run(() -> c.step(random));
            }
        }
    }

    @ParameterizedTest(name = "{0}, {1} players")
    @CsvSource({"EASY, 2", "EASY, 3", "EASY, 4", "MEDIUM, 2", "MEDIUM, 3", "MEDIUM, 4", "HARD, 2", "HARD, 3", "HARD, 4"})
    @DisplayName("JU-W75: a whole game is the same on all the computers, also when some of them are slow")
    void wholeGame(Difficulty level, int players) throws Exception {
        all = Computer.game(level, players);
        play(new Random(players), OnlineGameTest::over);
        List<String> boards = all.get(0).boards;
        assertTrue(boards.get(boards.size() - 1).startsWith("over:"));
        for (Computer c : all) {
            assertEquals(boards, c.boards, c.name + " sees the same game as the host");
        }
    }

    @Test
    @DisplayName("JU-W76: when a player leaves in the middle, all the others hear who it was, and the game stops")
    void leaving() throws Exception {
        for (int who = 0; who < 3; who++) {
            all = Computer.game(Difficulty.MEDIUM, 3);
            play(new Random(who), c -> c.boards.size() >= 40);
            Computer gone = all.remove(who);
            Computer.run(gone.room::close);
            for (Computer c : all) {
                Computer.await(() -> {
                    c.step(new Random());
                    return c.reason != null;
                });
                assertEquals(gone.name + " יצא מהמשחק או התנתק, ולכן המשחק נגמר.", c.reason);
            }
            assertNull(gone.reason, "who left does not need to be told");
        }
    }

    @Test
    @DisplayName("JU-W77: a player who finished can leave and the others play on, but without the host the game stops")
    void leavingAfterFinishing() throws Exception {
        boolean guestWon = false;
        boolean hostWon = false;
        for (int i = 0; i < 50 && !(guestWon && hostWon); i++) {
            all = Computer.game(Difficulty.EASY, 3);
            Random random = new Random(i);
            play(random, c -> c.online.getGame().getPlayers().stream().anyMatch(p -> p.getPlace() == 1));
            Computer winner = all.stream().filter(c -> c.online.getMe().getPlace() == 1).findFirst().get();
            Computer.run(winner.room::close);
            all.remove(winner);
            if (winner.name.equals("Host")) {
                for (Computer c : all) {
                    // sometimes this player gets home in the same turn: then the game is over, and nothing is told
                    Computer.await(() -> {
                        c.step(random);
                        return c.reason != null || over(c);
                    });
                    hostWon |= c.reason != null;
                }
            } else {
                guestWon = true;
                play(random, OnlineGameTest::over);
                assertEquals(all.get(0).boards, all.get(1).boards);
            }
            leave();
        }
        assertTrue(guestWon && hostWon);
    }

    @Test
    @DisplayName("JU-W78: what a player did before leaving still arrives, and after the end leaving says nothing")
    void leavingAtTheEnd() throws Exception {
        all = Computer.game(Difficulty.EASY, 3);
        play(new Random(1), OnlineGameTest::over);
        Computer.run(all.get(1).room::close);
        Computer.run(all.get(0).room::close);
        Computer last = all.get(2);
        Thread.sleep(300);
        for (int i = 0; i < 20; i++) {
            Computer.run(() -> last.online.showNext(move -> { }));
        }
        assertNull(last.reason);
        assertEquals(all.get(0).boards, last.boards);
    }

    @Test
    @DisplayName("JU-W79: a changed program cannot play in the turn of another player: the game stops on the other computers")
    void outOfTurn() throws Exception {
        String[] reasons = {"המשחק כבר לא זהה", "Guest2 יצא"};
        for (int as = 0; as < 2; as++) {
            all = Computer.game(Difficulty.EASY, 3);
            // it is the turn of the host, and Guest2 rolls: once as itself, and once as the host
            String seat = as == 0 ? "2" : "0";
            Computer.run(() -> all.get(2).room.send(seat, "ROLL", "6", "0"));
            for (Computer c : all.subList(0, 2)) {
                Computer.await(() -> {
                    c.online.showNext(c.online.getGame()::move);
                    return c.reason != null;
                });
                assertTrue(c.reason.startsWith(reasons[as]), c.reason);
            }
            leave();
        }
    }

    @Test
    @DisplayName("JU-W80: a mistake in the screen, that lets a player act in the turn of another one, is reported and not sent")
    void screenMistake() throws Exception {
        all = Computer.game(Difficulty.EASY, 2);
        Computer host = all.get(0);
        assertThrows(IllegalStateException.class, () -> Computer.run(() -> all.get(1).online.getGame().roll()));
        Thread.sleep(200);
        Computer.run(() -> host.online.showNext(host.online.getGame()::move));
        assertNull(host.reason);
        assertEquals(0, host.boards.size(), "nothing happened on the other computer");
    }

    @Test
    @DisplayName("JU-W81: when the dice are not the same on two computers, the game stops at once")
    void otherDice() throws Exception {
        all = Computer.game(Difficulty.EASY, 2);
        Computer guest = all.get(1);
        Game game = guest.online.getGame();
        Computer.run(() -> guest.online.arrived(new String[]{"0", "ROLL", "7", "0"}));
        Computer.run(() -> guest.online.showNext(game::move));
        Computer.await(() -> guest.reason != null);
        assertTrue(guest.reason.startsWith("המשחק כבר לא זהה"), guest.reason);
        Computer.await(() -> {
            all.get(0).online.showNext(all.get(0).online.getGame()::move);
            return all.get(0).reason != null;
        });
    }
}
