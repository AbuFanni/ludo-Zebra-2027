package Network;

import static Model.Texts.t;

import java.io.IOException;
import java.net.Socket;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

import Model.Difficulty;
import Model.PlayerColor;
import Model.Question;
import Model.QuestionFactory;
import Model.QuestionLevel;
import Model.Texts;

/**
 * The room on the computer of a player who joined it.
 *
 * @author Waseem Abu Fanna (Zebra) – Exercise 7
 */
public final class Guest extends Room {

    private static final int CONNECT_MILLIS = 5_000;

    /** The questions of the host, as they arrive. */
    private final List<Question> questions = new ArrayList<Question>();
    private final RoomCode code;
    private final String[] join;
    /** The start of the game, until everything that happened before also arrived; otherwise null. */
    private String[] start;
    private final List<String[]> missed = new ArrayList<String[]>();
    /** The connection was lost in the middle of the game: tries again until this time. */
    private long until;
    private boolean trying;
    private final Timer again = new Timer(againMillis, e -> tryAgain());
    private boolean hostLeft;

    /**
     * Joins a room. If it does not work, the screen hears it from {@link Listener#closed}.
     *
     * @throws IllegalArgumentException if the name is not allowed, with the message of the setup page
     */
    public Guest(RoomCode code, String name, PlayerColor colour, Listener listener) {
        super(listener);
        String problem = problem(Collections.singletonList(name), Collections.singletonList(colour));
        if (problem != null) {
            throw new IllegalArgumentException(problem);
        }
        this.code = code;
        this.join = new String[]{"JOIN", VERSION, code.getDigits(), name, colour.name()};
        again.setRepeats(false);
        connectInBackground();
    }

    private void connectInBackground() {
        Thread connecting = new Thread(this::connect, "wifi-connect");
        connecting.setDaemon(true);
        connecting.start();
    }

    /** Finding the other computer can take a few seconds, so it is not done on the Swing thread. */
    private void connect() {
        Socket socket = new Socket();
        try {
            socket.connect(code.target(), CONNECT_MILLIS);
            SwingUtilities.invokeLater(() -> enter(socket));
        } catch (IOException e) {
            SwingUtilities.invokeLater(() -> failed(t("לא מצאנו את החדר. בדקו את הקוד, ושכל המחשבים באותו Wi-Fi.")));
        }
    }

    private void enter(Socket socket) {
        try {
            if (isClosed() || online != null && !trying) {
                socket.close(); // the player left, or did not want to wait, while we were looking for the room
                return;
            }
            questions.clear();
            connections.clear();
            connections.add(new Connection(socket, this));
            send(join);
        } catch (IOException e) {
            failed(t("החיבור לחדר נותק."));
        }
    }

    @Override
    void received(Connection from, String[] words) {
        switch (words[0]) {
            case "NO":
                failed(Texts.received(words[1])); // the host sends it in Hebrew
                break;
            case "WAITING":
                readPlayers(words, 2);
                listener.waiting(names, colours, Integer.parseInt(words[1]));
                break;
            case "QUESTION":
                questions.add(QuestionFactory.forLevel(QuestionLevel.valueOf(words[1])).create(questions.size() + 1,
                        words[2], Arrays.asList(words).subList(3, 7), Integer.parseInt(words[7])));
                break;
            case "START":
                readPlayers(words, 7);
                start = words;
                missed.clear();
                beginWhenComplete();
                break;
            default:
                if (start != null) {
                    missed.add(words); // what happened before this player came back
                    beginWhenComplete();
                } else {
                    hostLeft |= words[0].equals("0") && words[1].equals(OnlineGame.LEFT);
                    online.arrived(words); // what another player did
                }
                break;
        }
    }

    /** The game opens when everything that happened in it before is here too: nothing in a new game. */
    private void beginWhenComplete() {
        if (missed.size() < Integer.parseInt(start[6])) {
            return;
        }
        String[] words = start;
        start = null;
        trying = false;
        again.stop();
        start(Difficulty.valueOf(words[1]), new ArrayList<Question>(questions), Long.parseLong(words[2]),
                Integer.parseInt(words[3]), Integer.parseInt(words[4]), Long.parseLong(words[5]), missed);
    }

    /** The end of a message of the host: name colour name colour ... */
    private void readPlayers(String[] words, int from) {
        names.clear();
        colours.clear();
        for (int i = from; i < words.length; i += 2) {
            names.add(words[i]);
            colours.add(PlayerColor.valueOf(words[i + 1]));
        }
    }

    @Override
    void gone(Connection host) {
        if (!connections.contains(host)) {
            return; // an old connection, and there is already a new one
        }
        if (online == null) {
            end(t("החדר נסגר."));
        } else if (!trying && !hostLeft && !online.getGame().isOver()) {
            trying = true;
            until = System.currentTimeMillis() + waitMillis;
            online.arrived(new String[]{"0", OnlineGame.LOST});
            again.setInitialDelay(againMillis);
            again.restart();
        } else if (trying) {
            again.restart();
        }
    }

    /** Joining did not work. In the middle of a game it is tried again, because the host may not know yet that we were lost. */
    private void failed(String reason) {
        if (online == null) {
            end(reason);
        } else if (trying) {
            start = null;
            close(connections);
            again.restart();
        }
    }

    private void tryAgain() {
        if (isClosed() || !trying) {
            return;
        }
        if (System.currentTimeMillis() > until) {
            playOn();
        } else {
            connectInBackground();
        }
    }

    @Override
    public void playOn() {
        if (trying) {
            trying = false;
            again.stop();
            close(connections);
            online.arrived(new String[]{"0", OnlineGame.LEFT});
        }
    }

    /** Says goodbye, so the others do not wait for this player. */
    @Override
    public void close() {
        again.stop();
        if (online != null && !isClosed() && !trying) {
            send(String.valueOf(online.getMe().getTurnOrder()), OnlineGame.LEFT);
        }
        super.close();
    }
}
