package Model;

/**
 * How a computer player chooses the piece to move. Design pattern: Strategy. Every level of the game has
 * its own class, so one level can change without touching the others, and {@link ComputerPlayer} only
 * picks the right one.
 *
 * @author Waseem Abu Fanna (Zebra) – Exercise 7
 */
interface MoveStrategy {

    /**
     * @param game a game in the phase {@link GamePhase#MOVE}, with at least one legal move
     * @return one of {@link Game#getLegalMoves()}
     */
    Move chooseMove(Game game);
}
