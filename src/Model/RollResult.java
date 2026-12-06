package Model;

/**
 * תוצאה של הטלת קובייה בתור.
 */
public final class RollResult {

    private final Player player;
    private final DiceRoll dice;
    private final boolean cancelledThirdSix;
    private final boolean hasMoves;
    private final boolean rollAgain;

    RollResult(Player player, DiceRoll dice, boolean cancelledThirdSix, boolean hasMoves, boolean rollAgain) {
        this.player = player;
        this.dice = dice;
        this.cancelledThirdSix = cancelledThirdSix;
        this.hasMoves = hasMoves;
        this.rollAgain = rollAgain;
    }

    /** @return השחקן שהטיל */
    public Player getPlayer() {
        return player;
    }

    /** @return the result of the step die, 1 to 6 */
    public int getValue() {
        return dice.getStep();
    }

    /** @return every die that was thrown, and the number of steps (FR-15, FR-16) */
    public DiceRoll getDice() {
        return dice;
    }

    /** @return true if this was a third 6 in a row: it is cancelled and the turn passes (FR-18) */
    public boolean isCancelledThirdSix() {
        return cancelledThirdSix;
    }

    /**
     * @return true if the player has at least one legal move. If false and there is no extra roll,
     *         the turn has already passed (FR-19).
     */
    public boolean hasMoves() {
        return hasMoves;
    }

    /** @return true if there is no legal move but a 6 was rolled, so the player rolls again (FR-17) */
    public boolean isRollAgain() {
        return rollAgain;
    }
}
