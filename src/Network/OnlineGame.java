package Network;

import static Model.Texts.t;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import java.util.function.Consumer;

import Model.AnswerResult;
import Model.DiceRoll;
import Model.Game;
import Model.GameListener;
import Model.Move;
import Model.MoveResult;
import Model.Pawn;
import Model.Player;
import Model.RollResult;
import Model.SurpriseEvent;
import Model.SurpriseResult;

/**
 * The game of a {@link Room}. Every computer has the whole game, and it is the same everywhere because it
 * comes from the same seed. So only what the players do has to be sent.
 * <p>
 * This class listens to the game, as the screen and the sounds do (Observer). When the player of this
 * computer did something, the game reports it and it is sent to the others. When something that another
 * player did arrives, it is done here too. The first word is the seat of the player:
 * <pre>
 * 0 ROLL 6 3      rolled: the step die and the multiplier die (0 on the easy level)
 * 0 MOVE 2 14     moved pawn 2 to square 14 of its path
 * 0 ANSWER 1      chose answer 1
 * 0 SURPRISE      did what the surprise says
 * 0 PUSH 1 3      a surprise: pushed pawn 3 of player 1 back
 * 0 BOOST 4 6     a surprise: rolled the step die and the UltraBoost die
 * 0 LEFT          is not in the game any more
 * </pre>
 * The game here has to report exactly the same words, with the same dice and the same square. If it does
 * not, the computers do not have the same game any more, and it stops instead of going on wrong.
 * <p>
 * The computer plays in the places that the host gave it, and for a player who left. Only one program chooses, the one
 * that {@link #playsForComputers()}: the host. It sends what it chose with the seat of the player who left, so
 * for the others nothing is different. Without the host nobody passes the moves on, so the game ends, except
 * for the last person: this one goes on alone against the computer.
 *
 * @author Waseem Abu Fanna (Zebra) – Exercise 7
 */
public final class OnlineGame implements GameListener {

    static final String LEFT = "LEFT";
    private static final String DIFFERENT =
            "המשחק כבר לא זהה בכל המחשבים, ולכן הוא נעצר. בדקו שבכולם אותה גרסה של המשחק.";

    private final Room room;
    private final Game game;
    private final Player me;
    /** true if this program chooses for the computers. */
    private boolean choosing;
    /** What the other players did and was not done here yet. */
    private final Deque<String[]> toDo = new ArrayDeque<String[]>();
    /** What another player did and is being done here now; null when the player of this computer acts. */
    private String[] doing;

    OnlineGame(Room room, Game game, int seat) {
        this.room = room;
        this.game = game;
        this.me = game.getPlayers().get(seat);
        this.choosing = seat == 0;
        game.addListener(this);
    }

    public Game getGame() {
        return game;
    }

    /** @return the player of this computer */
    public Player getMe() {
        return me;
    }

    /** @return true if this computer opened the room */
    public boolean isHost() {
        return me.getTurnOrder() == 0;
    }

    /** @return true when the game waits for the player of this computer: to roll, move, answer or do a surprise */
    public boolean isMyTurn() {
        return !game.isOver() && game.getPlayerToAct() == me;
    }

    /** @return true if this program chooses now for a computer */
    public boolean playsForComputers() {
        return choosing && !game.isOver() && game.getPlayerToAct().isComputer();
    }

    /** @return true if the computer plays on for the player of this computer, when this player leaves now */
    public boolean goesOnWithoutMe() {
        return !game.isOver() && me.getPlace() == 0 && !endsWithoutMe() && othersPlaying(me) > 0;
    }

    /** @return true if the game ends for everybody when the player of this computer leaves now */
    public boolean endsWithoutMe() {
        return !game.isOver() && isHost() && othersPlaying(me) > 1;
    }

    /** @return how many people still play, without this player: not the computer, and not who finished */
    private int othersPlaying(Player without) {
        int people = 0;
        for (Player p : game.getPlayers()) {
            people += p != without && !p.isComputer() && p.getPlace() == 0 ? 1 : 0;
        }
        return people;
    }

    /** @return true when the next thing to show is that a player left */
    public boolean isLeavingNext() {
        return !toDo.isEmpty() && LEFT.equals(toDo.peek()[1]);
    }

    void arrived(String[] words) {
        toDo.add(words);
    }

    // ------------------------------------------------------------ what the others did

    /**
     * Does here the next thing that another player did, if there is one. The screen calls this again and
     * again, but not while the dice roll, a pawn walks or a window is open, so the player sees everything
     * one after the other.
     *
     * @param mover makes a move in the game: {@code game::move}, or first shows the pawn walking
     */
    public void showNext(Consumer<Move> mover) {
        showNext(mover, who -> { });
    }

    /** @param left is told who left, when the game goes on */
    public void showNext(Consumer<Move> mover, Consumer<Player> left) {
        if (doing != null || toDo.isEmpty() || room.isClosed()) {
            return;
        }
        String[] words = toDo.poll();
        doing = words;
        try {
            if (LEFT.equals(words[1])) {
                doing = null;
                left(player(words[0]), left);
            } else {
                repeat(words, mover);
            }
        } catch (RuntimeException e) {
            System.err.println("Wi-Fi: cannot do " + String.join(" ", words) + ": " + e);
            room.end(t(DIFFERENT));
        }
    }

    /** The game refuses what its rules do not allow. */
    private void repeat(String[] words, Consumer<Move> mover) {
        switch (words[1]) {
            case "ROLL":
                game.roll();
                break;
            case "MOVE":
                Move move = game.legalMoveFor(pawn(words[0], words[2]));
                if (move == null) {
                    throw new IllegalArgumentException("Not a legal move");
                }
                mover.accept(move);
                break;
            case "ANSWER":
                game.answer(Integer.parseInt(words[2]));
                break;
            case "SURPRISE":
                game.getSurprises().resolveSurprise();
                break;
            case "PUSH":
                game.getSurprises().moveOpponent(pawn(words[2], words[3]));
                break;
            case "BOOST":
                game.getSurprises().rollUltraBoost();
                break;
            default:
                throw new IllegalArgumentException("Unknown action");
        }
    }

    /** Who finished is not needed any more. For the others the computer plays on, if there is somebody to send the moves. */
    private void left(Player who, Consumer<Player> told) {
        if (game.isOver()) {
            return;
        }
        if (who.getTurnOrder() == 0) {
            if (othersPlaying(who) > (me.getPlace() == 0 ? 1 : 0)) {
                room.end(t("{0} יצא מהמשחק או התנתק, ולכן המשחק נגמר.", who.getName()));
                return;
            }
            choosing = true; // nobody else plays any more, so there is nobody to send the moves to
        }
        if (who.getPlace() == 0) {
            who.giveToComputer();
        }
        told.accept(who);
    }

    private Player player(String seat) {
        return game.getPlayers().get(Integer.parseInt(seat));
    }

    private Pawn pawn(String seat, String number) {
        return player(seat).getPawns().get(Integer.parseInt(number));
    }

    // ------------------------------------------------------------ what the game reports

    /** Sends what the player of this computer did, or checks what was done here for another player. */
    private void did(Player who, Object... what) {
        String[] words = new String[what.length + 1];
        words[0] = String.valueOf(who.getTurnOrder());
        for (int i = 0; i < what.length; i++) {
            words[i + 1] = String.valueOf(what[i]);
        }
        if (doing != null) {
            if (!Arrays.equals(doing, words)) {
                System.err.println("Wi-Fi: " + String.join(" ", doing) + " was here " + String.join(" ", words));
                room.end(t(DIFFERENT));
            }
            doing = null;
        } else if (who == me || choosing && who.isComputer()) {
            room.send(words);
        } else {
            throw new IllegalStateException("The screen let " + me.getName() + " act in the turn of " + who.getName());
        }
    }

    @Override
    public void onRolled(RollResult r) {
        DiceRoll dice = r.getDice();
        did(r.getPlayer(), "ROLL", dice.getStep(), dice.getMultiplierDie());
    }

    @Override
    public void onMoved(MoveResult r) {
        Pawn pawn = r.getMove().getPawn();
        did(pawn.getOwner(), "MOVE", pawn.getNumber(), r.getMove().getTo());
    }

    @Override
    public void onAnswered(AnswerResult r) {
        did(r.getPawn().getOwner(), "ANSWER", r.getCheck().getChosenIndex());
    }

    @Override
    public void onSurpriseResolved(SurpriseResult r) {
        Player who = r.getPawn().getOwner();
        Pawn moved = r.getMovedPawn();
        if (r.getEvent() == SurpriseEvent.ULTRA_BOOST) {
            did(who, "BOOST", r.getStepRoll(), r.getUltraBoostRoll());
        } else if (r.getEvent() == SurpriseEvent.MOVE_OPPONENT && moved != null) {
            did(who, "PUSH", moved.getOwner().getTurnOrder(), moved.getNumber());
        } else {
            did(who, "SURPRISE");
        }
    }
}
