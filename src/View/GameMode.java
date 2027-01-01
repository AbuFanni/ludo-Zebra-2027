package View;

import static Model.Texts.t;

/**
 * Where a new game is played: the choice at the top of the New game page (bonus, Exercise 7).
 *
 * @author Nimer Ziad (Zebra) – Exercise 7
 */
public enum GameMode {
    /** Everybody plays on this computer, as before. */
    THIS_COMPUTER(t("במחשב הזה")),
    /** A game over Wi-Fi: this computer opens the room and gets its code. */
    OPEN_ROOM(t("פתיחת חדר")),
    /** A game over Wi-Fi: this computer joins a room with its code. */
    JOIN_ROOM(t("הצטרפות לחדר"));

    private final String hebrewName;

    GameMode(String hebrewName) {
        this.hebrewName = hebrewName;
    }

    /** The text of the button. */
    @Override
    public String toString() {
        return t(hebrewName);
    }
}
