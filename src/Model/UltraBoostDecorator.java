package Model;

/**
 * Adds the UltraBoost die (1 to 6) to the dice it wraps: the hard level (FR-15), and the
 * UltraBoost surprise on any level (FR-51).
 * The steps become step die x (UltraBoost - 1), so the multiplier is 0 to 5 (FR-16).
 * <p>
 * Decorator pattern: a <i>Concrete Decorator</i> (see {@link DiceSet}).
 *
 * @author Waseem Abu Fanna (Zebra) – Iteration 2, US-5 (FR-15, FR-16)
 */
public final class UltraBoostDecorator extends DiceDecorator {

    /**
     * @param inner         the dice to wrap, normally {@link PlainDice}
     * @param ultraBoostDie the UltraBoost die, normally an {@link UltraBoostDie}
     */
    public UltraBoostDecorator(DiceSet inner, Die ultraBoostDie) {
        super(inner, ultraBoostDie);
    }

    /** @return 6: the UltraBoost die shows 1 to 6 */
    @Override
    public int faces() {
        return UltraBoostDie.FACES;
    }
}
