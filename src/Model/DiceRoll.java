package Model;

/**
 * The result of one throw of the dice (FR-15, FR-16).
 * <p>
 * On the easy level only the step die is thrown, and the steps are its value. On the medium and
 * hard levels a multiplier die (Boost or UltraBoost) is thrown with it, and the steps are
 * <b>step die x (N - 1)</b>, where N is the result of the multiplier die (FR-16). With N = 1 the
 * multiplier is 0, so the piece does not move.
 * <p>
 * The rules of 6 (FR-17, FR-18) and leaving the castle (FR-20) look only at the step die, so
 * {@link #isSix()} never depends on the multiplier die.
 *
 * @author Waseem Abu Fanna (Zebra) – Iteration 2, US-5 (FR-15, FR-16)
 */
public final class DiceRoll {

    /** Value of {@link #getMultiplierDie()} when the level has no multiplier die. */
    public static final int NO_MULTIPLIER_DIE = 0;

    /** The result of the step die that the rules of 6 are about (FR-17, FR-18, FR-20). */
    public static final int SIX = 6;

    private final int step;
    private final int multiplierDie;

    private DiceRoll(int step, int multiplierDie) {
        if (step < 1 || step > SIX) {
            throw new IllegalArgumentException("Step die must be 1 to 6: " + step);
        }
        if (multiplierDie < 0) {
            throw new IllegalArgumentException("Multiplier die cannot be negative: " + multiplierDie);
        }
        this.step = step;
        this.multiplierDie = multiplierDie;
    }

    /** A throw of the step die alone (easy level). */
    public static DiceRoll stepOnly(int step) {
        return new DiceRoll(step, NO_MULTIPLIER_DIE);
    }

    /**
     * A throw of the step die together with a multiplier die (medium and hard levels).
     *
     * @param step          result of the step die, 1 to 6
     * @param multiplierDie result N of the Boost or UltraBoost die, 1 or more
     */
    public static DiceRoll withMultiplier(int step, int multiplierDie) {
        if (multiplierDie < 1) {
            throw new IllegalArgumentException("Multiplier die must be 1 or more: " + multiplierDie);
        }
        return new DiceRoll(step, multiplierDie);
    }

    /**
     * The same throw with a multiplier die added to it. Used by the dice decorators
     * ({@link DiceDecorator}): the wrapped dice give the step die, the decorator adds its own die.
     *
     * @param multiplierDie result N of the Boost or UltraBoost die, 1 or more
     * @throws IllegalStateException if this throw already has a multiplier die; the game never
     *                               throws two multiplier dice together
     */
    public DiceRoll withMultiplierDie(int multiplierDie) {
        if (hasMultiplierDie()) {
            throw new IllegalStateException("This roll already has a multiplier die: " + this);
        }
        return withMultiplier(step, multiplierDie);
    }

    /** @return result of the step die, 1 to 6 */
    public int getStep() {
        return step;
    }

    /** @return true if a multiplier die was thrown with the step die */
    public boolean hasMultiplierDie() {
        return multiplierDie != NO_MULTIPLIER_DIE;
    }

    /** @return result N of the multiplier die, or {@link #NO_MULTIPLIER_DIE} if there is none */
    public int getMultiplierDie() {
        return multiplierDie;
    }

    /** @return the multiplier N - 1 (FR-16), or 1 when no multiplier die was thrown */
    public int getMultiplier() {
        return hasMultiplierDie() ? multiplierDie - 1 : 1;
    }

    /** @return the number of steps the chosen piece moves: step die x multiplier (FR-16) */
    public int getSteps() {
        return step * getMultiplier();
    }

    /** @return true if the multiplier is 0, so the piece does not move on this throw (FR-16) */
    public boolean isZero() {
        return getMultiplier() == 0;
    }

    /** @return true if the step die shows 6, whatever the multiplier die shows (FR-17, FR-18, FR-20) */
    public boolean isSix() {
        return step == SIX;
    }

    @Override
    public String toString() {
        return hasMultiplierDie()
                ? step + " x (" + multiplierDie + " - 1) = " + getSteps()
                : String.valueOf(step);
    }
}
