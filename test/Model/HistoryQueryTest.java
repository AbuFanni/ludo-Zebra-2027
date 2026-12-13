package Model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.TimeZone;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * בדיקות יחידה ב-JUnit 5 לסינון ולמיון של ההיסטוריה ({@link HistoryQuery}, {@link HistoryColumn}, FR-58, FR-59)
 * ולקריאת הקובץ עם שורות פגומות ({@link HistoryRepository#load()}, FR-60): JU-H01 עד JU-H17.
 *
 * @author Nimer Ziad (Zebra) – Iteration 3, US-10
 */
class HistoryQueryTest {

    @TempDir
    Path dir;

    private static GameRecord rec(int id, String level, String time, String duration, String... names) {
        return new GameRecord(id, level, time, Arrays.asList(names), duration);
    }

    /** 5 משחקים, לפי הסדר בקובץ. */
    private static List<GameRecord> sample() {
        return Arrays.asList(
                rec(1, "hard", "30/10/2026;20:00:00", "01:05:00", "Mor", "Noy", "Safa", "Muhammed"),
                rec(2, "easy", "01/11/2026;09:00:05", "00:12:30", "nour", "Wasim"),
                rec(3, "medium", "15/10/2026;10:00:00", "00:40:00", "Ali", "bob", "Carl"),
                rec(4, "easy", "02/11/2026;08:00:00", "00:09:59", "Zed", "Amir"),
                rec(5, "medium", "02/11/2026;12:00:00", "00:10:00", "Bob", "Dana"));
    }

    private static List<Integer> ids(List<GameRecord> rows) {
        List<Integer> out = new ArrayList<Integer>();
        for (GameRecord r : rows) {
            out.add(r.getGameId());
        }
        return out;
    }

    @Test
    @DisplayName("JU-H01 FR-58: default is all levels, newest game first")
    void defaultIsAllLevelsNewestFirst() {
        assertEquals(Arrays.asList(5, 4, 3, 2, 1), ids(HistoryQuery.DEFAULT.apply(sample())));
    }

    @Test
    @DisplayName("JU-H02 FR-59: the level filter shows only that level")
    void filterByLevel() {
        assertEquals(Arrays.asList(5, 3), ids(HistoryQuery.DEFAULT.withLevel(Difficulty.MEDIUM).apply(sample())));
        assertEquals(Arrays.asList(4, 2), ids(HistoryQuery.DEFAULT.withLevel(Difficulty.EASY).apply(sample())));
        assertEquals(Arrays.asList(5, 4, 3, 2, 1), ids(HistoryQuery.DEFAULT.withLevel(Difficulty.HARD).withLevel(null).apply(sample())));
    }

    @Test
    @DisplayName("JU-H03 FR-59: a level with no games gives an empty list, no error")
    void levelWithNoGames() {
        List<GameRecord> onlyEasy = Arrays.asList(sample().get(1), sample().get(3));
        assertTrue(HistoryQuery.DEFAULT.withLevel(Difficulty.HARD).apply(onlyEasy).isEmpty());
        assertTrue(HistoryQuery.DEFAULT.apply(new ArrayList<GameRecord>()).isEmpty());
    }

    @Test
    @DisplayName("JU-H04 FR-59: a new column sorts ascending, a second click reverses it")
    void clickTogglesDirection() {
        HistoryQuery q = HistoryQuery.DEFAULT.sortBy(HistoryColumn.DURATION);
        assertSame(HistoryColumn.DURATION, q.getColumn());
        assertTrue(q.isAscending());
        assertFalse(q.sortBy(HistoryColumn.DURATION).isAscending());
        assertTrue(q.sortBy(HistoryColumn.DURATION).sortBy(HistoryColumn.DURATION).isAscending());
        // לחיצה על מס' כשהמסך כבר ממוין לפי מס' מהחדש לישן: עכשיו מהישן לחדש
        assertEquals(Arrays.asList(1, 2, 3, 4, 5), ids(HistoryQuery.DEFAULT.sortBy(HistoryColumn.GAME_ID).apply(sample())));
    }

    @Test
    @DisplayName("JU-H05 FR-59: sorting keeps the filter, and changing the level keeps the sort")
    void filterAndSortTogether() {
        HistoryQuery q = HistoryQuery.DEFAULT.withLevel(Difficulty.EASY).sortBy(HistoryColumn.DURATION);
        assertEquals(Difficulty.EASY, q.getLevel());
        assertEquals(Arrays.asList(4, 2), ids(q.apply(sample())));
        HistoryQuery all = q.withLevel(null);
        assertSame(HistoryColumn.DURATION, all.getColumn());
        assertEquals(Arrays.asList(4, 5, 2, 3, 1), ids(all.apply(sample())));
    }

    @Test
    @DisplayName("JU-H06 FR-59: date sorts by time, not by text (01/11 after 30/10)")
    void timestampSortsByTime() {
        List<GameRecord> rows = HistoryQuery.DEFAULT.sortBy(HistoryColumn.TIMESTAMP).apply(sample());
        assertEquals(Arrays.asList(3, 1, 2, 4, 5), ids(rows));
    }

    @Test
    @DisplayName("JU-H07 FR-59: duration sorts by seconds, also above 99 hours")
    void durationSortsBySeconds() {
        List<GameRecord> rows = Arrays.asList(
                rec(1, "easy", "01/11/2026;09:00:00", "100:00:00", "a", "b"),
                rec(2, "easy", "01/11/2026;09:00:00", "99:59:59", "a", "b"),
                rec(3, "easy", "01/11/2026;09:00:00", "00:00:59", "a", "b"));
        assertEquals(Arrays.asList(3, 2, 1), ids(HistoryQuery.DEFAULT.sortBy(HistoryColumn.DURATION).apply(rows)));
        assertEquals(360000L, HistoryColumn.seconds("100:00:00"));
    }

    @Test
    @DisplayName("JU-H08 FR-59: level sorts easy, medium, hard; ties keep the newest first")
    void difficultyOrderAndTies() {
        List<GameRecord> rows = HistoryQuery.DEFAULT.sortBy(HistoryColumn.DIFFICULTY).apply(sample());
        assertEquals(Arrays.asList(4, 2, 5, 3, 1), ids(rows));
        List<GameRecord> down = HistoryQuery.DEFAULT.sortBy(HistoryColumn.DIFFICULTY).sortBy(HistoryColumn.DIFFICULTY).apply(sample());
        assertEquals(Arrays.asList(1, 5, 3, 4, 2), ids(down));
    }

    @Test
    @DisplayName("JU-H09 FR-59: names A-Z ignoring case, an empty place always last")
    void namesAndEmptyPlaces() {
        HistoryQuery byFirst = HistoryQuery.DEFAULT.sortBy(HistoryColumn.PLACE_1);
        assertEquals(Arrays.asList(3, 5, 1, 2, 4), ids(byFirst.apply(sample())));
        HistoryQuery byThird = HistoryQuery.DEFAULT.sortBy(HistoryColumn.PLACE_3);
        assertEquals(Arrays.asList(3, 1, 5, 4, 2), ids(byThird.apply(sample())));
        // גם בסדר יורד, המשחקים בלי מקום 3 נשארים בסוף
        assertEquals(Arrays.asList(1, 3, 5, 4, 2), ids(byThird.sortBy(HistoryColumn.PLACE_3).apply(sample())));
    }

    @Test
    @DisplayName("JU-H10 FR-59: filtering and sorting do not change the list read from the file")
    void inputListUnchanged() {
        List<GameRecord> rows = new ArrayList<GameRecord>(sample());
        HistoryQuery.DEFAULT.withLevel(Difficulty.EASY).sortBy(HistoryColumn.PLACE_2).apply(rows);
        assertEquals(Arrays.asList(1, 2, 3, 4, 5), ids(rows));
    }

    @Test
    @DisplayName("JU-H11 FR-60: a missing file is an empty history with no damaged rows")
    void missingFileIsEmpty() throws Exception {
        HistoryLoadResult r = new HistoryRepository(dir.resolve("none.csv").toFile()).load();
        assertTrue(r.getRecords().isEmpty());
        assertFalse(r.hasSkippedLines());
        assertEquals("", r.getSkippedMessage());
        assertEquals("אין משחקים שמורים", HistoryLoadResult.NO_GAMES);
    }

    @Test
    @DisplayName("JU-H12 FR-60: damaged rows are skipped by their line number, good rows stay")
    void damagedLinesSkipped() throws Exception {
        File f = dir.resolve("history.csv").toFile();
        Files.write(f.toPath(), Arrays.asList(
                HistoryRepository.HEADER,                                   // 1
                "1,hard,19/10/2026;12:01:00,Mor,Noy,Safa,Muhammed,01:05:00", // 2 תקינה
                "x,easy,19/10/2026;12:01:00,a,b,,,00:10:00",                 // 3 מספר לא מספר
                "3,expert,19/10/2026;12:01:00,a,b,,,00:10:00",               // 4 רמה לא מוכרת
                "",                                                         // 5 ריקה: לא נחשבת פגומה
                "4,easy,31/02/2026;12:01:00,a,b,,,00:10:00",                 // 6 תאריך שלא קיים
                "5,easy,19/10/2026;12:01:00,a,b,,00:10:00",                  // 7 רק 7 שדות
                "6,easy,19/10/2026;12:01:00,a,,,,00:10:00",                  // 8 שחקן אחד
                "7,easy,19/10/2026;12:01:00,a,b,,,10 min",                   // 9 משך לא בפורמט
                "8,medium,20/10/2026;09:00:05,נור,וסים,,,00:12:30"),          // 10 תקינה
                StandardCharsets.UTF_8);
        HistoryLoadResult r = new HistoryRepository(f).load();
        assertEquals(Arrays.asList(1, 8), ids(r.getRecords()));
        assertEquals(Arrays.asList(3, 4, 6, 7, 8, 9), r.getSkippedLines());
        assertEquals("שורות 3, 4, 6, 7, 8, 9 בקובץ פגומות ולא מוצגות", r.getSkippedMessage());
    }

    @Test
    @DisplayName("JU-H13 FR-60: one damaged row gives the singular message; loadAll returns only good rows")
    void oneDamagedLine() throws Exception {
        File f = dir.resolve("history.csv").toFile();
        Files.write(f.toPath(), Arrays.asList(HistoryRepository.HEADER,
                "1,easy,19/10/2026;12:01:00,a,b,,,00:10:00",
                "2,easy,19/10/2026;12:01:00,a,b,c,d,e,00:10:00"), StandardCharsets.UTF_8);
        HistoryRepository repo = new HistoryRepository(f);
        assertEquals("שורה 3 בקובץ פגומה ולא מוצגת", repo.load().getSkippedMessage());
        assertEquals(1, repo.loadAll().size());
        assertEquals(3, repo.nextGameId()); // מספר 2 תפוס, גם אם השורה שלו פגומה
    }

    @Test
    @DisplayName("JU-H14 FR-55: a saved game reads back as a good row, Hebrew names and empty places too")
    void savedRowReadsBack() throws Exception {
        File f = dir.resolve("history.csv").toFile();
        HistoryRepository repo = new HistoryRepository(f);
        repo.append(rec(1, "medium", "20/10/2026;09:00:05", "00:12:30", "נור", "וסים"));
        HistoryLoadResult r = repo.load();
        assertFalse(r.hasSkippedLines());
        GameRecord back = r.getRecords().get(0);
        assertEquals("medium", back.getDifficulty());
        assertEquals("וסים", back.getPlace(2));
        assertEquals("", back.getPlace(4));
    }

    @Test
    @DisplayName("JU-H15 FR-60: row check edges - game number and time limits")
    void parseLineEdges() {
        assertNull(HistoryRepository.parseLine("0,easy,19/10/2026;12:01:00,a,b,,,00:10:00"));
        assertNull(HistoryRepository.parseLine("-2,easy,19/10/2026;12:01:00,a,b,,,00:10:00"));
        assertNull(HistoryRepository.parseLine("1,easy,19/10/2026;24:01:00,a,b,,,00:10:00"));
        assertNull(HistoryRepository.parseLine("1,easy,19/10/2026;12:01:00,a,b,,,00:60:00"));
        assertEquals(1, HistoryRepository.parseLine(" 1 , EASY ,19/10/2026;23:59:59, a , b ,,,00:00:00").getGameId());
    }

    @Test
    @DisplayName("JU-H16 FR-55, FR-60: a damaged row keeps its game number, so the next game never repeats it")
    void damagedRowKeepsItsNumber() throws Exception {
        File f = dir.resolve("history.csv").toFile();
        HistoryRepository repo = new HistoryRepository(f);
        String good = "4,easy,19/10/2026;12:01:00,a,b,,,00:10:00";
        String[] damaged = {
                "5,easy,31/02/2026;12:01:00,a,b,,,00:10:00", // תאריך שלא קיים
                "5,easy,19/10/2026;12:01:00,a,,,,00:10:00",  // שחקן אחד
                " 5 ,easy",                                  // שורה שנקטעה
        };
        for (String row : damaged) {
            Files.write(f.toPath(), Arrays.asList(HistoryRepository.HEADER, good, row), StandardCharsets.UTF_8);
            assertEquals(Arrays.asList(4), ids(repo.loadAll()), row);
            assertEquals(6, repo.nextGameId(), row);
        }
        // שורה פגומה בלי מספר משחק לא משפיעה על המספר הבא
        Files.write(f.toPath(), Arrays.asList(HistoryRepository.HEADER, good, "abc", "-9,easy", "x7,easy"),
                StandardCharsets.UTF_8);
        assertEquals(5, repo.nextGameId());
    }

    @Test
    @DisplayName("JU-H17 FR-60: the date check does not depend on the time zone of the computer")
    void dateCheckIgnoresTimeZone() {
        TimeZone before = TimeZone.getDefault();
        try {
            for (String zone : new String[] {"Asia/Jerusalem", "America/New_York", "UTC"}) {
                TimeZone.setDefault(TimeZone.getTimeZone(zone));
                // השעה שהשעון מדלג עליה במעבר לשעון קיץ, בישראל ובניו יורק
                for (String time : new String[] {"27/03/2026;02:30:00", "08/03/2026;02:30:00"}) {
                    assertNotNull(HistoryRepository.parseLine("1,easy," + time + ",a,b,,,00:10:00"), zone + " " + time);
                }
                assertNull(HistoryRepository.parseLine("1,easy,31/02/2026;12:00:00,a,b,,,00:10:00"), zone);
            }
        } finally {
            TimeZone.setDefault(before);
        }
    }
}
