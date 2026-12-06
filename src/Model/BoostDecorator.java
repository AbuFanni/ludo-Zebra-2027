package Model;

/**
 * Adds the Boost die (1 to 3) to the dice it wraps: the medium level (FR-15).
 * The steps become step die x (Boost - 1), so the multiplier is 0, 1 or 2 (FR-16).
 * <p>
 * Decorator pattern: a <i>Concrete Decorator</i> (see {@link DiceSet}).
 *
 * @author Waseem Abu Fanna (Zebra) – Iteration 2, US-5 (FR-15, FR-16)
 */
public final class BoostDecorator extends DiceDecorator {

    /**
     * @param inner    the dice to wrap, normally {@link PlainDice}
     * @param boostDie the Boost die, normally a {@link BoostDie}
     */
    public BoostDecorator(DiceSet inner, Die boostDie) {
        super(inner, boostDie);
    }

    /** @return 3: the Boost die shows 1 to 3 */
    @Override
    public int faces() {
        return BoostDie.FACES;
    }
}
