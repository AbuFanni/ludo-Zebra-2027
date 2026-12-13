package Model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Random;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * JUnit 5 tests of the dice Decorator (Exercise 6, item 2c): JU-W01 to JU-W12.
 * <p>
 * The class under test is {@link DiceDecorator}, through its two concrete decorators
 * {@link BoostDecorator} and {@link UltraBoostDecorator}. Every test throws dice with fixed
 * values, so the result of each throw is known in advance: steps = step die x (N - 1), where N
 * is the result of the multiplier die (FR-16).
 *
 * @author Waseem Abu Fanna (Zebra) – Iteration 3, tests of US-5 (FR-15–FR-18, FR-20)
 */
class DiceDecoratorTest {

    /** A die that shows the given values in order, and counts how many times it was thrown. */
    private static final class FixedDie implements Die {
        private final int[] values;
        private int thrown;

        FixedDie(int... values) {
            this.values = values;
        }

        @Override
        public int roll() {
            return values[thrown++ % values.length];
        }

        int timesThrown() {
            return thrown;
        }
    }

    private static DiceRoll boost(int step, int boost) {
        return new BoostDecorator(new PlainDice(new FixedDie(step)), new FixedDie(boost)).roll();
    }

    private static DiceRoll ultraBoost(int step, int ultraBoost) {
        return new UltraBoostDecorator(new PlainDice(new FixedDie(step)), new FixedDie(ultraBoost)).roll();
    }

    @Test
    @DisplayName("JU-W01 FR-16: Boost 3 doubles the step die, 4 x (3 - 1) = 8 steps")
    void boostThreeDoubles() {
        DiceRoll roll = boost(4, 3);
        assertEquals(2, roll.getMultiplier());
        assertEquals(8, roll.getSteps());
        assertTrue(roll.hasMultiplierDie());
    }

    @Test
    @DisplayName("JU-W02 FR-16: Boost 2 keeps the step die, 5 x (2 - 1) = 5 steps")
    void boostTwoKeeps() {
        DiceRoll roll = boost(5, 2);
        assertEquals(1, roll.getMultiplier());
        assertEquals(5, roll.getSteps());
    }

    @Test
    @DisplayName("JU-W03 FR-16: multiplier die 1 gives 0 steps, the piece does not move")
    void multiplierOneGivesZero() {
        DiceRoll roll = boost(4, 1);
        assertEquals(0, roll.getSteps());
        assertTrue(roll.isZero());
    }

    @Test
    @DisplayName("JU-W04 FR-16: the largest throw of the hard level, 6 x (6 - 1) = 30 steps")
    void largestUltraBoost() {
        DiceRoll roll = ultraBoost(6, 6);
        assertEquals(5, roll.getMultiplier());
        assertEquals(30, roll.getSteps());
    }

    @Test
    @DisplayName("JU-W05 FR-17, FR-20: a 6 of the step die is a 6 even when the multiplier is 0")
    void sixWithZeroMultiplier() {
        DiceRoll roll = ultraBoost(6, 1);
        assertTrue(roll.isSix());
        assertEquals(0, roll.getSteps());
    }

    @Test
    @DisplayName("JU-W06 FR-17: 6 steps from 3 x (3 - 1) are not a 6")
    void sixStepsAreNotASix() {
        DiceRoll roll = boost(3, 3);
        assertEquals(6, roll.getSteps());
        assertFalse(roll.isSix());
    }

    @Test
    @DisplayName("JU-W07 FR-15: each throw throws the step die once and the multiplier die once")
    void eachDieOncePerThrow() {
        FixedDie step = new FixedDie(2, 5, 6);
        FixedDie multiplier = new FixedDie(3, 1, 2);
        DiceSet dice = new BoostDecorator(new PlainDice(step), multiplier);
        assertEquals(4, dice.roll().getSteps());
        assertEquals(0, dice.roll().getSteps());
        assertEquals(6, dice.roll().getSteps());
        assertEquals(3, step.timesThrown());
        assertEquals(3, multiplier.timesThrown());
    }

    @Test
    @DisplayName("JU-W08 Decorator: the decorator gives the step die it wraps and adds only its own die")
    void wrapsWithoutChanging() {
        FixedDie step = new FixedDie(4);
        PlainDice plain = new PlainDice(step);
        BoostDecorator decorator = new BoostDecorator(plain, new FixedDie(3));
        assertSame(step, decorator.stepDie());
        assertSame(plain, decorator.getInner());
        DiceRoll boosted = decorator.roll();
        assertEquals(4, boosted.getStep());
        assertEquals(3, boosted.getMultiplierDie());
        assertEquals(8, boosted.getSteps());
        assertEquals(4, plain.roll().getSteps());
        assertFalse(plain.roll().hasMultiplierDie());
    }

    @Test
    @DisplayName("JU-W09 FR-15: a Boost die that shows 0 or 4 is refused (Boost has faces 1 to 3)")
    void faceOutOfRange() {
        assertThrows(IllegalStateException.class, () -> boost(4, 4));
        assertThrows(IllegalStateException.class, () -> boost(4, 0));
        assertThrows(IllegalStateException.class, () -> ultraBoost(4, 7));
    }

    @Test
    @DisplayName("JU-W10 FR-16: two multiplier dice in one throw are refused")
    void twoMultiplierDiceRefused() {
        DiceSet twice = new UltraBoostDecorator(
                new BoostDecorator(new PlainDice(new FixedDie(4)), new FixedDie(2)), new FixedDie(3));
        assertThrows(IllegalStateException.class, twice::roll);
    }

    @Test
    @DisplayName("JU-W11 FR-15: easy has the plain dice, medium adds Boost (3 faces), hard adds UltraBoost (6 faces)")
    void diceOfEachLevel() {
        Random random = new Random(7);
        assertTrue(DiceSet.forLevel(Difficulty.EASY, random) instanceof PlainDice);
        DiceSet medium = DiceSet.forLevel(Difficulty.MEDIUM, random);
        DiceSet hard = DiceSet.forLevel(Difficulty.HARD, random);
        assertTrue(medium instanceof BoostDecorator);
        assertTrue(hard instanceof UltraBoostDecorator);
        assertEquals(3, ((DiceDecorator) medium).faces());
        assertEquals(6, ((DiceDecorator) hard).faces());
        assertTrue(((DiceDecorator) medium).getInner() instanceof PlainDice);
        assertTrue(((DiceDecorator) hard).getInner() instanceof PlainDice);
    }

    @Test
    @DisplayName("JU-W12 a decorator without dice to wrap or without a multiplier die is refused")
    void needsBothDice() {
        assertThrows(IllegalArgumentException.class, () -> new BoostDecorator(null, new FixedDie(2)));
        assertThrows(IllegalArgumentException.class,
                () -> new UltraBoostDecorator(new PlainDice(new FixedDie(4)), null));
    }
}
