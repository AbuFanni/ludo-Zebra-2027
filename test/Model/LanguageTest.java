package Model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * JUnit 5 tests of the languages of the game (bonus, Exercise 7): JU-N23 to JU-N28, JU-N32 and JU-N33.
 *
 * @author Nour Eldin Khatib (Zebra) – Exercise 7
 */
class LanguageTest {

    @AfterEach
    void backToHebrew() {
        Texts.setLanguage(Language.HEBREW);
    }

    private static Set<String> places(String text) {
        Set<String> out = new TreeSet<String>();
        Matcher m = Pattern.compile("\\{\\d}").matcher(text);
        while (m.find()) {
            out.add(m.group());
        }
        return out;
    }

    private static boolean hasHebrew(String text) {
        return text.codePoints().anyMatch(c -> c >= 0x0590 && c <= 0x05FF);
    }

    @Test
    @DisplayName("JU-N23 every English text is filled, keeps the places of the values, and has no Hebrew")
    void everyRowIsGood() {
        Set<String> keys = new HashSet<String>();
        for (String[] row : English.TEXTS) {
            assertEquals(2, row.length, row[0]);
            assertTrue(keys.add(row[0]), "twice: " + row[0]);
            assertFalse(row[1].trim().isEmpty(), "empty: " + row[0]);
            assertFalse(hasHebrew(row[1]), "Hebrew in the translation: " + row[1]);
            assertEquals(places(row[0]), places(row[1]), row[0]);
            assertEquals(row[0].startsWith(" "), row[1].startsWith(" "), "space before: " + row[0]);
            assertEquals(row[0].endsWith(" "), row[1].endsWith(" "), "space after: " + row[0]);
        }
    }

    @Test
    @DisplayName("JU-N24 in Hebrew the text stays as it is, and the values go into their places")
    void hebrewStays() {
        assertEquals("חזרה לתפריט", Texts.t("חזרה לתפריט"));
        assertEquals("נור הטיל 6", Texts.t("{0} הטיל {1}", "נור", 6));
        assertEquals("צעד אחד", Texts.steps(1));
        assertEquals("3 צעדים", Texts.steps(3));
    }

    @Test
    @DisplayName("JU-N25 in English the texts, the levels and the steps are in English; a text with no translation stays")
    void english() {
        Texts.setLanguage(Language.ENGLISH);
        assertEquals("Back to menu", Texts.t("חזרה לתפריט"));
        assertEquals("נור rolled 6", Texts.t("{0} הטיל {1}", "נור", 6));
        assertEquals("1 step", Texts.steps(1));
        assertEquals("0 steps", Texts.steps(0));
        assertEquals("Hard", Difficulty.HARD.getHebrewName());
        assertEquals("No.", HistoryColumn.GAME_ID.getTitle());
        assertEquals("Computer", ComputerPlayer.names(1).get(0));
        assertEquals("אין כזה", Texts.t("אין כזה"));
        assertFalse(Texts.isRightToLeft());
    }

    @Test
    @DisplayName("JU-N26 a name with {1} in it goes into the text as it is")
    void nameWithBraces() {
        assertEquals("{1} הטיל 4", Texts.t("{0} הטיל {1}", "{1}", 4));
    }

    @Test
    @DisplayName("JU-N27 the language is saved, and read again the next time")
    void savedAndLoaded(@TempDir Path dir) throws Exception {
        File file = dir.resolve("settings.properties").toFile();
        assertEquals(Language.HEBREW, new Settings(file).getLanguage(), "the first time");
        Settings s = new Settings(file);
        s.setLanguage(Language.ARABIC);
        s.save();
        assertEquals(Language.ARABIC, new Settings(file).getLanguage());
        s.reset();
        assertEquals(Language.ARABIC, s.getLanguage(), "the reset button does not change the language");
    }

    @Test
    @DisplayName("JU-N28 an unknown language in the file gives Hebrew")
    void unknownLanguage(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("settings.properties");
        Files.write(file, "language=xx\n".getBytes(StandardCharsets.UTF_8));
        assertEquals(Language.HEBREW, new Settings(file.toFile()).getLanguage());
    }

    @Test
    @DisplayName("JU-N32 a message of a host in Hebrew is shown in the language of this computer, with its value")
    void messageFromAnotherComputer() {
        Texts.setLanguage(Language.ENGLISH);
        assertEquals("The room is full.", Texts.received("החדר מלא."));
        assertEquals("Player 2 already has this colour.", Texts.received("הצבע כבר נבחר ע\"י שחקן 2."));
        assertEquals("אין כזה.", Texts.received("אין כזה."));
        Texts.setLanguage(Language.HEBREW);
        assertEquals("החדר מלא.", Texts.received("החדר מלא."));
    }

    @Test
    @DisplayName("JU-N33 the name of a computer in any language is kept, because over Wi-Fi each player has a language")
    void computerNames() {
        for (Language l : Language.values()) {
            Texts.setLanguage(l);
            for (String name : new String[]{"המחשב", "Computer", "Computer 2", "מחשב 1"}) {
                assertTrue(GameSetupValidator.isComputerName(name), name + " in " + l);
            }
            assertFalse(GameSetupValidator.isComputerName("Nour"));
            assertEquals(l, Texts.getLanguage(), "the language did not change");
        }
    }
}
