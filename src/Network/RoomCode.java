package Network;

import static Model.Texts.t;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.UnknownHostException;
import java.security.SecureRandom;
import java.util.Locale;

/**
 * The code of a room: 28 digits that the player who opened it gives to the others. For example:
 * <pre>
 * 1921-6800-1023-5432-1748-2095-1368
 *
 * 192168001023   192.168.1.23, the address of the computer in the Wi-Fi network
 * 54321          the port, the number of the program in that computer
 * 74820951368    random, so nobody can guess the code
 * </pre>
 *
 * @author Waseem Abu Fanna (Zebra) – Exercise 7
 */
public final class RoomCode {

    private static final int ADDRESS = 12;
    private static final int PORT = 5;
    private static final int SECRET = 11;
    private static final String WRONG = "הקוד לא נכון. בקוד של חדר יש " + (ADDRESS + PORT + SECRET) + " ספרות.";

    private final String digits;

    /** A new code, for a room that is open at this address and port. */
    RoomCode(InetAddress address, int port) {
        StringBuilder s = new StringBuilder();
        for (byte part : address.getAddress()) {
            s.append(String.format(Locale.ROOT, "%03d", part & 0xFF));
        }
        s.append(String.format(Locale.ROOT, "%05d", port));
        SecureRandom random = new SecureRandom();
        for (int i = 0; i < SECRET; i++) {
            s.append(random.nextInt(10));
        }
        digits = s.toString();
    }

    /**
     * The code that a player typed or pasted. Only its digits count, so hyphens and spaces do not matter.
     *
     * @throws IllegalArgumentException if it is not the code of a room, with a message for the player
     */
    public RoomCode(String text) {
        StringBuilder s = new StringBuilder();
        for (char c : text.toCharArray()) {
            int digit = Character.digit(c, 10); // also the digits of an Arabic keyboard
            if (digit >= 0) {
                s.append(digit);
            }
        }
        digits = s.toString();
        if (digits.length() != ADDRESS + PORT + SECRET) {
            throw new IllegalArgumentException(t(WRONG));
        }
        target(); // refuses an address or a port that cannot be
    }

    /** @return the address and the port where the room is open */
    InetSocketAddress target() {
        byte[] address = new byte[4];
        for (int i = 0; i < address.length; i++) {
            int part = Integer.parseInt(digits.substring(3 * i, 3 * i + 3));
            if (part > 255) {
                throw new IllegalArgumentException(t(WRONG));
            }
            address[i] = (byte) part;
        }
        int port = Integer.parseInt(digits.substring(ADDRESS, ADDRESS + PORT));
        if (port < 1 || port > 65535) {
            throw new IllegalArgumentException(t(WRONG));
        }
        try {
            return new InetSocketAddress(InetAddress.getByAddress(address), port);
        } catch (UnknownHostException e) {
            throw new IllegalStateException(e); // cannot be: an address always has four parts here
        }
    }

    /** @return the digits alone, as they are sent to the room */
    String getDigits() {
        return digits;
    }

    /** @return the code as the players see it: groups of four digits */
    @Override
    public String toString() {
        StringBuilder s = new StringBuilder(digits);
        for (int i = digits.length() - 4; i > 0; i -= 4) {
            s.insert(i, '-');
        }
        return s.toString();
    }
}
