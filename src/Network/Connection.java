package Network;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.Socket;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

/**
 * The connection to one other computer. A message is a short list of words. A thread waits for the
 * messages and hands each of them to the room on the Swing thread, so the game itself is never touched by
 * two threads.
 *
 * @author Waseem Abu Fanna (Zebra) – Exercise 7
 */
final class Connection {

    /** The longest message is the start of a game with four players. */
    private static final int MAX_WORDS = 13;
    /** Every computer sends an empty message this often, which only says "I am still here"... */
    private static final int ALIVE_MILLIS = 5_000;
    /** ...and one that says nothing for this long is gone, for example because it lost its Wi-Fi. */
    private static final int SILENCE_MILLIS = 20_000;

    private final Socket socket;
    private final Room room;
    private final DataOutputStream out;
    private final Timer alive = new Timer(ALIVE_MILLIS, e -> send());

    Connection(Socket socket, Room room) throws IOException {
        this.socket = socket;
        this.room = room;
        socket.setSoTimeout(SILENCE_MILLIS);
        socket.setTcpNoDelay(true); // the messages are short: each one goes out at once, and does not wait for the next
        out = new DataOutputStream(new BufferedOutputStream(socket.getOutputStream()));
        Thread reader = new Thread(this::read, "wifi-messages");
        reader.setDaemon(true);
        reader.start();
        alive.start();
    }

    private void read() {
        try {
            DataInputStream in = new DataInputStream(new BufferedInputStream(socket.getInputStream()));
            while (true) {
                int count = in.readInt();
                if (count < 0 || count > MAX_WORDS) {
                    throw new IOException("Not a message of the game");
                }
                String[] words = new String[count];
                for (int i = 0; i < count; i++) {
                    words[i] = in.readUTF();
                }
                if (count > 0) {
                    SwingUtilities.invokeLater(() -> room.receive(this, words));
                }
            }
        } catch (IOException e) {
            close();
            SwingUtilities.invokeLater(() -> room.lost(this));
        }
    }

    void send(String... words) {
        try {
            out.writeInt(words.length);
            for (String word : words) {
                out.writeUTF(word);
            }
            out.flush();
        } catch (IOException e) {
            close(); // the thread that reads notices it, and tells the room
        }
    }

    void close() {
        alive.stop();
        try {
            socket.close();
        } catch (IOException e) {
            // it is closed anyway
        }
    }
}
