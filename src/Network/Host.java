package Network;

import java.io.IOException;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.swing.Timer;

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
    /** The start of the game and everything that happened since then, for a player who comes back. */
    private long seed;
    private int computers;
    private final List<String[]> history = new ArrayList<String[]>();
    /** The seats without a connection, and for the ones that the game waits for, when it stops waiting. */
    private final Set<Integer> absent = new HashSet<Integer>();
    private final Map<Integer, Timer> waiting = new HashMap<Integer, Timer>();
    /** Who is at the door to come back, by seat, until nothing moves on the screen of the host. */
    private final Map<Integer, Connection> returning = new HashMap<Integer, Connection>();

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
        Thread waitingAtDoor = new Thread(this::waitForGuests, "wifi-door");
        waitingAtDoor.setDaemon(true);
        waitingAtDoor.start();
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
        } else if (online != null && words[0].equals(String.valueOf(seat)) && !words[1].equals(OnlineGame.LOST)
                && !words[1].equals(OnlineGame.BACK)) {
            if (words[1].equals(OnlineGame.LEFT)) {
                absent.add(seat); // said goodbye, so nobody waits
            }
            history.add(words);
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
            comeBack(from, words[3]);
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
        int people = names.size();
        for (PlayerColor free : PlayerColor.values()) {
            if (names.size() < people + computers && !colours.contains(free)) {
                names.add(""); // the rules of the setup page give the computers their names
                colours.add(free);
            }
        }
        this.computers = computers;
        seed = new SecureRandom().nextLong();
        for (int seat = 1; seat < people; seat++) {
            sendGame(connections.get(seat - 1), seat, 0);
        }
        start(level, questions, seed, 0, computers, 0, Collections.<String[]>emptyList());
    }

    /** What a player needs to build the same game, and for who comes back everything that happened in it. */
    private void sendGame(Connection to, int seat, long elapsed) {
        for (Question q : questions) {
            List<String> a = q.getAnswers();
            to.send("QUESTION", q.getLevel().name(), q.getText(), a.get(0), a.get(1), a.get(2), a.get(3),
                    String.valueOf(q.getCorrectIndex()));
        }
        to.send(withPlayers("START", level.name(), String.valueOf(seed), String.valueOf(seat), String.valueOf(computers),
                String.valueOf(elapsed), String.valueOf(history.size())));
        for (String[] words : history) {
            to.send(words);
        }
    }

    // ------------------------------------------------------------ who loses the connection, and comes back

    /** In the game every message of the host is also written down. */
    @Override
    void send(String... words) {
        if (online != null) {
            history.add(words);
        }
        super.send(words);
    }

    private void tell(int seat, String what) {
        String[] words = {String.valueOf(seat), what};
        send(words);
        online.arrived(words);
    }

    /** Who lost the connection or left gets the seat back with the code and the same name. Nobody else gets in. */
    private void comeBack(Connection from, String name) {
        for (int seat : absent) {
            if (names.get(seat).equalsIgnoreCase(name) && !returning.containsKey(seat) && !online.getGame().isOver()) {
                returning.put(seat, from);
                online.arrived(new String[]{String.valueOf(seat), OnlineGame.BACK});
                return;
            }
        }
        from.send("NO", "המשחק כבר התחיל.");
    }

    @Override
    boolean letBack(int seat) {
        Connection to = returning.remove(seat);
        if (to == null) {
            return false;
        }
        stopTimer(seat);
        absent.remove(seat);
        sendGame(to, seat, online.getGame().getElapsedMillis());
        connections.set(seat - 1, to);
        send(String.valueOf(seat), OnlineGame.BACK);
        return true;
    }

    /** Nobody waits for a program that does what is not allowed. */
    @Override
    void refuse(Connection from) {
        int seat = connections.indexOf(from) + 1;
        if (online != null && seat > 0 && absent.add(seat)) {
            tell(seat, OnlineGame.LEFT);
        }
        super.refuse(from);
    }

    private boolean stopTimer(int seat) {
        Timer timer = waiting.remove(seat);
        if (timer != null) {
            timer.stop();
        }
        return timer != null;
    }

    @Override
    public void playOn() {
        for (int seat : new ArrayList<Integer>(waiting.keySet())) {
            stopWaiting(seat);
        }
    }

    private void stopWaiting(int seat) {
        if (stopTimer(seat)) {
            tell(seat, OnlineGame.LEFT);
        }
    }

    @Override
    void gone(Connection who) {
        returning.values().remove(who);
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
            if (!absent.add(seat)) {
                return; // it said goodbye
            }
            if (online.getGame().isOver() || online.getGame().getPlayers().get(seat).getPlace() > 0) {
                tell(seat, OnlineGame.LEFT); // nobody waits for who already finished
                return;
            }
            tell(seat, OnlineGame.LOST);
            Timer timer = new Timer(waitMillis, e -> stopWaiting(seat));
            timer.setRepeats(false);
            timer.start();
            waiting.put(seat, timer);
        }
    }

    @Override
    public void close() {
        for (Timer timer : waiting.values()) {
            timer.stop();
        }
        if (online != null && !isClosed()) {
            send("0", OnlineGame.LEFT); // goodbye: the others do not try to come back
        }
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
