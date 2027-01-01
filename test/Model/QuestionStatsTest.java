package Model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestReporter;
import org.junit.jupiter.api.io.TempDir;

/**
 * בדיקות JUnit 5 לבונוס של מטלה 7, סטטיסטיקת שאלות: JU-N13 עד JU-N22.
 * <p>
 * החלק הראשון בודק את הכלל של {@link QuestionStat} (אחוז הצלחה והתאמה לרמה) על הגבולות שלו.
 * החלק השני בודק את הטבלה בבסיס הנתונים המוצפן: כל בדיקה מקבלת תיקייה זמנית משלה עם מאגר חדש.
 *
 * @author Nor Eldin Khatib (Zebra) – בונוס, מטלה 7
 */
class QuestionStatsTest {

    @TempDir
    Path dir;

    private QuestionRepository repo;

    @BeforeEach
    void setUp() throws Exception {
        repo = new QuestionRepository(dir.resolve(QuestionRepository.DEFAULT_FILE).toFile());
        repo.saveAll(DefaultQuestions.all());
    }

    // ---------------------------------------------------------------- הכלל

    @Test
    @DisplayName("JU-N13 success rate is rounded to a whole percent, and -1 before the first answer")
    void successRate(TestReporter log) {
        assertEquals(-1, QuestionStat.none(1).getSuccessRate());
        assertEquals(67, new QuestionStat(1, 3, 2).getSuccessRate());
        assertEquals(0, new QuestionStat(1, 4, 0).getSuccessRate());
        assertEquals(100, new QuestionStat(1, 4, 4).getSuccessRate());
        log.publishEntry("actual", "2 of 3 = " + new QuestionStat(1, 3, 2).getSuccessRate() + "%");
    }

    @Test
    @DisplayName("JU-N14 with fewer than 5 answers there is no verdict, even at 0% or 100%")
    void fewAnswers() {
        for (QuestionLevel level : QuestionLevel.values()) {
            assertEquals(QuestionStat.Verdict.FEW_ANSWERS, new QuestionStat(1, 4, 0).verdict(level));
            assertEquals(QuestionStat.Verdict.FEW_ANSWERS, new QuestionStat(1, 4, 4).verdict(level));
        }
        assertEquals(QuestionStat.Verdict.HARDER, new QuestionStat(1, 5, 0).verdict(QuestionLevel.EASY));
    }

    @Test
    @DisplayName("JU-N15 easy: 60% fits, 59% is harder than expected")
    void easyBoundary() {
        assertEquals(QuestionStat.Verdict.FITS, new QuestionStat(1, 100, 60).verdict(QuestionLevel.EASY));
        assertEquals(QuestionStat.Verdict.HARDER, new QuestionStat(1, 100, 59).verdict(QuestionLevel.EASY));
        assertEquals(QuestionStat.Verdict.FITS, new QuestionStat(1, 10, 10).verdict(QuestionLevel.EASY));
    }

    @Test
    @DisplayName("JU-N16 medium: 30% and 85% fit, 29% is harder and 86% is easier")
    void mediumBoundaries() {
        assertEquals(QuestionStat.Verdict.HARDER, new QuestionStat(1, 100, 29).verdict(QuestionLevel.MEDIUM));
        assertEquals(QuestionStat.Verdict.FITS, new QuestionStat(1, 100, 30).verdict(QuestionLevel.MEDIUM));
        assertEquals(QuestionStat.Verdict.FITS, new QuestionStat(1, 100, 85).verdict(QuestionLevel.MEDIUM));
        assertEquals(QuestionStat.Verdict.EASIER, new QuestionStat(1, 100, 86).verdict(QuestionLevel.MEDIUM));
    }

    @Test
    @DisplayName("JU-N17 hard: 60% fits, 61% is easier than expected")
    void hardBoundary() {
        assertEquals(QuestionStat.Verdict.FITS, new QuestionStat(1, 100, 60).verdict(QuestionLevel.HARD));
        assertEquals(QuestionStat.Verdict.EASIER, new QuestionStat(1, 100, 61).verdict(QuestionLevel.HARD));
        assertEquals(QuestionStat.Verdict.FITS, new QuestionStat(1, 10, 0).verdict(QuestionLevel.HARD));
    }

    @Test
    @DisplayName("JU-N18 a count with more right answers than questions asked is refused")
    void badCount() {
        assertThrows(IllegalArgumentException.class, () -> new QuestionStat(1, 2, 3));
        assertThrows(IllegalArgumentException.class, () -> new QuestionStat(1, -1, 0));
    }

    // ---------------------------------------------------------------- בסיס הנתונים

    @Test
    @DisplayName("JU-N19 answers add up, and are still there after the file is opened again")
    void recordAddsUp(TestReporter log) throws Exception {
        repo.recordAnswer(1, true);
        repo.recordAnswer(1, false);
        repo.recordAnswer(1, true);
        repo.recordAnswer(2, false);
        Map<Integer, QuestionStat> stats = new QuestionRepository(repo.getFile()).loadStats();
        assertEquals(3, stats.get(1).getAsked());
        assertEquals(2, stats.get(1).getCorrect());
        assertEquals(1, stats.get(2).getAsked());
        assertEquals(0, stats.get(2).getCorrect());
        assertFalse(stats.containsKey(3), "a question that was not asked has no row");
        log.publishEntry("actual", stats.get(1) + ", " + stats.get(2));
    }

    @Test
    @DisplayName("JU-N20 saving the bank in the wizard keeps the counts, and drops those of a deleted question")
    void saveKeepsCounts() throws Exception {
        repo.recordAnswer(1, true);
        repo.recordAnswer(2, true);
        List<Question> without2 = new ArrayList<Question>();
        for (Question q : repo.loadAll()) {
            if (q.getId() != 2) {
                without2.add(q);
            }
        }
        repo.saveAll(without2);
        Map<Integer, QuestionStat> stats = repo.loadStats();
        assertEquals(1, stats.get(1).getAsked());
        assertFalse(stats.containsKey(2), "the deleted question left no counts behind");
    }

    @Test
    @DisplayName("JU-N21 reset deletes the counts and leaves every question in the bank")
    void resetKeepsQuestions() throws Exception {
        int before = repo.loadAll().size();
        repo.recordAnswer(1, true);
        repo.resetStats();
        assertTrue(repo.loadStats().isEmpty());
        assertEquals(before, repo.loadAll().size());
    }

    @Test
    @DisplayName("JU-N22 an old file with no statistics table reads as no counts, and a missing file is refused")
    void oldAndMissingFiles() throws Exception {
        try (Connection c = repo.connect(false); Statement s = c.createStatement()) {
            s.execute("DROP TABLE " + QuestionRepository.STATS_TABLE); // כמו קובץ מאיטרציה 3
        }
        assertTrue(repo.loadStats().isEmpty());
        repo.recordAnswer(5, false); // הטבלה נוצרת בתשובה הראשונה
        assertEquals(1, repo.loadStats().get(5).getAsked());

        QuestionRepository missing = new QuestionRepository(new File(dir.toFile(), "none.mv.db"));
        assertThrows(IOException.class, () -> missing.recordAnswer(1, true));
        assertFalse(missing.exists(), "recording an answer does not create an empty bank");
    }
}
