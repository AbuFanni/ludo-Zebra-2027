package Model;

import java.util.Random;

/**
 * The Boost die of the medium level (FR-15): 1, 2 or 3, each with the same chance.
 * <p>
 * It is rolled together with the step die. The steps are the step die times (Boost result - 1),
 * so the Boost die gives a multiplier of 0, 1 or 2 (FR-16).
 *
 * @author Waseem Abu Fanna (Zebra) – Iteration 2, US-5 (FR-15)
 */
public class BoostDie implements Die {

    /** Number of faces: the results are 1 to 3. */
    public static final int FACES = 3;

    private final Random random;

    /**
     * @param random source of randomness; tests pass a seeded one so a run can be repeated
     */
    public BoostDie(Random random) {
        this.random = random;
    }

    /** @return 1, 2 or 3 */
    @Override
    public int roll() {
        return random.nextInt(FACES) + 1;
    }
}
