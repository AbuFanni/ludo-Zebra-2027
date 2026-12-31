package View;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Component;
import java.awt.ComponentOrientation;
import java.awt.Container;
import java.awt.Rectangle;
import java.awt.event.MouseEvent;
import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import javax.swing.AbstractButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import Controller.SettingsController;
import Controller.SoundController;
import Model.Settings;

/**
 * JUnit 5 tests of the settings page, the songs and the volumes (Exercise 7): JU-W47 to JU-W52. The
 * window is not shown and nothing is heard.
 *
 * @author Waseem Abu Fanna (Zebra) – Exercise 7
 */
class SettingsPageTest {

    private boolean animateBefore;

    @BeforeEach
    void keep() {
        animateBefore = SurpriseDialog.animate;
    }

    @AfterEach
    void restore() {
        SurpriseDialog.animate = animateBefore;
    }

    /** Remembers the last thing that was asked. */
    private static final class Heard implements SoundPlayer {
        double volume = -1;
        double music = -1;
        Song song;
        boolean muted;
        final List<Sound> played = new ArrayList<Sound>();

        @Override
        public void play(Sound sound, int delayMillis) {
            played.add(sound);
        }

        @Override
        public void setMusic(double volume) {
            music = volume;
        }

        @Override
        public void setSong(Song song) {
            this.song = song;
        }

        @Override
        public void setVolume(double volume) {
            this.volume = volume;
        }

        @Override
        public void setMuted(boolean muted) {
            this.muted = muted;
        }

        @Override
        public boolean isMuted() {
            return muted;
        }
    }

    private static void mouse(Component c, int id, int x) {
        c.dispatchEvent(new MouseEvent(c, id, 0, 0, x, c.getHeight() / 2, 1, false, MouseEvent.BUTTON1));
    }

    private static void layOut(Component c) {
        if (c instanceof Container) {
            c.doLayout();
            for (Component child : ((Container) c).getComponents()) {
                layOut(child);
            }
        }
    }

    @Test
    @DisplayName("JU-W47: the slider goes from the right (0) to the left (100) in steps of 5, also outside its ends")
    void slider() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            VolumeSlider s = new VolumeSlider("");
            s.applyComponentOrientation(ComponentOrientation.RIGHT_TO_LEFT);
            s.setSize(400, 40);
            List<Integer> values = new ArrayList<Integer>();
            s.onChange(values::add);
            int[] released = {0};
            s.onRelease(() -> released[0]++);
            mouse(s, MouseEvent.MOUSE_PRESSED, 395);
            assertEquals(0, s.getValue());
            mouse(s, MouseEvent.MOUSE_DRAGGED, 221);
            assertEquals(50, s.getValue());
            mouse(s, MouseEvent.MOUSE_DRAGGED, 5);
            mouse(s, MouseEvent.MOUSE_DRAGGED, 2);
            mouse(s, MouseEvent.MOUSE_RELEASED, 2);
            assertEquals("[0, 50, 100] 1", values + " " + released[0]);
            s.getActionMap().get("RIGHT").actionPerformed(null);
            assertEquals(95, s.getValue());
            s.setValue(30);
            assertEquals("[0, 50, 100, 95]", values.toString(), "showing a value is not a choice");
        });
    }

    @Test
    @DisplayName("JU-W48: every change on the page works at once and is saved; the reset brings the first values back")
    void changes(@TempDir Path dir) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            File file = dir.resolve(Settings.DEFAULT_FILE).toFile();
            Heard heard = new Heard();
            MainFrame frame = new MainFrame();
            SoundController sounds = new SoundController(heard);
            sounds.bindSpeakers(frame.getSoundButton());
            new SettingsController(new Settings(file), frame, sounds).bind();
            sounds.screenShown(MainFrame.SETTINGS);
            SettingsPanel page = frame.getSettingsPanel();
            assertEquals("1.0 1.0 " + Song.values()[0].name(), heard.volume + " " + heard.music + " " + heard.song.name());

            sounds.toggle();
            page.getSoundSlider().getActionMap().get("RIGHT").actionPerformed(null);
            assertTrue(!heard.muted && frame.getSoundButton().isSoundOn(), "moving the volume turns the sound on");
            assertEquals(0.9025, heard.volume, 1e-9);
            assertEquals("[DICE]", heard.played.toString(), "an example of the new volume");
            page.getMusicSlider().setSize(400, 40);
            mouse(page.getMusicSlider(), MouseEvent.MOUSE_PRESSED, 395);
            mouse(page.getMusicSlider(), MouseEvent.MOUSE_RELEASED, 395);
            assertEquals(0, heard.music);
            page.getSongBox().setSelectedItem(Song.SUGAR_PLUM);
            page.getSpeedBox().setSelectedIndex(1);
            page.getAnimationBox().setSelectedIndex(1);
            assertEquals(Song.SUGAR_PLUM, heard.song);
            assertTrue(frame.getGamePanel().getBoardPanel().isFastPawns());
            assertFalse(SurpriseDialog.animate);
            Settings next = new Settings(file);
            assertEquals("95 0 SUGAR_PLUM true false", next.getSoundVolume() + " " + next.getMusicVolume() + " " + next.getSong()
                    + " " + next.isFastPawns() + " " + next.isAnimations());

            page.getResetButton().doClick(0);
            assertEquals("1.0 1.0", heard.volume + " " + heard.music);
            assertEquals(Song.values()[0], heard.song);
            assertEquals(100, page.getMusicSlider().getValue());
            assertFalse(frame.getGamePanel().getBoardPanel().isFastPawns());
            assertEquals(100, new Settings(file).getSoundVolume());
            assertEquals(" ", page.getMessage());
            frame.dispose();
        });
    }

    @Test
    @DisplayName("JU-W49: when the file cannot be written the page says so, and the change still works")
    void notSaved(@TempDir Path dir) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            Heard heard = new Heard();
            MainFrame frame = new MainFrame();
            new SettingsController(new Settings(dir.resolve("none").resolve("s").toFile()), frame,
                    new SoundController(heard)).bind();
            frame.getSettingsPanel().getSongBox().setSelectedItem(Song.SUGAR_PLUM);
            assertEquals(Song.SUGAR_PLUM, heard.song);
            assertTrue(frame.getSettingsPanel().getMessage().trim().length() > 10);
            frame.dispose();
        });
    }

    /** @return the loudest value in the next blocks of 10 ms, 0 to 1 */
    private static double loudest(SoundMixer mixer, int blocks) {
        int top = 0;
        for (int b = 0; b < blocks; b++) {
            byte[] block = new byte[SoundMixer.BLOCK_FRAMES * 4];
            mixer.mix(block);
            for (int i = 0; i < block.length; i += 2) {
                top = Math.max(top, Math.abs((short) ((block[i] & 0xFF) | (block[i + 1] << 8))));
            }
        }
        return top / 32768.0;
    }

    @Test
    @DisplayName("JU-W50: every song is in the JAR and is heard; a new song waits until the old one is quiet")
    void songs() throws Exception {
        SoundMixer mixer = new SoundMixer();
        mixer.setMusic(1);
        for (Song song : Song.values()) {
            mixer.setSong(song);
            mixer.readSong();
            loudest(mixer, 150); // the old one goes out, the new one comes in
            double top = loudest(mixer, 500);
            assertTrue(top > 0.01 && top < 0.3, song.name() + " " + top);
        }
        mixer.setSong(Song.values()[0]);
        mixer.readSong();
        assertTrue(loudest(mixer, 1) > 0, "no cut");
        assertEquals(Song.ZEBRA, Song.of(""), "the game starts with our own song");
        assertEquals(Song.ZEBRA, Song.of("no such song"));
        assertEquals(Song.SUGAR_PLUM, Song.of("SUGAR_PLUM"));
    }

    @Test
    @DisplayName("JU-W51: the volume of the sounds changes the dice and not the music; at 0 the dice are not heard")
    void volume() throws Exception {
        SoundMixer mixer = new SoundMixer();
        mixer.load();
        mixer.play(Sound.DICE, 0, 0);
        double full = loudest(mixer, 100);
        mixer.setVolume(0.25);
        mixer.play(Sound.DICE, 0, 0);
        assertEquals(full / 4, loudest(mixer, 100), 0.01);
        mixer.setVolume(0);
        mixer.play(Sound.DICE, 0, 0);
        assertEquals(0, loudest(mixer, 100));
        mixer.setMusic(1);
        assertTrue(loudest(mixer, 300) > 0.005);
    }

    private static void inside(Container part, JComponent page, String where) {
        for (Component c : part.getComponents()) {
            if (c.isVisible() && (c instanceof AbstractButton || c instanceof VolumeSlider || c instanceof JLabel)) {
                Rectangle r = SwingUtilities.convertRectangle(part, c.getBounds(), page);
                assertTrue(new Rectangle(page.getSize()).contains(r), where + " cuts " + c);
                assertTrue(c.getWidth() >= Math.min(c.getPreferredSize().width, 374) && c.getHeight() >= c.getPreferredSize().height
                        || c instanceof VolumeSlider, where + " is too small for " + c);
            }
            if (c instanceof Container) {
                inside((Container) c, page, where);
            }
        }
    }

    @Test
    @DisplayName("JU-W52: the menu with its five buttons and the settings page fit in every window, also the smallest")
    void fits() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            for (int[] size : new int[][] {{900, 612}, {1280, 720}, {1440, 900}, {1920, 1080}}) {
                for (JComponent page : new JComponent[] {new MainMenuPanel(), new SettingsPanel()}) {
                    page.applyComponentOrientation(ComponentOrientation.RIGHT_TO_LEFT);
                    page.setSize(size[0], size[1]);
                    for (int pass = 0; pass < 4; pass++) {
                        layOut(page);
                    }
                    inside(page, page, page.getClass().getSimpleName() + " " + size[0] + "x" + size[1]);
                }
            }
        });
    }
}
