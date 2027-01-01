package Model;

/**
 * The languages of the game (bonus, Exercise 7). The questions of the bank are not translated: each one
 * is shown as the admin wrote it.
 *
 * @author Nour Eldin Khatib (Zebra) – Exercise 7
 */
public enum Language {

    HEBREW("he", "עברית", true),
    ENGLISH("en", "English", false),
    ARABIC("ar", "العربية", true);

    private final String code;
    private final String ownName;
    private final boolean rightToLeft;

    Language(String code, String ownName, boolean rightToLeft) {
        this.code = code;
        this.ownName = ownName;
        this.rightToLeft = rightToLeft;
    }

    /** @return the short name that is kept in the settings file */
    public String getCode() {
        return code;
    }

    public boolean isRightToLeft() {
        return rightToLeft;
    }

    /** @return the language with this short name, or Hebrew when there is no such language */
    public static Language of(String code) {
        for (Language l : values()) {
            if (l.code.equals(code)) {
                return l;
            }
        }
        return HEBREW;
    }

    /** @return the name of the language in the language itself, so that everyone finds their own */
    @Override
    public String toString() {
        return ownName;
    }
}
