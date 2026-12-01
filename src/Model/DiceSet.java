package Model;

import java.util.Random;

/**
 * The dice a player throws in one roll (FR-15).
 * <p>
 * <b>Design pattern: Decorator.</b> This interface is the <i>Component</i>. {@link PlainDice} is
 * the <i>Concrete Component</i>: the step die alone, as on the easy level. {@link DiceDecorator} is
 * the <i>Decorator</i>, and {@link BoostDecorator} and {@link UltraBoostDecorator} are the
 * <i>Concrete Decorators</i>: each wraps another DiceSet and adds its multiplier die to the throw.
 * <p>
 * Why Decorator: the multiplier dice change the result of a throw without changing the step die
 * or the game. The game holds one DiceSet and calls {@link #roll()}; it does not know which dice
 * are inside. A multiplier die can also be added while the game runs, for example the UltraBoost
 * surprise on a medium game (FR-51), by wrapping the plain dice once more.
 * <p>
 * Note (29.11.2026): this pattern needs the TA's approval (Exercise 5, section 2).
 * Remove this note when it is approved.
 *
 * @author Waseem Abu Fanna (Zebra) – Iteration 2, US-5 (FR-15, FR-16)
 */
public interface DiceSet {

    /** Throws every die of this set once and returns the result. */
    DiceRoll roll();

    /**
     * The step die inside this set, without any multiplier die. A surprise event throws it alone
     * ("move an opponent's piece", FR-46) or with its own UltraBoost die (FR-51).
     */
    Die stepDie();

    /**
     * The dice of a level, as {@link Difficulty#getMultiplierFaces()} says: the plain dice on the
     * easy level, wrapped with a Boost die on the medium level, or with an UltraBoost die on the
     * hard level.
     */
    static DiceSet forLevel(Difficulty level, Random random) {
        DiceSet plain = new PlainDice(new StepDie(random));
        int faces = level.getMultiplierFaces();
        if (faces == 0) {
            return plain;
        }
        if (faces == BoostDie.FACES) {
            return new BoostDecorator(plain, new BoostDie(random));
        }
        if (faces == UltraBoostDie.FACES) {
            return new UltraBoostDecorator(plain, new UltraBoostDie(random));
        }
        throw new IllegalArgumentException("No multiplier die with " + faces + " faces");
    }
}
