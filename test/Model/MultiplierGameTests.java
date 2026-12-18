package Model;

import static Model.ModelTests.check;
import static Model.ModelTests.checkEq;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;

/**
 * Tests for the multiplier dice inside a game (FR-15 to FR-20): what {@link Game} does with a
 * {@link DiceRoll}. The formula and the dice themselves are tested in {@link MultiplierRuleTests}
 * and {@link BoostDiceTests}.
 * <p>
 * Green (P1) plays first, against blue (P2), and the dice are scripted. Each test name starts with
 * the FR it checks. The tests run with the other model tests ({@link ModelTests}) through build.sh /
 * build.bat.
 *
 * @author Waseem Abu Fanna (Zebra) – Iteration 2, US-5 (FR-15 to FR-18, FR-20)
 */
final class MultiplierGameTests {

    /** Minimum index of the squares the tests use, far enough from the start square. */
    private static final int FROM = 6;

    private MultiplierGameTests() {
    }

    static void runAll() {
        ModelTests.run("FR-15 a roll in the game throws each die once and reports both results", MultiplierGameTests::reportsEveryDie);
        ModelTests.run("FR-15 NFR-15 the game throws the dice of its level: none, Boost or UltraBoost", MultiplierGameTests::diceOfTheLevel);
        ModelTests.run("FR-16 FR-21 one piece moves step die x (N - 1), for every pair of results", MultiplierGameTests::everyPairMoves);
        ModelTests.run("FR-16 FR-19 multiplier 0 without a 6: nothing moves and the turn passes", MultiplierGameTests::zeroPassesTurn);
        ModelTests.run("FR-16 multiplier 0 does not trigger the ? or ! square of the piece again", MultiplierGameTests::zeroTriggersNothing);
        ModelTests.run("FR-17 a 6 with multiplier 0 and no piece in the castle: roll again", MultiplierGameTests::sixWithZeroRollsAgain);
        ModelTests.run("FR-17 a 6 with no legal move for the multiplied steps: roll again", MultiplierGameTests::sixWithNoMoveRollsAgain);
        ModelTests.run("FR-17 after a move only a 6 of the step die gives another roll", MultiplierGameTests::onlyStepDieSixGivesRoll);
        ModelTests.run("FR-17 a capture does not give a roll, and a 6 that captures gives exactly one", MultiplierGameTests::captureGivesNoRoll);
        ModelTests.run("FR-17 FR-24 entering home does not give a roll, unless the step die was a 6", MultiplierGameTests::homeGivesNoRoll);
        ModelTests.run("FR-18 the third 6 in a row is cancelled, for every three multiplier results", MultiplierGameTests::thirdSixCancelled);
        ModelTests.run("FR-18 6 steps that are not a 6 are not counted in the row", MultiplierGameTests::sixStepsNotCounted);
        ModelTests.run("FR-20 the castle opens only on a 6 of the step die, not on 6 steps or UltraBoost 6", MultiplierGameTests::castleOnlyOnSix);
        ModelTests.run("FR-20 on a 6 the player chooses: leave the castle or move the multiplied steps", MultiplierGameTests::choiceOnSix);
        ModelTests.run("FR-20 FR-16 a 6 with multiplier 0 still lets a piece leave the castle", MultiplierGameTests::leaveWithZero);
        ModelTests.run("FR-20 FR-36 a 6 cannot leave onto a Double Block, with any multiplier", MultiplierGameTests::blockedStart);
        ModelTests.run("FR-24 home needs the exact number of steps", MultiplierGameTests::exactHome);
        ModelTests.run("home path: a piece on it moves by the step die only, for every multiplier", MultiplierGameTests::homePathStepDieOnly);
        ModelTests.run("home path: 1 x 0 finishes from 1 away, 1 x 2 moves 1, too big a step die does not move", MultiplierGameTests::homePathExamples);
        ModelTests.run("home path: the move that enters it still uses the multiplied steps", MultiplierGameTests::enteringUsesMultiplied);
        ModelTests.run("home path: after an UltraBoost surprise with multiplier 0 a piece on it still moves", MultiplierGameTests::ultraBoostSurpriseOnHomePath);
        ModelTests.run("FR-33 FR-35 the multiplied steps stop before a Double Block, also when they are 6", MultiplierGameTests::stopsBeforeBlock);
        ModelTests.run("FR-46 FR-51 a surprise roll uses the step die without the multiplier die of the level", MultiplierGameTests::surpriseUsesStepDie);
        ModelTests.run("NFR-10 30 full games with the dice of every level, questions and surprises", MultiplierGameTests::fullGames);
    }

    // ------------------------------------------------------------- helpers

    private static final class Setup {
        final Game game;
        final DieAndTurnTests.ScriptedDie step;
        final DieAndTurnTests.ScriptedDie multiplier;

        Setup(Game game, DieAndTurnTests.ScriptedDie step, DieAndTurnTests.ScriptedDie multiplier) {
            this.game = game;
            this.step = step;
            this.multiplier = multiplier;
        }
    }

    /** The multiplier die of the level, wrapped around a step die, both with preset results. */
    private static DiceSet dice(Difficulty level, Die step, Die multiplier) {
        return level == Difficulty.MEDIUM
                ? new BoostDecorator(new PlainDice(step), multiplier)
                : new UltraBoostDecorator(new PlainDice(step), multiplier);
    }

    /** A green against blue game on the board, with preset results and no questions or surprises. */
    private static Setup setup(Board board, int[] steps, int[] multipliers, QuestionDeck questions,
                               SurpriseDeck surprises) {
        DieAndTurnTests.ScriptedDie step = new DieAndTurnTests.ScriptedDie(steps);
        DieAndTurnTests.ScriptedDie multiplier = new DieAndTurnTests.ScriptedDie(multipliers);
        List<Player> players = new ArrayList<Player>();
        players.add(new Player("P1", PlayerColor.GREEN, 0));
        players.add(new Player("P2", PlayerColor.BLUE, 1));
        Game g = new Game(board, players, dice(board.getDifficulty(), step, multiplier), () -> 0L, questions, surprises);
        return new Setup(g, step, multiplier);
    }

    private static Game game(Difficulty level, int step, int multiplier) {
        return setup(BoardBuilder.build(level, new Random(7)), new int[]{step}, new int[]{multiplier}, null, null).game;
    }

    private static Pawn pawn(Game g, int player, int number) {
        return g.getPlayers().get(player).getPawns().get(number);
    }

    private static int finish(Game g) {
        return g.getBoard().getFinishIndex();
    }

    private static String turn(Game g) {
        return g.getCurrentPlayer().getName();
    }

    /** The places of all pieces, to check that nothing moved. */
    private static String places(Game g) {
        StringBuilder sb = new StringBuilder();
        for (Player p : g.getPlayers()) {
            for (Pawn pawn : p.getPawns()) {
                sb.append(pawn.getPathIndex()).append(' ');
            }
        }
        return sb.toString();
    }

    /** Puts pieces of blue on a square of green's path. */
    private static void putBlue(Game g, int greenIndex, int count) {
        Square square = g.getBoard().getPath(PlayerColor.GREEN).get(greenIndex);
        int index = g.getBoard().getPath(PlayerColor.BLUE).indexOf(square);
        check(index >= 0, "blue passes the square");
        for (int i = 0; i < count; i++) {
            pawn(g, 1, i).setPathIndex(index);
        }
    }

    /** The first place of green from which {@code steps} ahead is a regular square blue also passes. */
    private static int placeBefore(Game g, int steps) {
        List<Square> green = g.getBoard().getPath(PlayerColor.GREEN);
        List<Square> blue = g.getBoard().getPath(PlayerColor.BLUE);
        for (int from = FROM; from + steps < green.size(); from++) {
            Square target = green.get(from + steps);
            if (target.getKind() == SquareKind.REGULAR && blue.indexOf(target) > 0) {
                return from;
            }
        }
        throw new AssertionError("no square " + steps + " steps ahead");
    }

    private static int[] faces(Difficulty level) {
        int[] faces = new int[level.getMultiplierFaces()];
        for (int i = 0; i < faces.length; i++) {
            faces[i] = i + 1;
        }
        return faces;
    }

    private static final Difficulty[] WITH_MULTIPLIER = {Difficulty.MEDIUM, Difficulty.HARD};

    // ------------------------------------------------------------- FR-15

    private static void reportsEveryDie() {
        Setup s = setup(BoardBuilder.build(Difficulty.MEDIUM, new Random(7)), new int[]{4}, new int[]{3}, null, null);
        Game g = s.game;
        pawn(g, 0, 0).setPathIndex(FROM);
        final List<DiceRoll> shown = new ArrayList<DiceRoll>();
        g.addListener(new GameListener() {
            @Override
            public void onRolled(RollResult result) {
                shown.add(result.getDice());
            }
        });
        check(g.getLastDice() == null, "no dice before the first roll");
        RollResult r = g.roll();
        checkEq(1, s.step.throwsCount, "step die thrown once");
        checkEq(1, s.multiplier.throwsCount, "multiplier die thrown once");
        checkEq(4, r.getValue(), "the value is the step die");
        checkEq(4, g.getLastRoll(), "the last roll is the step die");
        checkEq(3, r.getDice().getMultiplierDie(), "multiplier die in the result");
        checkEq(8, r.getDice().getSteps(), "4 x (3 - 1)");
        check(g.getLastDice() == r.getDice(), "the game keeps the dice of the last roll");
        checkEq(1, shown.size(), "the screen is told once");
        check(shown.get(0) == r.getDice(), "the screen gets every die");
    }

    private static void diceOfTheLevel() {
        checkEq("", Difficulty.EASY.getMultiplierName(), "easy: no multiplier die");
        checkEq("Boost", Difficulty.MEDIUM.getMultiplierName(), "medium");
        checkEq("UltraBoost", Difficulty.HARD.getMultiplierName(), "hard");
        for (Difficulty level : Difficulty.values()) {
            List<Player> players = new ArrayList<Player>();
            players.add(new Player("P1", PlayerColor.GREEN, 0));
            players.add(new Player("P2", PlayerColor.BLUE, 1));
            Game g = new Game(BoardBuilder.build(level, new Random(3)), players,
                    DiceSet.forLevel(level, new Random(3)), () -> 0L, null, null);
            boolean[] seen = new boolean[7];
            for (int i = 0; i < 4000; i++) {
                if (g.getPhase() == GamePhase.MOVE) {
                    g.move(g.getLegalMoves().get(0));
                    for (Player p : players) {
                        for (Pawn pawn : p.getPawns()) {
                            pawn.sendToBase(); // the game never ends, so the dice are thrown many times
                        }
                    }
                } else {
                    DiceRoll dice = g.roll().getDice();
                    checkEq(level.getMultiplierFaces() > 0, dice.hasMultiplierDie(), level.name() + ": multiplier die thrown");
                    seen[dice.getMultiplierDie()] = true;
                }
            }
            for (int face = 1; face <= 6; face++) {
                checkEq(face <= level.getMultiplierFaces(), seen[face], level.name() + ": multiplier die showed " + face);
            }
        }
    }

    // ------------------------------------------------------------- FR-16

    private static void everyPairMoves() {
        for (Difficulty level : WITH_MULTIPLIER) {
            for (int n : faces(level)) {
                for (int step = 1; step <= 6; step++) {
                    String what = level.name() + " " + step + " x (" + n + " - 1)";
                    Game g = game(level, step, n);
                    Pawn piece = pawn(g, 0, 0);
                    Pawn other = pawn(g, 0, 1);
                    piece.setPathIndex(FROM);
                    other.setPathIndex(FROM + 2);
                    RollResult r = g.roll();
                    checkEq(step * (n - 1), r.getDice().getSteps(), what);
                    Move m = null;
                    for (Move legal : g.getLegalMoves()) {
                        if (legal.getPawn() == piece) {
                            m = legal;
                        }
                    }
                    if (n == 1) {
                        check(m == null, what + ": a piece on the board has no move");
                        checkEq(FROM, piece.getPathIndex(), what + ": the piece did not move");
                        continue;
                    }
                    check(m != null, what + ": the piece can move");
                    g.move(m);
                    checkEq(FROM + step * (n - 1), piece.getPathIndex(), what + ": steps");
                    checkEq(FROM + 2, other.getPathIndex(), what + ": only one piece moves");
                }
            }
        }
    }

    private static void zeroPassesTurn() {
        for (Difficulty level : WITH_MULTIPLIER) {
            for (int step = 1; step <= 5; step++) {
                Game g = game(level, step, 1);
                pawn(g, 0, 0).setPathIndex(FROM);
                // both pieces on the shared track; a piece on the home path would move by the step die
                pawn(g, 0, 1).setPathIndex(FROM + 2);
                String before = places(g);
                RollResult r = g.roll();
                String what = level.name() + " " + step + " x 0";
                check(r.getDice().isZero(), what + ": multiplier 0");
                check(!r.hasMoves(), what + ": no move");
                check(!r.isRollAgain(), what + ": no extra roll");
                checkEq(before, places(g), what + ": nothing moved");
                checkEq("P2", turn(g), what + ": the turn passed");
                checkEq(GamePhase.ROLL, g.getPhase(), what + ": blue rolls next");
            }
        }
    }

    private static void zeroTriggersNothing() {
        for (SquareKind kind : new SquareKind[]{SquareKind.QUESTION, SquareKind.SURPRISE}) {
            Board board = BoardBuilder.build(Difficulty.MEDIUM, new Random(7));
            int index = -1;
            List<Square> path = board.getPath(PlayerColor.GREEN);
            for (int i = 1; i < path.size() && index < 0; i++) {
                if (path.get(i).getKind() == kind) {
                    index = i;
                }
            }
            check(index > 0, "a " + kind + " square on green's path");
            Setup s = setup(board, new int[]{4}, new int[]{1}, new QuestionDeck(DefaultQuestions.all(), new Random(1)),
                    new SurpriseDeck(new Random(1)));
            Game g = s.game;
            pawn(g, 0, 0).setPathIndex(index);
            final List<String> events = new ArrayList<String>();
            g.addListener(new GameListener() {
                @Override
                public void onMoved(MoveResult result) {
                    events.add("moved");
                }

                @Override
                public void onSurprise(SurpriseEvent event, Pawn pawn) {
                    events.add("surprise");
                }
            });
            g.roll();
            checkEq(index, pawn(g, 0, 0).getPathIndex(), kind + ": the piece stays");
            check(g.getPendingQuestion() == null, kind + ": no question");
            check(g.getSurprises().getPendingSurprise() == null, kind + ": no surprise");
            checkEq("[]", events.toString(), kind + ": nothing was triggered");
            checkEq("P2", turn(g), kind + ": the turn passed");
        }
    }

    // ------------------------------------------------------------- FR-17

    private static void sixWithZeroRollsAgain() {
        for (Difficulty level : WITH_MULTIPLIER) {
            Game g = game(level, 6, 1);
            for (int i = 0; i < 4; i++) {
                pawn(g, 0, i).setPathIndex(FROM + i);
            }
            String before = places(g);
            RollResult r = g.roll();
            check(r.isRollAgain(), level.name() + ": rolls again");
            check(!r.hasMoves(), level.name() + ": no move");
            checkEq(before, places(g), level.name() + ": nothing moved");
            checkEq("P1", turn(g), level.name() + ": the same player");
            checkEq(GamePhase.ROLL, g.getPhase(), level.name() + ": roll phase");
        }
    }

    private static void sixWithNoMoveRollsAgain() {
        for (Difficulty level : WITH_MULTIPLIER) {
            for (int n : faces(level)) {
                Game g = game(level, 6, n);
                for (int i = 0; i < 4; i++) {
                    pawn(g, 0, i).setPathIndex(finish(g) - 1);
                }
                RollResult r = g.roll();
                check(r.isRollAgain() && !r.hasMoves(), level.name() + " 6 and " + n + ": rolls again");
                checkEq("P1", turn(g), level.name() + " 6 and " + n + ": the same player");
            }
        }
    }

    private static void onlyStepDieSixGivesRoll() {
        for (Difficulty level : WITH_MULTIPLIER) {
            for (int n : faces(level)) {
                for (int step = 1; n > 1 && step <= 6; step++) {
                    String what = level.name() + " " + step + " x (" + n + " - 1)";
                    Game g = game(level, step, n);
                    pawn(g, 0, 0).setPathIndex(FROM);
                    g.roll();
                    Move m = g.legalMoveFor(pawn(g, 0, 0));
                    check(m != null, what + ": the piece can move");
                    MoveResult moved = g.move(m);
                    // also 3 x 2 and 2 x 3, which are 6 steps, and UltraBoost 6, which is not the step die
                    checkEq(step == 6, moved.isExtraTurn(), what + ": extra roll");
                    checkEq(step == 6 ? "P1" : "P2", turn(g), what + ": whose turn it is");
                }
            }
        }
    }

    private static void captureGivesNoRoll() {
        int[][] rolls = {{4, 3}, {3, 3}, {6, 2}, {6, 3}};
        for (int[] roll : rolls) {
            String what = roll[0] + " x (" + roll[1] + " - 1)";
            Game g = game(Difficulty.MEDIUM, roll[0], roll[1]);
            int steps = roll[0] * (roll[1] - 1);
            int from = placeBefore(g, steps);
            pawn(g, 0, 0).setPathIndex(from);
            putBlue(g, from + steps, 1);
            g.roll();
            MoveResult m = g.move(g.legalMoveFor(pawn(g, 0, 0)));
            checkEq(1, m.getCaptured().size(), what + ": one piece captured");
            check(pawn(g, 1, 0).isInBase(), what + ": back in the castle");
            checkEq(roll[0] == 6, m.isExtraTurn(), what + ": extra roll");
            checkEq(roll[0] == 6 ? "P1" : "P2", turn(g), what + ": whose turn it is");
            if (roll[0] == 6) {
                // the capture adds nothing: this next 6 is the second in a row, not the third
                checkEq(GamePhase.ROLL, g.getPhase(), what + ": one roll is waiting");
                check(!g.roll().isCancelledThirdSix(), what + ": second 6 in a row");
            }
        }
    }

    private static void homeGivesNoRoll() {
        int[][] rolls = {{4, 3}, {5, 2}, {6, 2}, {6, 3}};
        for (int[] roll : rolls) {
            String what = roll[0] + " x (" + roll[1] + " - 1)";
            Game g = game(Difficulty.MEDIUM, roll[0], roll[1]);
            pawn(g, 0, 0).setPathIndex(finish(g) - roll[0] * (roll[1] - 1));
            g.roll();
            MoveResult m = g.move(g.legalMoveFor(pawn(g, 0, 0)));
            check(m.isReachedFinish(), what + ": home with the exact number");
            checkEq(roll[0] == 6, m.isExtraTurn(), what + ": extra roll");
            checkEq(roll[0] == 6 ? "P1" : "P2", turn(g), what + ": whose turn it is");
        }
    }

    // ------------------------------------------------------------- FR-18

    private static void thirdSixCancelled() {
        for (Difficulty level : WITH_MULTIPLIER) {
            Board board = BoardBuilder.build(level, new Random(7));
            for (int a : faces(level)) {
                for (int b : faces(level)) {
                    for (int c : faces(level)) {
                        String what = level.name() + " 6 6 6 with " + a + " " + b + " " + c;
                        Game g = setup(board, new int[]{6}, new int[]{a, b, c}, null, null).game;
                        pawn(g, 0, 0).setPathIndex(FROM);
                        for (int i = 1; i <= 2; i++) {
                            check(!g.roll().isCancelledThirdSix(), what + ": roll " + i + " counts");
                            if (g.getPhase() == GamePhase.MOVE) {
                                g.move(g.getLegalMoves().get(0));
                            }
                            checkEq("P1", turn(g), what + ": rolls again after 6 number " + i);
                        }
                        String before = places(g);
                        RollResult third = g.roll();
                        check(third.isCancelledThirdSix(), what + ": the third 6 is cancelled");
                        check(!third.hasMoves() && !third.isRollAgain(), what + ": no move and no roll");
                        checkEq(c, third.getDice().getMultiplierDie(), what + ": both results are still shown");
                        checkEq(before, places(g), what + ": nothing moved");
                        checkEq("P2", turn(g), what + ": the turn passed");
                        check(g.getLegalMoves().isEmpty(), what + ": no moves left over");
                    }
                }
            }
        }
    }

    private static void sixStepsNotCounted() {
        // 6, 6, and then 3 x (3 - 1) = 6 steps, which is not a third 6
        Game g = setup(BoardBuilder.build(Difficulty.MEDIUM, new Random(7)), new int[]{6, 6, 3}, new int[]{1, 1, 3},
                null, null).game;
        for (int i = 0; i < 4; i++) {
            pawn(g, 0, i).setPathIndex(FROM + i);
        }
        check(g.roll().isRollAgain(), "first 6");
        check(g.roll().isRollAgain(), "second 6");
        RollResult r = g.roll();
        check(!r.isCancelledThirdSix(), "6 steps are not a 6 of the step die");
        check(r.hasMoves(), "the roll counts");
        checkEq(6, r.getDice().getSteps(), "3 x (3 - 1)");
        Move m = g.legalMoveFor(pawn(g, 0, 3));
        checkEq(FROM + 3 + 6, m.getTo(), "the piece moves 6 steps");
        g.move(m);
        checkEq("P2", turn(g), "and the turn passes");
    }

    // ------------------------------------------------------------- FR-20

    private static void castleOnlyOnSix() {
        for (Difficulty level : WITH_MULTIPLIER) {
            for (int n : faces(level)) {
                for (int step = 1; step <= 6; step++) {
                    String what = level.name() + " step " + step + ", multiplier die " + n;
                    Game g = game(level, step, n);
                    RollResult r = g.roll();
                    checkEq(step == 6, r.hasMoves(), what + ": the castle is open");
                    if (step == 6) {
                        checkEq(1, g.getLegalMoves().size(), what + ": one exit move");
                        g.move(g.getLegalMoves().get(0));
                        checkEq(0, pawn(g, 0, 0).getPathIndex(), what + ": the start square, without the multiplier");
                    } else {
                        checkEq("P2", turn(g), what + ": the turn passed");
                    }
                }
            }
        }
    }

    private static void choiceOnSix() {
        for (Difficulty level : WITH_MULTIPLIER) {
            for (int n : faces(level)) {
                if (n == 1) {
                    continue; // multiplier 0 is tested in leaveWithZero
                }
                String what = level.name() + " 6 x (" + n + " - 1)";
                for (boolean leave : new boolean[]{true, false}) {
                    Game g = game(level, 6, n);
                    pawn(g, 0, 0).setPathIndex(FROM);
                    g.roll();
                    check(g.hasExitAndBoardChoice(), what + ": the player has to choose");
                    checkEq(2, g.getLegalMoves().size(), what + ": leave, or move the piece on the board");
                    Pawn chosen = pawn(g, 0, leave ? 1 : 0);
                    MoveResult m = g.move(g.legalMoveFor(chosen));
                    checkEq(leave ? 0 : FROM + 6 * (n - 1), m.getMove().getPawn().getPathIndex(), what + ": place");
                    checkEq(leave ? FROM : FROM + 6 * (n - 1), pawn(g, 0, 0).getPathIndex(), what + ": the board piece");
                    check(m.isExtraTurn(), what + ": a 6 gives another roll either way");
                }
            }
        }
    }

    private static void leaveWithZero() {
        for (Difficulty level : WITH_MULTIPLIER) {
            Game g = game(level, 6, 1);
            pawn(g, 0, 0).setPathIndex(FROM);
            RollResult r = g.roll();
            check(r.hasMoves(), level.name() + ": a piece can leave the castle");
            checkEq(1, g.getLegalMoves().size(), level.name() + ": leaving is the only move");
            check(g.legalMoveFor(pawn(g, 0, 0)) == null, level.name() + ": the piece on the board has no move");
            MoveResult m = g.move(g.legalMoveFor(pawn(g, 0, 1)));
            checkEq(0, m.getMove().getPawn().getPathIndex(), level.name() + ": on the start square");
            checkEq(FROM, pawn(g, 0, 0).getPathIndex(), level.name() + ": the other piece stayed");
            check(m.isExtraTurn(), level.name() + ": a 6 gives another roll");
        }
    }

    private static void blockedStart() {
        for (Difficulty level : WITH_MULTIPLIER) {
            for (int n : faces(level)) {
                Game g = game(level, 6, n);
                putBlue(g, 0, 2);
                RollResult r = g.roll();
                check(!r.hasMoves(), level.name() + " N = " + n + ": the Double Block on # keeps the pieces in");
                check(r.isRollAgain(), level.name() + " N = " + n + ": and the 6 still rolls again");
            }
        }
    }

    // ------------------------------------------------------------- movement with the multiplied steps

    private static void exactHome() {
        for (Difficulty level : WITH_MULTIPLIER) {
            for (int n : faces(level)) {
                for (int step = 1; n > 1 && step <= 5; step++) {
                    int steps = step * (n - 1);
                    for (int left = Math.max(1, steps - 1); left <= steps + 1; left++) {
                        Game g = game(level, step, n);
                        Pawn p = pawn(g, 0, 0);
                        p.setPathIndex(finish(g) - left);
                        // on the home path only the step die counts
                        int moves = g.isOnHomePath(p) ? step : steps;
                        String what = level.name() + " " + moves + " steps, " + left + " from home";
                        RollResult r = g.roll();
                        checkEq(moves <= left, r.hasMoves(), what + ": can move");
                        if (moves <= left) {
                            checkEq(moves == left, g.move(g.getLegalMoves().get(0)).isReachedFinish(), what + ": home");
                        }
                    }
                }
            }
        }
    }

    private static void homePathStepDieOnly() {
        for (Difficulty level : WITH_MULTIPLIER) {
            for (int n : faces(level)) {
                for (int step = 1; step <= 5; step++) {
                    for (int left = 1; left <= BoardBuilder.HOME_PATH_LENGTH; left++) {
                        String what = level.name() + " step " + step + ", multiplier die " + n + ", " + left + " from home";
                        Game g = game(level, step, n);
                        Pawn p = pawn(g, 0, 0);
                        int from = finish(g) - left;
                        p.setPathIndex(from);
                        check(g.isOnHomePath(p), what + ": on the home path");
                        RollResult r = g.roll();
                        checkEq(step <= left, r.hasMoves(), what + ": can move");
                        if (step <= left) {
                            checkEq(from + step, g.legalMoveFor(p).getTo(), what + ": moves by the step die only");
                        }
                    }
                }
            }
        }
    }

    private static void homePathExamples() {
        // hard, 1 from home, steps 1 and UltraBoost 1: 1 x 0 = 0, but on the home path the pawn finishes
        Game g = game(Difficulty.HARD, 1, 1);
        Pawn p = pawn(g, 0, 0);
        p.setPathIndex(finish(g) - 1);
        check(g.roll().hasMoves(), "multiplier 0 still moves a piece on the home path");
        check(g.move(g.legalMoveFor(p)).isReachedFinish(), "1 from home with step 1 finishes");
        // hard, 2 from home, steps 1 and UltraBoost 3: 1 x 2 = 2, but the pawn moves 1
        g = game(Difficulty.HARD, 1, 3);
        p = pawn(g, 0, 0);
        p.setPathIndex(finish(g) - 2);
        g.roll();
        checkEq(finish(g) - 1, g.legalMoveFor(p).getTo(), "2 from home with steps 1 x 2 moves 1");
        // medium, 3 from home, steps 4 and Boost 1: the step die is too big for the exact finish
        g = game(Difficulty.MEDIUM, 4, 1);
        p = pawn(g, 0, 0);
        p.setPathIndex(finish(g) - 3);
        check(!g.roll().hasMoves(), "step 4 is more than the 3 squares left");
    }

    private static void enteringUsesMultiplied() {
        for (Difficulty level : WITH_MULTIPLIER) {
            Game g = game(level, 1, 3);
            Pawn p = pawn(g, 0, 0);
            int from = finish(g) - BoardBuilder.HOME_PATH_LENGTH - 1;
            p.setPathIndex(from);
            check(!g.isOnHomePath(p), level.name() + ": the square before the home path is not on it");
            g.roll();
            Move m = g.legalMoveFor(p);
            checkEq(from + 2, m.getTo(), level.name() + ": entering the home path uses 1 x (3 - 1) = 2 steps");
            g.move(m);
            check(g.isOnHomePath(p), level.name() + ": now on the home path");
        }
    }

    private static void ultraBoostSurpriseOnHomePath() {
        for (int seed = 1; seed <= 20000; seed++) {
            Board b = BoardBuilder.build(Difficulty.MEDIUM, new Random(seed));
            List<Square> path = b.getPath(PlayerColor.GREEN);
            int shared = b.getSharedTrack().size();
            int surprise = -1;
            for (int i = 4; i < shared - 2 && surprise < 0; i++) {
                if (path.get(i).getKind() == SquareKind.SURPRISE && path.get(i - 1).getKind() == SquareKind.REGULAR
                        && path.get(i - 2).getKind() == SquareKind.REGULAR) {
                    surprise = i;
                }
            }
            if (surprise < 0) {
                continue;
            }
            // rolls: 2 to land on the surprise, then step 1 for the UltraBoost roll; UltraBoost 1 = multiplier 0
            List<Player> players = new ArrayList<Player>();
            players.add(new Player("Green", PlayerColor.GREEN, 0));
            players.add(new Player("Blue", PlayerColor.BLUE, 1));
            SurpriseDeck deck = new SurpriseDeck(() -> SurpriseEvent.ULTRA_BOOST, new DieAndTurnTests.ScriptedDie(new int[]{1}));
            Game g = new Game(b, players, new DieAndTurnTests.ScriptedDie(new int[]{2, 1}), () -> 0L, null, deck);
            Pawn lander = pawn(g, 0, 0);
            Pawn home = pawn(g, 0, 1);
            lander.setPathIndex(surprise - 2);
            home.setPathIndex(finish(g) - 1);
            g.roll();
            g.move(g.legalMoveFor(lander));
            checkEq(GamePhase.SURPRISE, g.getPhase(), "landed on the surprise");
            SurpriseResult r = g.getSurprises().rollUltraBoost();
            checkEq(0, r.getUltraBoostSteps(), "1 x (1 - 1) = 0 steps");
            check(r.hasMoves(), "the piece on the home path can still move");
            checkEq(null, g.legalMoveFor(lander), "the piece on the shared track does not move with 0");
            check(g.move(g.legalMoveFor(home)).isReachedFinish(), "the piece on the home path finishes with step 1");
            return;
        }
        throw new AssertionError("no board found for the scenario");
    }

    private static void stopsBeforeBlock() {
        // 3 x 2 and 2 x 3 are exactly 6 steps: a piece in the castle must not hide the stop move
        int[][] rolls = {{4, 3}, {3, 3}, {2, 4}, {5, 6}};
        for (int[] roll : rolls) {
            Difficulty level = roll[1] > BoostDie.FACES ? Difficulty.HARD : Difficulty.MEDIUM;
            String what = level.name() + " " + roll[0] + " x (" + roll[1] + " - 1)";
            Game g = game(level, roll[0], roll[1]);
            int from = placeBefore(g, 4);
            pawn(g, 0, 0).setPathIndex(from);
            putBlue(g, from + 4, 2);
            RollResult r = g.roll();
            check(r.hasMoves(), what + ": the piece may stop before the block");
            checkEq(1, g.getLegalMoves().size(), what + ": only that move, the castle is closed");
            Move m = g.getLegalMoves().get(0);
            check(m.isStoppedByBlock(), what + ": stopped by the block");
            checkEq(from + 3, m.getTo(), what + ": on the square before the block");
        }
        // FR-35: with a piece that can move all the steps, stopping is not allowed
        Game g = game(Difficulty.MEDIUM, 4, 3);
        int from = placeBefore(g, 4);
        pawn(g, 0, 0).setPathIndex(from);
        pawn(g, 0, 1).setPathIndex(finish(g) - 8);
        putBlue(g, from + 4, 2);
        g.roll();
        checkEq(1, g.getLegalMoves().size(), "one move");
        check(g.getLegalMoves().get(0).getPawn() == pawn(g, 0, 1), "the piece that can move all 8 steps");
    }

    // ------------------------------------------------------------- surprises

    private static void surpriseUsesStepDie() {
        Board board = BoardBuilder.build(Difficulty.MEDIUM, new Random(7));
        List<Square> path = board.getPath(PlayerColor.GREEN);
        int surprise = -1;
        for (int i = FROM + 8; i < path.size() && surprise < 0; i++) {
            if (path.get(i) instanceof SurpriseSquare) {
                surprise = i;
            }
        }
        check(surprise > 0, "a surprise square on green's path");

        // FR-46: a new roll of the step die only
        Setup s = setup(board, new int[]{4, 5}, new int[]{3}, null,
                new SurpriseDeck(() -> SurpriseEvent.MOVE_OPPONENT, () -> 1));
        pawn(s.game, 0, 0).setPathIndex(surprise - 8);
        Pawn blue = pawn(s.game, 1, 0);
        blue.setPathIndex(FROM + 4);
        s.game.roll();
        s.game.move(s.game.legalMoveFor(pawn(s.game, 0, 0)));
        SurpriseResult moved = s.game.getSurprises().moveOpponent(blue);
        checkEq(5, moved.getStepRoll(), "FR-46: the step die");
        checkEq(FROM + 4 - 3, blue.getPathIndex(), "FR-46: half of 5, rounded up");
        checkEq(2, s.step.throwsCount, "FR-46: the step die was thrown once more");
        checkEq(1, s.multiplier.throwsCount, "FR-46: the Boost die was not thrown");

        // FR-51: the step die with an UltraBoost die, also on the medium level
        s = setup(board, new int[]{4, 5}, new int[]{3}, null, new SurpriseDeck(() -> SurpriseEvent.ULTRA_BOOST, () -> 6));
        pawn(s.game, 0, 0).setPathIndex(surprise - 8);
        s.game.roll();
        s.game.move(s.game.legalMoveFor(pawn(s.game, 0, 0)));
        SurpriseResult ultra = s.game.getSurprises().rollUltraBoost();
        checkEq(5, ultra.getStepRoll(), "FR-51: the step die");
        checkEq(6, ultra.getUltraBoostRoll(), "FR-51: the UltraBoost die");
        checkEq(25, ultra.getUltraBoostSteps(), "FR-51: 5 x (6 - 1)");
        checkEq(1, s.multiplier.throwsCount, "FR-51: the Boost die was not thrown");
    }

    // ------------------------------------------------------------- NFR-10

    private static void fullGames() {
        for (Difficulty level : Difficulty.values()) {
            for (int seed = 1; seed <= 10; seed++) {
                String what = level.name() + " game " + seed;
                Random r = new Random(seed);
                List<Player> players = new ArrayList<Player>();
                PlayerColor[] colors = PlayerColor.values();
                for (int i = 0; i < 2 + seed % 3; i++) {
                    players.add(new Player("P" + (i + 1), colors[i], i));
                }
                QuestionDeck questions = level.getQuestionsPerLevel() == 0 ? null
                        : new QuestionDeck(DefaultQuestions.all(), r);
                Game g = new Game(BoardBuilder.build(level, r), players, DiceSet.forLevel(level, r), () -> 0L,
                        questions, new SurpriseDeck(r));
                for (int i = 0; !g.isOver(); i++) {
                    check(i < 500000, what + " did not finish");
                    playOne(g, r);
                }
                checkEq(players.size(), g.getRanking().size(), what + ": everyone has a place");
                checkEq(players.size(), new HashSet<Player>(g.getRanking()).size(), what + ": and only one place");
            }
        }
    }

    /** One random action that is allowed now. */
    private static void playOne(Game g, Random r) {
        SurpriseHandler s = g.getSurprises();
        switch (g.getPhase()) {
            case ROLL:
                RollResult roll = g.roll();
                checkRoll(g, roll);
                break;
            case MOVE:
                List<Move> moves = g.getLegalMoves();
                g.move(moves.get(r.nextInt(moves.size())));
                break;
            case QUESTION:
                g.answer(r.nextInt(Question.ANSWERS));
                break;
            default:
                if (s.getPendingSurprise() == SurpriseEvent.ULTRA_BOOST) {
                    s.rollUltraBoost();
                } else if (!s.surpriseOpponents().isEmpty()) {
                    List<Player> opponents = s.surpriseOpponents();
                    List<Pawn> targets = s.surpriseTargets(opponents.get(r.nextInt(opponents.size())));
                    s.moveOpponent(targets.get(r.nextInt(targets.size())));
                } else {
                    s.resolveSurprise();
                }
        }
    }

    /** What must hold after every roll of a full game. */
    private static void checkRoll(Game g, RollResult roll) {
        DiceRoll dice = roll.getDice();
        for (Move m : g.getLegalMoves()) {
            if (m.getFrom() == Pawn.IN_BASE) {
                check(dice.isSix(), "left the castle without a 6: " + dice);
                checkEq(0, m.getTo(), "left to the start square");
            } else if (m.isStoppedByBlock()) {
                check(m.getTo() - m.getFrom() < dice.getSteps(), "stopped before the block: " + dice);
            } else {
                // on the home path only the step die counts
                List<Square> path = g.getBoard().getPath(m.getPawn().getOwner().getColor());
                int steps = g.isOnHomePath(path, m.getFrom()) ? dice.getStep() : dice.getSteps();
                checkEq(steps, m.getTo() - m.getFrom(), "steps of the move: " + dice);
            }
        }
        check(!roll.isRollAgain() || dice.isSix(), "rolled again without a 6: " + dice);
        check(!roll.isCancelledThirdSix() || dice.isSix(), "cancelled without a 6: " + dice);
        checkEq(roll.hasMoves(), !g.getLegalMoves().isEmpty(), "moves are listed: " + dice);
    }
}
