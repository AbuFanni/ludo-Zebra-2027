package Model;

import static Model.ModelTests.check;
import static Model.ModelTests.checkEq;

import java.util.Random;

/**
 * Tests for the multiplier rule (FR-16) and for the dice each level throws (FR-15):
 * {@link DiceRoll}, and the Decorator classes {@link DiceSet}, {@link PlainDice},
 * {@link BoostDecorator} and {@link UltraBoostDecorator}.
 * <p>
 * Each test name starts with the FR it checks. The tests run with the other model tests
 * ({@link ModelTests}) through build.sh / build.bat.
 *
 * @author Waseem Abu Fanna (Zebra) – Iteration 2, US-5 (FR-15, FR-16)
 */
final class MultiplierRuleTests {

    private MultiplierRuleTests() {
    }

    static void runAll() {
        ModelTests.run("FR-16 steps are the step die times (N - 1), for every pair of results", MultiplierRuleTests::stepsFormula);
        ModelTests.run("FR-16 multiplier die 1 gives multiplier 0: no steps, the piece does not move", MultiplierRuleTests::zeroMultiplier);
        ModelTests.run("FR-15 easy level: only the step die is thrown, and the steps are its value", MultiplierRuleTests::easyStepOnly);
        ModelTests.run("FR-15 medium level throws a Boost die (1 to 3), hard level an UltraBoost die (1 to 6)", MultiplierRuleTests::diceOfEachLevel);
        ModelTests.run("FR-15 one roll throws each die exactly once", MultiplierRuleTests::eachDieOnce);
        ModelTests.run("FR-17 FR-18 a 6 is read from the step die only, whatever the multiplier die shows", MultiplierRuleTests::sixIsStepDieOnly);
        ModelTests.run("FR-16 a roll with impossible values is refused", MultiplierRuleTests::badValuesRefused);
        ModelTests.run("FR-15 Decorator: wrapping adds a multiplier die and leaves the wrapped dice unchanged", MultiplierRuleTests::decoratorAddsOnly);
        ModelTests.run("FR-15 Decorator: an UltraBoost die can be added to the plain dice of any level", MultiplierRuleTests::ultraBoostOnAnyLevel);
        ModelTests.run("FR-15 Decorator: a second multiplier die on the same roll is refused", MultiplierRuleTests::oneMultiplierOnly);
        ModelTests.run("FR-15 Decorator: Boost accepts only 1 to 3 from its die, UltraBoost only 1 to 6", MultiplierRuleTests::dieRangeOfEachDecorator);
    }

    /** A die that gives the same value every time, and counts how often it was thrown. */
    private static final class FixedDie implements Die {
        private final int value;
        private int throwsCount;

        FixedDie(int value) {
            this.value = value;
        }

        @Override
        public int roll() {
            throwsCount++;
            return value;
        }
    }

    private static void stepsFormula() {
        for (int step = 1; step <= 6; step++) {
            for (int n = 1; n <= 6; n++) {
                DiceRoll roll = DiceRoll.withMultiplier(step, n);
                checkEq(step * (n - 1), roll.getSteps(), "step " + step + ", multiplier die " + n);
                checkEq(n - 1, roll.getMultiplier(), "multiplier for die " + n);
                checkEq(step, roll.getStep(), "step die kept");
                checkEq(n, roll.getMultiplierDie(), "multiplier die kept");
            }
        }
    }

    private static void zeroMultiplier() {
        for (int step = 1; step <= 6; step++) {
            DiceRoll zero = DiceRoll.withMultiplier(step, 1);
            check(zero.isZero(), "step " + step + " with multiplier die 1 is a zero roll");
            checkEq(0, zero.getSteps(), "step " + step + " with multiplier die 1");
            for (int n = 2; n <= 6; n++) {
                check(!DiceRoll.withMultiplier(step, n).isZero(), "multiplier die " + n + " is not a zero roll");
            }
            check(!DiceRoll.stepOnly(step).isZero(), "a step-only roll is never a zero roll");
        }
    }

    private static void easyStepOnly() {
        for (int step = 1; step <= 6; step++) {
            DiceRoll roll = DiceRoll.stepOnly(step);
            check(!roll.hasMultiplierDie(), "no multiplier die");
            checkEq(step, roll.getSteps(), "steps of a step-only roll " + step);
        }
        DiceSet easy = DiceSet.forLevel(Difficulty.EASY, new Random(1));
        check(easy instanceof PlainDice, "easy level uses the plain dice");
        for (int i = 0; i < 600; i++) {
            DiceRoll roll = easy.roll();
            check(!roll.hasMultiplierDie(), "easy roll has no multiplier die");
            checkEq(roll.getStep(), roll.getSteps(), "easy roll: steps are the step die");
        }
    }

    private static void diceOfEachLevel() {
        checkEq(0, Difficulty.EASY.getMultiplierFaces(), "easy: no multiplier die");
        checkEq(3, Difficulty.MEDIUM.getMultiplierFaces(), "medium: Boost die, 3 faces");
        checkEq(6, Difficulty.HARD.getMultiplierFaces(), "hard: UltraBoost die, 6 faces");
        check(DiceSet.forLevel(Difficulty.MEDIUM, new Random(1)) instanceof BoostDecorator,
                "medium level wraps the plain dice with a Boost decorator");
        check(DiceSet.forLevel(Difficulty.HARD, new Random(1)) instanceof UltraBoostDecorator,
                "hard level wraps the plain dice with an UltraBoost decorator");
        for (Difficulty level : new Difficulty[]{Difficulty.MEDIUM, Difficulty.HARD}) {
            int faces = level.getMultiplierFaces();
            DiceSet dice = DiceSet.forLevel(level, new Random(7));
            check(((DiceDecorator) dice).getInner() instanceof PlainDice, level.name() + ": the plain dice are inside");
            boolean[] seenStep = new boolean[7];
            boolean[] seenMultiplier = new boolean[faces + 1];
            for (int i = 0; i < 6000; i++) {
                DiceRoll roll = dice.roll();
                check(roll.hasMultiplierDie(), level.name() + ": the multiplier die was thrown");
                int n = roll.getMultiplierDie();
                check(n >= 1 && n <= faces, level.name() + ": multiplier die showed " + n);
                seenStep[roll.getStep()] = true;
                seenMultiplier[n] = true;
            }
            for (int face = 1; face <= 6; face++) {
                check(seenStep[face], level.name() + ": step die never showed " + face);
            }
            for (int face = 1; face <= faces; face++) {
                check(seenMultiplier[face], level.name() + ": multiplier die never showed " + face);
            }
        }
    }

    private static void eachDieOnce() {
        FixedDie step = new FixedDie(4);
        FixedDie multiplier = new FixedDie(3);
        DiceSet dice = new BoostDecorator(new PlainDice(step), multiplier);
        DiceRoll roll = dice.roll();
        checkEq(1, step.throwsCount, "step die thrown once");
        checkEq(1, multiplier.throwsCount, "multiplier die thrown once");
        checkEq(8, roll.getSteps(), "4 x (3 - 1)");
        dice.roll();
        checkEq(2, step.throwsCount, "second roll throws the step die again");
        checkEq(2, multiplier.throwsCount, "second roll throws the multiplier die again");

        FixedDie alone = new FixedDie(5);
        DiceRoll single = new PlainDice(alone).roll();
        checkEq(1, alone.throwsCount, "step die thrown once when it is alone");
        checkEq(5, single.getSteps(), "step die alone");
    }

    private static void sixIsStepDieOnly() {
        for (int n = 1; n <= 6; n++) {
            check(DiceRoll.withMultiplier(6, n).isSix(), "step die 6 with multiplier die " + n + " is a 6");
        }
        check(DiceRoll.withMultiplier(6, 1).isZero() && DiceRoll.withMultiplier(6, 1).isSix(),
                "a 6 with multiplier 0 is still a 6");
        check(DiceRoll.stepOnly(6).isSix(), "a 6 on the step die alone");
        // 6 steps that do not come from a 6 on the step die
        check(!DiceRoll.withMultiplier(3, 3).isSix(), "3 x 2 = 6 steps is not a 6");
        check(!DiceRoll.withMultiplier(2, 4).isSix(), "2 x 3 = 6 steps is not a 6");
        check(!DiceRoll.withMultiplier(1, 6).isSix(), "multiplier die 6 is not a 6 of the step die");
        for (int step = 1; step <= 5; step++) {
            check(!DiceRoll.stepOnly(step).isSix(), step + " is not a 6");
        }
    }

    private static void badValuesRefused() {
        DieAndTurnTests.expectThrows(IllegalArgumentException.class, () -> DiceRoll.stepOnly(0), "step die 0");
        DieAndTurnTests.expectThrows(IllegalArgumentException.class, () -> DiceRoll.stepOnly(7), "step die 7");
        DieAndTurnTests.expectThrows(IllegalArgumentException.class, () -> DiceRoll.withMultiplier(3, 0), "multiplier die 0");
        DieAndTurnTests.expectThrows(IllegalArgumentException.class, () -> DiceRoll.withMultiplier(3, -1), "multiplier die -1");
        DieAndTurnTests.expectThrows(IllegalArgumentException.class, () -> new PlainDice(null), "no step die");
        DieAndTurnTests.expectThrows(IllegalArgumentException.class,
                () -> new BoostDecorator(null, new FixedDie(2)), "a decorator with nothing to wrap");
        DieAndTurnTests.expectThrows(IllegalArgumentException.class,
                () -> new BoostDecorator(new PlainDice(new FixedDie(2)), null), "a decorator with no multiplier die");
    }

    // ------------------------------------------------------------- Decorator

    private static void decoratorAddsOnly() {
        for (int step = 1; step <= 6; step++) {
            PlainDice plain = new PlainDice(new FixedDie(step));
            DiceSet boosted = new BoostDecorator(plain, new FixedDie(3));
            DiceRoll wrapped = boosted.roll();
            checkEq(step, wrapped.getStep(), "the step die passes through the decorator");
            checkEq(3, wrapped.getMultiplierDie(), "the decorator added its die");
            checkEq(step * 2, wrapped.getSteps(), step + " x (3 - 1)");
            // the wrapped dice still work alone, exactly as before
            DiceRoll alone = plain.roll();
            check(!alone.hasMultiplierDie(), "the plain dice were not changed by the wrapping");
            checkEq(step, alone.getSteps(), "plain dice still give the step die");
        }
    }

    private static void ultraBoostOnAnyLevel() {
        // FR-51: the UltraBoost surprise throws the step die with an UltraBoost die, also on medium
        for (int n = 1; n <= 6; n++) {
            DiceSet special = new UltraBoostDecorator(new PlainDice(new FixedDie(6)), new FixedDie(n));
            DiceRoll roll = special.roll();
            checkEq(6 * (n - 1), roll.getSteps(), "6 x (" + n + " - 1)");
            check(roll.isSix(), "the step die 6 is still seen through the decorator");
        }
        DiceSet random = new UltraBoostDecorator(new PlainDice(new StepDie(new Random(3))), new UltraBoostDie(new Random(4)));
        boolean[] seen = new boolean[7];
        for (int i = 0; i < 6000; i++) {
            seen[random.roll().getMultiplierDie()] = true;
        }
        for (int face = 1; face <= 6; face++) {
            check(seen[face], "UltraBoost never showed " + face);
        }
    }

    private static void dieRangeOfEachDecorator() {
        checkEq(3, new BoostDecorator(new PlainDice(new FixedDie(1)), new FixedDie(1)).faces(), "Boost faces");
        checkEq(6, new UltraBoostDecorator(new PlainDice(new FixedDie(1)), new FixedDie(1)).faces(), "UltraBoost faces");
        for (int n = 1; n <= 3; n++) {
            checkEq(n, new BoostDecorator(new PlainDice(new FixedDie(2)), new FixedDie(n)).roll().getMultiplierDie(),
                    "Boost die " + n + " is accepted");
        }
        for (int bad : new int[]{0, 4, 6}) {
            DiceSet boost = new BoostDecorator(new PlainDice(new FixedDie(2)), new FixedDie(bad));
            DieAndTurnTests.expectThrows(IllegalStateException.class, boost::roll, "Boost die showing " + bad);
        }
        for (int bad : new int[]{0, 7}) {
            DiceSet ultra = new UltraBoostDecorator(new PlainDice(new FixedDie(2)), new FixedDie(bad));
            DieAndTurnTests.expectThrows(IllegalStateException.class, ultra::roll, "UltraBoost die showing " + bad);
        }
    }

    private static void oneMultiplierOnly() {
        DiceSet twice = new UltraBoostDecorator(
                new BoostDecorator(new PlainDice(new FixedDie(2)), new FixedDie(2)), new FixedDie(2));
        DieAndTurnTests.expectThrows(IllegalStateException.class, twice::roll, "two multiplier dice on one roll");
        DieAndTurnTests.expectThrows(IllegalStateException.class,
                () -> DiceRoll.withMultiplier(2, 2).withMultiplierDie(3), "adding a second multiplier die");
    }
}
