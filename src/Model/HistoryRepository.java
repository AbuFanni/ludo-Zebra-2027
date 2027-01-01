package Model;

import static Model.Texts.t;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.TimeZone;

/**
 * שמירה וקריאה של היסטוריית המשחקים בקובץ CSV, לפי התבנית הקבועה של הקורס
 * (History-DataBase Tempalte - Game.csv). הכותרת והסדר של העמודות לא משתנים.
 * <p>
 * Repository: שאר המערכת לא יודעת איך הנתונים נשמרים, רק קוראת ל-{@link #save} ול-{@link #loadAll}.
 */
public class HistoryRepository {

    /** שורת הכותרת, כמו בתבנית של הקורס. */
    public static final String HEADER = "gameID,difficulty,timestamp(DD/MM/YYYY; HH:MM:SS),1st_place_name,"
            + "2nd_place_name,3rd_place_name,4rd_place_name,game_duration(HH:MM:SS)";

    /** שם הקובץ שנשמר ליד קובץ ההרצה. */
    public static final String DEFAULT_FILE = "History-DataBase.csv";

    private static final String NEWLINE = "\r\n";
    private final File file;

    public HistoryRepository(File file) {
        this.file = file;
    }

    public File getFile() {
        return file;
    }

    /** @return כל המשחקים שנשמרו, לפי הסדר בקובץ. קובץ חסר או שורה פגומה מדולגים. */
    public List<GameRecord> loadAll() throws IOException {
        return load().getRecords();
    }

    /**
     * קורא את הקובץ ומדלג על שורות פגומות, עם מספרי השורות שדולגו כדי שהמסך יוכל להודיע עליהן (FR-60).
     * קובץ שלא קיים הוא היסטוריה ריקה, לא שגיאה.
     */
    public HistoryLoadResult load() throws IOException {
        List<GameRecord> records = new ArrayList<GameRecord>();
        List<Integer> skipped = new ArrayList<Integer>();
        int highestId = 0;
        if (!file.exists()) {
            return new HistoryLoadResult(records, skipped, highestId);
        }
        BufferedReader in = new BufferedReader(new InputStreamReader(new FileInputStream(file), StandardCharsets.UTF_8));
        try {
            String line;
            int lineNumber = 0;
            while ((line = in.readLine()) != null) {
                lineNumber++;
                if (lineNumber == 1) {
                    if (line.startsWith("﻿")) {
                        line = line.substring(1);
                    }
                    if (line.startsWith("gameID")) {
                        continue;
                    }
                }
                if (line.trim().isEmpty()) {
                    continue;
                }
                highestId = Math.max(highestId, gameNumber(line)); // גם משורה פגומה: המספר שלה תפוס
                GameRecord r = parseLine(line);
                if (r == null) {
                    skipped.add(lineNumber);
                } else {
                    records.add(r);
                }
            }
        } finally {
            in.close();
        }
        return new HistoryLoadResult(records, skipped, highestId);
    }

    /** @return מספר המשחק שבתחילת השורה, גם אם שאר השורה פגומה; 0 אם אין שם מספר */
    private static int gameNumber(String line) {
        try {
            return Integer.parseInt(line.split(",", -1)[0].trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /**
     * בודק שורה אחת לפי התבנית: 8 שדות, מספר משחק חיובי, רמה מוכרת, תאריך ושעה אמיתיים,
     * משך HH:MM:SS, ולפחות שני שחקנים במקומות 1 ו-2 (משחק הוא 2 עד 4 שחקנים, FR-03).
     *
     * @return השורה, או null אם היא פגומה
     */
    static GameRecord parseLine(String line) {
        String[] f = line.split(",", -1);
        if (f.length != 8) {
            return null;
        }
        int id = gameNumber(line);
        String difficulty = f[1].trim();
        String timestamp = f[2].trim();
        String duration = f[7].trim();
        if (id <= 0 || Difficulty.fromCsvName(difficulty) == null || !isTimestamp(timestamp)
                || !duration.matches("\\d{2,}:[0-5]\\d:[0-5]\\d")) {
            return null;
        }
        List<String> places = Arrays.asList(f[3].trim(), f[4].trim(), f[5].trim(), f[6].trim());
        if (places.get(0).isEmpty() || places.get(1).isEmpty()) {
            return null;
        }
        return new GameRecord(id, difficulty, timestamp, places, duration);
    }

    /**
     * הבדיקה ב-UTC, שאין בו שעון קיץ: באזור הזמן של המחשב, שעה שהשעון מדלג עליה (27/03/2026;02:30 בישראל) הייתה נדחית.
     *
     * @return true אם זה תאריך ושעה קיימים בפורמט DD/MM/YYYY;HH:MM:SS (למשל לא 31/02)
     */
    private static boolean isTimestamp(String s) {
        if (!s.matches("\\d{2}/\\d{2}/\\d{4};\\d{2}:\\d{2}:\\d{2}")) {
            return false;
        }
        SimpleDateFormat f = new SimpleDateFormat("dd/MM/yyyy;HH:mm:ss");
        f.setLenient(false);
        f.setTimeZone(TimeZone.getTimeZone("UTC"));
        try {
            f.parse(s);
            return true;
        } catch (java.text.ParseException e) {
            return false;
        }
    }

    /** @return מספר המשחק הבא: הגדול ביותר בקובץ ועוד 1, גם אם הגדול ביותר בשורה פגומה (מספר משחק לא חוזר) */
    public int nextGameId() throws IOException {
        return load().getHighestGameId() + 1;
    }

    /**
     * מוסיף משחק שהסתיים לסוף הקובץ, ויוצר את הקובץ עם הכותרת אם הוא לא קיים.
     *
     * @return השורה שנשמרה
     */
    public GameRecord save(Game game) throws IOException {
        List<String> places = new ArrayList<String>();
        for (Player p : game.getRanking()) {
            places.add(p.getName());
        }
        GameRecord record = new GameRecord(nextGameId(), game.getBoard().getDifficulty().getCsvName(),
                formatTimestamp(game.getStartMillis()), places, formatDuration(game.getElapsedMillis()));
        append(record);
        return record;
    }

    /**
     * מוסיף שורה לקובץ בכתיבה בטוחה (NFR-12): התוכן החדש (השורות הקיימות, בייט בבייט, ועוד השורה החדשה)
     * נכתב קודם לקובץ זמני באותה תיקייה ונשמר לדיסק, ורק אז מחליף את הקובץ בפעולה אחת.
     * אם התוכנה נסגרת או הכתיבה נכשלת באמצע, הקובץ המקורי נשאר כמו שהיה, ולכן אפשר לנסות שוב (FR-57)
     * בלי לאבד שורות ובלי לשמור משחק פעמיים.
     *
     * @throws IOException אם השמירה נכשלה; הקובץ המקורי לא השתנה
     */
    public void append(GameRecord r) throws IOException {
        Path target = file.getAbsoluteFile().toPath();
        Path parent = target.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        byte[] old = Files.exists(target) ? Files.readAllBytes(target) : new byte[0];
        StringBuilder add = new StringBuilder();
        if (old.length == 0) {
            add.append(HEADER).append(NEWLINE);
        } else if (old[old.length - 1] != '\n') {
            // השורה האחרונה בקובץ לא נגמרה: השורה החדשה מתחילה בשורה משלה
            add.append(NEWLINE);
        }
        add.append(r.getGameId()).append(',').append(r.getDifficulty()).append(',').append(r.getTimestamp());
        for (int place = 1; place <= 4; place++) {
            add.append(',').append(r.getPlace(place));
        }
        add.append(',').append(r.getDuration()).append(NEWLINE);
        byte[] row = add.toString().getBytes(StandardCharsets.UTF_8);
        byte[] all = Arrays.copyOf(old, old.length + row.length);
        System.arraycopy(row, 0, all, old.length, row.length);

        Path temp = target.resolveSibling(target.getFileName() + ".tmp");
        try {
            writeTemp(temp, all);
            try {
                Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    /**
     * כותב את כל התוכן לקובץ הזמני ומחכה עד שהוא באמת בדיסק (force), כדי שמה שמחליף את הקובץ
     * יהיה שלם. נפרד כדי שבדיקה תוכל לדמות נפילה באמצע הכתיבה.
     */
    void writeTemp(Path temp, byte[] content) throws IOException {
        try (FileChannel ch = FileChannel.open(temp, StandardOpenOption.CREATE, StandardOpenOption.WRITE,
                StandardOpenOption.TRUNCATE_EXISTING)) {
            ByteBuffer buf = ByteBuffer.wrap(content);
            while (buf.hasRemaining()) {
                ch.write(buf);
            }
            ch.force(true);
        }
    }

    /**
     * @param fileName שם קובץ ההיסטוריה
     * @return ההודעה לשחקן כשהשמירה נכשלה (FR-57): מה קרה ומה אפשר לעשות
     */
    public static String saveErrorMessage(String fileName) {
        return t("לא הצלחנו לשמור את המשחק בהיסטוריה ({0}). אם הקובץ פתוח בתוכנה אחרת, כמו Excel, סגרו אותה ולחצו \"נסה שוב\".",
                fileName);
    }

    /** @return התאריך והשעה בפורמט של התבנית, למשל 19/10/2026;12:01:00 */
    public static String formatTimestamp(long millis) {
        return new SimpleDateFormat("dd/MM/yyyy;HH:mm:ss").format(new Date(millis));
    }

    /** @return משך בפורמט HH:MM:SS */
    public static String formatDuration(long millis) {
        long total = Math.max(0, millis / 1000);
        return String.format("%02d:%02d:%02d", total / 3600, (total / 60) % 60, total % 60);
    }
}
