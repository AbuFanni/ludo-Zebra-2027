package Model;

import static Model.Texts.t;

import java.io.File;
import java.io.IOException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * מאגר השאלות בבסיס נתונים מוצפן (SRS טבלה 3, NFR-14).
 * <p>
 * Repository: שאר המערכת לא יודעת איך השאלות נשמרות, ומשתמשת רק ב-{@link #loadAll},
 * {@link #saveAll} ו-{@link #createIfMissing}.
 * <p>
 * השאלות נשמרות בבסיס נתונים H2 מוטמע (embedded), בקובץ אחד {@value #DEFAULT_FILE} ליד קובץ
 * ההרצה. H2 כתוב כולו ב-Java ונכנס לתוך ה-JAR, ולכן אין צורך להתקין שום דבר (NFR-08).
 * <p>
 * <b>הצפנה (NFR-14):</b> H2 מצפין את כל הקובץ ב-AES ({@code CIPHER=AES}), ולכן פתיחתו בעורך טקסט
 * לא מראה שאלות או תשובות. בלי מפתח ההצפנה אי אפשר לפתוח את בסיס הנתונים. המפתח נמצא בקוד,
 * כי אין משתמש שמקליד אותו; זה מספיק לדרישה (עורך טקסט), אבל לא מגן מפני מי שמפרק את ה-JAR.
 * <p>
 * טבלה אחת, {@code QUESTIONS}: מזהה (מפתח ראשי), רמה, טקסט, ארבע תשובות, מספר התשובה הנכונה
 * (1-4), ומיקום (כדי לשמור על הסדר). כל שאלה נקראת דרך {@link QuestionFactory}, ולכן רשומה פגומה
 * מתגלה בקריאה.
 *
 * @author Mohamed Shini (Zebra) – Iteration 2, US-7 (FR-43): ה-API והבדיקות של השאלות
 * @author Nor Eldin Khatib (Zebra) – Iteration 3, US-11 (NFR-14): בסיס הנתונים וההצפנה
 * @author Nor Eldin Khatib (Zebra) – בונוס, מטלה 7: טבלת הסטטיסטיקה של התשובות
 */
public class QuestionRepository {

    /** הסיומת ש-H2 נותן לקובץ בסיס הנתונים. */
    static final String DB_SUFFIX = ".mv.db";

    /** שם הקובץ שנשמר ליד קובץ ההרצה. */
    public static final String DEFAULT_FILE = "questions" + DB_SUFFIX;

    static final String TABLE = "QUESTIONS";

    private static final String CREATE_TABLE = "CREATE TABLE IF NOT EXISTS " + TABLE + " ("
            + "ID INT PRIMARY KEY, "
            + "LEVEL VARCHAR(10) NOT NULL, "
            + "TEXT VARCHAR(2000) NOT NULL, "
            + "ANSWER1 VARCHAR(1000) NOT NULL, "
            + "ANSWER2 VARCHAR(1000) NOT NULL, "
            + "ANSWER3 VARCHAR(1000) NOT NULL, "
            + "ANSWER4 VARCHAR(1000) NOT NULL, "
            + "CORRECT INT NOT NULL, "
            + "POS INT NOT NULL)";

    private static final String INSERT = "INSERT INTO " + TABLE
            + " (ID, LEVEL, TEXT, ANSWER1, ANSWER2, ANSWER3, ANSWER4, CORRECT, POS) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";

    private static final String SELECT = "SELECT ID, LEVEL, TEXT, ANSWER1, ANSWER2, ANSWER3, ANSWER4, CORRECT FROM "
            + TABLE + " ORDER BY POS";

    /**
     * טבלת הסטטיסטיקה (בונוס, מטלה 7): לכל שאלה כמה פעמים נשאלה במשחק וכמה פעמים ענו נכון.
     * טבלה נפרדת, כדי ששמירת השאלות באשף (שמוחקת וכותבת מחדש את {@value #TABLE}) לא תמחק אותה.
     */
    static final String STATS_TABLE = "ANSWER_STATS";

    private static final String CREATE_STATS = "CREATE TABLE IF NOT EXISTS " + STATS_TABLE + " ("
            + "QUESTION_ID INT PRIMARY KEY, "
            + "ASKED INT NOT NULL, "
            + "CORRECT INT NOT NULL)";

    /** מפתח ההצפנה של הקובץ (NFR-14). שינוי שלו יהפוך קבצים קיימים ללא קריאים. */
    private static final String FILE_KEY = "Zebra-Ludo-2027-questions-AES";
    private static final String DB_USER = "zebra";
    private static final String DB_PASSWORD = "zebra-questions";

    private final File file;

    /**
     * @param file קובץ בסיס הנתונים. אם השם לא מסתיים ב-{@value #DB_SUFFIX}, הסיומת נוספת,
     *             כי כך H2 קורא לקובץ.
     */
    public QuestionRepository(File file) {
        this.file = file.getName().endsWith(DB_SUFFIX) ? file : new File(file.getPath() + DB_SUFFIX);
    }

    /** @return קובץ בסיס הנתונים עצמו */
    public File getFile() {
        return file;
    }

    public boolean exists() {
        return file.isFile();
    }

    /**
     * קורא את כל השאלות. בסיס הנתונים תקין רק אם אפשר לפתוח אותו במפתח שלנו, כל רשומה בו
     * תקינה, ויש לפחות שאלה אחת בכל רמה (FR-43).
     *
     * @return השאלות לפי הסדר שבו נשמרו
     * @throws QuestionFileException אם הקובץ חסר או פגום, עם הסבר בעברית
     */
    public List<Question> loadAll() throws QuestionFileException {
        String badPath = pathProblem();
        if (badPath != null) {
            throw new QuestionFileException(badPath);
        }
        if (!file.isFile()) {
            throw new QuestionFileException(t("קובץ השאלות {0} לא נמצא.", file.getName()));
        }
        List<Question> questions = new ArrayList<Question>();
        try (Connection c = connect(false)) {
            if (!hasTable(c)) {
                throw new QuestionFileException(t("קובץ השאלות פגום: אין בו טבלת שאלות."));
            }
            try (Statement s = c.createStatement(); ResultSet rs = s.executeQuery(SELECT)) {
                int row = 0;
                while (rs.next()) {
                    row++;
                    questions.add(read(rs, row));
                }
            }
        } catch (QuestionFileException e) {
            throw e;
        } catch (SQLException e) {
            if (isInUse(e)) {
                throw new QuestionFileException(inUseMessage(), e);
            }
            throw new QuestionFileException(t("קובץ השאלות {0} פגום או לא נפתח במפתח שלנו ({1}).",
                    file.getName(), e.getErrorCode()), e);
        }
        for (QuestionLevel level : QuestionLevel.values()) {
            if (count(questions, level) == 0) {
                throw new QuestionFileException(t("קובץ השאלות פגום: אין בו שאלות ברמה {0}.", level.getHebrewName()));
            }
        }
        return questions;
    }

    /**
     * שומר את כל השאלות במקום התוכן הקודם, בטרנזקציה אחת: או שהכול נשמר, או שהתוכן הקודם
     * נשאר (FR-73). יוצר את בסיס הנתונים אם הוא עוד לא קיים.
     *
     * @throws IOException אם אי אפשר לכתוב, אם הקובץ פגום, או אם מזהה חוזר פעמיים
     */
    public void saveAll(List<Question> questions) throws IOException {
        String badPath = pathProblem();
        if (badPath != null) {
            throw new IOException(badPath);
        }
        File parent = file.getAbsoluteFile().getParentFile();
        if (parent != null && !parent.exists() && !parent.mkdirs()) {
            throw new IOException("Cannot create " + parent);
        }
        try (Connection c = connect(true)) {
            c.setAutoCommit(false);
            try {
                try (Statement s = c.createStatement()) {
                    s.execute(CREATE_TABLE);
                    s.execute("DELETE FROM " + TABLE);
                }
                try (PreparedStatement ps = c.prepareStatement(INSERT)) {
                    int pos = 0;
                    for (Question q : questions) {
                        List<String> a = q.getAnswers();
                        ps.setInt(1, q.getId());
                        ps.setString(2, q.getLevel().name());
                        ps.setString(3, q.getText());
                        for (int i = 0; i < 4; i++) {
                            ps.setString(4 + i, a.get(i));
                        }
                        ps.setInt(8, q.getCorrectIndex() + 1);
                        ps.setInt(9, pos++);
                        ps.addBatch();
                    }
                    ps.executeBatch();
                }
                try (Statement s = c.createStatement()) {
                    // שאלה שנמחקה באשף לא משאירה נתונים, ושאלה חדשה שמקבלת את המספר שלה מתחילה מאפס
                    s.execute(CREATE_STATS);
                    s.execute("DELETE FROM " + STATS_TABLE + " WHERE QUESTION_ID NOT IN (SELECT ID FROM " + TABLE + ")");
                }
                c.commit();
            } catch (SQLException e) {
                c.rollback();
                throw e;
            }
        } catch (SQLException e) {
            if (isInUse(e)) {
                throw new IOException(inUseMessage(), e);
            }
            throw new IOException(t("לא הצלחנו לשמור את השאלות: {0}", e.getMessage()), e);
        }
    }

    /**
     * יוצר את בסיס הנתונים עם המאגר ההתחלתי אם הוא עוד לא קיים (בהפעלה הראשונה, FR-74).
     *
     * @return true אם בסיס הנתונים נוצר עכשיו
     */
    public boolean createIfMissing(List<Question> initial) throws IOException {
        if (file.exists()) {
            return false;
        }
        saveAll(initial);
        return true;
    }

    // ---------------------------------------------------------------- סטטיסטיקה (בונוס, מטלה 7)

    /**
     * רושם תשובה אחת לשאלה: מוסיף 1 לפעמים שנשאלה, ו-1 לתשובות הנכונות אם ענו נכון.
     * הכול בטרנזקציה אחת, כך שאין מצב שנספרה שאלה בלי התשובה שלה.
     *
     * @throws IOException אם בסיס הנתונים חסר, פגום או פתוח בעותק אחר. המשחק ממשיך בלי לרשום.
     */
    public void recordAnswer(int questionId, boolean correct) throws IOException {
        String badPath = pathProblem();
        if (badPath != null) {
            throw new IOException(badPath);
        }
        if (!file.isFile()) {
            throw new IOException(t("קובץ השאלות {0} לא נמצא.", file.getName()));
        }
        try (Connection c = connect(false)) {
            c.setAutoCommit(false);
            try {
                try (Statement s = c.createStatement()) {
                    s.execute(CREATE_STATS);
                }
                int add = correct ? 1 : 0;
                int changed;
                try (PreparedStatement ps = c.prepareStatement("UPDATE " + STATS_TABLE
                        + " SET ASKED = ASKED + 1, CORRECT = CORRECT + ? WHERE QUESTION_ID = ?")) {
                    ps.setInt(1, add);
                    ps.setInt(2, questionId);
                    changed = ps.executeUpdate();
                }
                if (changed == 0) {
                    try (PreparedStatement ps = c.prepareStatement("INSERT INTO " + STATS_TABLE
                            + " (QUESTION_ID, ASKED, CORRECT) VALUES (?, 1, ?)")) {
                        ps.setInt(1, questionId);
                        ps.setInt(2, add);
                        ps.executeUpdate();
                    }
                }
                c.commit();
            } catch (SQLException e) {
                c.rollback();
                throw e;
            }
        } catch (SQLException e) {
            if (isInUse(e)) {
                throw new IOException(inUseMessage(), e);
            }
            throw new IOException(t("לא הצלחנו לרשום את התשובה: {0}", e.getMessage()), e);
        }
    }

    /**
     * קורא את הסטטיסטיקה של כל השאלות שנשאלו לפחות פעם אחת.
     *
     * @return מספר שאלה ← הנתונים שלה. שאלה שלא נשאלה לא מופיעה. בסיס נתונים מגרסה ישנה, בלי
     *         טבלת סטטיסטיקה, מחזיר רשימה ריקה.
     * @throws QuestionFileException אם הקובץ חסר או פגום
     */
    public Map<Integer, QuestionStat> loadStats() throws QuestionFileException {
        String badPath = pathProblem();
        if (badPath != null) {
            throw new QuestionFileException(badPath);
        }
        if (!file.isFile()) {
            throw new QuestionFileException(t("קובץ השאלות {0} לא נמצא.", file.getName()));
        }
        Map<Integer, QuestionStat> stats = new LinkedHashMap<Integer, QuestionStat>();
        try (Connection c = connect(false)) {
            if (!hasTable(c, STATS_TABLE)) {
                return stats;
            }
            try (Statement s = c.createStatement(); ResultSet rs = s.executeQuery(
                    "SELECT QUESTION_ID, ASKED, CORRECT FROM " + STATS_TABLE + " ORDER BY QUESTION_ID")) {
                while (rs.next()) {
                    int id = rs.getInt(1);
                    try {
                        stats.put(id, new QuestionStat(id, rs.getInt(2), rs.getInt(3)));
                    } catch (IllegalArgumentException e) {
                        throw new QuestionFileException(t("נתוני הסטטיסטיקה של שאלה {0} פגומים: {1}.",
                                id, e.getMessage()));
                    }
                }
            }
        } catch (QuestionFileException e) {
            throw e;
        } catch (SQLException e) {
            if (isInUse(e)) {
                throw new QuestionFileException(inUseMessage(), e);
            }
            throw new QuestionFileException(t("לא הצלחנו לקרוא את הסטטיסטיקה ({0}).", e.getErrorCode()), e);
        }
        return stats;
    }

    /**
     * מוחק את כל הסטטיסטיקה, למשל אחרי שהמנהל שינה את הרמות לפי הנתונים ורוצה למדוד מחדש.
     * השאלות עצמן לא משתנות.
     */
    public void resetStats() throws IOException {
        if (!file.isFile()) {
            throw new IOException(t("קובץ השאלות {0} לא נמצא.", file.getName()));
        }
        try (Connection c = connect(false); Statement s = c.createStatement()) {
            s.execute(CREATE_STATS);
            s.execute("DELETE FROM " + STATS_TABLE);
        } catch (SQLException e) {
            if (isInUse(e)) {
                throw new IOException(inUseMessage(), e);
            }
            throw new IOException(t("לא הצלחנו לאפס את הסטטיסטיקה: {0}", e.getMessage()), e);
        }
    }

    // ---------------------------------------------------------------- בסיס הנתונים

    /**
     * פותח חיבור לבסיס הנתונים המוצפן. ארוז (package) כדי שהבדיקות יוכלו לכתוב רשומה פגומה.
     *
     * @param create האם ליצור את בסיס הנתונים אם הוא חסר
     */
    Connection connect(boolean create) throws SQLException {
        String base = file.getAbsolutePath();
        base = base.substring(0, base.length() - DB_SUFFIX.length()).replace('\\', '/');
        String url = "jdbc:h2:file:" + base
                + ";CIPHER=AES"
                + ";TRACE_LEVEL_FILE=0"
                + (create ? "" : ";IFEXISTS=TRUE");
        // ב-H2, "סיסמה" של קובץ מוצפן היא מפתח הקובץ, רווח, והסיסמה של המשתמש
        return DriverManager.getConnection(url, DB_USER, FILE_KEY + " " + DB_PASSWORD);
    }

    /** קוד השגיאה של H2 כשבסיס הנתונים כבר פתוח בתהליך אחר (DATABASE_ALREADY_OPEN). */
    static final int DATABASE_IN_USE = 90020;

    /** @return true אם בסיס הנתונים פתוח כבר בעותק אחר של המשחק */
    static boolean isInUse(SQLException e) {
        for (Throwable t = e; t != null; t = t.getCause()) {
            if (t instanceof SQLException && ((SQLException) t).getErrorCode() == DATABASE_IN_USE) {
                return true;
            }
        }
        return false;
    }

    private String inUseMessage() {
        return t("קובץ השאלות {0} פתוח בעותק אחר של המשחק. סגרו את העותק השני ונסו שוב.", file.getName());
    }

    /**
     * H2 קורא ';' בכתובת בסיס הנתונים כתחילת הגדרה, ולכן נתיב עם ';' לא עובד. במקום שגיאה
     * טכנית ("URL format error") מחזירים הסבר ברור.
     *
     * @return הסבר בעברית אם הנתיב לא מתאים, או null אם הוא בסדר
     */
    String pathProblem() {
        if (file.getAbsolutePath().indexOf(';') >= 0) {
            return t("אי אפשר לשמור את קובץ השאלות בתיקייה שיש בנתיב שלה התו ';' ({0}). העבירו את המשחק לתיקייה בלי ';'.",
                    file.getAbsoluteFile().getParent());
        }
        return null;
    }

    private static boolean hasTable(Connection c) throws SQLException {
        return hasTable(c, TABLE);
    }

    private static boolean hasTable(Connection c, String name) throws SQLException {
        try (ResultSet rs = c.getMetaData().getTables(null, null, name, null)) {
            return rs.next();
        }
    }

    private static Question read(ResultSet rs, int row) throws SQLException, QuestionFileException {
        int id = rs.getInt(1);
        String levelName = rs.getString(2);
        QuestionLevel level;
        try {
            level = QuestionLevel.valueOf(levelName.trim());
        } catch (IllegalArgumentException e) {
            throw damaged(row, t("רמה לא מוכרת: {0}", levelName));
        }
        List<String> answers = Arrays.asList(rs.getString(4), rs.getString(5), rs.getString(6), rs.getString(7));
        int correct = rs.getInt(8);
        try {
            return QuestionFactory.forLevel(level).create(id, rs.getString(3), answers, correct - 1);
        } catch (IllegalArgumentException e) {
            throw damaged(row, e.getMessage());
        }
    }

    private static QuestionFileException damaged(int row, String why) {
        return new QuestionFileException(t("קובץ השאלות פגום (רשומה {0}): {1}.", row, why));
    }

    static int count(List<Question> questions, QuestionLevel level) {
        int n = 0;
        for (Question q : questions) {
            if (q.getLevel() == level) {
                n++;
            }
        }
        return n;
    }
}
