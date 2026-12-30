package Model;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * The choices of the computer in a game of one player against one to three computers (Exercise 7, bonus):
 * which piece to move, how to answer a question, and which piece of an opponent to send back. It keeps
 * nothing between its choices, so one object can play for all the computers of a game. The computers do
 * not play together: each one treats all the other players the same.
 * <p>
 * It only chooses. The rules stay in {@link Game}: the computer rolls the same dice, gets the same list
 * of legal moves as a person, and never looks at a roll before it happens. How well it plays follows the
 * level of the game:
 * <ul>
 *   <li><b>Easy:</b> any legal move, at random.</li>
 *   <li><b>Medium:</b> the first that is possible: capture, bring a piece home, leave the castle;
 *       otherwise any move. It does not think about the next roll of the opponent.</li>
 *   <li><b>Hard:</b> compares the whole position after every move: the steps, what is captured, safe
 *       squares, and the chance that the opponent captures each piece with the next roll.</li>
 * </ul>
 * The weights of the hard level were chosen by playing thousands of games against the medium level;
 * JU-M27 checks that a better level still wins more.
 *
 * @author Mohamed Shini (Zebra) – Exercise 7
 */
public final class ComputerPlayer {

    /** The most computers in one game: with the player, all the four colours. */
    public static final int MAX_COMPUTERS = 3;
    /** The name of a computer that plays alone, on the screens and in the history file. */
    public static final String NAME = "המחשב";

    /** What a piece on the board is worth above its steps: the long wait for a 6 to leave the castle. */
    private static final double OUT_OF_BASE = 70;
    private static final double REACHED_FINISH = 10;
    /** A small push to the piece that is ahead, so pieces get home one after the other. */
    private static final double AHEAD = .05;
    /** What standing on a safe square of the track is worth, and also coming to the home path. */
    private static final double SAFE = 6;
    /** How much the danger of the next roll counts next to what is gained now. */
    private static final double RISK = .5;
    /** What a lost turn costs, in steps. */
    private static final double LOST_TURN = 8;
    private static final int DIE_FACES = 6;

    private final Difficulty level;
    private final Random random;

    /**
     * @param level  the level of the game, which is also how well the computer plays
     * @param random the source of its random choices (fixed in the tests)
     */
    public ComputerPlayer(Difficulty level, Random random) {
        this.level = level;
        this.random = random;
    }

    /** @return the names of the computers of one game: {@link #NAME}, or numbered names when there are more */
    public static List<String> names(int computers) {
        List<String> names = new ArrayList<String>();
        for (int i = 1; i <= computers; i++) {
            names.add(computers == 1 ? NAME : "מחשב " + i);
        }
        return names;
    }

    // ---------------------------------------------------------------- the choices

    /**
     * @param game a game in the phase {@link GamePhase#MOVE}
     * @return one of {@link Game#getLegalMoves()}; between moves that are equally good, a random one
     */
    public Move chooseMove(Game game) {
        List<Move> best = new ArrayList<Move>();
        double bestScore = 0;
        for (Move m : game.getLegalMoves()) {
            double score = score(game, m);
            if (best.isEmpty() || score > bestScore) {
                best.clear();
                bestScore = score;
            }
            if (score == bestScore) {
                best.add(m);
            }
        }
        if (best.isEmpty()) {
            throw new IllegalStateException("No legal move to choose from");
        }
        return best.get(random.nextInt(best.size()));
    }

    /**
     * The computer does not read the question. It is right by a fixed chance, so its answers are as
     * good as its level.
     *
     * @return the index of the answer, 0 to 3
     */
    public int chooseAnswer(Question question) {
        int correct = question.getCorrectIndex();
        if (random.nextInt(100) < getCorrectAnswerPercent()) {
            return correct;
        }
        int wrong = random.nextInt(Question.ANSWERS - 1);
        return wrong < correct ? wrong : wrong + 1;
    }

    /** @return the chance of a right answer. The easy level has no question squares. */
    public int getCorrectAnswerPercent() {
        switch (level) {
            case EASY:
                return 40;
            case MEDIUM:
                return 60;
            case HARD:
            default:
                return 80;
        }
    }

    /**
     * The piece to send back in the surprise "move an opponent's piece" (FR-46): on the easy level any
     * of them, and on the others the one that is furthest ahead.
     *
     * @return the piece, or null if no opponent has a piece that can move back (FR-47)
     */
    public Pawn chooseTarget(SurpriseHandler surprises) {
        List<Pawn> all = new ArrayList<Pawn>();
        for (Player opponent : surprises.surpriseOpponents()) {
            all.addAll(surprises.surpriseTargets(opponent));
        }
        if (all.isEmpty()) {
            return null;
        }
        if (level == Difficulty.EASY) {
            return all.get(random.nextInt(all.size()));
        }
        Pawn first = all.get(0);
        for (Pawn p : all) {
            if (p.getPathIndex() > first.getPathIndex()) {
                first = p;
            }
        }
        return first;
    }

    // ---------------------------------------------------------------- how good a move is

    private double score(Game game, Move m) {
        switch (level) {
            case EASY:
                return 0; // all the moves are equal, so the choice is random
            case MEDIUM:
                return simpleScore(game, m);
            case HARD:
            default:
                return fullScore(game, m);
        }
    }

    /** The first rule that fits decides; moves with the same rule are equal. */
    private static double simpleScore(Game game, Move m) {
        if (!victims(game, m).isEmpty()) {
            return 3;
        }
        if (m.getTo() == game.getBoard().getFinishIndex()) {
            return 2;
        }
        return m.getFrom() == Pawn.IN_BASE ? 1 : 0;
    }

    /** The gain of a move in steps: what the computer gains now, less what it may lose in the next roll. */
    private double fullScore(Game game, Move m) {
        Pawn pawn = m.getPawn();
        int to = m.getTo();
        int finish = game.getBoard().getFinishIndex();
        List<Pawn> victims = victims(game, m);
        double score = value(to) - value(m.getFrom()) + AHEAD * to;
        for (Pawn victim : victims) {
            score += value(victim.getPathIndex());
        }
        if (to == finish) {
            score += REACHED_FINISH;
        }
        Square target = target(game, m);
        Square from = game.squareOf(pawn);
        if (target.isSafe() && (from == null || !from.isPrivate())) {
            score += SAFE;
        }
        if (from != null && from.isSafe() && !from.isPrivate()) {
            score -= SAFE;
        }
        if (target instanceof QuestionSquare) {
            score += (2 * getCorrectAnswerPercent() / 100.0 - 1) * ((QuestionSquare) target).getLevel().getSteps();
        } else if (target instanceof SurpriseSquare) {
            score += surpriseValue(to, finish);
        }
        List<Pawn> none = new ArrayList<Pawn>();
        return score + RISK * (risk(game, pawn.getOwner(), pawn, m.getFrom(), none)
                - risk(game, pawn.getOwner(), pawn, to, victims));
    }

    private static double value(int pathIndex) {
        return pathIndex == Pawn.IN_BASE ? 0 : OUT_OF_BASE + pathIndex;
    }

    /** What a surprise is worth on average, by the chances of its events (FR-44). */
    private static double surpriseValue(int at, int finish) {
        double sum = 0;
        for (SurpriseEvent e : SurpriseEvent.values()) {
            double worth;
            switch (e) {
                case JUMP_TO_FINISH:
                    worth = finish - at + REACHED_FINISH;
                    break;
                case BACK_TO_BASE:
                    worth = -value(at);
                    break;
                case BACK_THREE:
                    worth = -3;
                    break;
                case LOSE_NEXT_TURN:
                    worth = -LOST_TURN;
                    break;
                case MOVE_OPPONENT:
                    worth = 2; // half of a step die
                    break;
                case ULTRA_BOOST:
                default:
                    worth = LOST_TURN; // one more roll
                    break;
            }
            sum += worth * e.getPercent() / 100;
        }
        return sum;
    }

    /**
     * What the player may lose in one roll of the opponents, on average: the value of every single piece
     * on a square that is not safe, times the chance that an opponent lands on it.
     *
     * @param moved   the piece that is looked at as if it stands on {@code movedTo}
     * @param without pieces of the opponents that this move sends to the castle
     */
    private static double risk(Game game, Player player, Pawn moved, int movedTo, List<Pawn> without) {
        List<Square> path = game.getBoard().getPath(player.getColor());
        double sum = 0;
        for (Pawn p : player.getPawns()) {
            int at = p == moved ? movedTo : p.getPathIndex();
            if (at == Pawn.IN_BASE || path.get(at).isSafe()) {
                continue;
            }
            int here = 0;
            for (Pawn other : player.getPawns()) {
                here += (other == moved ? movedTo : other.getPathIndex()) == at ? 1 : 0;
            }
            if (here == 1) { // two pieces are a Double Block, which is not captured
                sum += value(at) * captureChance(game, player, path.get(at), without);
            }
        }
        return sum;
    }

    /** The chance that one roll brings a piece of an opponent exactly to the square. */
    private static double captureChance(Game game, Player player, Square square, List<Pawn> without) {
        List<Integer> distances = new ArrayList<Integer>();
        for (Player opponent : game.getPlayers()) {
            if (opponent == player) {
                continue;
            }
            int at = game.getBoard().getPath(opponent.getColor()).indexOf(square);
            for (Pawn p : opponent.getPawns()) {
                if (at >= 0 && !p.isInBase() && p.getPathIndex() < at && !without.contains(p)) {
                    distances.add(at - p.getPathIndex());
                }
            }
        }
        int faces = game.getBoard().getDifficulty().getMultiplierFaces();
        int rolls = 0;
        int hits = 0;
        for (int step = 1; step <= DIE_FACES; step++) {
            for (int n = 1; n <= Math.max(1, faces); n++) {
                DiceRoll roll = faces == 0 ? DiceRoll.stepOnly(step) : DiceRoll.withMultiplier(step, n);
                rolls++;
                hits += distances.contains(roll.getSteps()) ? 1 : 0;
            }
        }
        return (double) hits / rolls;
    }

    private static Square target(Game game, Move m) {
        return game.getBoard().getPath(m.getPawn().getColor()).get(m.getTo());
    }

    /** The pieces that this move captures, by the same rule as {@link Game#captureAt}. */
    private static List<Pawn> victims(Game game, Move m) {
        List<Pawn> result = new ArrayList<Pawn>();
        Square target = target(game, m);
        if (target.isSafe()) {
            return result;
        }
        // a legal move never ends on an opponent's Double Block, so every opponent here stands alone
        for (Pawn p : game.pawnsAt(target)) {
            if (p.getOwner() != m.getPawn().getOwner()) {
                result.add(p);
            }
        }
        return result;
    }
}
