package Network;

import java.net.InetAddress;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import javax.swing.SwingUtilities;

import Model.DefaultQuestions;
import Model.Difficulty;
import Model.PlayerColor;
import Model.Question;

/**
 * One computer in the tests of the game over Wi-Fi: a room and its player, without a screen. The
 * connections are real; all the computers are in this one.
 *
 * @author Waseem Abu Fanna (Zebra) – Exercise 7
 */
final class Computer implements Room.Listener {

    private static final PlayerColor[] COLOURS = PlayerColor.values();

    final String name;
    final PlayerColor colour;
    Room room;
    OnlineGame online;
    /** How many players are in the room, as this computer was told. */
    int here;
    /** Who they are. */
    String who;
    /** Why the room was closed, or null. */
    String reason;

    Computer(String name, int colour) {
        this.name = name;
        this.colour = COLOURS[colour];
    }

    @Override
    public void waiting(List<String> names, List<PlayerColor> colours, int of) {
        here = names.size();
        who = names + " " + colours + " of " + of;
    }

    @Override
    public void started(OnlineGame online) {
        this.online = online;
    }

    @Override
    public void closed(String reason) {
        this.reason = reason;
    }

    // ------------------------------------------------------------ rooms

    /** Opens a room on this computer. */
    static Computer host(Difficulty level, int players) throws Exception {
        List<Question> questions = level == Difficulty.EASY ? Collections.<Question>emptyList() : DefaultQuestions.all();
        Computer c = new Computer("Host", 0);
        c.room = swing(() -> {
            try {
                return new Host(InetAddress.getLoopbackAddress(), level, players, c.name, c.colour, questions, c);
            } catch (java.io.IOException e) {
                throw new IllegalStateException(e);
            }
        });
        c.here = 1;
        return c;
    }

    String code() {
        return ((Host) room).getCode().toString();
    }

    Computer join(String code) throws Exception {
        room = swing(() -> new Guest(new RoomCode(code), name, colour, this));
        return this;
    }

    // ------------------------------------------------------------ the Swing thread

    /** Everything of a room is done on the Swing thread, as in the program. */
    static <T> T swing(Supplier<T> what) throws Exception {
        List<T> result = new ArrayList<T>();
        List<RuntimeException> problem = new ArrayList<RuntimeException>();
        SwingUtilities.invokeAndWait(() -> {
            try {
                result.add(what.get());
            } catch (RuntimeException e) {
                problem.add(e);
            }
        });
        if (!problem.isEmpty()) {
            throw problem.get(0);
        }
        return result.get(0);
    }

    static void run(Runnable what) throws Exception {
        swing(() -> {
            what.run();
            return null;
        });
    }

    /** Waits until something is true, and fails after 10 seconds. */
    static void await(BooleanSupplier what) throws Exception {
        long end = System.nanoTime() + 10_000_000_000L;
        while (!swing(what::getAsBoolean)) {
            if (System.nanoTime() > end) {
                throw new AssertionError("it did not happen in 10 seconds");
            }
            Thread.sleep(2);
        }
    }
}
