package Model;

/**
 * The plain dice: the step die alone (easy level). The steps are the value of the step die.
 * <p>
 * Decorator pattern: this is the <i>Concrete Component</i> that the dice decorators wrap
 * (see {@link DiceSet}).
 *
 * @author Waseem Abu Fanna (Zebra) – Iteration 2, US-5 (FR-15)
 */
public final class PlainDice implements DiceSet {

    private final Die stepDie;

    /**
     * @param stepDie the step die; a test can pass a die with fixed values
     */
    public PlainDice(Die stepDie) {
        if (stepDie == null) {
            throw new IllegalArgumentException("A step die is needed");
        }
        this.stepDie = stepDie;
    }

    @Override
    public DiceRoll roll() {
        return DiceRoll.stepOnly(stepDie.roll());
    }

    @Override
    public Die stepDie() {
        return stepDie;
    }
}
