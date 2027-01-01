package Model;

import java.util.ArrayList;
import java.util.List;

/**
 * The hard level of the computer, by ExpectiMax: it looks one turn ahead. For every legal move it
 * <ol>
 *   <li>plays the move on a copy of the game, so the real pieces never move,</li>
 *   <li>goes over all the results that the dice of the next player can show,</li>
 *   <li>for each result takes the best reply of that player, and</li>
 *   <li>gives the position a number ({@link #value}).</li>
 * </ol>
 * The average of these numbers is how good the move is, and the move with the best average is played. The
 * computer does not know what the dice will show: it counts all the results, each with the same chance.
 * After a 6 the next player is the computer itself, because it rolls again.
 *
 * @author Waseem Abu Fanna (Zebra) – Exercise 7
 */
final class ExpectiMaxStrategy implements MoveStrategy {

    /** What a piece is worth above its steps when it is out of the castle: the long wait for a 6. */
    private static final double OUT_OF_BASE = 70;
    /** What standing on a safe square is worth, in steps. */
    private static final double SAFE = 6;
    /** A small push to the piece that is ahead, so pieces get home one after the other. */
    private static final double AHEAD = .003;

    private Game copy;

    /** MAX: the legal move with the best average. */
    @Override
    public Move chooseMove(Game game) {
        if (game.getLegalMoves().size() == 1) {
            return game.getLegalMoves().get(0); // nothing to choose
        }
        copy = copyOf(game);
        Move best = null;
        double top = 0;
        for (Move move : game.getLegalMoves()) {
            Player me = copy.getPlayers().get(move.getPawn().getOwner().getTurnOrder());
            int[] before = save();
            play(me.getPawns().get(move.getPawn().getNumber()), move.getTo());
            double value = average(me, game.getLastRoll() == DiceRoll.SIX ? me : after(me));
            restore(before);
            if (best == null || value > top) {
                best = move;
                top = value;
            }
        }
        return best;
    }

    /** CHANCE: the average over all the results of the next roll. They all have the same chance. */
    private double average(Player me, Player next) {
        int faces = copy.getBoard().getDifficulty().getMultiplierFaces(); // 0 when there is only the step die
        double sum = 0;
        int results = 0;
        for (int step = 1; step <= DiceRoll.SIX; step++) {
            for (int n = 1; n <= Math.max(1, faces); n++) {
                sum += afterReply(me, next, faces == 0 ? DiceRoll.stepOnly(step) : DiceRoll.withMultiplier(step, n));
                results++;
            }
        }
        return sum / results;
    }

    /** What the position is worth for the computer after the next player made the best reply to this roll. */
    private double afterReply(Player me, Player next, DiceRoll roll) {
        double top = Double.NEGATIVE_INFINITY;
        double mine = value(me); // without a legal move nothing changes
        for (Move reply : copy.computeLegalMoves(next, roll.getSteps(), roll.isSix(), roll.getStep())) {
            int[] before = save();
            play(reply.getPawn(), reply.getTo());
            double theirs = value(next);
            if (theirs > top) {
                top = theirs;
                mine = value(me);
            }
            restore(before);
        }
        return mine;
    }

    /** How good the position is for a player: the pieces of that player, less the average of the others. */
    private double value(Player player) {
        double sum = 0;
        for (Player p : copy.getPlayers()) {
            double pieces = 0;
            for (Pawn pawn : p.getPawns()) {
                int at = pawn.getPathIndex();
                if (at != Pawn.IN_BASE) {
                    pieces += OUT_OF_BASE + at + AHEAD * at * at + (copy.squareOf(pawn).isSafe() ? SAFE : 0);
                }
            }
            sum += p == player ? pieces : -pieces / (copy.getPlayers().size() - 1);
        }
        return sum;
    }

    // ---------------------------------------------------------------- the copy of the game

    private static Game copyOf(Game game) {
        List<Player> players = new ArrayList<Player>();
        for (Player p : game.getPlayers()) {
            Player twin = new Player(p.getName(), p.getColor(), p.getTurnOrder());
            for (Pawn pawn : p.getPawns()) {
                twin.getPawns().get(pawn.getNumber()).setPathIndex(pawn.getPathIndex());
            }
            players.add(twin);
        }
        return new Game(game.getBoard(), players, () -> 1, () -> 0L);
    }

    /** Puts the piece on its new square, and a single opponent that stands there goes back to the castle. */
    private void play(Pawn pawn, int to) {
        pawn.setPathIndex(to);
        copy.captureAt(pawn);
    }

    /** The next player who still has pieces to bring home. */
    private Player after(Player player) {
        List<Player> all = copy.getPlayers();
        Player next = player;
        do {
            next = all.get((next.getTurnOrder() + 1) % all.size());
        } while (next.getPawns().stream().allMatch(copy::isFinished));
        return next;
    }

    /** The places of all the pieces, to come back to after trying a move. */
    private int[] save() {
        int[] at = new int[copy.getPlayers().size() * Player.PAWNS];
        for (int i = 0; i < at.length; i++) {
            at[i] = piece(i).getPathIndex();
        }
        return at;
    }

    private void restore(int[] at) {
        for (int i = 0; i < at.length; i++) {
            piece(i).setPathIndex(at[i]);
        }
    }

    private Pawn piece(int i) {
        return copy.getPlayers().get(i / Player.PAWNS).getPawns().get(i % Player.PAWNS);
    }
}
