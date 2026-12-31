package View;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.SourceDataLine;
import javax.sound.sampled.UnsupportedAudioFileException;

/**
 * Plays the sounds of the game through one audio line. It adds the sounds that play at the same time
 * into one stream, in a thread of its own, so the screen never waits for a sound.
 * <p>
 * The game must work without sound: if the computer has no speakers, or a file is missing, the
 * mixer writes one line to the error output and stays quiet.
 *
 * @author Waseem Abu Fanna (Zebra) – Exercise 7
 */
public final class SoundMixer implements SoundPlayer {

    static final AudioFormat FORMAT = new AudioFormat(44100f, 16, 2, true, false);
    private static final int CHANNELS = 2;
    /** The stream is made in blocks of 10 milliseconds. */
    static final int BLOCK_FRAMES = 441;
    /** A sound that is turned off fades for 10 milliseconds, because a sudden cut makes a click. */
    private static final int FADE_FRAMES = 441;
    /** Quiet blocks after the last sound, so no old sound is left in the audio line. */
    private static final int QUIET_BLOCKS = 12;
    /** When the speakers disappear (headphones that were pulled out), the next try is after this time. */
    private static final int RETRY_MILLIS = 100;
    /** The music comes in and goes out in about 700 milliseconds, and mute stops it in 10. */
    private static final double MUSIC_FADE = 1.0 / 30000;
    private static final double MUTE_FADE = 1.0 / FADE_FRAMES;
    /** Above this level the sum of the sounds is pressed softly and not cut. */
    private static final double KNEE = 0.8;

    /** One sound that is playing now. */
    private static final class Voice {
        final short[] data;
        int waitFrames;
        int pos;
        /** Frames until the end of the fade, or -1 when the sound is not fading. */
        int fade = -1;

        Voice(short[] data, int waitFrames) {
            this.data = data;
            this.waitFrames = waitFrames;
        }
    }

    // everything below is used by the screen thread and by the sound thread: only inside synchronized
    private final Map<Sound, List<short[]>> files = new EnumMap<Sound, List<short[]>>(Sound.class);
    private final Map<Sound, Integer> lastTake = new EnumMap<Sound, Integer>(Sound.class);
    private final Random random = new Random();
    private final List<Voice> voices = new ArrayList<Voice>();
    private double volume = 1;
    private Song song = Song.values()[0];
    /** True after all the sounds were read: from then on a new song is read when it is chosen. */
    private boolean loaded;
    private short[] music = new short[0];
    /** The new song, which waits until the old one is quiet; null when there is none. */
    private short[] nextMusic;
    private int musicPos;
    private double musicGain;
    private double musicVolume;
    private boolean muted;
    private boolean broken;

    /** Without a thread and without speakers, for the tests. */
    SoundMixer() {
    }

    /** @return a mixer that loads the files and plays them on the speakers */
    public static SoundMixer start() {
        SoundMixer mixer = new SoundMixer();
        Thread thread = new Thread(mixer::run, "sounds");
        thread.setDaemon(true); // does not keep the program open
        thread.start();
        return mixer;
    }

    @Override
    public synchronized void play(Sound sound, int delayMillis) {
        if (!muted && !broken && files.containsKey(sound)) {
            int take = pick(sound);
            lastTake.put(sound, take);
            play(sound, take, delayMillis);
        }
    }

    /** @return the next file of the sound. A random one is never the same file twice in a row. */
    synchronized int pick(Sound sound) {
        int takes = sound.getTakes();
        int last = lastTake.getOrDefault(sound, -1);
        if (!sound.isRandom()) {
            return (last + 1) % takes;
        }
        if (last < 0) {
            return random.nextInt(takes);
        }
        return (last + 1 + random.nextInt(takes - 1)) % takes;
    }

    /** @return the file that was played last, or -1 */
    synchronized int lastTake(Sound sound) {
        return lastTake.getOrDefault(sound, -1);
    }

    /** Plays one file of the sound. */
    synchronized void play(Sound sound, int take, int delayMillis) {
        List<short[]> takes = files.get(sound);
        voices.add(new Voice(takes.get(take), (int) (Math.max(0, delayMillis) * FORMAT.getFrameRate() / 1000)));
        notifyAll();
    }

    @Override
    public synchronized void setMusic(double volume) {
        musicVolume = volume;
        notifyAll();
    }

    @Override
    public synchronized void setVolume(double volume) {
        this.volume = volume;
    }

    @Override
    public synchronized void setSong(Song song) {
        if (this.song == song) {
            return;
        }
        this.song = song;
        if (loaded && !broken) {
            // reading takes a moment, so the screen does not wait for it
            Thread reader = new Thread(this::readSong, "song");
            reader.setDaemon(true);
            reader.start();
        }
    }

    @Override
    public synchronized void setMuted(boolean muted) {
        this.muted = muted;
        notifyAll();
        if (muted) {
            for (Voice v : voices) {
                v.fade = v.fade < 0 ? FADE_FRAMES : v.fade;
            }
        }
    }

    @Override
    public synchronized boolean isMuted() {
        return muted;
    }

    // ------------------------------------------------------------ the sound thread

    private void run() {
        try {
            load();
            try (SourceDataLine line = AudioSystem.getSourceDataLine(FORMAT)) {
                line.open(FORMAT, 6 * BLOCK_FRAMES * FORMAT.getFrameSize());
                line.start();
                playOn(line);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (IOException | UnsupportedAudioFileException | LineUnavailableException | RuntimeException e) {
            System.err.println("The game runs without sound: " + e);
            synchronized (this) {
                broken = true;
                voices.clear();
            }
        }
    }

    /** Sends the sounds to the speakers, block after block, for as long as the game is open. */
    void playOn(SourceDataLine line) throws InterruptedException {
        byte[] block = new byte[BLOCK_FRAMES * FORMAT.getFrameSize()];
        int quiet = 0;
        while (true) {
            synchronized (this) {
                while (isQuiet() && quiet >= QUIET_BLOCKS) {
                    wait();
                }
                quiet = isQuiet() ? quiet + 1 : 0;
                mix(block);
            }
            // write waits until there is place in the line, but it returns at once when there are no speakers
            if (line.write(block, 0, block.length) < block.length) {
                Thread.sleep(RETRY_MILLIS);
            }
        }
    }

    /** @return true if there is nothing to play now */
    synchronized boolean isQuiet() {
        return voices.isEmpty() && musicGain == 0
                && (musicVolume == 0 || muted || music.length == 0 && nextMusic == null);
    }

    /** Reads all the files from the JAR into memory. */
    void load() throws IOException, UnsupportedAudioFileException {
        for (Sound sound : Sound.values()) {
            List<short[]> takes = new ArrayList<short[]>();
            for (int i = 0; i < sound.getTakes(); i++) {
                takes.add(read(sound.resource(i)));
            }
            synchronized (this) {
                files.put(sound, takes);
            }
        }
        synchronized (this) {
            loaded = true;
        }
        readSong();
    }

    /** Reads the chosen song. If another one was chosen in the meantime, this one is not used. */
    void readSong() {
        Song wanted;
        synchronized (this) {
            wanted = song;
        }
        try {
            short[] data = read(wanted.resource());
            synchronized (this) {
                if (wanted == song) {
                    nextMusic = data;
                    notifyAll();
                }
            }
        } catch (IOException | UnsupportedAudioFileException e) {
            System.err.println("The song was not read, so the music stays as it is: " + e);
        }
    }

    private static short[] read(String resource) throws IOException, UnsupportedAudioFileException {
        try (InputStream in = SoundMixer.class.getResourceAsStream(resource)) {
            if (in == null) {
                throw new IOException("missing sound file " + resource);
            }
            AudioInputStream audio = AudioSystem.getAudioInputStream(new BufferedInputStream(in));
            AudioFormat format = audio.getFormat();
            boolean half = format.getSampleRate() == FORMAT.getSampleRate() / 2; // the long tune, to keep the JAR small
            boolean mono = format.getChannels() == 1;
            if (!mono && format.getChannels() != CHANNELS || format.getSampleSizeInBits() != 16 || format.isBigEndian()
                    || !half && format.getSampleRate() != FORMAT.getSampleRate()) {
                throw new UnsupportedAudioFileException(resource + " is " + format);
            }
            byte[] bytes = audio.readAllBytes();
            int copies = mono ? CHANNELS : 1; // one channel is heard on both sides
            short[] data = new short[bytes.length / 2 * copies];
            for (int i = 0; i < data.length; i++) {
                int at = i / copies * 2;
                data[i] = (short) ((bytes[at] & 0xFF) | (bytes[at + 1] << 8));
            }
            return half ? twice(data) : data;
        }
    }

    /** Adds a middle value after every value, so a file of 22050 values a second plays at 44100. */
    private static short[] twice(short[] data) {
        short[] out = new short[data.length * 2];
        for (int i = 0; i < data.length; i++) {
            int at = i / CHANNELS * 2 * CHANNELS + i % CHANNELS;
            out[at] = data[i];
            out[at + CHANNELS] = (short) ((data[i] + data[(i + CHANNELS) % data.length]) / 2); // the end goes on to the start
        }
        return out;
    }

    /** Fills one block with the sum of the sounds that play now, and removes the ones that ended. */
    synchronized void mix(byte[] block) {
        double[] sum = new double[block.length / 2];
        for (Iterator<Voice> it = voices.iterator(); it.hasNext();) {
            Voice v = it.next();
            for (int f = 0; f < sum.length / CHANNELS && v.pos < v.data.length && v.fade != 0; f++) {
                double gain = v.fade < 0 ? 1 : v.fade / (double) FADE_FRAMES;
                if (v.waitFrames > 0) {
                    v.waitFrames--;
                } else {
                    for (int c = 0; c < CHANNELS; c++) {
                        sum[f * CHANNELS + c] += gain * volume * v.data[v.pos++] / 32768.0;
                    }
                }
                if (v.fade > 0) {
                    v.fade--;
                }
            }
            if (v.pos >= v.data.length || v.fade == 0) {
                it.remove();
            }
        }
        addMusic(sum);
        for (int i = 0; i < sum.length; i++) {
            int s = (int) Math.round(soft(sum[i]) * 32767);
            block[2 * i] = (byte) s;
            block[2 * i + 1] = (byte) (s >> 8);
        }
    }

    /** Adds the music, which starts again when it ends. */
    private void addMusic(double[] sum) {
        if (nextMusic != null && musicGain == 0) {
            music = nextMusic;
            musicPos = 0;
            nextMusic = null;
        }
        double wanted = muted || nextMusic != null ? 0 : musicVolume;
        if (music.length == 0 || wanted == 0 && musicGain == 0) {
            return;
        }
        double change = muted ? MUTE_FADE : MUSIC_FADE;
        for (int f = 0; f < sum.length / CHANNELS; f++) {
            musicGain = musicGain < wanted ? Math.min(wanted, musicGain + change) : Math.max(wanted, musicGain - change);
            for (int c = 0; c < CHANNELS; c++) {
                sum[f * CHANNELS + c] += musicGain * music[musicPos + c] / 32768.0;
            }
            musicPos = (musicPos + CHANNELS) % music.length;
        }
    }

    /** Keeps the sum between -1 and 1. Quiet sounds do not change. */
    static double soft(double x) {
        double size = Math.abs(x);
        if (size <= KNEE) {
            return x;
        }
        return Math.signum(x) * (KNEE + (1 - KNEE) * Math.tanh((size - KNEE) / (1 - KNEE)));
    }

    /** @return how many sounds are playing or waiting now */
    synchronized int activeCount() {
        return voices.size();
    }
}
