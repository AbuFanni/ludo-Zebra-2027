package Network;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import Model.Difficulty;
import Model.Player;

/**
 * JUnit 5 tests of a room over Wi-Fi (Exercise 7): JU-W68 to JU-W74. The code, who can come in and who
 * cannot, and leaving before the game.
 *
 * @author Waseem Abu Fanna (Zebra) – Exercise 7
 */
class RoomTest {

    private static final String WRONG_CODE = "הקוד לא נכון.";

    private final List<Computer> all = new ArrayList<Computer>();
    private Computer host;

    private void open(Difficulty level, int players) throws Exception {
        host = Computer.host(level, players);
        all.add(host);
    }

    private Computer join(String name, int colour, String code) throws Exception {
        Computer c = new Computer(name, colour).join(code);
        all.add(c);
        return c;
    }

    @AfterEach
    void leave() throws Exception {
        for (Computer c : all) {
            Computer.run(c.room::close);
        }
    }

    // ------------------------------------------------------------ the code

    @Test
    @DisplayName("JU-W68: the code has the address and the port, in digits also on a computer in Arabic, and the rest is random")
    void code() throws Exception {
        Locale before = Locale.getDefault();
        try {
            Locale.setDefault(Locale.forLanguageTag("ar-EG"));
            InetAddress address = InetAddress.getByAddress(new byte[]{(byte) 192, (byte) 168, 1, 23});
            RoomCode code = new RoomCode(address, 5432);
            assertTrue(code.toString().matches("1921-6800-1023-0543-2[0-9]{3}-[0-9]{4}-[0-9]{4}"), code.toString());
            assertNotEquals(code.toString(), new RoomCode(address, 5432).toString());
            // pasted from a chat, with the marks that Hebrew text adds
            RoomCode typed = new RoomCode("\u200F הקוד: " + code.toString().replace('-', ' ') + "\u200E\n");
            assertEquals(code.getDigits(), typed.getDigits());
            assertEquals(new InetSocketAddress(address, 5432), typed.target());
            // typed with an Arabic keyboard
            StringBuilder arabic = new StringBuilder();
            for (char c : code.getDigits().toCharArray()) {
                arabic.append((char) ('\u0660' + c - '0'));
            }
            assertEquals(code.toString(), new RoomCode(arabic.toString()).toString());
        } finally {
            Locale.setDefault(before);
        }
    }

    @Test
    @DisplayName("JU-W69: a text that is not a code is refused at once")
    void notACode() {
        for (String text : new String[]{"", "1234", "1921-6800-1023-5432-1748-2095-136", "1921-6800-1023-5432-1748-2095-13680",
                "3001-6800-1023-5432-1748-2095-1368", "1921-6800-1023-7000-0748-2095-1368", "1921-6800-1023-0000-0748-2095-1368"}) {
            assertThrows(IllegalArgumentException.class, () -> new RoomCode(text), text);
        }
    }

    // ------------------------------------------------------------ coming in

    @Test
    @DisplayName("JU-W70: the players sit in the order in which they came, with their names and colours, and the last one starts the game")
    void order() throws Exception {
        open(Difficulty.HARD, 3);
        Computer first = join("נועה", 2, host.code());
        Computer.await(() -> host.here == 2 && first.here == 2);
        assertNull(first.online, "one player is still missing");
        assertEquals("[Host, נועה] " + List.of(host.colour, first.colour) + " of 3", first.who);
        assertEquals(first.who, host.who);
        Computer second = join("  Dana  ", 1, host.code());
        for (Computer c : all) {
            Computer.await(() -> c.online != null);
            assertEquals(Difficulty.HARD, c.online.getGame().getBoard().getDifficulty());
            List<String> names = new ArrayList<String>();
            for (Player p : c.online.getGame().getPlayers()) {
                names.add(p.getName() + " " + p.getColor().name());
            }
            assertEquals(List.of("Host GREEN", "נועה BLUE", "Dana YELLOW"), names);
            assertEquals(host.online.getGame().getBoard().getSharedTrack().toString(),
                    c.online.getGame().getBoard().getSharedTrack().toString(), "the special squares are in the same places");
        }
        assertEquals("Host", host.online.getMe().getName());
        assertEquals("נועה", first.online.getMe().getName());
        assertEquals("Dana", second.online.getMe().getName());
        assertTrue(Computer.swing(host.online::isMyTurn));
        assertFalse(Computer.swing(first.online::isMyTurn));
    }

    @Test
    @DisplayName("JU-W71: a wrong code, a name or a colour that is taken: the player hears why, and can come in after fixing it")
    void refused() throws Exception {
        open(Difficulty.EASY, 2);
        String code = host.code();
        char last = code.charAt(code.length() - 1);
        Computer c = join("Ben", 1, code.substring(0, code.length() - 1) + (last == '9' ? '0' : (char) (last + 1)));
        Computer.await(() -> c.reason != null);
        assertEquals(WRONG_CODE, c.reason);
        Computer d = join("HOST", 1, code);
        Computer.await(() -> d.reason != null);
        assertEquals("השם כבר נבחר ע\"י שחקן 1.", d.reason);
        Computer e = join("Ben", 0, code);
        Computer.await(() -> e.reason != null);
        assertEquals("הצבע כבר נבחר ע\"י שחקן 1.", e.reason);
        assertThrows(IllegalArgumentException.class, () -> new Computer(" ", 1).join(code), "an empty name does not even connect");
        assertEquals(1, host.here, "nobody came in");
        Computer good = join("Ben", 1, code);
        Computer.await(() -> good.online != null && host.online != null);
        Computer late = join("Late", 2, code);
        Computer.await(() -> late.reason != null);
        assertEquals("המשחק כבר התחיל.", late.reason, "after the start only who lost the connection can come back");
    }

    @Test
    @DisplayName("JU-W72: another version of the game or another program is not let in, and the room stays open for the players")
    void strangers() throws Exception {
        open(Difficulty.EASY, 2);
        InetSocketAddress door = new RoomCode(host.code()).target();
        String digits = new RoomCode(host.code()).getDigits();
        try (Socket old = new Socket(door.getAddress(), door.getPort())) {
            write(old, "JOIN", "0", digits, "Ben", "BLUE");
            assertEquals("NO", read(old)[0]);
        }
        try (Socket browser = new Socket(door.getAddress(), door.getPort())) {
            browser.setSoTimeout(5000);
            browser.getOutputStream().write("GET / HTTP/1.1\r\n\r\n".getBytes("US-ASCII"));
            assertEquals(-1, browser.getInputStream().read(), "not a message of the game: the connection is closed");
        }
        try (Socket cheater = new Socket(door.getAddress(), door.getPort())) {
            write(cheater, "0", "ROLL", "6", "0");
            assertEquals("NO", read(cheater)[0], "without the code nothing can be done");
        }
        try (Socket broken = new Socket(door.getAddress(), door.getPort())) {
            broken.setSoTimeout(5000);
            write(broken, "JOIN", Room.VERSION, digits, "Ben", "PINK");
            assertThrows(EOFException.class, () -> read(broken), "there is no such colour");
        }
        Computer guest = join("Ben", 1, host.code());
        Computer.await(() -> guest.online != null && host.online != null);
        assertEquals(2, host.online.getGame().getPlayers().size());
    }

    // ------------------------------------------------------------ leaving before the game

    @Test
    @DisplayName("JU-W73: who leaves before the game gives back the place, the name and the colour")
    void changedMind() throws Exception {
        open(Difficulty.EASY, 3);
        Computer a = join("Ben", 1, host.code());
        Computer.await(() -> host.here == 2);
        Computer b = join("Ben", 1, host.code());
        Computer.await(() -> b.reason != null);
        Computer.run(a.room::close);
        Computer.await(() -> host.here == 1);
        Computer c = join("Ben", 1, host.code());
        Computer.await(() -> host.here == 2 && c.here == 2);
        Computer d = join("Dana", 2, host.code());
        Computer.await(() -> host.online != null && c.online != null && d.online != null);
        assertEquals("Dana", d.online.getMe().getName());
        assertNull(a.reason);
    }

    @Test
    @DisplayName("JU-W74: when the host closes the room before the game, the others hear it, and the code does not work any more")
    void hostLeft() throws Exception {
        open(Difficulty.EASY, 3);
        String code = host.code();
        Computer a = join("Ben", 1, code);
        Computer.await(() -> a.here == 2);
        Computer.run(host.room::close);
        Computer.await(() -> a.reason != null);
        assertEquals("החדר נסגר.", a.reason);
        Computer b = join("Dana", 2, code);
        Computer.await(() -> b.reason != null);
        assertTrue(b.reason.startsWith("לא מצאנו את החדר"), b.reason);
        assertNull(host.reason);
    }

    // ------------------------------------------------------------ a program that is not ours

    private static void write(Socket socket, String... words) throws Exception {
        DataOutputStream out = new DataOutputStream(socket.getOutputStream());
        out.writeInt(words.length);
        for (String word : words) {
            out.writeUTF(word);
        }
        out.flush();
    }

    private static String[] read(Socket socket) throws Exception {
        DataInputStream in = new DataInputStream(socket.getInputStream());
        String[] words = new String[in.readInt()];
        for (int i = 0; i < words.length; i++) {
            words[i] = in.readUTF();
        }
        return words;
    }
}
