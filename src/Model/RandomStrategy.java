package Model;

import java.util.List;
import java.util.Random;

/**
 * The easy level of the computer: any legal move, at random.
 *
 * @author Mohamed Shini, Waseem Abu Fanna (Zebra) – Exercise 7
 */
final class RandomStrategy implements MoveStrategy {

    private final Random random;

    RandomStrategy(Random random) {
        this.random = random;
    }

    @Override
    public Move chooseMove(Game game) {
        List<Move> moves = game.getLegalMoves();
        return moves.get(random.nextInt(moves.size()));
    }
}
