package Model;

import java.io.File;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Properties;

/**
 * What the player chose on the settings page. It is kept in a small text file next to the game, so it is
 * the same the next time. A missing file, or a value in it that makes no sense, gives the first value
 * (100%, animations on): a problem with the settings never stops the game.
 *
 * @author Waseem Abu Fanna (Zebra) – Exercise 7
 */
public final class Settings {

    public static final String DEFAULT_FILE = "settings.properties";
    public static final int MAX_VOLUME = 100;

    private final File file;
    private int soundVolume;
    private int musicVolume;
    private String song;
    private boolean fastPawns;
    private boolean animations;
    /** Not one of the values of {@link #reset()}: the page stays in the language the player reads. */
    private Language language = Language.HEBREW;

    /** @param file where the settings are kept; null to keep them only until the game is closed */
    public Settings(File file) {
        this.file = file;
        reset();
        load();
    }

    /** Back to the first values. They are written to the file only by {@link #save()}. */
    public void reset() {
        soundVolume = MAX_VOLUME;
        musicVolume = MAX_VOLUME;
        song = "";
        fastPawns = false;
        animations = true;
    }

    private void load() {
        if (file == null || !file.isFile()) {
            return;
        }
        Properties p = new Properties();
        try (Reader in = Files.newBufferedReader(file.toPath(), StandardCharsets.UTF_8)) {
            p.load(in);
        } catch (IOException | IllegalArgumentException e) {
            System.err.println("The settings file was not read, so the first settings are used: " + e);
            return;
        }
        soundVolume = volume(p.getProperty("soundVolume"));
        musicVolume = volume(p.getProperty("musicVolume"));
        song = p.getProperty("song", "");
        fastPawns = "true".equals(p.getProperty("fastPawns"));
        animations = !"false".equals(p.getProperty("animations"));
        language = Language.of(p.getProperty("language"));
    }

    private static int volume(String text) {
        try {
            int v = Integer.parseInt(text);
            return v >= 0 && v <= MAX_VOLUME ? v : MAX_VOLUME;
        } catch (NumberFormatException e) {
            return MAX_VOLUME;
        }
    }

    /** Writes a new file and then puts it in the place of the old one, so a half-written file is never left. */
    public void save() throws IOException {
        if (file == null) {
            return;
        }
        Properties p = new Properties();
        p.setProperty("soundVolume", String.valueOf(soundVolume));
        p.setProperty("musicVolume", String.valueOf(musicVolume));
        p.setProperty("song", song);
        p.setProperty("fastPawns", String.valueOf(fastPawns));
        p.setProperty("animations", String.valueOf(animations));
        p.setProperty("language", language.getCode());
        Path target = file.toPath().toAbsolutePath();
        Path temp = target.resolveSibling(file.getName() + ".tmp");
        try (Writer out = Files.newBufferedWriter(temp, StandardCharsets.UTF_8)) {
            p.store(out, "Ludo Zebra");
        }
        Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
    }

    /** @return 0 to 100 */
    public int getSoundVolume() {
        return soundVolume;
    }

    public void setSoundVolume(int percent) {
        soundVolume = Math.max(0, Math.min(MAX_VOLUME, percent));
    }

    /** @return 0 to 100 */
    public int getMusicVolume() {
        return musicVolume;
    }

    public void setMusicVolume(int percent) {
        musicVolume = Math.max(0, Math.min(MAX_VOLUME, percent));
    }

    /** @return the name of the chosen song; empty when nothing was chosen */
    public String getSong() {
        return song;
    }

    public void setSong(String song) {
        this.song = song;
    }

    public boolean isFastPawns() {
        return fastPawns;
    }

    public void setFastPawns(boolean fastPawns) {
        this.fastPawns = fastPawns;
    }

    public boolean isAnimations() {
        return animations;
    }

    public void setAnimations(boolean animations) {
        this.animations = animations;
    }

    public Language getLanguage() {
        return language;
    }

    public void setLanguage(Language language) {
        this.language = language;
    }
}
