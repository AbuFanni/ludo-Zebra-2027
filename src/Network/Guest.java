package Network;

import static Model.Texts.t;

import java.io.IOException;
import java.net.Socket;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import javax.swing.SwingUtilities;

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
        Thread connecting = new Thread(() -> connect(code, name, colour), "wifi-connect");
        connecting.setDaemon(true);
        connecting.start();
    }

    /** Finding the other computer can take a few seconds, so it is not done on the Swing thread. */
    private void connect(RoomCode code, String name, PlayerColor colour) {
        Socket socket = new Socket();
        try {
            socket.connect(code.target(), CONNECT_MILLIS);
            SwingUtilities.invokeLater(() -> enter(socket, "JOIN", VERSION, code.getDigits(), name, colour.name()));
        } catch (IOException e) {
            SwingUtilities.invokeLater(() -> end(t("לא מצאנו את החדר. בדקו את הקוד, ושכל המחשבים באותו Wi-Fi.")));
        }
    }

    private void enter(Socket socket, String... join) {
        try {
            if (isClosed()) {
                socket.close(); // the player left while we were looking for the room
                return;
            }
            connections.add(new Connection(socket, this));
            send(join);
        } catch (IOException e) {
            end(t("החיבור לחדר נותק."));
        }
    }

    @Override
    void received(Connection from, String[] words) {
        switch (words[0]) {
            case "NO":
                end(Texts.received(words[1])); // the host sends it in Hebrew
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
                readPlayers(words, 5);
                start(Difficulty.valueOf(words[1]), questions, Long.parseLong(words[2]), Integer.parseInt(words[3]),
                        Integer.parseInt(words[4]));
                break;
            default:
                online.arrived(words); // what another player did
                break;
        }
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
        if (online == null) {
            end(t("החדר נסגר."));
        } else {
            online.arrived(new String[]{"0", OnlineGame.LEFT});
        }
    }
}
