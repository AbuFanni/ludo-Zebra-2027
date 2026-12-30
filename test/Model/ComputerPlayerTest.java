package Model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestReporter;
import org.junit.jupiter.api.Timeout;

/**
 * JUnit 5 tests of the game against the computer, the model part (Exercise 7, bonus): JU-M18 to JU-M27,
 * and JU-M35 to JU-M37 with two and three computers.
 * All the random sources have a fixed seed, so every run checks the same games.
 *
 * @author Mohamed Shini (Zebra) – Exercise 7
 */
@Timeout(value = 30, unit = TimeUnit.SECONDS)
class ComputerPlayerTest {

    private static final List<PlayerColor> COLORS = Arrays.asList(PlayerColor.RED, PlayerColor.BLUE);

    // ------------------------------------------------------------------ help

    private static List<Player> twoComputers() {
        return Arrays.asList(new Player("A", PlayerColor.GREEN, 0, true), new Player("B", PlayerColor.BLUE, 1, true));
    }

    private static Game game(Board b, int step) {
        return new Game(b, twoComputers(), () -> step, () -> 0L);
    }

    private static Pawn pawn(Game g, int player, int n) {
        return g.getPlayers().get(player).getPawns().get(n);
    }

    /** Puts a piece of the blue player on the square that is number greenIndex on the path of the green one. */
    private static void putBlue(Game g, int n, int greenIndex) {
        Square s = g.getBoard().getPath(PlayerColor.GREEN).get(greenIndex);
        int at = g.getBoard().getPath(PlayerColor.BLUE).indexOf(s);
        assertTrue(at > 0, "the square is on the path of both players");
        pawn(g, 1, n).setPathIndex(at);
    }

    /** An easy board on which these squares of the green path are regular and open to both players. */
    private static Board plainBoard(int... greenIndexes) {
        for (int seed = 1; seed < 5000; seed++) {
            Board b = BoardBuilder.build(Difficulty.EASY, new Random(seed));
            boolean fits = true;
            for (int i : greenIndexes) {
                Square s = b.getPath(PlayerColor.GREEN).get(i);
                fits &= s.getKind() == SquareKind.REGULAR && b.getPath(PlayerColor.BLUE).indexOf(s) > 0;
            }
            if (fits) {
                return b;
            }
        }
        throw new AssertionError("no such board");
    }

    /** Plays a whole game between two computers. @return the winner, 0 or 1 */
    private static int play(Difficulty d, Difficulty first, Difficulty second, long seed) {
        Random random = new Random(seed);
        return play(d, twoComputers(), random, new ComputerPlayer(first, random), new ComputerPlayer(second, random))
                .getRanking().get(0).getTurnOrder();
    }

    /** Plays a whole game. @param minds who chooses for each player, in the order of the turns */
    private static Game play(Difficulty d, List<Player> players, Random random, ComputerPlayer... minds) {
        Game g = new Game(BoardBuilder.build(d, random), players, DiceSet.forLevel(d, random), () -> 0L,
                new QuestionDeck(DefaultQuestions.all(), random), new SurpriseDeck(random));
        for (int actions = 0; !g.isOver(); actions++) {
            assertTrue(actions < 20000, "the game ends, " + d + ", " + players.size() + " players");
            ComputerPlayer mind = minds[g.getPlayerToAct().getTurnOrder()];
            switch (g.getPhase()) {
                case ROLL:
                    g.roll();
                    break;
                case MOVE:
                    g.move(mind.chooseMove(g)); // throws if the move is not legal
                    break;
                case QUESTION:
                    g.answer(mind.chooseAnswer(g.getPendingQuestion()));
                    break;
                default:
                    SurpriseHandler s = g.getSurprises();
                    Pawn target = mind.chooseTarget(s);
                    if (target != null) {
                        s.moveOpponent(target);
                    } else if (s.getPendingSurprise() == SurpriseEvent.ULTRA_BOOST) {
                        s.rollUltraBoost();
                    } else {
                        s.resolveSurprise();
                    }
                    break;
            }
        }
        return g;
    }

    /** @return how many percent of the games the first one wins; each one starts half of them */
    private static int winsOf(Difficulty board, Difficulty better, Difficulty other, int games) {
        int wins = 0;
        for (int i = 0; i < games; i++) {
            wins += i % 2 == 0 ? 1 - play(board, better, other, i) : play(board, other, better, i);
        }
        return wins * 100 / games;
    }

    // ------------------------------------------------------------------ the setup

    @Test
    @DisplayName("JU-M18 on every level a game against the computer has the player first and the computer second")
    void settings() {
        for (Difficulty d : Difficulty.values()) {
            GameSettings s = GameSetupValidator.validateAgainstComputer(d, " Dana ", 1, COLORS).getSettings();
            List<Player> players = s.createPlayers();
            assertTrue(s.isAgainstComputer());
            assertEquals(d, s.getDifficulty());
            assertEquals(2, players.size());
            assertEquals("Dana", players.get(0).getName());
            assertFalse(players.get(0).isComputer());
            assertEquals(ComputerPlayer.NAME, players.get(1).getName());
            assertTrue(players.get(1).isComputer());
        }
    }

    @Test
    @DisplayName("JU-M19 FR-04, FR-05: wrong input against the computer is told on the row that can be fixed")
    void wrongInput() {
        String[] names = {"", "  ", "a,b", "1234567890123456", ComputerPlayer.NAME, " " + ComputerPlayer.NAME + " "};
        for (String name : names) {
            SetupValidationResult r = GameSetupValidator.validateAgainstComputer(Difficulty.EASY, name, 1, COLORS);
            assertFalse(r.isValid(), "refused: \"" + name + "\"");
            assertEquals(new HashSet<Integer>(Arrays.asList(0)), r.getNameErrors().keySet(), "\"" + name + "\"");
        }
        SetupValidationResult same = GameSetupValidator.validateAgainstComputer(Difficulty.EASY, "Dana", 1,
                Arrays.asList(PlayerColor.RED, PlayerColor.RED));
        assertFalse(same.isValid());
        assertEquals(new HashSet<Integer>(Arrays.asList(1)), same.getColorErrors().keySet());
    }

    @Test
    @DisplayName("JU-M20 a game of 2 to 4 people has no computer in it")
    void noComputerBetweenPeople() {
        for (int n = 2; n <= 4; n++) {
            GameSettings s = GameSetupValidator.validate(n, Difficulty.HARD, Arrays.asList("A", "B", "C", "D"),
                    Arrays.asList(PlayerColor.values())).getSettings();
            assertFalse(s.isAgainstComputer());
            assertTrue(s.createPlayers().stream().noneMatch(Player::isComputer));
        }
    }

    // ------------------------------------------------------------------ the choices

    @Test
    @DisplayName("JU-M21 easy: every legal move is chosen sometimes")
    void easyIsRandom() {
        Game g = game(plainBoard(3, 10, 20, 30), 2);
        for (int i = 0; i < 4; i++) {
            pawn(g, 0, i).setPathIndex(new int[]{1, 8, 18, 28}[i]);
        }
        g.roll();
        ComputerPlayer easy = new ComputerPlayer(Difficulty.EASY, new Random(1));
        Set<Move> chosen = new HashSet<Move>();
        for (int i = 0; i < 200; i++) {
            chosen.add(easy.chooseMove(g));
        }
        assertEquals(new HashSet<Move>(g.getLegalMoves()), chosen);
    }

    @Test
    @DisplayName("JU-M22 medium and hard: capture a piece rather than move the piece that is ahead")
    void captures() {
        for (Difficulty d : new Difficulty[]{Difficulty.MEDIUM, Difficulty.HARD}) {
            Game g = game(plainBoard(20, 23, 30, 33), 3);
            pawn(g, 0, 0).setPathIndex(20);
            pawn(g, 0, 1).setPathIndex(30);
            putBlue(g, 0, 23);
            g.roll();
            assertSame(pawn(g, 0, 0), new ComputerPlayer(d, new Random(1)).chooseMove(g).getPawn(), d + " captures");
        }
    }

    @Test
    @DisplayName("JU-M23 only hard: does not stop where the opponent can capture in the next roll")
    void hardAvoidsDanger() {
        Game g = game(plainBoard(20, 22, 30, 32), 2);
        pawn(g, 0, 0).setPathIndex(20);
        pawn(g, 0, 1).setPathIndex(30);
        putBlue(g, 0, 31); // one step behind square 32, and past the squares of the other piece
        assertFalse(g.getBoard().getPath(PlayerColor.GREEN).get(31).isPrivate());
        g.roll();
        Pawn back = pawn(g, 0, 0);
        ComputerPlayer medium = new ComputerPlayer(Difficulty.MEDIUM, new Random(1));
        ComputerPlayer hard = new ComputerPlayer(Difficulty.HARD, new Random(1));
        Set<Pawn> mediumChoices = new HashSet<Pawn>();
        for (int i = 0; i < 50; i++) {
            mediumChoices.add(medium.chooseMove(g).getPawn());
            assertSame(back, hard.chooseMove(g).getPawn(), "hard");
        }
        assertEquals(new HashSet<Pawn>(Arrays.asList(back, pawn(g, 0, 1))), mediumChoices, "medium");
    }

    @Test
    @DisplayName("JU-M24 the answers are right by the chance of the level: 40%, 60%, 80%")
    void answers(TestReporter report) {
        List<Question> questions = DefaultQuestions.all();
        StringBuilder actual = new StringBuilder();
        for (Difficulty d : Difficulty.values()) {
            ComputerPlayer c = new ComputerPlayer(d, new Random(5));
            Set<Integer> chosen = new HashSet<Integer>();
            int right = 0;
            for (int i = 0; i < 20000; i++) {
                Question q = questions.get(i % questions.size());
                int choice = c.chooseAnswer(q);
                chosen.add(choice);
                right += choice == q.getCorrectIndex() ? 1 : 0;
            }
            assertEquals(new HashSet<Integer>(Arrays.asList(0, 1, 2, 3)), chosen, "only real answers");
            assertEquals(c.getCorrectAnswerPercent(), right / 200.0, 2, d + " right answers");
            actual.append(d).append(' ').append(right / 200.0).append("%  ");
        }
        report.publishEntry("actual", actual.toString());
    }

    @Test
    @DisplayName("JU-M25 FR-46, FR-47: sends back the opponent's piece that is furthest ahead, or none")
    void target() {
        for (int seed = 1;; seed++) {
            Board b = BoardBuilder.build(Difficulty.HARD, new Random(seed));
            List<Square> path = b.getPath(PlayerColor.GREEN);
            int at = -1;
            for (int i = 1; i <= 6; i++) {
                at = path.get(i) instanceof SurpriseSquare ? i : at;
            }
            if (at < 2) {
                continue;
            }
            final int step = at - 1;
            SurpriseDeck deck = new SurpriseDeck(() -> SurpriseEvent.MOVE_OPPONENT, () -> 1);
            for (boolean onBoard : new boolean[]{true, false}) {
                Game g = new Game(b, twoComputers(), () -> step, () -> 0L, null, deck);
                pawn(g, 0, 0).setPathIndex(1);
                if (onBoard) {
                    pawn(g, 1, 1).setPathIndex(5);
                    pawn(g, 1, 2).setPathIndex(9);
                }
                g.roll();
                g.move(g.getLegalMoves().get(0));
                assertEquals(GamePhase.SURPRISE, g.getPhase());
                Pawn target = new ComputerPlayer(Difficulty.HARD, new Random(1)).chooseTarget(g.getSurprises());
                if (onBoard) {
                    assertSame(pawn(g, 1, 2), target);
                } else {
                    assertNull(target);
                }
            }
            return;
        }
    }

    // ------------------------------------------------------------------ whole games

    @Test
    @DisplayName("JU-M26 NFR-10: 100 whole games of the computer on every level end, with legal moves only")
    void wholeGames() {
        for (Difficulty d : Difficulty.values()) {
            for (int seed = 0; seed < 100; seed++) {
                play(d, d, d, seed);
            }
        }
    }

    @Test
    @DisplayName("JU-M27 on every board medium wins more than easy, and hard wins more than medium")
    void betterLevelsWin(TestReporter report) {
        StringBuilder actual = new StringBuilder();
        for (Difficulty board : Difficulty.values()) {
            int medium = winsOf(board, Difficulty.MEDIUM, Difficulty.EASY, 400);
            int hard = winsOf(board, Difficulty.HARD, Difficulty.MEDIUM, 400);
            actual.append(board.name()).append(" board: medium-easy ").append(medium).append("%, hard-medium ")
                    .append(hard).append("%; ");
        }
        report.publishEntry("actual", actual.toString());
        System.out.println(actual);
        for (String percent : actual.toString().replaceAll("[^0-9%]", "").split("%")) {
            assertTrue(Integer.parseInt(percent) >= 55, actual.toString());
        }
    }

    // ------------------------------------------------------------------ two and three computers

    @Test
    @DisplayName("JU-M35 on every level one player can play against 1, 2 or 3 computers, each with its own name")
    void severalComputers() {
        List<PlayerColor> colors = Arrays.asList(PlayerColor.values());
        for (Difficulty d : Difficulty.values()) {
            for (int n = 1; n <= 3; n++) {
                GameSettings s = GameSetupValidator.validateAgainstComputer(d, "Dana", n, colors).getSettings();
                List<Player> players = s.createPlayers();
                assertTrue(s.isAgainstComputer());
                assertEquals(d, s.getDifficulty());
                assertEquals(1 + n, players.size());
                assertFalse(players.get(0).isComputer());
                assertTrue(players.stream().skip(1).allMatch(Player::isComputer));
                assertEquals(1 + n, new HashSet<String>(s.getNames()).size(), "different names");
            }
        }
        for (int n : new int[]{0, 4}) {
            assertThrows(IllegalArgumentException.class,
                    () -> GameSetupValidator.validateAgainstComputer(Difficulty.EASY, "Dana", n, colors));
        }
    }

    @Test
    @DisplayName("JU-M36 FR-04, FR-05: the name of any computer is refused, and the same colour is told on its row")
    void wrongInputSeveral() {
        List<PlayerColor> colors = Arrays.asList(PlayerColor.values());
        for (int n = 2; n <= 3; n++) {
            for (String name : ComputerPlayer.names(n)) {
                SetupValidationResult r = GameSetupValidator.validateAgainstComputer(Difficulty.EASY, name, n, colors);
                assertFalse(r.isValid(), name);
                assertEquals(new HashSet<Integer>(Arrays.asList(0)), r.getNameErrors().keySet(), name);
            }
        }
        SetupValidationResult same = GameSetupValidator.validateAgainstComputer(Difficulty.EASY, "Dana", 3,
                Arrays.asList(PlayerColor.RED, PlayerColor.BLUE, PlayerColor.GREEN, PlayerColor.BLUE));
        assertFalse(same.isValid());
        assertEquals(new HashSet<Integer>(Arrays.asList(3)), same.getColorErrors().keySet());
    }

    @Test
    @DisplayName("JU-M37 NFR-10: 50 whole games with 3 and with 4 players on every level end with a full ranking")
    void wholeGamesOfSeveral() {
        for (Difficulty d : Difficulty.values()) {
            for (int n = 3; n <= 4; n++) {
                for (int seed = 0; seed < 50; seed++) {
                    Random random = new Random(seed);
                    List<Player> players = new ArrayList<Player>();
                    ComputerPlayer[] minds = new ComputerPlayer[n];
                    Arrays.fill(minds, new ComputerPlayer(d, random)); // one for all, as in the program
                    for (int i = 0; i < n; i++) {
                        players.add(new Player("P" + i, PlayerColor.values()[i], i, true));
                    }
                    Game g = play(d, players, random, minds);
                    assertEquals(new HashSet<Player>(players), new HashSet<Player>(g.getRanking()));
                    assertEquals(n, g.getRanking().size());
                }
            }
        }
    }
}
