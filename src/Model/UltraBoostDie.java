package Model;

import java.util.Random;

/**
 * The UltraBoost die of the hard level (FR-15): 1 to 6, each with the same chance.
 * <p>
 * It is rolled together with the step die. The steps are the step die times (UltraBoost result - 1),
 * so the UltraBoost die gives a multiplier of 0 to 5 (FR-16).
 *
 * @author Waseem Abu Fanna (Zebra) – Iteration 2, US-5 (FR-15)
 */
public class UltraBoostDie implements Die {

    /** Number of faces: the results are 1 to 6. */
    public static final int FACES = 6;

    private final Random random;

    /**
     * @param random source of randomness; tests pass a seeded one so a run can be repeated
     */
    public UltraBoostDie(Random random) {
        this.random = random;
    }

    /** @return 1 to 6 */
    @Override
    public int roll() {
        return random.nextInt(FACES) + 1;
    }
}
