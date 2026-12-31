package View;

/**
 * Something that can play the sounds of the game. The game uses {@link SoundMixer}; the tests use
 * {@link #silent()} or a list that writes down what was played.
 *
 * @author Waseem Abu Fanna (Zebra) – Exercise 7
 */
public interface SoundPlayer {

    /**
     * Plays a sound and returns at once. If other sounds are playing, they are heard together.
     *
     * @param delayMillis how long to wait before the sound starts, 0 for now
     */
    void play(Sound sound, int delayMillis);

    /**
     * The music in the background. It changes softly to the new volume, and never starts again from the beginning.
     *
     * @param volume 0 for no music, up to 1
     */
    void setMusic(double volume);

    /** Changes the song in the background: the old one goes out softly, and the new one comes in from its start. */
    void setSong(Song song);

    /** @param volume of all the sounds except the music, 0 to 1 */
    void setVolume(double volume);

    /** Turns all the sounds off, also the ones that are playing now, or on again. */
    void setMuted(boolean muted);

    boolean isMuted();

    /** @return a player that plays nothing, and only remembers if it is muted */
    static SoundPlayer silent() {
        return new SoundPlayer() {
            private boolean muted;

            @Override
            public void play(Sound sound, int delayMillis) {
                // quiet on purpose
            }

            @Override
            public void setMusic(double volume) {
                // quiet on purpose
            }

            @Override
            public void setSong(Song song) {
                // quiet on purpose
            }

            @Override
            public void setVolume(double volume) {
                // quiet on purpose
            }

            @Override
            public void setMuted(boolean muted) {
                this.muted = muted;
            }

            @Override
            public boolean isMuted() {
                return muted;
            }
        };
    }
}
