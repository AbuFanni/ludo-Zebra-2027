package Model;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * בדיקות יחידה ב-JUnit 5 לשמירה הבטוחה של ההיסטוריה ({@link HistoryRepository#append}, NFR-12)
 * ולשמירה מחדש אחרי כישלון (FR-57): JU-S01 עד JU-S08.
 * <p>
 * נפילה באמצע הכתיבה מדומה במחלקת בדיקה שכותבת חצי מהקובץ הזמני ואז זורקת שגיאה.
 *
 * @author Nimer Ziad (Zebra) – Iteration 3, US-10
 */
class HistorySaveTest {

    @TempDir
    Path dir;

    /** מאגר שהכתיבה שלו "נופלת" באמצע, כמה פעמים שצריך. */
    private static final class CrashingRepository extends HistoryRepository {
        int crashesLeft;

        CrashingRepository(File file, int crashes) {
            super(file);
            this.crashesLeft = crashes;
        }

        @Override
        void writeTemp(Path temp, byte[] content) throws IOException {
            if (crashesLeft > 0) {
                crashesLeft--;
                Files.write(temp, Arrays.copyOf(content, content.length / 2));
                throw new IOException("simulated crash while writing");
            }
            super.writeTemp(temp, content);
        }
    }

    private static GameRecord rec(int id) {
        return new GameRecord(id, "easy", "19/10/2026;12:01:00", Arrays.asList("Mor", "Noy"), "00:10:00");
    }

    private static List<Integer> ids(List<GameRecord> rows) {
        List<Integer> out = new ArrayList<Integer>();
        for (GameRecord r : rows) {
            out.add(r.getGameId());
        }
        return out;
    }

    @Test
    @DisplayName("JU-S01 NFR-12: a crash in the middle of writing leaves the saved rows exactly as they were")
    void crashKeepsOldRows() throws Exception {
        File f = dir.resolve("History-DataBase.csv").toFile();
        new HistoryRepository(f).append(rec(1));
        new HistoryRepository(f).append(rec(2));
        byte[] before = Files.readAllBytes(f.toPath());

        CrashingRepository repo = new CrashingRepository(f, 1);
        assertThrows(IOException.class, () -> repo.append(rec(3)));

        assertArrayEquals(before, Files.readAllBytes(f.toPath()));
        assertEquals(Arrays.asList(1, 2), ids(repo.load().getRecords()));
        assertFalse(repo.load().hasSkippedLines());
    }

    @Test
    @DisplayName("JU-S02 NFR-12: no temp file is left next to the history after a crash or a save")
    void noTempFileLeft() throws Exception {
        File f = dir.resolve("History-DataBase.csv").toFile();
        CrashingRepository repo = new CrashingRepository(f, 1);
        assertThrows(IOException.class, () -> repo.append(rec(1)));
        assertFalse(f.exists(), "a failed first save does not create a half file");
        repo.append(rec(1));
        String[] names = dir.toFile().list();
        assertEquals(Arrays.asList("History-DataBase.csv"), Arrays.asList(names));
    }

    @Test
    @DisplayName("JU-S03 FR-57: trying again after a failed save adds the game once, with the next number")
    void retrySavesOnce() throws Exception {
        File f = dir.resolve("History-DataBase.csv").toFile();
        new HistoryRepository(f).append(rec(1));
        CrashingRepository repo = new CrashingRepository(f, 2);
        assertThrows(IOException.class, () -> repo.append(rec(repo.nextGameId())));
        assertThrows(IOException.class, () -> repo.append(rec(repo.nextGameId())));
        repo.append(rec(repo.nextGameId()));
        assertEquals(Arrays.asList(1, 2), ids(repo.load().getRecords()));
    }

    @Test
    @DisplayName("JU-S04 FR-56: the first save creates the file with the template header and CRLF lines")
    void firstSaveWritesHeader() throws Exception {
        File f = dir.resolve("sub").resolve("History-DataBase.csv").toFile();
        new HistoryRepository(f).append(rec(1));
        String raw = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
        assertEquals(HistoryRepository.HEADER + "\r\n" + "1,easy,19/10/2026;12:01:00,Mor,Noy,,,00:10:00\r\n", raw);
    }

    @Test
    @DisplayName("JU-S05 NFR-12: existing bytes are kept as they are, including a BOM written by Excel")
    void existingBytesKept() throws Exception {
        File f = dir.resolve("History-DataBase.csv").toFile();
        byte[] old = ("﻿" + HistoryRepository.HEADER + "\r\n" + "7,hard,19/10/2026;12:01:00,a,b,c,d,01:00:00\r\n")
                .getBytes(StandardCharsets.UTF_8);
        Files.write(f.toPath(), old);
        HistoryRepository repo = new HistoryRepository(f);
        repo.append(rec(repo.nextGameId()));
        byte[] now = Files.readAllBytes(f.toPath());
        assertArrayEquals(old, Arrays.copyOf(now, old.length));
        assertEquals(Arrays.asList(7, 8), ids(repo.load().getRecords()));
    }

    @Test
    @DisplayName("JU-S06 a last line with no line break: the new row still starts on its own line")
    void unfinishedLastLine() throws Exception {
        File f = dir.resolve("History-DataBase.csv").toFile();
        Files.write(f.toPath(), (HistoryRepository.HEADER + "\r\n" + "1,easy,19/10/2026;12:01:00,a,b,,,00:10:00")
                .getBytes(StandardCharsets.UTF_8));
        HistoryRepository repo = new HistoryRepository(f);
        repo.append(rec(2));
        HistoryLoadResult r = repo.load();
        assertEquals(Arrays.asList(1, 2), ids(r.getRecords()));
        assertFalse(r.hasSkippedLines());
    }

    @Test
    @DisplayName("JU-S07 FR-57: a save that cannot replace the file throws, and the message says what to do")
    void cannotReplaceFile() throws Exception {
        File target = dir.resolve("History-DataBase.csv").toFile();
        assertTrue(target.mkdir());
        Files.write(target.toPath().resolve("inside.txt"), new byte[]{1});
        HistoryRepository repo = new HistoryRepository(target);
        assertThrows(IOException.class, () -> repo.append(rec(1)));
        assertTrue(target.isDirectory());
        String msg = HistoryRepository.saveErrorMessage("History-DataBase.csv");
        assertTrue(msg.contains("History-DataBase.csv"));
        assertTrue(msg.contains("נסה שוב"));
    }

    @Test
    @DisplayName("JU-S08 FR-55: many games saved one after another are all kept, in order")
    void manySaves() throws Exception {
        File f = dir.resolve("History-DataBase.csv").toFile();
        HistoryRepository repo = new HistoryRepository(f);
        for (int i = 0; i < 12; i++) {
            repo.append(rec(repo.nextGameId()));
        }
        List<Integer> expected = new ArrayList<Integer>();
        for (int i = 1; i <= 12; i++) {
            expected.add(i);
        }
        assertEquals(expected, ids(repo.load().getRecords()));
        assertEquals(13, Files.readAllLines(f.toPath(), StandardCharsets.UTF_8).size());
    }
}
