package Controller;

import static Model.Texts.t;

import java.io.IOException;

import Model.Language;
import Model.Settings;
import View.MainFrame;
import View.SettingsPanel;
import View.Song;

/**
 * The settings page: every change works at once and is written to the file.
 *
 * @author Waseem Abu Fanna (Zebra) – Exercise 7
 */
public final class SettingsController {

    static final String NOT_SAVED = "ההגדרות לא נשמרו בקובץ, והן יפעלו רק עד סגירת המשחק.";

    private final Settings settings;
    private final MainFrame frame;
    private final SettingsPanel view;
    private final SoundController sounds;
    /** Opens the window again in another language. */
    private Runnable languageListener = () -> { };

    public SettingsController(Settings settings, MainFrame frame, SoundController sounds) {
        this.settings = settings;
        this.frame = frame;
        this.view = frame.getSettingsPanel();
        this.sounds = sounds;
    }

    /** Connects the page, and makes the saved settings work from the start of the game. */
    public void bind() {
        view.show(settings);
        apply();
        view.getSoundSlider().onChange(v -> {
            settings.setSoundVolume(v);
            sounds.turnOn(); // a player who moves the volume wants to hear it
            apply();
        });
        view.getSoundSlider().onRelease(() -> {
            sounds.menuDiceRolled(); // an example of the new volume
            save();
        });
        view.getMusicSlider().onChange(v -> {
            settings.setMusicVolume(v);
            sounds.turnOn();
            apply();
        });
        view.getMusicSlider().onRelease(this::save);
        view.getSongBox().addActionListener(e -> {
            Song song = (Song) view.getSongBox().getSelectedItem();
            if (song != Song.of(settings.getSong())) {
                settings.setSong(song.name());
                applyAndSave();
            }
        });
        view.getSpeedBox().addActionListener(e -> {
            boolean fast = view.getSpeedBox().getSelectedIndex() == 1;
            if (fast != settings.isFastPawns()) {
                settings.setFastPawns(fast);
                applyAndSave();
            }
        });
        view.getAnimationBox().addActionListener(e -> {
            boolean on = view.getAnimationBox().getSelectedIndex() == 0;
            if (on != settings.isAnimations()) {
                settings.setAnimations(on);
                applyAndSave();
            }
        });
        view.getLanguageBox().addActionListener(e -> {
            Language chosen = (Language) view.getLanguageBox().getSelectedItem();
            if (chosen != settings.getLanguage()) {
                settings.setLanguage(chosen);
                save();
                languageListener.run();
            }
        });
        view.getResetButton().addActionListener(e -> {
            settings.reset();
            view.show(settings);
            applyAndSave();
        });
    }

    /** @param listener runs after the player chose another language, when it is already saved */
    void onLanguageChanged(Runnable listener) {
        languageListener = listener;
    }

    public void open() {
        view.show(settings);
        view.showMessage(null);
        frame.showCard(MainFrame.SETTINGS);
    }

    private void applyAndSave() {
        apply();
        save();
    }

    private void apply() {
        sounds.setVolumes(settings.getSoundVolume(), settings.getMusicVolume());
        sounds.setSong(Song.of(settings.getSong()));
        frame.getGamePanel().getBoardPanel().setFastPawns(settings.isFastPawns());
        frame.setAnimations(settings.isAnimations());
    }

    private void save() {
        try {
            settings.save();
            view.showMessage(null);
        } catch (IOException e) {
            System.err.println("Cannot save the settings: " + e);
            view.showMessage(t(NOT_SAVED));
        }
    }
}
