package Network;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.function.Consumer;

import Model.Game;
import Model.Move;
import Model.Player;

/**
 * The game of a {@link Room}. Every computer has the whole game, and it is the same everywhere because it
 * comes from the same seed. So only what the players do has to be sent. The first word is the seat of the
 * player:
 * <pre>
 * 0 ROLL 6 3      rolled: the step die and the multiplier die (0 on the easy level)
 * 0 MOVE 2 14     moved pawn 2 to square 14 of its path
 * 0 ANSWER 1      chose answer 1
 * 0 SURPRISE      did what the surprise says
 * 0 PUSH 1 3      a surprise: pushed pawn 3 of player 1 back
 * 0 BOOST 4 6     a surprise: rolled the step die and the UltraBoost die
 * 0 LEFT          is not in the game any more
 * </pre>
 * This is the base: who plays here, and what the others sent. The next step is to send what happens here,
 * and to repeat here what the others did. It is explained in README.md in this folder.
 *
 * @author Waseem Abu Fanna (Zebra) – Exercise 7
 */
public final class OnlineGame {

    static final String LEFT = "LEFT";

    /** Sends what happens here to the other computers: {@code room.send("0", "ROLL", "6", "3")}. */
    private final Room room;
    private final Game game;
    private final Player me;
    /** What the other players did and was not done here yet. */
    private final Deque<String[]> toDo = new ArrayDeque<String[]>();

    OnlineGame(Room room, Game game, int seat) {
        this.room = room;
        this.game = game;
        this.me = game.getPlayers().get(seat);
    }

    public Game getGame() {
        return game;
    }

    /** @return the player of this computer */
    public Player getMe() {
        return me;
    }

    /** @return true when the game waits for the player of this computer: to roll, move, answer or do a surprise */
    public boolean isMyTurn() {
        return !game.isOver() && game.getPlayerToAct() == me;
    }

    /** The room calls this for everything that another player did. */
    void arrived(String[] words) {
        toDo.add(words);
    }

    /**
     * Does here the next thing that another player did, if there is one. The screen calls this again and
     * again, but not while the dice roll, a pawn walks or a window is open, so the player sees everything
     * one after the other.
     *
     * @param mover makes a move in the game: {@code game::move}, or first shows the pawn walking
     */
    public void showNext(Consumer<Move> mover) {
        // the next step: take one message from toDo and do the same thing in the game
    }
}
