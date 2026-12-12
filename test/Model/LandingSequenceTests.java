package Model;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

import static Model.ModelTests.check;
import static Model.ModelTests.checkEq;

/**
 * Unit tests for the Template Method {@link LandingSequence} (US-6): the fixed order of the landing
 * rules, and the two hooks. A small test subclass moves the piece straight to a chosen square and
 * records which steps were called.
 *
 * @author Nimer Ziad (Zebra) – Iteration 2, US-6
 */
final class LandingSequenceTests {

    private LandingSequenceTests() {
    }

    static void runAll() {
        ModelTests.run("T13.01 Template Method: capture first, then the ? square stops the sequence", LandingSequenceTests::captureThenQuestion);
        ModelTests.run("T13.02 Template Method: a regular square runs every step to the end and passes the turn", LandingSequenceTests::fullSequence);
        ModelTests.run("T13.03 Template Method: a piece that did not move captures and triggers nothing", LandingSequenceTests::notMoved);
        ModelTests.run("T13.04 hook canReachFinish(): false means home is not counted", LandingSequenceTests::finishHook);
        ModelTests.run("T13.05 hook turnHolder(): the extra roll on 6 follows the hook", LandingSequenceTests::turnHolderHook);
        ModelTests.run("T13.06 move, answer and surprise all land through the same sequence", LandingSequenceTests::allKindsUseIt);
    }

    // ------------------------------------------------------------- helpers

    private static final class Dice implements Die {
        private final int[] values;
        private int i;

        Dice(int... values) {
            this.values = values;
        }

        @Override
        public int roll() {
            return values[i++ % values.length];
        }
    }

    /** Moves the piece straight to {@code target} and records the steps that were called. */
    private static class Probe extends LandingSequence<String> {
        final List<String> calls = new ArrayList<String>();
        private final int target;
        List<Pawn> captured;
        Question question;
        boolean reachedFinish;
        boolean extraTurn;

        Probe(Game game, Pawn pawn, int target) {
            super(game, pawn);
            this.target = target;
        }

        @Override
        protected int place() {
            calls.add("place");
            pawn.setPathIndex(target);
            return target;
        }

        @Override
        protected String reportWaiting(List<Pawn> captured, Question question) {
            calls.add("waiting");
            this.captured = captured;
            this.question = question;
            return "waiting";
        }

        @Override
        protected String reportDone(List<Pawn> captured, boolean reachedFinish, boolean playerFinished,
                                    boolean extraTurn, boolean gameOver) {
            calls.add("done");
            this.captured = captured;
            this.reachedFinish = reachedFinish;
            this.extraTurn = extraTurn;
            return "done";
        }
    }

    private static Question q(int id, QuestionLevel level) {
        return QuestionFactory.forLevel(level).create(id, "Question " + id, Arrays.asList("A", "B", "C", "D"), 0);
    }

    private static Game game(Board b, boolean questions, int... rolls) {
        List<Player> players = new ArrayList<Player>();
        players.add(new Player("Green", PlayerColor.GREEN, 0));
        players.add(new Player("Blue", PlayerColor.BLUE, 1));
        QuestionDeck deck = !questions ? null : new QuestionDeck(Arrays.asList(
                q(1, QuestionLevel.EASY), q(2, QuestionLevel.MEDIUM), q(3, QuestionLevel.HARD)), new Random(1));
        return new Game(b, players, new Dice(rolls), () -> 0L, deck);
    }

    private static Pawn pawn(Game g, int player, int n) {
        return g.getPlayers().get(player).getPawns().get(n);
    }

    /** A medium board and a ? square on green's path that blue also passes. */
    private static Object[] questionSpot() {
        for (int seed = 1; seed < 5000; seed++) {
            Board b = BoardBuilder.build(Difficulty.MEDIUM, new Random(seed));
            List<Square> p = b.getPath(PlayerColor.GREEN);
            for (int i = 8; i < b.getSharedTrack().size(); i++) {
                if (p.get(i) instanceof QuestionSquare && b.getPath(PlayerColor.BLUE).indexOf(p.get(i)) > 0) {
                    return new Object[]{b, i};
                }
            }
        }
        throw new AssertionError("no medium board with a shared ? square");
    }

    private static int regularIndex(Board b, int from) {
        List<Square> p = b.getPath(PlayerColor.GREEN);
        for (int i = from; i < p.size(); i++) {
            if (p.get(i).getKind() == SquareKind.REGULAR && b.getPath(PlayerColor.BLUE).indexOf(p.get(i)) > 0) {
                return i;
            }
        }
        throw new AssertionError("no regular shared square");
    }

    // ------------------------------------------------------------- tests

    /** A blue piece on a ? square: it is captured (FR-29), then the question waits (FR-27). */
    private static void captureThenQuestion() {
        Object[] spot = questionSpot();
        Board b = (Board) spot[0];
        int i = (Integer) spot[1];
        Game g = game(b, true, 3);
        Pawn blue = pawn(g, 1, 0);
        blue.setPathIndex(b.getPath(PlayerColor.BLUE).indexOf(b.getPath(PlayerColor.GREEN).get(i)));
        g.roll();
        Probe probe = new Probe(g, pawn(g, 0, 0), i);
        checkEq("waiting", probe.run(), "the sequence stops at the question");
        checkEq(Arrays.asList("place", "waiting"), probe.calls, "steps called");
        check(blue.isInBase(), "the blue piece was captured before the question");
        checkEq(1, probe.captured.size(), "the capture is reported with the waiting result");
        check(probe.question != null, "a question waits");
        checkEq(GamePhase.QUESTION, g.getPhase(), "the game waits for the answer");
        check(g.getQuestionPawn() == pawn(g, 0, 0), "about the piece that landed");
    }

    /** On a regular square: capture, no trigger, then done, and the turn passes (roll 3). */
    private static void fullSequence() {
        Board b = BoardBuilder.build(Difficulty.EASY, new Random(7));
        int i = regularIndex(b, 10);
        Game g = game(b, false, 3);
        Pawn blue = pawn(g, 1, 0);
        blue.setPathIndex(b.getPath(PlayerColor.BLUE).indexOf(b.getPath(PlayerColor.GREEN).get(i)));
        pawn(g, 0, 0).setPathIndex(i - 3); // a piece on the board, so the 3 waits for a move
        g.roll();
        Probe probe = new Probe(g, pawn(g, 0, 0), i);
        checkEq("done", probe.run(), "the sequence runs to the end");
        checkEq(Arrays.asList("place", "done"), probe.calls, "steps called");
        checkEq(1, probe.captured.size(), "captured");
        check(!probe.extraTurn, "no extra roll on a 3");
        checkEq(PlayerColor.BLUE, g.getCurrentPlayer().getColor(), "the turn passed");
    }

    /** place() returns the same index: no capture and no trigger, even on a ? square. */
    private static void notMoved() {
        Object[] spot = questionSpot();
        Board b = (Board) spot[0];
        int i = (Integer) spot[1];
        Game g = game(b, true, 3);
        Pawn green = pawn(g, 0, 0);
        green.setPathIndex(i);
        Pawn blue = pawn(g, 1, 0);
        blue.setPathIndex(b.getPath(PlayerColor.BLUE).indexOf(b.getPath(PlayerColor.GREEN).get(i)));
        g.roll();
        Probe probe = new Probe(g, green, i);
        checkEq("done", probe.run(), "nothing waits");
        check(probe.captured.isEmpty(), "no capture without a move");
        check(!blue.isInBase(), "the blue piece stays");
        check(g.getPendingQuestion() == null, "no question without a move");
    }

    /** Landing exactly on home: counted by default, not counted when the hook says no. */
    private static void finishHook() {
        Board b = BoardBuilder.build(Difficulty.EASY, new Random(7));
        int finish = b.getFinishIndex();
        Game g = game(b, false, 3);
        pawn(g, 0, 0).setPathIndex(finish - 3);
        g.roll();
        Probe normal = new Probe(g, pawn(g, 0, 0), finish);
        normal.run();
        check(normal.reachedFinish, "default: home is counted");

        Game g2 = game(b, false, 3);
        pawn(g2, 0, 0).setPathIndex(finish - 3);
        g2.roll();
        Probe back = new Probe(g2, pawn(g2, 0, 0), finish) {
            @Override
            protected boolean canReachFinish() {
                return false;
            }
        };
        back.run();
        check(!back.reachedFinish, "hook false: home is not counted");
    }

    /**
     * Roll 6, and the piece that moves is blue's while it is green's turn. Default hook (owner =
     * blue, not done): extra roll. Hook returns a player who is done: no extra roll.
     */
    private static void turnHolderHook() {
        Board b = BoardBuilder.build(Difficulty.EASY, new Random(7));
        int i = regularIndex(b, 10);
        int blueTarget = b.getPath(PlayerColor.BLUE).indexOf(b.getPath(PlayerColor.GREEN).get(i));

        Game g = game(b, false, 6);
        pawn(g, 0, 0).setPathIndex(i - 6);
        g.roll();
        Probe owner = new Probe(g, pawn(g, 1, 0), blueTarget);
        owner.run();
        check(owner.extraTurn, "default hook: a 6 gives an extra roll");

        Game g2 = game(b, false, 6);
        pawn(g2, 0, 0).setPathIndex(i - 6);
        g2.roll();
        final Player done = new Player("Done", PlayerColor.YELLOW, 2);
        done.setPlace(1);
        Probe finished = new Probe(g2, pawn(g2, 1, 0), blueTarget) {
            @Override
            protected Player turnHolder() {
                return done;
            }
        };
        finished.run();
        check(done.isDone(), "the hook's player has finished");
        check(!finished.extraTurn, "hook player is done: no extra roll");
    }

    /**
     * The three kinds of move give the same answer on the same square: a single blue piece on a ?
     * square is captured and the question is asked. (Normal move here; answer and surprise are
     * covered by T8.18, T8.22, T9.10 and T9.24, which still pass through the same run().)
     */
    private static void allKindsUseIt() {
        Object[] spot = questionSpot();
        Board b = (Board) spot[0];
        int i = (Integer) spot[1];
        Game g = game(b, true, 2);
        Pawn green = pawn(g, 0, 0);
        green.setPathIndex(i - 2);
        Pawn blue = pawn(g, 1, 0);
        blue.setPathIndex(b.getPath(PlayerColor.BLUE).indexOf(b.getPath(PlayerColor.GREEN).get(i)));
        g.roll();
        Move m = g.legalMoveFor(green);
        check(m != null, "green can reach the ? square");
        MoveResult r = g.move(m);
        checkEq(1, r.getCaptured().size(), "captured by Game.move");
        checkEq(GamePhase.QUESTION, g.getPhase(), "question asked by Game.move");
    }
}
