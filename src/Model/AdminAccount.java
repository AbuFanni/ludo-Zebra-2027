package Model;

import static Model.Texts.t;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.LongSupplier;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/**
 * חשבון המנהל היחיד של המערכת (US-11, SRS 3.2.2.1): כניסה, חסימה אחרי כניסות שגויות, החלפת
 * סיסמה ויציאה. המחלקה שייכת ל-Model ולא משתמשת ב-Swing (NFR-06); המסכים של האשף קוראים לה.
 * <p>
 * <b>הקובץ ({@value #DEFAULT_FILE}).</b> קובץ טקסט ליד קובץ ההרצה, עם שם המשתמש, salt אקראי
 * וגיבוב PBKDF2 של הסיסמה, בלי הסיסמה עצמה (NFR-13). החשבון מוגדר מראש ומגיע עם הפרויקט, עם
 * סיסמה ראשונית שחובה להחליף בכניסה הראשונה (FR-63). אין דרך ליצור מנהל מהממשק. אם הקובץ
 * חסר או פגום, אי אפשר להיכנס, והמערכת לא יוצרת מנהל ברירת מחדל (FR-67): אחרת מחיקת הקובץ
 * הייתה מאפסת את המנהל.
 * <p>
 * <b>כניסה ({@link #login}).</b> מחזירה {@link LoginResult#OK}, {@link LoginResult#WRONG} או
 * {@link LoginResult#BLOCKED}. התוצאה WRONG לא מגלה אם טעו בשם המשתמש או בסיסמה, כדי שהמסך יציג
 * הודעה כללית. אחרי {@value #MAX_FAILED} כניסות שגויות ברצף כל ניסיון נחסם ל-60 שניות, גם עם
 * סיסמה נכונה (FR-62). כניסה מוצלחת מאפסת את הספירה.
 * <p>
 * <b>אחרי הכניסה.</b> כשהסיסמה עוד ראשונית, {@link #mustChangePassword()} מחזירה true, והמסך
 * צריך לבקש סיסמה חדשה לפני שהוא פותח את האשף (FR-63). {@link #changePassword} דורשת את הסיסמה
 * הנוכחית, וסיסמה חדשה של {@value #MIN_LENGTH} תווים לפחות עם אות וספרה (FR-64). {@link #logout()}
 * מנתקת, וכניסה חוזרת דורשת סיסמה (FR-65).
 * <p>
 * השעון מוזרק מבחוץ, כך שבבדיקות אפשר לבדוק את החסימה בלי לחכות דקה.
 *
 * @author Nor Eldin Khatib (Zebra) – Iteration 3, US-11 (FR-61–FR-65, FR-67, NFR-13)
 */
public final class AdminAccount {

    /** שם הקובץ שנשמר ליד קובץ ההרצה. */
    public static final String DEFAULT_FILE = "admin.dat";

    /** מספר הכניסות השגויות ברצף שאחריו הכניסה נחסמת (FR-62). */
    public static final int MAX_FAILED = 3;

    /** משך החסימה במילישניות (FR-62). */
    public static final long BLOCK_MILLIS = 60_000L;

    /** אורך מינימלי לסיסמה חדשה (FR-64). */
    public static final int MIN_LENGTH = 8;

    /** הכלל לסיסמה חדשה, להצגה במסך (FR-64). */
    public static final String PASSWORD_RULE = "הסיסמה צריכה להכיל " + MIN_LENGTH
            + " תווים לפחות, ובהם לפחות אות אחת וספרה אחת.";

    /** תוצאת ניסיון כניסה. */
    public enum LoginResult {
        /** שם המשתמש והסיסמה נכונים. */
        OK,
        /** שם משתמש או סיסמה שגויים. לא אומרים איזה מהשניים (FR-62). */
        WRONG,
        /** יותר מדי ניסיונות שגויים; צריך לחכות (FR-62). */
        BLOCKED
    }

    /** תוצאת ניסיון להחליף סיסמה. */
    public enum ChangeResult {
        /** הסיסמה הוחלפה ונשמרה. */
        OK,
        /** המנהל לא מחובר. */
        NOT_LOGGED_IN,
        /** הסיסמה הנוכחית שהוקלדה לא נכונה. */
        WRONG_CURRENT,
        /** הסיסמה החדשה לא עומדת בכלל {@link #PASSWORD_RULE}. */
        TOO_WEAK,
        /** הסיסמה החדשה זהה לנוכחית. */
        SAME_AS_CURRENT
    }

    // הגיבוב: PBKDF2 עם HMAC-SHA256, שנמצא בכל Java 17 בלי ספריות נוספות.
    private static final String ALGORITHM = "PBKDF2WithHmacSHA256";
    private static final int ITERATIONS = 65_536;
    private static final int SALT_BYTES = 16;
    private static final int HASH_BYTES = 32;

    private static final String HEADER = "# Ludo Zebra admin account (NFR-13): user name, salt and password hash only. Do not edit.";
    private static final String VERSION = "zebra-admin-v1";

    private static final SecureRandom RANDOM = new SecureRandom();

    private final File file;
    private final LongSupplier clock;

    private int failedInRow;
    private long blockedUntil;
    private boolean loggedIn;

    /** חשבון שנקרא מהקובץ הנתון, עם השעון של המערכת. */
    public AdminAccount(File file) {
        this(file, System::currentTimeMillis);
    }

    /**
     * @param file  קובץ המנהל
     * @param clock שעון במילישניות (בבדיקות: שעון מדומה)
     */
    public AdminAccount(File file, LongSupplier clock) {
        this.file = file;
        this.clock = clock;
    }

    public File getFile() {
        return file;
    }

    // ------------------------------------------------------------------ הקובץ

    /**
     * בודק שקובץ המנהל קיים ותקין. המסך קורא לה לפני שהוא מציג את מסך הכניסה, ומציג את ההודעה
     * אם יש בעיה (FR-67).
     *
     * @throws AdminFileException אם הקובץ חסר או פגום, עם הסבר בעברית
     */
    public void checkFile() throws AdminFileException {
        read();
    }

    /** האם אפשר להיכנס לאשף בכלל: הקובץ קיים ותקין (FR-67). */
    public boolean isAvailable() {
        try {
            read();
            return true;
        } catch (AdminFileException e) {
            return false;
        }
    }

    // ------------------------------------------------------------------ כניסה

    /**
     * ניסיון כניסה (FR-61, FR-62).
     *
     * @return OK, WRONG (בלי לפרט מה שגוי) או BLOCKED
     * @throws AdminFileException אם קובץ המנהל חסר או פגום (FR-67)
     */
    public LoginResult login(String user, String password) throws AdminFileException {
        if (isBlocked()) {
            return LoginResult.BLOCKED;
        }
        Record r = read();
        boolean userOk = r.user.equals(user == null ? "" : user);
        boolean passOk = r.matches(password);
        if (userOk && passOk) {
            failedInRow = 0;
            loggedIn = true;
            return LoginResult.OK;
        }
        loggedIn = false;
        failedInRow++;
        if (failedInRow >= MAX_FAILED) {
            failedInRow = 0;
            blockedUntil = clock.getAsLong() + BLOCK_MILLIS;
        }
        return LoginResult.WRONG;
    }

    /** האם הכניסה חסומה עכשיו (FR-62). */
    public boolean isBlocked() {
        return clock.getAsLong() < blockedUntil;
    }

    /** כמה שניות שלמות נשארו לחסימה, מעוגל למעלה; 0 אם אין חסימה. להצגה במסך. */
    public int blockedSecondsLeft() {
        long left = blockedUntil - clock.getAsLong();
        return left <= 0 ? 0 : (int) ((left + 999) / 1000);
    }

    /** האם המנהל מחובר עכשיו. */
    public boolean isLoggedIn() {
        return loggedIn;
    }

    /**
     * האם המנהל המחובר חייב להחליף את הסיסמה הראשונית לפני שהאשף נפתח (FR-63).
     *
     * @return false כשאף אחד לא מחובר
     * @throws AdminFileException אם קובץ המנהל חסר או פגום
     */
    public boolean mustChangePassword() throws AdminFileException {
        return loggedIn && read().mustChange;
    }

    /** ניתוק המנהל (FR-65). כניסה חוזרת דורשת סיסמה. */
    public void logout() {
        loggedIn = false;
    }

    // ----------------------------------------------------------- החלפת סיסמה

    /**
     * בודק אם סיסמה חדשה עומדת בכלל (FR-64): {@value #MIN_LENGTH} תווים לפחות, ובהם אות וספרה.
     */
    public static boolean isStrongEnough(String password) {
        if (password == null || password.length() < MIN_LENGTH) {
            return false;
        }
        boolean letter = false;
        boolean digit = false;
        for (int i = 0; i < password.length(); i++) {
            char c = password.charAt(i);
            letter |= Character.isLetter(c);
            digit |= Character.isDigit(c);
        }
        return letter && digit;
    }

    /**
     * מחליף את הסיסמה של המנהל המחובר ושומר מיד (FR-64). אחרי ההחלפה כבר לא צריך להחליף סיסמה
     * ראשונית (FR-63). salt חדש נוצר בכל החלפה.
     *
     * @return OK, או הסיבה שההחלפה לא נעשתה
     * @throws AdminFileException אם קובץ המנהל חסר או פגום
     * @throws IOException        אם השמירה נכשלה; הסיסמה הקודמת נשארת בתוקף
     */
    public ChangeResult changePassword(String current, String newPassword) throws IOException {
        if (!loggedIn) {
            return ChangeResult.NOT_LOGGED_IN;
        }
        Record r = read();
        if (!r.matches(current)) {
            return ChangeResult.WRONG_CURRENT;
        }
        if (!isStrongEnough(newPassword)) {
            return ChangeResult.TOO_WEAK;
        }
        if (newPassword.equals(current)) {
            return ChangeResult.SAME_AS_CURRENT;
        }
        write(file, Record.create(r.user, newPassword, false));
        return ChangeResult.OK;
    }

    // ------------------------------------------------- יצירת הקובץ ההתחלתי

    /**
     * יוצר את קובץ המנהל עם סיסמה ראשונית שחובה להחליף בכניסה הראשונה (FR-63). משמש רק כדי
     * להכין את הקובץ שמגיע עם הפרויקט, ובבדיקות; הממשק לא קורא לה, כי אסור ליצור מנהלים
     * מהממשק (FR-63, FR-67).
     */
    static void createInitialFile(File target, String user, String initialPassword) throws IOException {
        if (user == null || user.trim().isEmpty() || user.contains("\n") || user.contains("=")) {
            throw new IllegalArgumentException("bad user name");
        }
        if (initialPassword == null || initialPassword.isEmpty()) {
            throw new IllegalArgumentException("empty password");
        }
        write(target, Record.create(user, initialPassword, true));
    }

    // -------------------------------------------------------------- פנימי

    /** תוכן הקובץ: שם המשתמש, salt, גיבוב ומספר איטרציות. */
    private static final class Record {
        final String user;
        final byte[] salt;
        final byte[] hash;
        final int iterations;
        final boolean mustChange;

        Record(String user, byte[] salt, byte[] hash, int iterations, boolean mustChange) {
            this.user = user;
            this.salt = salt;
            this.hash = hash;
            this.iterations = iterations;
            this.mustChange = mustChange;
        }

        static Record create(String user, String password, boolean mustChange) {
            byte[] salt = new byte[SALT_BYTES];
            RANDOM.nextBytes(salt);
            return new Record(user, salt, pbkdf2(password, salt, ITERATIONS), ITERATIONS, mustChange);
        }

        boolean matches(String password) {
            if (password == null) {
                return false;
            }
            // השוואה בזמן קבוע, כדי שמשך הבדיקה לא ירמז כמה מהסיסמה נכון
            return MessageDigest.isEqual(hash, pbkdf2(password, salt, iterations));
        }
    }

    private static byte[] pbkdf2(String password, byte[] salt, int iterations) {
        PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), salt, iterations, HASH_BYTES * 8);
        try {
            return SecretKeyFactory.getInstance(ALGORITHM).generateSecret(spec).getEncoded();
        } catch (GeneralSecurityException e) {
            // PBKDF2WithHmacSHA256 חובה בכל Java 8 ומעלה, ולכן זה לא אמור לקרות
            throw new IllegalStateException("PBKDF2 is not available", e);
        } finally {
            spec.clearPassword();
        }
    }

    /** קורא את הקובץ מחדש בכל פעם, כדי ששינוי או מחיקה של הקובץ ייתפסו מיד (FR-67). */
    private Record read() throws AdminFileException {
        if (!file.isFile()) {
            throw new AdminFileException(t("קובץ המנהל ({0}) חסר, ולכן אי אפשר להיכנס לניהול השאלות. צריך להחזיר את הקובץ שהגיע עם המשחק.",
                    file.getName()));
        }
        List<String> lines;
        try {
            lines = Files.readAllLines(file.toPath(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new AdminFileException(t("לא הצלחנו לקרוא את קובץ המנהל ({0}).", file.getName()), e);
        }
        Map<String, String> fields = new LinkedHashMap<String, String>();
        boolean version = false;
        for (String raw : lines) {
            String line = raw.replace("﻿", "").trim();
            if (line.isEmpty() || line.startsWith("#")) {
                continue;
            }
            if (line.equals(VERSION)) {
                version = true;
                continue;
            }
            int eq = line.indexOf('=');
            if (eq <= 0) {
                throw damaged(t("שורה לא מוכרת"));
            }
            fields.put(line.substring(0, eq), line.substring(eq + 1));
        }
        if (!version) {
            throw damaged(t("חסרה שורת הגרסה"));
        }
        String user = fields.get("user");
        String salt = fields.get("salt");
        String hash = fields.get("hash");
        String iterations = fields.get("iterations");
        String mustChange = fields.get("mustChange");
        if (user == null || user.isEmpty() || salt == null || hash == null || iterations == null || mustChange == null) {
            throw damaged(t("חסר שדה"));
        }
        if (!mustChange.equals("true") && !mustChange.equals("false")) {
            throw damaged(t("ערך לא תקין ב-mustChange"));
        }
        try {
            byte[] s = Base64.getDecoder().decode(salt);
            byte[] h = Base64.getDecoder().decode(hash);
            int it = Integer.parseInt(iterations);
            if (s.length < SALT_BYTES || h.length != HASH_BYTES || it < 1_000) {
                throw damaged(t("ה-salt או הגיבוב לא באורך הנכון"));
            }
            return new Record(user, s, h, it, Boolean.parseBoolean(mustChange));
        } catch (IllegalArgumentException e) {
            throw damaged(t("ה-salt או הגיבוב לא בפורמט הנכון"));
        }
    }

    private AdminFileException damaged(String why) {
        return new AdminFileException(t("קובץ המנהל ({0}) פגום: {1}. אי אפשר להיכנס לניהול השאלות, וגם לא נוצר מנהל חדש במקומו.",
                file.getName(), why));
    }

    /**
     * כותב לקובץ זמני ואז מחליף, כדי שסגירה פתאומית באמצע לא תשאיר קובץ פגום, שהיה חוסם את
     * המנהל לתמיד (FR-67).
     */
    private static void write(File target, Record r) throws IOException {
        File dir = target.getAbsoluteFile().getParentFile();
        if (dir != null && !dir.exists() && !dir.mkdirs()) {
            throw new IOException("Cannot create " + dir);
        }
        String text = HEADER + "\n"
                + VERSION + "\n"
                + "user=" + r.user + "\n"
                + "salt=" + Base64.getEncoder().encodeToString(r.salt) + "\n"
                + "hash=" + Base64.getEncoder().encodeToString(r.hash) + "\n"
                + "iterations=" + r.iterations + "\n"
                + "mustChange=" + r.mustChange + "\n";
        File tmp = new File(dir, target.getName() + ".tmp");
        Files.write(tmp.toPath(), text.getBytes(StandardCharsets.UTF_8));
        try {
            Files.move(tmp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(tmp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING);
        }
    }
}
