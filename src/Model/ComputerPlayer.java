package Model;

import static Model.Texts.t;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * The choices of the computer in a game with one to three computers (Exercise 7, bonus): which piece to
 * move, how to answer a question, and which piece of an opponent to send back. It keeps nothing between its
 * choices, so one object can play for all the computers of a game. The computers do not play together: each
 * one treats all the other players the same.
 * <p>
 * It only chooses. The rules stay in {@link Game}: the computer rolls the same dice, gets the same list
 * of legal moves as a person, and never looks at a roll before it happens. How well it plays follows the
 * level of the game:
 * <ul>
 *   <li><b>Easy:</b> any legal move, at random ({@link RandomStrategy}).</li>
 *   <li><b>Medium:</b> the first that is possible: capture, bring a piece home, leave the castle;
 *       otherwise any move ({@link SimpleStrategy}).</li>
 *   <li><b>Hard:</b> looks one turn ahead, at everything the next player can roll
 *       ({@link ExpectiMaxStrategy}).</li>
 * </ul>
 * JU-M27 plays whole games and checks that a better level wins more.
 *
 * @author Mohamed Shini (Zebra) – Exercise 7
 */
public final class ComputerPlayer {

    /** The most computers in one game: with one person, all the four colours. */
    public static final int MAX_COMPUTERS = 3;
    /** The name of a computer that plays alone, on the screens and in the history file. */
    public static final String NAME = "המחשב";

    private final Difficulty level;
    private final Random random;
    private final MoveStrategy strategy;

    /**
     * @param level  the level of the game, which is also how well the computer plays
     * @param random the source of its random choices (fixed in the tests)
     */
    public ComputerPlayer(Difficulty level, Random random) {
        this.level = level;
        this.random = random;
        this.strategy = strategyFor(level, random);
    }

    private static MoveStrategy strategyFor(Difficulty level, Random random) {
        switch (level) {
            case EASY:
                return new RandomStrategy(random);
            case MEDIUM:
                return new SimpleStrategy(random);
            case HARD:
            default:
                return new ExpectiMaxStrategy();
        }
    }

    /** @return the names of the computers of one game: {@link #NAME}, or numbered names when there are more */
    public static List<String> names(int computers) {
        List<String> names = new ArrayList<String>();
        for (int i = 1; i <= computers; i++) {
            names.add(computers == 1 ? t(NAME) : t("מחשב {0}", i));
        }
        return names;
    }

    /**
     * @param game a game in the phase {@link GamePhase#MOVE}
     * @return one of {@link Game#getLegalMoves()}
     */
    public Move chooseMove(Game game) {
        if (game.getLegalMoves().isEmpty()) {
            throw new IllegalStateException("No legal move to choose from");
        }
        return strategy.chooseMove(game);
    }

    /**
     * The computer does not read the question. It is right by a fixed chance
     * ({@link #getCorrectAnswerPercent}); when it is wrong, it gives one of the three wrong answers.
     *
     * @return the index of the answer, 0 to 3
     */
    public int chooseAnswer(Question question) {
        int correct = question.getCorrectIndex();
        if (random.nextInt(100) < getCorrectAnswerPercent(question.getLevel())) {
            return correct;
        }
        int wrong = random.nextInt(Question.ANSWERS - 1);
        return wrong < correct ? wrong : wrong + 1;
    }

    /**
     * The chance of a right answer: lower when the question is harder, and higher in a hard game. The easy
     * game has no question squares, so there the computer is never asked.
     */
    public int getCorrectAnswerPercent(QuestionLevel question) {
        boolean hardGame = level == Difficulty.HARD;
        switch (question) {
            case EASY:
                return hardGame ? 100 : 80;
            case MEDIUM:
                return hardGame ? 90 : 70;
            case HARD:
            default:
                return hardGame ? 80 : 50;
        }
    }

    /**
     * The piece to send back in the surprise "move an opponent's piece" (FR-46): on the easy level any
     * of them, and on the others the one that is furthest ahead.
     *
     * @return the piece, or null if no opponent has a piece that can move back (FR-47)
     */
    public Pawn chooseTarget(SurpriseHandler surprises) {
        List<Pawn> all = new ArrayList<Pawn>();
        for (Player opponent : surprises.surpriseOpponents()) {
            all.addAll(surprises.surpriseTargets(opponent));
        }
        if (all.isEmpty()) {
            return null;
        }
        if (level == Difficulty.EASY) {
            return all.get(random.nextInt(all.size()));
        }
        Pawn first = all.get(0);
        for (Pawn p : all) {
            if (p.getPathIndex() > first.getPathIndex()) {
                first = p;
            }
        }
        return first;
    }
}
