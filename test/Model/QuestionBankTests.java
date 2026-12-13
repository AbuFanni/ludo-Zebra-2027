package Model;

import static Model.ModelTests.check;
import static Model.ModelTests.checkEq;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Tests of the question bank of the wizard (US-11, FR-69–FR-73): T12.01–T12.15.
 * Every test works on its own temporary database that starts with 30 questions: the first 10 of
 * each level of the initial bank. Each level is then exactly at the minimum of FR-72, however many
 * questions the initial bank has.
 *
 * @author Waseem Abu Fanna (Zebra) – Iteration 3, US-11 (FR-69–FR-73)
 */
final class QuestionBankTests {

    private static final List<String> ANSWERS = Arrays.asList("one", "two", "three", "four");

    private QuestionBankTests() {
    }

    static void runAll() {
        ModelTests.run("T12.01 FR-69 FR-73 a new question gets a new id, goes last and is saved", QuestionBankTests::addSaves);
        ModelTests.run("T12.02 FR-71 empty question text is refused and named", QuestionBankTests::emptyText);
        ModelTests.run("T12.03 FR-71 an empty answer is refused and its number is named", QuestionBankTests::emptyAnswer);
        ModelTests.run("T12.04 FR-71 two equal answers are refused", QuestionBankTests::equalAnswers);
        ModelTests.run("T12.05 FR-71 no correct answer is refused", QuestionBankTests::noCorrectAnswer);
        ModelTests.run("T12.06 FR-69 no level is refused", QuestionBankTests::noLevel);
        ModelTests.run("T12.07 text or answer over the length limit is refused, the limit itself is accepted", QuestionBankTests::tooLong);
        ModelTests.run("T12.08 FR-71 a refused question changes nothing", QuestionBankTests::refusedChangesNothing);
        ModelTests.run("T12.09 FR-70 FR-73 edit changes every field, keeps id and place, and is saved", QuestionBankTests::editSaves);
        ModelTests.run("T12.10 FR-72 change of level: refused at 10 in the old level, allowed at 11", QuestionBankTests::levelChangeLimit);
        ModelTests.run("T12.11 FR-70 FR-73 delete removes the question and is saved", QuestionBankTests::deleteSaves);
        ModelTests.run("T12.12 FR-72 delete: refused at 10 in the level, allowed at 11", QuestionBankTests::deleteLimit);
        ModelTests.run("T12.13 FR-73 a save that fails leaves the bank as it was", QuestionBankTests::failedSave);
        ModelTests.run("T12.14 FR-70 edit or delete of a question that is not in the bank is refused", QuestionBankTests::unknownId);
        ModelTests.run("T12.15 FR-72 the delete check alone: refused at 10, allowed at 11, deletes nothing", QuestionBankTests::checkDeleteOnly);
    }

    // ------------------------------------------------------------------ helpers

    private static QuestionRepository newRepository() throws Exception {
        File dir = Files.createTempDirectory("zebra-bank").toFile();
        dir.deleteOnExit();
        QuestionRepository repository = new QuestionRepository(new File(dir, QuestionRepository.DEFAULT_FILE));
        repository.createIfMissing(tenPerLevel());
        return repository;
    }

    /** The first {@link QuestionBank#MIN_PER_LEVEL} questions of each level of the initial bank, in their order. */
    private static List<Question> tenPerLevel() {
        Map<QuestionLevel, Integer> taken = new EnumMap<QuestionLevel, Integer>(QuestionLevel.class);
        List<Question> out = new ArrayList<Question>();
        for (Question q : DefaultQuestions.all()) {
            int n = taken.containsKey(q.getLevel()) ? taken.get(q.getLevel()) : 0;
            if (n < QuestionBank.MIN_PER_LEVEL) {
                out.add(q);
                taken.put(q.getLevel(), n + 1);
            }
        }
        for (QuestionLevel level : QuestionLevel.values()) {
            if (!Integer.valueOf(QuestionBank.MIN_PER_LEVEL).equals(taken.get(level))) {
                throw new IllegalStateException("the initial bank has fewer than " + QuestionBank.MIN_PER_LEVEL
                        + " questions at level " + level);
            }
        }
        return out;
    }

    private static QuestionBank loaded(QuestionRepository repository) throws Exception {
        QuestionBank bank = new QuestionBank(repository);
        bank.load();
        return bank;
    }

    /** Runs a change that must be refused, and returns the message of the refusal. */
    private static String refused(String what, Change change) throws Exception {
        try {
            change.run();
        } catch (IllegalArgumentException e) {
            return e.getMessage();
        }
        throw new AssertionError(what + " must be refused");
    }

    interface Change {
        void run() throws Exception;
    }

    private static String chars(int n) {
        char[] c = new char[n];
        Arrays.fill(c, 'x');
        return new String(c);
    }

    private static Question firstOf(QuestionBank bank, QuestionLevel level) {
        for (Question q : bank.getAll()) {
            if (q.getLevel() == level) {
                return q;
            }
        }
        throw new AssertionError("no question at " + level);
    }

    // -------------------------------------------------------------------- tests

    private static void addSaves() throws Exception {
        QuestionRepository repository = newRepository();
        QuestionBank bank = loaded(repository);
        int maxId = 0;
        for (Question q : bank.getAll()) {
            maxId = Math.max(maxId, q.getId());
        }
        Question added = bank.add(QuestionLevel.MEDIUM, "  What is a sprint?  ", ANSWERS, 2);
        checkEq(maxId + 1, added.getId(), "new id");
        checkEq("What is a sprint?", added.getText(), "text without the spaces around it");
        checkEq(31, bank.getAll().size(), "questions in the bank");
        checkEq(11, bank.count(QuestionLevel.MEDIUM), "medium questions");
        checkEq(added.getId(), bank.getAll().get(30).getId(), "the new question is last");
        List<Question> saved = loaded(repository).getAll();
        checkEq(31, saved.size(), "questions in the database");
        checkEq("three", saved.get(30).getCorrectAnswer(), "correct answer in the database");
        checkEq(QuestionLevel.MEDIUM, saved.get(30).getLevel(), "level in the database");
    }

    private static void emptyText() throws Exception {
        QuestionBank bank = loaded(newRepository());
        String message = refused("empty text", () -> bank.add(QuestionLevel.EASY, "   ", ANSWERS, 0));
        check(message.contains("טקסט השאלה"), "message names the question text: " + message);
        refused("null text", () -> bank.add(QuestionLevel.EASY, null, ANSWERS, 0));
    }

    private static void emptyAnswer() throws Exception {
        QuestionBank bank = loaded(newRepository());
        String message = refused("empty answer 3",
                () -> bank.add(QuestionLevel.EASY, "Question?", Arrays.asList("one", "two", " ", "four"), 0));
        check(message.contains("תשובה 3"), "message names answer 3: " + message);
        refused("three answers", () -> bank.add(QuestionLevel.EASY, "Question?", Arrays.asList("one", "two", "three"), 0));
    }

    private static void equalAnswers() throws Exception {
        QuestionBank bank = loaded(newRepository());
        String message = refused("equal answers",
                () -> bank.add(QuestionLevel.HARD, "Question?", Arrays.asList("same", "two", "Same ", "four"), 0));
        check(message.contains("זהה"), "message says an answer repeats: " + message);
    }

    private static void noCorrectAnswer() throws Exception {
        QuestionBank bank = loaded(newRepository());
        String message = refused("no correct answer", () -> bank.add(QuestionLevel.EASY, "Question?", ANSWERS, -1));
        check(message.contains("נכונה"), "message asks for the correct answer: " + message);
        refused("correct answer 5", () -> bank.add(QuestionLevel.EASY, "Question?", ANSWERS, 4));
        // an empty field is reported before the missing choice
        String first = refused("empty text and no correct answer", () -> bank.add(QuestionLevel.EASY, "", ANSWERS, -1));
        check(first.contains("טקסט השאלה"), "empty text comes first: " + first);
    }

    private static void noLevel() throws Exception {
        QuestionBank bank = loaded(newRepository());
        String message = refused("no level", () -> bank.add(null, "Question?", ANSWERS, 0));
        check(message.contains("רמת"), "message asks for a level: " + message);
    }

    private static void tooLong() throws Exception {
        QuestionBank bank = loaded(newRepository());
        String longText = refused("text over the limit",
                () -> bank.add(QuestionLevel.EASY, chars(QuestionBank.MAX_TEXT + 1), ANSWERS, 0));
        check(longText.contains(String.valueOf(QuestionBank.MAX_TEXT)), "message gives the limit: " + longText);
        String longAnswer = refused("answer over the limit", () -> bank.add(QuestionLevel.EASY, "Question?",
                Arrays.asList("one", chars(QuestionBank.MAX_ANSWER + 1), "three", "four"), 0));
        check(longAnswer.contains("תשובה 2"), "message names answer 2: " + longAnswer);
        Question atLimit = bank.add(QuestionLevel.EASY, chars(QuestionBank.MAX_TEXT),
                Arrays.asList(chars(QuestionBank.MAX_ANSWER), "two", "three", "four"), 0);
        checkEq(QuestionBank.MAX_TEXT, atLimit.getText().length(), "text at the limit is accepted");
    }

    private static void refusedChangesNothing() throws Exception {
        QuestionRepository repository = newRepository();
        QuestionBank bank = loaded(repository);
        refused("empty text", () -> bank.add(QuestionLevel.EASY, "", ANSWERS, 0));
        Question first = bank.getAll().get(0);
        refused("edit with equal answers", () -> bank.update(first.getId(), first.getLevel(), "Changed?",
                Arrays.asList("a", "a", "c", "d"), 0));
        checkEq(30, bank.getAll().size(), "questions in the bank");
        checkEq(first.getText(), bank.getAll().get(0).getText(), "first question in the bank");
        List<Question> saved = loaded(repository).getAll();
        checkEq(30, saved.size(), "questions in the database");
        checkEq(first.getText(), saved.get(0).getText(), "first question in the database");
    }

    private static void editSaves() throws Exception {
        QuestionRepository repository = newRepository();
        QuestionBank bank = loaded(repository);
        bank.add(QuestionLevel.EASY, "Extra easy question?", ANSWERS, 0);
        Question old = firstOf(bank, QuestionLevel.EASY);
        int place = bank.getAll().indexOf(old);
        Question edited = bank.update(old.getId(), QuestionLevel.HARD, "New text?",
                Arrays.asList("w", "x", "y", "z"), 3);
        checkEq(old.getId(), edited.getId(), "id is kept");
        Question saved = loaded(repository).getAll().get(place);
        checkEq(old.getId(), saved.getId(), "place in the bank is kept");
        checkEq("New text?", saved.getText(), "text");
        checkEq(Arrays.asList("w", "x", "y", "z"), saved.getAnswers(), "answers");
        checkEq("z", saved.getCorrectAnswer(), "correct answer");
        checkEq(QuestionLevel.HARD, saved.getLevel(), "level");
        checkEq(3, saved.getSteps(), "steps of the new level");
        checkEq(31, bank.getAll().size(), "an edit adds no question");
    }

    private static void levelChangeLimit() throws Exception {
        QuestionBank bank = loaded(newRepository());
        Question easy = firstOf(bank, QuestionLevel.EASY);
        String message = refused("level change at 10", () -> bank.update(easy.getId(), QuestionLevel.MEDIUM,
                easy.getText(), easy.getAnswers(), easy.getCorrectIndex()));
        check(message.contains("10") && message.contains(QuestionLevel.EASY.getHebrewName()),
                "message names the level and the limit: " + message);
        checkEq(10, bank.count(QuestionLevel.EASY), "easy questions after the refusal");
        // the same level is not a change of level, so the text can still be edited at 10
        bank.update(easy.getId(), QuestionLevel.EASY, "Still easy?", easy.getAnswers(), easy.getCorrectIndex());
        checkEq(10, bank.count(QuestionLevel.EASY), "easy questions after an edit in the same level");
        bank.add(QuestionLevel.EASY, "Eleventh easy question?", ANSWERS, 0);
        bank.update(easy.getId(), QuestionLevel.MEDIUM, "Now medium?", easy.getAnswers(), easy.getCorrectIndex());
        checkEq(10, bank.count(QuestionLevel.EASY), "easy questions after the allowed change");
        checkEq(11, bank.count(QuestionLevel.MEDIUM), "medium questions after the allowed change");
    }

    private static void deleteSaves() throws Exception {
        QuestionRepository repository = newRepository();
        QuestionBank bank = loaded(repository);
        Question added = bank.add(QuestionLevel.HARD, "Extra hard question?", ANSWERS, 1);
        Question victim = firstOf(bank, QuestionLevel.HARD);
        bank.delete(victim.getId());
        checkEq(30, bank.getAll().size(), "questions in the bank");
        check(bank.find(victim.getId()) == null, "the deleted question is gone");
        QuestionBank again = loaded(repository);
        checkEq(30, again.getAll().size(), "questions in the database");
        check(again.find(victim.getId()) == null, "the deleted question is not in the database");
        check(again.find(added.getId()) != null, "the other questions stay");
    }

    private static void deleteLimit() throws Exception {
        QuestionBank bank = loaded(newRepository());
        Question hard = firstOf(bank, QuestionLevel.HARD);
        String message = refused("delete at 10", () -> bank.delete(hard.getId()));
        check(message.contains("10") && message.contains(QuestionLevel.HARD.getHebrewName()),
                "message names the level and the limit: " + message);
        checkEq(10, bank.count(QuestionLevel.HARD), "hard questions after the refusal");
        bank.add(QuestionLevel.HARD, "Eleventh hard question?", ANSWERS, 0);
        bank.delete(hard.getId());
        checkEq(10, bank.count(QuestionLevel.HARD), "hard questions after the allowed delete");
        refused("delete at 10 again", () -> bank.delete(firstOf(bank, QuestionLevel.HARD).getId()));
    }

    private static void failedSave() throws Exception {
        QuestionRepository real = newRepository();
        final boolean[] broken = {false};
        QuestionRepository repository = new QuestionRepository(real.getFile()) {
            @Override
            public void saveAll(List<Question> questions) throws IOException {
                if (broken[0]) {
                    throw new IOException("disk is full");
                }
                super.saveAll(questions);
            }
        };
        QuestionBank bank = loaded(repository);
        Question extra = bank.add(QuestionLevel.EASY, "Extra easy question?", ANSWERS, 0);
        broken[0] = true;
        Change[] changes = {
            () -> bank.add(QuestionLevel.EASY, "Not saved?", ANSWERS, 0),
            () -> bank.update(extra.getId(), QuestionLevel.EASY, "Not saved?", ANSWERS, 1),
            () -> bank.delete(extra.getId()),
        };
        for (int i = 0; i < changes.length; i++) {
            try {
                changes[i].run();
                throw new AssertionError("change " + i + " must fail when the save fails");
            } catch (IOException expected) {
                // the bank must stay as it was
            }
            checkEq(31, bank.getAll().size(), "questions in the bank after failed change " + i);
            checkEq("Extra easy question?", bank.find(extra.getId()).getText(), "text after failed change " + i);
        }
        checkEq(31, loaded(real).getAll().size(), "questions in the database");
    }

    private static void checkDeleteOnly() throws Exception {
        QuestionRepository repository = newRepository();
        QuestionBank bank = loaded(repository);
        Question medium = firstOf(bank, QuestionLevel.MEDIUM);
        String message = refused("check at 10", () -> bank.checkDelete(medium.getId()));
        check(message.contains("10"), "message gives the limit: " + message);
        bank.add(QuestionLevel.MEDIUM, "Eleventh medium question?", ANSWERS, 0);
        bank.checkDelete(medium.getId());
        checkEq(11, bank.count(QuestionLevel.MEDIUM), "the check alone deletes nothing");
        checkEq(31, loaded(repository).getAll().size(), "questions in the database");
        refused("check of id 999", () -> bank.checkDelete(999));
    }

    private static void unknownId() throws Exception {
        QuestionBank bank = loaded(newRepository());
        refused("edit of id 999", () -> bank.update(999, QuestionLevel.EASY, "Question?", ANSWERS, 0));
        refused("delete of id 999", () -> bank.delete(999));
        checkEq(30, bank.getAll().size(), "questions in the bank");
    }
}
