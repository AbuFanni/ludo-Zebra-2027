package Model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * JUnit 5 tests of {@link Settings} (Exercise 7): JU-W43 to JU-W46.
 *
 * @author Waseem Abu Fanna (Zebra) – Exercise 7
 */
class SettingsTest {

    @TempDir
    Path dir;

    private static String all(Settings s) {
        return s.getSoundVolume() + " " + s.getMusicVolume() + " [" + s.getSong() + "] " + s.isFastPawns() + " "
                + s.isAnimations();
    }

    private Settings read(String text) throws IOException {
        Path file = dir.resolve("s.properties");
        Files.write(file, text.getBytes(StandardCharsets.UTF_8));
        return new Settings(file.toFile());
    }

    @Test
    @DisplayName("JU-W43: without a file the volumes are 100%, the pawns are normal and the animations are on")
    void first() {
        File file = dir.resolve(Settings.DEFAULT_FILE).toFile();
        assertEquals("100 100 [] false true", all(new Settings(file)));
        assertFalse(file.exists(), "nothing is written before something is chosen");
    }

    @Test
    @DisplayName("JU-W44: what was saved is there the next time, and no other file is left")
    void saved() throws IOException {
        File file = dir.resolve(Settings.DEFAULT_FILE).toFile();
        Settings s = new Settings(file);
        s.setSoundVolume(35);
        s.setMusicVolume(0);
        s.setSong("ZEBRA");
        s.setFastPawns(true);
        s.setAnimations(false);
        s.save();
        assertEquals("35 0 [ZEBRA] true false", all(new Settings(file)));
        s.reset();
        s.save();
        assertEquals("100 100 [] false true", all(new Settings(file)));
        assertEquals(1, dir.toFile().list().length);
    }

    @Test
    @DisplayName("JU-W45: a value that makes no sense gets its first value, and the good ones are kept")
    void broken() throws IOException {
        assertEquals("100 40 [X] false true", all(read("soundVolume=loud\nmusicVolume=40\nsong=X\nfastPawns=1\nanimations=?")));
        assertEquals("100 100 [] false true", all(read("soundVolume=101\nmusicVolume=-1")));
        assertEquals("100 100 [] false true", all(read("\\u12")), "a file that cannot be read");
        Settings s = new Settings(null);
        s.setSoundVolume(250);
        s.setMusicVolume(-3);
        assertEquals("100 0 [] false true", all(s));
    }

    @Test
    @DisplayName("JU-W46: a file that cannot be written is told to the caller, and without a file nothing is written")
    void notWritten() throws IOException {
        Settings s = new Settings(dir.resolve("no folder").resolve("s.properties").toFile());
        assertThrows(IOException.class, s::save);
        new Settings(null).save();
        assertEquals(0, dir.toFile().list().length);
    }
}
