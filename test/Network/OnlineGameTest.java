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
import Model.Player;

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
    @DisplayName("JU-W76: when a guest leaves in the middle, the computer plays on for this player, the same for all the others")
    void guestLeaves() throws Exception {
        for (int i = 0; i < 6; i++) {
            all = Computer.game(Difficulty.values()[i % 3], 3);
            int seat = 1 + i % 2;
            int moment = 15 + 17 * i;
            play(new Random(i), c -> c.boards.size() >= moment || over(c));
            Computer gone = all.remove(seat);
            Computer.run(gone.room::close);
            play(new Random(i), OnlineGameTest::over);
            assertEquals(all.get(0).boards, all.get(1).boards);
            for (Computer c : all) {
                Player left = c.online.getGame().getPlayers().get(seat);
                assertTrue(left.isComputer() || left.getPlace() > 0, c.name);
                assertEquals(3, c.online.getGame().getRanking().size(), c.name);
            }
            assertNull(gone.reason, "who left does not need to be told");
            leave();
        }
    }

    @Test
    @DisplayName("JU-W90: when the host leaves a game of three the others hear who it was, and a game of two goes on against the computer")
    void hostLeaves() throws Exception {
        for (int players = 2; players <= 3; players++) {
            all = Computer.game(Difficulty.HARD, players);
            play(new Random(players), c -> c.boards.size() >= 40);
            Computer host = all.remove(0);
            assertEquals(players == 3, Computer.swing(host.online::endsWithoutMe));
            assertEquals(players == 2, Computer.swing(host.online::goesOnWithoutMe));
            Computer.run(host.room::close);
            if (players == 2) {
                play(new Random(players), OnlineGameTest::over);
                assertEquals(2, all.get(0).online.getGame().getRanking().size());
                continue;
            }
            for (Computer c : all) {
                Computer.await(() -> {
                    c.step(new Random());
                    return c.reason != null;
                });
                assertEquals("Host יצא מהמשחק או התנתק, ולכן המשחק נגמר.", c.reason);
            }
        }
    }

    @Test
    @DisplayName("JU-W91: both guests leave and the host plays on with two computers; or a guest and the host leave, and the last one plays on")
    void lastPerson() throws Exception {
        for (int stays = 0; stays < 3; stays++) {
            all = Computer.game(Difficulty.MEDIUM, 3);
            play(new Random(stays), c -> c.boards.size() >= 30);
            Computer last = all.get(stays);
            for (int seat = 2; seat >= 0; seat--) { // the host last, so the computer already plays for the other guest
                if (seat != stays) {
                    Computer gone = all.remove(seat);
                    Player left = last.online.getGame().getPlayers().get(seat);
                    Computer.run(gone.room::close);
                    play(new Random(seat), c -> c != last || left.isComputer() || left.getPlace() > 0 || over(c));
                }
            }
            play(new Random(stays), OnlineGameTest::over);
            assertNull(last.reason);
            assertEquals(3, last.online.getGame().getRanking().size());
        }
    }

    @Test
    @DisplayName("JU-W97: whole games that started early, with every number of people and computers, are the same everywhere")
    void startedEarly() throws Exception {
        for (int people = 1; people <= 3; people++) {
            for (int computers = people == 1 ? 1 : 0; people + computers <= 4; computers++) {
                Computer host = Computer.host(Difficulty.values()[(people + computers) % 3], 4);
                all = new ArrayList<Computer>();
                all.add(host);
                for (int i = 1; i < people; i++) {
                    Computer guest = new Computer("Guest" + i, i).join(host.code());
                    all.add(guest);
                    int here = i + 1;
                    Computer.await(() -> guest.here == here && host.here == here);
                }
                int add = computers;
                Computer.run(() -> ((Host) host.room).startNow(add));
                assertThrows(IllegalStateException.class, () -> Computer.run(() -> ((Host) host.room).startNow(0)));
                for (Computer c : all) {
                    Computer.await(() -> c.online != null);
                }
                play(new Random(people), OnlineGameTest::over);
                for (Computer c : all) {
                    assertEquals(host.boards, c.boards, people + " people and " + computers + " computers, " + c.name);
                    assertEquals(people + computers, c.online.getGame().getRanking().size());
                    assertEquals(computers, c.online.getGame().getPlayers().stream().filter(Player::isComputer).count());
                }
                leave();
            }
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
    @DisplayName("JU-W79: a changed program cannot play in the turn of another player: the game stops, or this program is thrown out")
    void outOfTurn() throws Exception {
        for (int as = 0; as < 2; as++) {
            all = Computer.game(Difficulty.EASY, 3);
            // it is the turn of the host, and Guest2 rolls: once as itself, and once as the host
            String seat = as == 0 ? "2" : "0";
            Computer.run(() -> all.get(2).room.send(seat, "ROLL", "6", "0"));
            for (Computer c : all.subList(0, 2)) {
                Player changed = c.online.getGame().getPlayers().get(2);
                Computer.await(() -> {
                    c.online.showNext(c.online.getGame()::move);
                    return c.reason != null || changed.isComputer();
                });
                if (as == 0) {
                    assertTrue(c.reason.startsWith("המשחק כבר לא זהה"), c.reason);
                } else {
                    assertNull(c.reason, "the host threw it out, and the computer plays on for it");
                }
                assertEquals(0, c.boards.stream().filter(b -> b.startsWith("Guest2")).count(), "it did not play");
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
    @DisplayName("JU-W81: when the dice are not the same on two computers, this one stops at once, and the computer plays on for it")
    void otherDice() throws Exception {
        all = Computer.game(Difficulty.EASY, 2);
        Computer guest = all.get(1);
        Game game = guest.online.getGame();
        Computer.run(() -> guest.online.arrived(new String[]{"0", "ROLL", "7", "0"}));
        Computer.run(() -> guest.online.showNext(game::move));
        Computer.await(() -> guest.reason != null);
        assertTrue(guest.reason.startsWith("המשחק כבר לא זהה"), guest.reason);
        Computer host = all.get(0);
        Computer.await(() -> {
            host.online.showNext(host.online.getGame()::move);
            return host.online.getGame().getPlayers().get(1).isComputer();
        });
        assertNull(host.reason);
    }
}
