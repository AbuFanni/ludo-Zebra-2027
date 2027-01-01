package Model;

import static Model.Texts.t;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The question bank as the admin edits it in the wizard (US-11): add, edit and delete, with the
 * rules of the bank.
 * <p>
 * Every change is checked first, then saved to the database at once, and only then kept here
 * (FR-73). A change that is refused or that cannot be saved leaves the bank as it was. A running
 * game is not touched: a game reads the questions when it starts, so a change applies from the
 * next game.
 * <p>
 * The rules:
 * <ul>
 * <li>a question needs a text, 4 different answers, one correct answer and a level (FR-69, FR-71);
 * the message of a refused question says what is missing;</li>
 * <li>a delete or a change of level is refused when it would leave a level with fewer than
 * {@value #MIN_PER_LEVEL} questions (FR-72).</li>
 * </ul>
 * The question itself is built by {@link QuestionFactory}, like every other question of the
 * system, so the wizard cannot put a damaged question into the bank.
 *
 * @author Waseem Abu Fanna (Zebra) – Iteration 3, US-11 (FR-69–FR-73)
 */
public final class QuestionBank {

    /** The smallest number of questions a level may have (FR-72). */
    public static final int MIN_PER_LEVEL = 10;

    /** Longest question text, in characters. Well inside the database column. */
    public static final int MAX_TEXT = 300;

    /** Longest answer, in characters. Well inside the database column. */
    public static final int MAX_ANSWER = 150;

    private final QuestionRepository repository;
    private List<Question> questions = new ArrayList<Question>();

    public QuestionBank(QuestionRepository repository) {
        this.repository = repository;
    }

    /**
     * Reads the bank from the database, in place of what was kept here.
     *
     * @return the questions, in the order of the bank
     * @throws QuestionFileException when the database is missing or damaged
     */
    public List<Question> load() throws QuestionFileException {
        questions = new ArrayList<Question>(repository.loadAll());
        return getAll();
    }

    /** @return the questions of the bank as last read or saved; the list cannot be changed */
    public List<Question> getAll() {
        return Collections.unmodifiableList(questions);
    }

    /** @return the number of questions of one level */
    public int count(QuestionLevel level) {
        int n = 0;
        for (Question q : questions) {
            if (q.getLevel() == level) {
                n++;
            }
        }
        return n;
    }

    /** @return the question with this id, or null when the bank has none */
    public Question find(int id) {
        for (Question q : questions) {
            if (q.getId() == id) {
                return q;
            }
        }
        return null;
    }

    /**
     * Adds a question at the end of the bank and saves (FR-69, FR-73).
     *
     * @param correctIndex index of the correct answer, 0 to 3; -1 when none was chosen
     * @return the new question, with its new id
     * @throws IllegalArgumentException when the question is refused; the message says what is
     *                                  missing (FR-71)
     * @throws IOException              when the bank cannot be saved; nothing is added
     */
    public Question add(QuestionLevel level, String text, List<String> answers, int correctIndex)
            throws IOException {
        Question created = build(nextId(), level, text, answers, correctIndex);
        List<Question> changed = new ArrayList<Question>(questions);
        changed.add(created);
        save(changed);
        return created;
    }

    /**
     * Replaces the fields of one question and saves (FR-70, FR-73). The question keeps its id and
     * its place in the bank.
     *
     * @throws IllegalArgumentException when the question is refused (FR-71), when its old level
     *                                  would be left with too few questions (FR-72), or when the
     *                                  bank has no question with this id
     * @throws IOException              when the bank cannot be saved; nothing is changed
     */
    public Question update(int id, QuestionLevel level, String text, List<String> answers, int correctIndex)
            throws IOException {
        int at = indexOf(id);
        Question old = questions.get(at);
        Question edited = build(id, level, text, answers, correctIndex);
        if (edited.getLevel() != old.getLevel() && count(old.getLevel()) - 1 < MIN_PER_LEVEL) {
            throw new IllegalArgumentException(t("אי אפשר לשנות את הרמה: ברמה {0} חייבות להישאר לפחות {1} שאלות.",
                    old.getLevel().getHebrewName(), MIN_PER_LEVEL));
        }
        List<Question> changed = new ArrayList<Question>(questions);
        changed.set(at, edited);
        save(changed);
        return edited;
    }

    /**
     * Deletes one question and saves (FR-70, FR-73). The caller asks the admin to confirm first.
     *
     * @throws IllegalArgumentException when the level would be left with too few questions
     *                                  (FR-72), or when the bank has no question with this id
     * @throws IOException              when the bank cannot be saved; nothing is deleted
     */
    public void delete(int id) throws IOException {
        checkDelete(id);
        List<Question> changed = new ArrayList<Question>(questions);
        changed.remove(indexOf(id));
        save(changed);
    }

    /**
     * Checks that a question may be deleted, without deleting it (FR-72). The wizard asks this
     * before it asks the admin to confirm, so a delete that cannot happen is not confirmed first.
     *
     * @throws IllegalArgumentException when the level would be left with too few questions, or
     *                                  when the bank has no question with this id
     */
    public void checkDelete(int id) {
        QuestionLevel level = questions.get(indexOf(id)).getLevel();
        if (count(level) - 1 < MIN_PER_LEVEL) {
            throw new IllegalArgumentException(t("אי אפשר למחוק: ברמה {0} חייבות להישאר לפחות {1} שאלות.",
                    level.getHebrewName(), MIN_PER_LEVEL));
        }
    }

    /** Checks what the admin typed, in the order of the form, and builds the question. */
    private static Question build(int id, QuestionLevel level, String text, List<String> answers, int correctIndex) {
        if (level == null) {
            throw new IllegalArgumentException(t("צריך לבחור רמת קושי."));
        }
        if (text != null && text.trim().length() > MAX_TEXT) {
            throw new IllegalArgumentException(t("טקסט השאלה ארוך מדי: עד {0} תווים.", MAX_TEXT));
        }
        if (answers != null) {
            for (int i = 0; i < answers.size(); i++) {
                String answer = answers.get(i);
                if (answer != null && answer.trim().length() > MAX_ANSWER) {
                    throw new IllegalArgumentException(t("תשובה {0} ארוכה מדי: עד {1} תווים.", i + 1, MAX_ANSWER));
                }
            }
        }
        // the factory checks empty fields and equal answers before it looks at the correct answer,
        // so a form with nothing chosen is told about the empty field first
        Question built;
        try {
            built = QuestionFactory.forLevel(level).create(id, text, answers, Math.max(correctIndex, 0));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(e.getMessage() + ".");
        }
        if (correctIndex < 0 || correctIndex >= Question.ANSWERS) {
            throw new IllegalArgumentException(t("צריך לסמן איזו תשובה נכונה."));
        }
        return built;
    }

    private void save(List<Question> changed) throws IOException {
        repository.saveAll(changed);
        questions = changed;
    }

    private int indexOf(int id) {
        for (int i = 0; i < questions.size(); i++) {
            if (questions.get(i).getId() == id) {
                return i;
            }
        }
        throw new IllegalArgumentException(t("השאלה כבר לא נמצאת במאגר."));
    }

    private int nextId() {
        int max = 0;
        for (Question q : questions) {
            max = Math.max(max, q.getId());
        }
        return max + 1;
    }
}
