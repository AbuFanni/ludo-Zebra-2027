package Model;

import static Model.ModelTests.check;

import java.util.Random;

/**
 * Tests for the two multiplier dice (FR-15): the Boost die of the medium level and the UltraBoost
 * die of the hard level. The distribution tests follow NFR-11: 60,000 rolls, every result within
 * 1 percentage point of its expected share.
 * <p>
 * Each test name starts with the FR it checks. The tests run with the other model tests
 * ({@link ModelTests}) through build.sh / build.bat.
 *
 * @author Waseem Abu Fanna (Zebra) – Iteration 2, US-5 (FR-15, NFR-11)
 */
final class BoostDiceTests {

    /** Chi-square limit for 2 degrees of freedom (3 faces) at significance level 0.001. */
    private static final double CHI_SQUARE_LIMIT_3_FACES = 13.816;

    /** Chi-square limit for 5 degrees of freedom (6 faces) at significance level 0.001. */
    private static final double CHI_SQUARE_LIMIT_6_FACES = 20.515;

    /** NFR-11: the number of rolls, and how far a share may be from the expected one. */
    private static final int ROLLS = 60000;
    private static final double MAX_DIFFERENCE = 0.01;

    private BoostDiceTests() {
    }

    static void runAll() {
        ModelTests.run("FR-15 Boost die gives only 1 to 3, and every face comes up",
                () -> onlyItsFaces("Boost", BoostDie.FACES));
        ModelTests.run("FR-15 UltraBoost die gives only 1 to 6, and every face comes up",
                () -> onlyItsFaces("UltraBoost", UltraBoostDie.FACES));
        ModelTests.run("FR-15 Boost die: equal chance for every face (NFR-11: 5 x 60,000 rolls, chi-square)",
                () -> equalChance("Boost", BoostDie.FACES, CHI_SQUARE_LIMIT_3_FACES));
        ModelTests.run("FR-15 UltraBoost die: equal chance for every face (NFR-11: 5 x 60,000 rolls, chi-square)",
                () -> equalChance("UltraBoost", UltraBoostDie.FACES, CHI_SQUARE_LIMIT_6_FACES));
    }

    private static Die die(String name, long seed) {
        Random random = new Random(seed);
        return name.equals("Boost") ? new BoostDie(random) : new UltraBoostDie(random);
    }

    private static void onlyItsFaces(String name, int faces) {
        for (int seed = 0; seed < 10; seed++) {
            Die die = die(name, seed);
            boolean[] seen = new boolean[faces + 1];
            for (int i = 0; i < 6000; i++) {
                int v = die.roll();
                check(v >= 1 && v <= faces, name + ", seed " + seed + ": rolled " + v);
                seen[v] = true;
            }
            for (int face = 1; face <= faces; face++) {
                check(seen[face], name + ", seed " + seed + ": " + face + " never came up");
            }
        }
    }

    /**
     * Equal chance for every result (FR-15), measured as NFR-11 asks: 60,000 rolls for each of 5
     * seeds, and every face within 1 percentage point of its expected share. A chi-square test
     * must also not reject a uniform distribution.
     */
    private static void equalChance(String name, int faces, double chiSquareLimit) {
        double expected = ROLLS / (double) faces;
        for (int seed = 1; seed <= 5; seed++) {
            Die die = die(name, seed);
            int[] count = new int[faces + 1];
            for (int i = 0; i < ROLLS; i++) {
                count[die.roll()]++;
            }
            double chiSquare = 0;
            for (int face = 1; face <= faces; face++) {
                double diff = count[face] - expected;
                chiSquare += diff * diff / expected;
                double share = count[face] / (double) ROLLS;
                check(Math.abs(share - 1.0 / faces) < MAX_DIFFERENCE,
                        name + ", seed " + seed + ": face " + face + " share " + share);
            }
            check(chiSquare < chiSquareLimit,
                    name + ", seed " + seed + ": chi-square " + chiSquare + " >= " + chiSquareLimit);
        }
    }
}
