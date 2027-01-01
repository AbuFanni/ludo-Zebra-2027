package Model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * JUnit 5 tests of the Arabic texts (bonus, Exercise 7): JU-A01 to JU-A07. They do not check the language
 * itself, only the mistakes that break a screen: a missing text, a lost number or name, a lost space, or a
 * hidden character.
 *
 * @author Nimer Ziad (Zebra) – Exercise 7
 */
class ArabicTest {

    private static final Pattern PLACE = Pattern.compile("\\{\\d+\\}");
    /** Marks that change the direction of a text and are not seen. They made the game hang on Windows before. */
    private static final Pattern HIDDEN = Pattern.compile("[\\u061C\\u200B-\\u200F\\u202A-\\u202E\\u2060-\\u2069\\uFEFF]");
    private static final Pattern HEBREW = Pattern.compile("[\\u0590-\\u05FF\\uFB1D-\\uFB4F]");

    @Test
    @DisplayName("JU-A01 every row has a Hebrew text and a translation that is not empty, and no text is there twice")
    void rows() {
        Set<String> keys = new HashSet<String>();
        for (String[] row : Arabic.TEXTS) {
            assertEquals(2, row.length, row[0]);
            assertFalse(row[0].trim().isEmpty());
            assertFalse(row[1].trim().isEmpty(), "no translation: " + row[0]);
            assertTrue(keys.add(row[0]), "twice: " + row[0]);
        }
    }

    @Test
    @DisplayName("JU-A02 the translation has the same {0}, {1}... as the Hebrew, each one the same number of times")
    void places() {
        for (String[] row : Arabic.TEXTS) {
            assertEquals(placesOf(row[0]), placesOf(row[1]), row[0]);
        }
    }

    @Test
    @DisplayName("JU-A03 the spaces at the beginning and at the end are the same, because some texts are joined")
    void spaces() {
        for (String[] row : Arabic.TEXTS) {
            assertEquals(row[0].indexOf(row[0].trim()), row[1].indexOf(row[1].trim()), "beginning: " + row[0]);
            assertEquals(spacesAtEnd(row[0]), spacesAtEnd(row[1]), "end: " + row[0]);
        }
    }

    @Test
    @DisplayName("JU-A04 the same number of new lines, <br> and <html>")
    void lines() {
        for (String[] row : Arabic.TEXTS) {
            for (String part : new String[]{"\n", "<br>", "<html>", "</html>"}) {
                assertEquals(count(row[0], part), count(row[1], part), row[0]);
            }
        }
    }

    @Test
    @DisplayName("JU-A05 no hidden direction marks, and no Hebrew letters in the translation")
    void letters() {
        for (String[] row : Arabic.TEXTS) {
            assertFalse(HIDDEN.matcher(row[1]).find(), "hidden character: " + row[0]);
            assertFalse(HEBREW.matcher(row[1]).find(), "Hebrew letter: " + row[0]);
        }
    }

    @Test
    @DisplayName("JU-A06 the number of steps: 1, 2, 3 to 10, and 0 or from 11 each have their own form")
    void steps() {
        assertEquals("0 خطوة", Arabic.steps(0));
        assertEquals("خطوة واحدة", Arabic.steps(1));
        assertEquals("خطوتين", Arabic.steps(2));
        assertEquals("3 خطوات", Arabic.steps(3));
        assertEquals("10 خطوات", Arabic.steps(10));
        assertEquals("11 خطوة", Arabic.steps(11));
    }

    @Test
    @DisplayName("JU-A07 the name of a player stays where the moves panel looks for it, and a computer's name fits in 15 letters")
    void names() {
        for (String[] row : Arabic.TEXTS) {
            if (row[0].contains("של {")) {
                assertTrue(row[1].contains("للاعب {"), row[0]);
            }
            if (row[0].equals("המחשב") || row[0].equals("מחשב {0}")) {
                assertTrue(row[1].replace("{0}", "4").length() <= 15, row[1]);
            }
        }
    }

    private static List<String> placesOf(String text) {
        List<String> places = new ArrayList<String>();
        Matcher m = PLACE.matcher(text);
        while (m.find()) {
            places.add(m.group());
        }
        Collections.sort(places); // the order in the sentence can be different
        return places;
    }

    private static int spacesAtEnd(String text) {
        int spaces = 0;
        while (spaces < text.length() && text.charAt(text.length() - 1 - spaces) == ' ') {
            spaces++;
        }
        return spaces;
    }

    private static int count(String text, String part) {
        int found = 0;
        for (int at = text.indexOf(part); at >= 0; at = text.indexOf(part, at + part.length())) {
            found++;
        }
        return found;
    }
}
