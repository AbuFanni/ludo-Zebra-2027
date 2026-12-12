package Model;

import java.util.Collections;
import java.util.List;

/**
 * Template Method: what happens after a piece moves, in the same order for every kind of move
 * (US-6).
 * <p>
 * A piece moves in three ways: a normal move after a roll ({@link Game#move(Move)}), a move after
 * answering a question ({@link Game#answer(int)}) and a move back after a surprise
 * ({@link SurpriseHandler}). After each of them the same rules apply, in this order:
 * <ol>
 *   <li>the piece is placed on its new square ({@link #place()}, different for each kind);</li>
 *   <li>a single opponent piece there is captured (FR-29, FR-30, FR-31);</li>
 *   <li>a question or surprise square triggers at once, for the piece's owner (FR-27). Then the
 *       move stops here and the game waits for the answer or the event;</li>
 *   <li>otherwise: reaching home and the player's place (FR-24, FR-53), game over (FR-54), and
 *       an extra roll or the next player's turn (FR-17, FR-19, FR-50).</li>
 * </ol>
 * {@link #run()} is the template method and is {@code final}, so no kind of move can skip a rule
 * or change their order. Each subclass fills in only what is different: how the piece moves, and
 * which result it reports to the listeners.
 * <p>
 * Before this class, the same steps were written out three times (in {@code move}, {@code answer}
 * and {@code SurpriseHandler.moveBack}), so a fix to one copy could be missed in the others.
 *
 * @param <R> the result reported for this kind of move
 * @author Nimer Ziad (Zebra) – Iteration 2, US-6 (design pattern: Template Method)
 */
abstract class LandingSequence<R> {

    protected final Game game;
    protected final Pawn pawn;

    /**
     * @param game the game
     * @param pawn the piece that moves (for a surprise on an opponent, the opponent's piece)
     */
    LandingSequence(Game game, Pawn pawn) {
        this.game = game;
        this.pawn = pawn;
    }

    /**
     * The template method: moves the piece and applies the landing rules in a fixed order.
     *
     * @return the result of this kind of move
     */
    final R run() {
        int from = pawn.getPathIndex();
        int to = place();                                           // 1. move (subclass)
        boolean moved = to != from;

        List<Pawn> captured = moved ? game.captureAt(pawn)         // 2. capture (FR-29)
                : Collections.<Pawn>emptyList();

        Question question = moved ? game.drawQuestion(pawn) : null; // 3. landing square (FR-27)
        boolean surprise = moved && question == null && game.getSurprises().draw(pawn);
        if (question != null || surprise) {
            R waiting = reportWaiting(captured, question);
            if (surprise) {
                game.getSurprises().fireDrawn();
            }
            return waiting;
        }

        boolean reachedFinish = moved && canReachFinish() && game.isFinished(pawn);  // 4. home
        boolean playerFinished = reachedFinish && game.recordFinish(pawn.getOwner());
        boolean gameOver = game.checkGameOver();
        boolean extraTurn = !gameOver && game.getSurprises().extraRollDue(game.getLastRoll())
                && !turnHolder().isDone();
        R result = reportDone(captured, reachedFinish, playerFinished, extraTurn, gameOver);
        game.endMove(gameOver, extraTurn);
        return result;
    }

    // ---------------------------------------------------------------- steps for the subclasses

    /**
     * Step 1: puts the piece on its new place on its path.
     *
     * @return the new path index (the same as before if the piece did not move)
     */
    protected abstract int place();

    /**
     * Step 3 stopped the move: a question or a surprise now waits. Builds the result and tells the
     * listeners.
     *
     * @param captured the pieces captured in step 2
     * @param question the question that waits, or null if a surprise waits
     */
    protected abstract R reportWaiting(List<Pawn> captured, Question question);

    /** The move is over: builds the result and tells the listeners. */
    protected abstract R reportDone(List<Pawn> captured, boolean reachedFinish, boolean playerFinished,
                                    boolean extraTurn, boolean gameOver);

    // ---------------------------------------------------------------- hooks with a default

    /** Hook: false for a move that can only go back, so it never ends on the home square. */
    protected boolean canReachFinish() {
        return true;
    }

    /**
     * Hook: the player who keeps the turn on a 6 only if he has not finished. Usually the
     * piece's owner; for a surprise that moved an opponent's piece, the player whose turn it is.
     */
    protected Player turnHolder() {
        return pawn.getOwner();
    }
}
