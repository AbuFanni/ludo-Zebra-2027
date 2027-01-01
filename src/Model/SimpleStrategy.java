package Model;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * The medium level of the computer: the first rule that fits decides – capture, bring a piece home, leave
 * the castle. Moves with the same rule are equal, and one of them is chosen at random. It does not think
 * about the next roll of the others.
 *
 * @author Mohamed Shini, Waseem Abu Fanna (Zebra) – Exercise 7
 */
final class SimpleStrategy implements MoveStrategy {

    private final Random random;

    SimpleStrategy(Random random) {
        this.random = random;
    }

    @Override
    public Move chooseMove(Game game) {
        List<Move> best = new ArrayList<Move>();
        int top = 0;
        for (Move m : game.getLegalMoves()) {
            int score = score(game, m);
            if (score > top) {
                best.clear();
                top = score;
            }
            if (score == top) {
                best.add(m);
            }
        }
        return best.get(random.nextInt(best.size()));
    }

    private static int score(Game game, Move m) {
        if (captures(game, m)) {
            return 3;
        }
        if (m.getTo() == game.getBoard().getFinishIndex()) {
            return 2;
        }
        return m.getFrom() == Pawn.IN_BASE ? 1 : 0;
    }

    /** By the same rule as {@link Game#captureAt}: nobody is captured on a safe square. */
    private static boolean captures(Game game, Move m) {
        Player mover = m.getPawn().getOwner();
        Square target = game.getBoard().getPath(mover.getColor()).get(m.getTo());
        // a legal move never ends on an opponent's Double Block, so every opponent here stands alone
        return !target.isSafe() && game.pawnsAt(target).stream().anyMatch(p -> p.getOwner() != mover);
    }
}
