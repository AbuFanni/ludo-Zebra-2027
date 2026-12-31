package View;

/**
 * The sounds of the game, one for each moment that has a sound. The files are in View/sounds.
 * <p>
 * There is no sound for the end of the game: the winners screen is quiet on purpose.
 *
 * @author Waseem Abu Fanna (Zebra) – Exercise 7
 */
public enum Sound {
    /** Two dice: eight different throws, picked at random, so the rolls do not all sound the same. */
    DICE("dice", 8, 450),
    /** One hoof. There are eight a little different files, so a long move does not sound like a machine. */
    STEP("step", 8, 0),
    /** The zebra runs out of the castle. */
    LEAVE("leave", 1, 600),
    /** A drum that falls: a pawn was captured. */
    CAPTURE("capture", 1, 550),
    /** A tune that does not end: a question. */
    QUESTION("question", 1, 500),
    CORRECT("correct", 1, 600),
    WRONG("wrong", 1, 650),
    SURPRISE("surprise", 1, 700),
    /** The zebra comes home and stops. */
    HOME("home", 1, 900),
    /** The mouse comes over a button of the menu: four soft notes, one after the other. */
    HOVER("hover", 4, 0),
    /** A click on a button. */
    CLICK("click", 1, 0),
    /** The logo of the menu jumps, and lands after 450 milliseconds. */
    HOP("hop", 1, 0);

    private final String file;
    private final int takes;
    private final int leadMillis;

    Sound(String file, int takes, int leadMillis) {
        this.file = file;
        this.takes = takes;
        this.leadMillis = leadMillis;
    }

    /** @return how many files this sound has */
    public int getTakes() {
        return takes;
    }

    /** @return true if the file is picked at random; false if the files are played one after the other */
    public boolean isRandom() {
        return this == DICE;
    }

    /** @return the main part of the sound, in milliseconds. The next event waits for it, so both are heard. */
    public int getLeadMillis() {
        return leadMillis;
    }

    /** @return the place of a file of this sound inside the JAR, for take 0 and up */
    String resource(int take) {
        return "/View/sounds/" + file + (takes > 1 ? "_" + (take + 1) : "") + ".wav";
    }
}
