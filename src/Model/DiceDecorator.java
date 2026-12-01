package Model;

/**
 * Base class of the dice decorators (FR-15, FR-16).
 * <p>
 * Decorator pattern: this is the <i>Decorator</i> (see {@link DiceSet}). It is a DiceSet that
 * holds another DiceSet. First the wrapped dice are thrown, then the decorator throws its own
 * multiplier die and adds it to the result, so the steps become step die x (N - 1).
 * The wrapped dice are not changed and do not know they are wrapped.
 *
 * @author Waseem Abu Fanna (Zebra) – Iteration 2, US-5 (FR-15, FR-16)
 */
public abstract class DiceDecorator implements DiceSet {

    private final DiceSet inner;
    private final Die multiplierDie;

    /**
     * @param inner         the dice this decorator wraps
     * @param multiplierDie the die this decorator adds; a test can pass a die with fixed values
     */
    protected DiceDecorator(DiceSet inner, Die multiplierDie) {
        if (inner == null || multiplierDie == null) {
            throw new IllegalArgumentException("A decorator needs dice to wrap and a multiplier die");
        }
        this.inner = inner;
        this.multiplierDie = multiplierDie;
    }

    /** @return number of faces of the multiplier die this decorator adds: its results are 1 to faces */
    public abstract int faces();

    /** Throws the wrapped dice, then the multiplier die of this decorator (each once). */
    @Override
    public final DiceRoll roll() {
        DiceRoll base = inner.roll();
        int n = multiplierDie.roll();
        if (n < 1 || n > faces()) {
            throw new IllegalStateException("Multiplier die with " + faces() + " faces showed " + n);
        }
        return base.withMultiplierDie(n);
    }

    /** The step die of the wrapped dice: a decorator only adds its own die. */
    @Override
    public final Die stepDie() {
        return inner.stepDie();
    }

    /** @return the dice this decorator wraps */
    public DiceSet getInner() {
        return inner;
    }
}
