package View;

import static Model.Texts.t;

/**
 * The songs that can play in the background. The files are in View/sounds, and the player chooses one on
 * the settings page. The first one plays until another is chosen.
 *
 * @author Waseem Abu Fanna (Zebra) – Exercise 7
 */
public enum Song {
    /** A thumb piano, made for this game. */
    ZEBRA("music", "מנגינת הזברה"),
    /** Tchaikovsky, Dance of the Sugar Plum Fairy. Recording by Kevin MacLeod, CC BY 3.0 (see NOTICE.md). */
    SUGAR_PLUM("song_plum", "פיית הסוכר");

    private final String file;
    private final String title;

    Song(String file, String title) {
        this.file = file;
        this.title = title;
    }

    /** @return the name on the settings page */
    @Override
    public String toString() {
        return t(title);
    }

    String resource() {
        return "/View/sounds/" + file + ".wav";
    }

    /** @return the song with this name, or the first song when there is no such name */
    public static Song of(String name) {
        for (Song s : values()) {
            if (s.name().equals(name)) {
                return s;
            }
        }
        return values()[0];
    }
}
