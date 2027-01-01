package Network;

import java.io.IOException;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import Model.Difficulty;
import Model.Language;
import Model.PlayerColor;
import Model.Question;
import Model.Texts;

/**
 * The room on the computer that opened it. It lets in only who has the code, starts the game when
 * everybody is here, and passes on what each player does. The host is the first player, and the others
 * follow in the order in which they came.
 *
 * @author Waseem Abu Fanna (Zebra) – Exercise 7
 */
public final class Host extends Room {

    private final Difficulty level;
    private final int players;
    private final List<Question> questions;
    private final ServerSocket door;
    private final RoomCode code;

    /**
     * Opens a room in the Wi-Fi network of this computer.
     *
     * @param players   how many players the game has, 2 to 4
     * @param questions the questions of this computer, which everybody gets; an empty list on the easy level
     * @throws IOException              if this computer is not connected to a network
     * @throws IllegalArgumentException if the name is not allowed, with the message of the setup page
     */
    public Host(Difficulty level, int players, String name, PlayerColor colour, List<Question> questions,
                Listener listener) throws IOException {
        this(myAddress(), level, players, name, colour, questions, listener);
    }

    Host(InetAddress address, Difficulty level, int players, String name, PlayerColor colour,
         List<Question> questions, Listener listener) throws IOException {
        super(listener);
        this.level = level;
        this.players = players;
        this.questions = questions;
        names.add(name);
        colours.add(colour);
        String problem = problem(names, colours);
        if (problem != null) {
            throw new IllegalArgumentException(problem);
        }
        door = new ServerSocket(0, 10, address); // port 0: the system finds a free one
        code = new RoomCode(address, door.getLocalPort());
        Thread waiting = new Thread(this::waitForGuests, "wifi-door");
        waiting.setDaemon(true);
        waiting.start();
    }

    /**
     * The address of this computer in its network. The system is asked from which address it would send
     * to another network. Nothing is sent, and 192.0.2.1 is an address that nobody has.
     */
    private static InetAddress myAddress() throws IOException {
        try (DatagramSocket socket = new DatagramSocket()) {
            socket.connect(new InetSocketAddress("192.0.2.1", 9));
            if (socket.getLocalAddress().isAnyLocalAddress()) {
                throw new IOException("Not connected to a network");
            }
            return socket.getLocalAddress();
        }
    }

    public RoomCode getCode() {
        return code;
    }

    private void waitForGuests() {
        while (!door.isClosed()) {
            try {
                new Connection(door.accept(), this);
            } catch (IOException e) {
                // the door was closed, or this guest is already gone; the others can still come in
            }
        }
    }

    @Override
    void received(Connection from, String[] words) {
        int seat = connections.indexOf(from) + 1;
        if (seat == 0) {
            join(from, words);
        } else if (online != null && words[0].equals(String.valueOf(seat))) {
            for (Connection guest : connections) {
                if (guest != from) {
                    guest.send(words);
                }
            }
            online.arrived(words);
        } else {
            throw new IllegalArgumentException("Player " + seat + " cannot send " + words[0]);
        }
    }

    /** A computer that is not in the room yet: it gets in only with the code, and a name and a colour that are free. */
    private void join(Connection from, String[] words) {
        if (!words[0].equals("JOIN") || !words[1].equals(VERSION)) {
            from.send("NO", "בשני המחשבים צריכה להיות אותה גרסה של המשחק.");
        } else if (!words[2].equals(code.getDigits())) {
            from.send("NO", "הקוד לא נכון.");
        } else if (online != null) {
            from.send("NO", "המשחק כבר התחיל.");
        } else if (names.size() == players) {
            from.send("NO", "החדר מלא.");
        } else {
            PlayerColor colour = PlayerColor.valueOf(words[4]); // before the lists change: it can be refused
            names.add(words[3]);
            colours.add(colour);
            String problem = Texts.in(Language.HEBREW, () -> problem(names, colours));
            if (problem != null) {
                names.remove(names.size() - 1);
                colours.remove(colours.size() - 1);
                from.send("NO", problem + ".");
                return;
            }
            connections.add(from);
            tellWhoIsHere();
            if (names.size() == players) {
                startGame(0);
            }
        }
    }

    private void tellWhoIsHere() {
        send(withPlayers("WAITING", String.valueOf(players)));
        listener.waiting(names, colours, players);
    }

    /** A message that ends with all the players who are here: name colour name colour ... */
    private String[] withPlayers(String... first) {
        List<String> words = new ArrayList<String>(Arrays.asList(first));
        for (int i = 0; i < names.size(); i++) {
            words.add(names.get(i));
            words.add(colours.get(i).name());
        }
        return words.toArray(new String[0]);
    }

    /**
     * Starts the game now, without waiting for the places that are still free. In some of them the computer can
     * play, and the others are left out.
     *
     * @param computers in how many of the free places the computer plays
     */
    public void startNow(int computers) {
        int all = names.size() + computers;
        if (online != null || computers < 0 || all < 2 || all > players) {
            throw new IllegalStateException("Cannot start with " + names.size() + " people and " + computers + " computers");
        }
        startGame(computers);
    }

    /** Everybody gets the questions, the seed, the seat of the player, how many computers there are, and who plays. */
    private void startGame(int computers) {
        closeDoor();
        int people = names.size();
        for (PlayerColor free : PlayerColor.values()) {
            if (names.size() < people + computers && !colours.contains(free)) {
                names.add(""); // the rules of the setup page give the computers their names
                colours.add(free);
            }
        }
        for (Question q : questions) {
            List<String> a = q.getAnswers();
            send("QUESTION", q.getLevel().name(), q.getText(), a.get(0), a.get(1), a.get(2), a.get(3),
                    String.valueOf(q.getCorrectIndex()));
        }
        long seed = new SecureRandom().nextLong();
        for (int seat = 1; seat < people; seat++) {
            connections.get(seat - 1).send(withPlayers("START", level.name(), String.valueOf(seed), String.valueOf(seat),
                    String.valueOf(computers)));
        }
        start(level, questions, seed, 0, computers);
    }

    @Override
    void gone(Connection who) {
        int seat = connections.indexOf(who) + 1;
        if (seat == 0) {
            return; // it was never let in
        }
        if (online == null) {
            connections.remove(who);
            names.remove(seat);
            colours.remove(seat);
            tellWhoIsHere();
        } else {
            String[] left = {String.valueOf(seat), OnlineGame.LEFT};
            send(left);
            online.arrived(left);
        }
    }

    @Override
    public void close() {
        super.close();
        closeDoor();
    }

    private void closeDoor() {
        try {
            door.close();
        } catch (IOException e) {
            // it is closed anyway
        }
    }
}
