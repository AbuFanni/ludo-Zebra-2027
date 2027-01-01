package Network;

import static Model.Texts.t;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import javax.swing.SwingUtilities;

import Model.BoardBuilder;
import Model.DiceSet;
import Model.Difficulty;
import Model.Game;
import Model.GameSettings;
import Model.GameSetupValidator;
import Model.PlayerColor;
import Model.Question;
import Model.QuestionDeck;
import Model.SetupValidationResult;
import Model.SurpriseDeck;

/**
 * The computers that play one game together over Wi-Fi. The computer that opened the room is the
 * {@link Host}. Each of the others is a {@link Guest}, connected only to the host, which passes on to the
 * others what each one sends. These are the messages:
 * <pre>
 * JOIN version code name colour              guest to host: let me in
 * NO reason                                  host to guest: you cannot come in
 * WAITING of name colour ...                 host to guests: who is here, and how many the game needs
 * QUESTION level text answer x 4 correct     host to guests: the questions of the game, one by one
 * START level seed seat name colour ...      host to guests: everybody is here, the game starts
 * seat what ...                              what a player did in the game, see {@link OnlineGame}
 * </pre>
 * What the screen does with a room:
 * <ol>
 * <li>opens one ({@link Host}) and shows its code, or joins one ({@link Guest});</li>
 * <li>when the game starts, shows {@link OnlineGame#getGame()}, and lets the player act only when
 *     {@link OnlineGame#isMyTurn()};</li>
 * <li>calls {@link OnlineGame#showNext} again and again, except when something moves on the screen or a
 *     window is open;</li>
 * <li>when the room is closed tells the player why, and when the player leaves calls {@link #close()}.</li>
 * </ol>
 * All of this is on the Swing thread. Only waiting for the other computers is done by other threads.
 *
 * @author Waseem Abu Fanna (Zebra) – Exercise 7
 */
public abstract class Room {

    /** What the screen hears from the room. */
    public interface Listener {

        /** A player came in, or left before the game started. These are the players who are here now. */
        void waiting(List<String> names, List<PlayerColor> colours, int of);

        /** Everybody is here. */
        void started(OnlineGame online);

        /** The room is closed, and why, in words for the player. */
        void closed(String reason);
    }

    /** Has to grow when the messages or the rules of the game change: other versions cannot play together. */
    static final String VERSION = "4";

    /** How long a game waits for a player who lost the connection, and how often this player tries again. */
    public static final int WAIT_SECONDS = 60;
    int waitMillis = WAIT_SECONDS * 1000;
    int againMillis = 2_000;

    final Listener listener;
    /** The players who are here, by their seats. The host is the first one. */
    final List<String> names = new ArrayList<String>();
    final List<PlayerColor> colours = new ArrayList<PlayerColor>();
    /** The host has a connection to each guest, by their seats; a guest has only the one to the host. */
    final List<Connection> connections = new ArrayList<Connection>();
    /** The game, or null until everybody is here. */
    OnlineGame online;
    private boolean closed;

    Room(Listener listener) {
        this.listener = listener;
    }

    abstract void received(Connection from, String[] words);

    /** The other computer closed the connection, or was silent for too long. */
    abstract void gone(Connection who);

    final void receive(Connection from, String[] words) {
        if (closed) {
            from.close();
            return;
        }
        try {
            received(from, words);
        } catch (RuntimeException e) {
            System.err.println("Wi-Fi: cannot do " + words[0] + ": " + e);
            refuse(from);
        }
    }

    /** The other program did something that is not allowed. */
    void refuse(Connection from) {
        from.close(); // and then lost() is called
    }

    final void lost(Connection who) {
        if (!closed) {
            gone(who);
        }
    }

    /** Sends a message to all the computers that this one is connected to. */
    void send(String... words) {
        for (Connection c : connections) {
            c.send(words);
        }
    }

    /**
     * Builds the game. The seed is the same on all the computers and all the luck of a game comes from
     * it, so the board, the dice, the questions and the surprises are the same everywhere.
     *
     * @param computers how many of the players are computers; they have the last seats
     * @param elapsed   how long the game is already played, for a player who came back
     * @param missed    everything that happened in it until now
     */
    final void start(Difficulty level, List<Question> questions, long seed, int seat, int computers, long elapsed,
                     List<String[]> missed) {
        List<Boolean> rows = new ArrayList<Boolean>(Collections.nCopies(names.size() - computers, false));
        rows.addAll(Collections.nCopies(computers, true));
        GameSettings settings = GameSetupValidator.validate(names.size(), level, names, colours, rows).getSettings();
        Random random = new Random(seed);
        long[] ahead = {0}; // the clock of the game starts now, and then goes on from where the others are
        Game game = new Game(BoardBuilder.build(level, random), settings.createPlayers(),
                DiceSet.forLevel(level, random), () -> System.currentTimeMillis() + ahead[0],
                questions.isEmpty() ? null : new QuestionDeck(questions, random), new SurpriseDeck(random));
        ahead[0] = elapsed;
        online = new OnlineGame(this, game, seat);
        online.catchUp(missed);
        listener.started(online);
    }

    /** Does not wait any longer for who lost the connection: the computer plays on. */
    public abstract void playOn();

    /**
     * The next thing in the game of the host is that a player comes back.
     *
     * @return false if this player is already gone again
     */
    boolean letBack(int seat) {
        return true;
    }

    /** Leaves the room. When the host leaves, the room is closed for everybody. */
    public void close() {
        closed = true;
        close(connections);
    }

    static void close(List<Connection> connections) {
        for (Connection c : connections) {
            c.close();
        }
    }

    final boolean isClosed() {
        return closed;
    }

    /** Closes the room because of something that happened, and tells the screen when that is over. */
    final void end(String reason) {
        if (!closed) {
            close();
            SwingUtilities.invokeLater(() -> listener.closed(reason));
        }
    }

    /**
     * Checks the last player of the list by the rules of the setup page.
     *
     * @return the message of the setup page, or null when the name and the colour are fine
     */
    static String problem(List<String> names, List<PlayerColor> colours) {
        int last = names.size() - 1;
        if (GameSetupValidator.isComputerName(names.get(last))) {
            return t(GameSetupValidator.COMPUTER_NAME);
        }
        SetupValidationResult result =
                GameSetupValidator.validate(Math.max(2, names.size()), Difficulty.EASY, names, colours);
        String name = result.getNameErrors().get(last);
        return name != null ? name : result.getColorErrors().get(last);
    }
}
