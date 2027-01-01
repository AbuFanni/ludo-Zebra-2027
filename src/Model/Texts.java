package Model;

import static Model.Texts.t;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Gives every text of the game in the chosen language (bonus, Exercise 7). The code keeps the Hebrew text,
 * and {@link #t} looks for its translation. A text without a translation stays in Hebrew, so a missing row
 * never stops the game.
 *
 * @author Nour Eldin Khatib (Zebra) – Exercise 7
 */
public final class Texts {

    private static final Map<Language, Map<String, String>> TABLES =
            new EnumMap<Language, Map<String, String>>(Language.class);
    private static Language language = Language.HEBREW;

    static {
        TABLES.put(Language.HEBREW, new HashMap<String, String>());
        TABLES.put(Language.ENGLISH, table(English.TEXTS));
        TABLES.put(Language.ARABIC, table(Arabic.TEXTS));
    }

    private Texts() {
    }

    private static Map<String, String> table(String[][] rows) {
        Map<String, String> table = new HashMap<String, String>();
        for (String[] row : rows) {
            table.put(row[0], row[1]);
        }
        return table;
    }

    public static Language getLanguage() {
        return language;
    }

    /** From now on the texts are in this language. Screens that are already open do not change by themselves. */
    public static void setLanguage(Language chosen) {
        language = chosen;
    }

    public static boolean isRightToLeft() {
        return language.isRightToLeft();
    }

    /**
     * @param hebrew the text as it is in the code, with {0}, {1} in the places of the values
     * @param values names and numbers that go into the text as they are
     * @return the text in the chosen language
     */
    public static String t(String hebrew, Object... values) {
        String text = TABLES.get(language).getOrDefault(hebrew, hebrew);
        if (values.length == 0) {
            return text;
        }
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            int value = i + 2 < text.length() && text.charAt(i) == '{' && text.charAt(i + 2) == '}'
                    ? text.charAt(i + 1) - '0' : -1;
            if (value >= 0 && value < values.length) {
                out.append(values[value]);
                i += 2;
            } else {
                out.append(text.charAt(i));
            }
        }
        return out.toString();
    }

    /**
     * A message from another computer of a game over Wi-Fi. It is sent in Hebrew, because every player can
     * have another language.
     *
     * @param hebrew a text of the code, perhaps with its values already in it and a full stop after it
     * @return the same message in the language of this computer
     */
    public static String received(String hebrew) {
        Map<String, String> table = TABLES.get(language);
        if (table.containsKey(hebrew) || language == Language.HEBREW) {
            return t(hebrew);
        }
        if (hebrew.endsWith(".")) {
            return received(hebrew.substring(0, hebrew.length() - 1)) + ".";
        }
        for (String text : table.keySet()) {
            int value = text.indexOf("{0}");
            if (value > 0 && !text.contains("{1}") && hebrew.length() >= text.length() - 2
                    && hebrew.startsWith(text.substring(0, value)) && hebrew.endsWith(text.substring(value + 3))) {
                return t(text, hebrew.substring(value, hebrew.length() - (text.length() - value - 3)));
            }
        }
        return hebrew;
    }

    /** @return what the action gives in another language, for example for a message to another computer */
    public static <T> T in(Language other, Supplier<T> action) {
        Language before = language;
        language = other;
        try {
            return action.get();
        } finally {
            language = before;
        }
    }

    /** @return the same texts, each one in the chosen language */
    public static String[] all(String... hebrew) {
        String[] out = new String[hebrew.length];
        for (int i = 0; i < out.length; i++) {
            out[i] = t(hebrew[i]);
        }
        return out;
    }

    /** @return a number of steps, like "צעד אחד" or "3 צעדים" */
    public static String steps(int n) {
        switch (language) {
            case ENGLISH:
                return English.steps(n);
            case ARABIC:
                return Arabic.steps(n);
            case HEBREW:
            default:
                return n == 1 ? "צעד אחד" : n + " צעדים";
        }
    }
}
