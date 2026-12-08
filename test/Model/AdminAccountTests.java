package Model;

import static Model.ModelTests.check;
import static Model.ModelTests.checkEq;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;

/**
 * בדיקות לחשבון המנהל (US-11): כניסה, חסימה אחרי 3 כניסות שגויות, החלפת סיסמה ראשונית, כלל
 * הסיסמה, יציאה, קובץ חסר או פגום, ושהסיסמה לא נשמרת כטקסט גלוי (FR-61–FR-65, FR-67, NFR-13).
 * <p>
 * כל בדיקה מסומנת T11.xx כמו ברשומת הבדיקות. השעון מדומה, כך שבדיקת החסימה לא מחכה דקה.
 *
 * @author Nor Eldin Khatib (Zebra) – Iteration 3, US-11
 */
final class AdminAccountTests {

    private static final String USER = "admin";
    private static final String FIRST = "Zebra2027";
    private static final String NEW = "Ludo4ever";

    private AdminAccountTests() {
    }

    static void runAll() {
        ModelTests.run("T11.01 FR-61 right user and password log in", AdminAccountTests::rightLogin);
        ModelTests.run("T11.02 FR-62 wrong password and wrong user give the same WRONG", AdminAccountTests::wrongLogin);
        ModelTests.run("T11.03 FR-62 3 wrong in a row block for 60 seconds, even the right password", AdminAccountTests::blockAfterThree);
        ModelTests.run("T11.04 FR-62 the block ends after 60 seconds", AdminAccountTests::blockEnds);
        ModelTests.run("T11.05 FR-62 a right login resets the count of wrong ones", AdminAccountTests::successResets);
        ModelTests.run("T11.06 FR-63 the first password must be changed on first entry", AdminAccountTests::mustChangeFirst);
        ModelTests.run("T11.07 FR-64 change needs the current password", AdminAccountTests::changeNeedsCurrent);
        ModelTests.run("T11.08 FR-64 new password: 8+ characters with a letter and a digit", AdminAccountTests::passwordRule);
        ModelTests.run("T11.09 FR-64 FR-63 after a change: new password works, old does not, no forced change", AdminAccountTests::changeSaved);
        ModelTests.run("T11.10 FR-65 logout, and entering again needs the password", AdminAccountTests::logout);
        ModelTests.run("T11.11 FR-64 change only when logged in", AdminAccountTests::changeNeedsLogin);
        ModelTests.run("T11.12 FR-67 missing file blocks login and no admin is created", AdminAccountTests::missingFile);
        ModelTests.run("T11.13 FR-67 damaged file blocks login", AdminAccountTests::damagedFile);
        ModelTests.run("T11.14 NFR-13 the file has no password, and each save uses a new salt", AdminAccountTests::noPlainPassword);
        ModelTests.run("T11.15 FR-67 the file that comes with the project is valid and asks for a change", AdminAccountTests::shippedFile);
    }

    // ------------------------------------------------------------------ עזר

    /** שעון מדומה במילישניות. */
    private static final class FakeClock {
        long now = 1_000_000L;
    }

    private static File newFile() throws Exception {
        File dir = Files.createTempDirectory("zebra-admin").toFile();
        File f = new File(dir, AdminAccount.DEFAULT_FILE);
        AdminAccount.createInitialFile(f, USER, FIRST);
        return f;
    }

    // ---------------------------------------------------------------- בדיקות

    private static void rightLogin() throws Exception {
        AdminAccount a = new AdminAccount(newFile());
        check(!a.isLoggedIn(), "not logged in before login");
        checkEq(AdminAccount.LoginResult.OK, a.login(USER, FIRST), "login");
        check(a.isLoggedIn(), "logged in after OK");
    }

    private static void wrongLogin() throws Exception {
        AdminAccount a = new AdminAccount(newFile());
        checkEq(AdminAccount.LoginResult.WRONG, a.login(USER, "Zebra2028"), "wrong password");
        checkEq(AdminAccount.LoginResult.WRONG, a.login("Admin", FIRST), "wrong user (case matters)");
        check(!a.isLoggedIn(), "not logged in after WRONG");
        checkEq(AdminAccount.LoginResult.WRONG, new AdminAccount(newFile()).login(null, null), "null user and password");
    }

    private static void blockAfterThree() throws Exception {
        FakeClock clock = new FakeClock();
        AdminAccount a = new AdminAccount(newFile(), () -> clock.now);
        for (int i = 0; i < AdminAccount.MAX_FAILED; i++) {
            checkEq(AdminAccount.LoginResult.WRONG, a.login(USER, "bad" + i), "wrong login " + (i + 1));
        }
        check(a.isBlocked(), "blocked after 3 wrong");
        checkEq(60, a.blockedSecondsLeft(), "seconds left right after the block");
        checkEq(AdminAccount.LoginResult.BLOCKED, a.login(USER, FIRST), "right password while blocked");
        check(!a.isLoggedIn(), "not logged in while blocked");
        clock.now += 59_000;
        checkEq(1, a.blockedSecondsLeft(), "seconds left after 59 s");
        checkEq(AdminAccount.LoginResult.BLOCKED, a.login(USER, FIRST), "still blocked after 59 s");
    }

    private static void blockEnds() throws Exception {
        FakeClock clock = new FakeClock();
        AdminAccount a = new AdminAccount(newFile(), () -> clock.now);
        for (int i = 0; i < AdminAccount.MAX_FAILED; i++) {
            a.login(USER, "bad");
        }
        clock.now += AdminAccount.BLOCK_MILLIS;
        check(!a.isBlocked(), "block over after 60 s");
        checkEq(0, a.blockedSecondsLeft(), "no seconds left");
        checkEq(AdminAccount.LoginResult.OK, a.login(USER, FIRST), "login after the block");
    }

    private static void successResets() throws Exception {
        FakeClock clock = new FakeClock();
        AdminAccount a = new AdminAccount(newFile(), () -> clock.now);
        a.login(USER, "bad");
        a.login(USER, "bad");
        checkEq(AdminAccount.LoginResult.OK, a.login(USER, FIRST), "third try is right");
        a.logout();
        a.login(USER, "bad");
        a.login(USER, "bad");
        check(!a.isBlocked(), "2 wrong after a right login do not block");
        checkEq(AdminAccount.LoginResult.OK, a.login(USER, FIRST), "can still log in");
    }

    private static void mustChangeFirst() throws Exception {
        AdminAccount a = new AdminAccount(newFile());
        check(!a.mustChangePassword(), "nobody logged in: nothing to change");
        a.login(USER, FIRST);
        check(a.mustChangePassword(), "first password must be changed");
    }

    private static void changeNeedsCurrent() throws Exception {
        AdminAccount a = new AdminAccount(newFile());
        a.login(USER, FIRST);
        checkEq(AdminAccount.ChangeResult.WRONG_CURRENT, a.changePassword("Zebra2028", NEW), "wrong current password");
        check(a.mustChangePassword(), "still must change after a failed change");
        checkEq(AdminAccount.ChangeResult.SAME_AS_CURRENT, a.changePassword(FIRST, FIRST), "same as current");
    }

    private static void passwordRule() throws Exception {
        check(AdminAccount.isStrongEnough("abcdefg1"), "8 chars with letter and digit");
        check(AdminAccount.isStrongEnough("סיסמהטו1"), "Hebrew letters count as letters");
        check(!AdminAccount.isStrongEnough("abcdef1"), "7 chars");
        check(!AdminAccount.isStrongEnough("abcdefgh"), "no digit");
        check(!AdminAccount.isStrongEnough("12345678"), "no letter");
        check(!AdminAccount.isStrongEnough(""), "empty");
        check(!AdminAccount.isStrongEnough(null), "null");
        AdminAccount a = new AdminAccount(newFile());
        a.login(USER, FIRST);
        checkEq(AdminAccount.ChangeResult.TOO_WEAK, a.changePassword(FIRST, "short1"), "weak password rejected");
    }

    private static void changeSaved() throws Exception {
        File f = newFile();
        AdminAccount a = new AdminAccount(f);
        a.login(USER, FIRST);
        checkEq(AdminAccount.ChangeResult.OK, a.changePassword(FIRST, NEW), "change");
        check(!a.mustChangePassword(), "no forced change after a change");
        a.logout();
        AdminAccount b = new AdminAccount(f); // כמו הפעלה חדשה של המשחק
        checkEq(AdminAccount.LoginResult.WRONG, b.login(USER, FIRST), "old password after the change");
        checkEq(AdminAccount.LoginResult.OK, b.login(USER, NEW), "new password after the change");
        check(!b.mustChangePassword(), "no forced change in a new run");
    }

    private static void logout() throws Exception {
        AdminAccount a = new AdminAccount(newFile());
        a.login(USER, FIRST);
        a.logout();
        check(!a.isLoggedIn(), "logged out");
        check(!a.mustChangePassword(), "logged out: nothing to change");
        checkEq(AdminAccount.LoginResult.WRONG, a.login(USER, ""), "empty password does not enter again");
        checkEq(AdminAccount.LoginResult.OK, a.login(USER, FIRST), "password enters again");
    }

    private static void changeNeedsLogin() throws Exception {
        AdminAccount a = new AdminAccount(newFile());
        checkEq(AdminAccount.ChangeResult.NOT_LOGGED_IN, a.changePassword(FIRST, NEW), "change before login");
        a.login(USER, FIRST);
        a.logout();
        checkEq(AdminAccount.ChangeResult.NOT_LOGGED_IN, a.changePassword(FIRST, NEW), "change after logout");
    }

    private static void missingFile() throws Exception {
        File dir = Files.createTempDirectory("zebra-admin").toFile();
        File f = new File(dir, AdminAccount.DEFAULT_FILE);
        AdminAccount a = new AdminAccount(f);
        check(!a.isAvailable(), "not available without the file");
        try {
            a.login(USER, FIRST);
            throw new AssertionError("login without the file must fail");
        } catch (AdminFileException e) {
            check(e.getMessage().contains("חסר"), "message says the file is missing: " + e.getMessage());
        }
        check(!f.exists(), "no default admin file was created");
        check(!a.isLoggedIn(), "not logged in");
    }

    private static void damagedFile() throws Exception {
        String[] broken = {
            "",                                                     // ריק
            "zebra-admin-v1\nuser=admin\n",                         // חסרים שדות
            "user=admin\nsalt=AAAA\nhash=AAAA\niterations=1\nmustChange=true\n", // בלי שורת גרסה
            "zebra-admin-v1\nuser=admin\nsalt=!!!\nhash=???\niterations=65536\nmustChange=true\n", // לא Base64
        };
        for (int i = 0; i < broken.length; i++) {
            File f = newFile();
            Files.write(f.toPath(), broken[i].getBytes(StandardCharsets.UTF_8));
            AdminAccount a = new AdminAccount(f);
            check(!a.isAvailable(), "damaged file " + i + " is not available");
            try {
                a.login(USER, FIRST);
                throw new AssertionError("login with damaged file " + i + " must fail");
            } catch (AdminFileException e) {
                check(e.getMessage().contains("פגום"), "message says the file is damaged: " + e.getMessage());
            }
        }
        // שינוי של תו אחד בגיבוב: הקובץ עדיין "תקין", אבל אף סיסמה לא עוברת
        File f = newFile();
        List<String> lines = Files.readAllLines(f.toPath(), StandardCharsets.UTF_8);
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).startsWith("hash=")) {
                // התו הראשון אחרי "hash=": כל 6 הביטים שלו נקראים. בתו האחרון לפני "=" שני ביטים
                // לא נקראים, ולכן שינוי שלו (A ל-B) לפעמים לא משנה את הגיבוב בכלל
                String h = lines.get(i);
                int at = "hash=".length();
                char first = h.charAt(at);
                lines.set(i, h.substring(0, at) + (first == 'A' ? 'B' : 'A') + h.substring(at + 1));
            }
        }
        Files.write(f.toPath(), lines, StandardCharsets.UTF_8);
        checkEq(AdminAccount.LoginResult.WRONG, new AdminAccount(f).login(USER, FIRST), "edited hash rejects the password");
    }

    private static void noPlainPassword() throws Exception {
        File f = newFile();
        String text = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
        check(!text.contains(FIRST), "first password is not in the file");
        String salt1 = line(text, "salt=");
        AdminAccount a = new AdminAccount(f);
        a.login(USER, FIRST);
        a.changePassword(FIRST, NEW);
        String text2 = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
        check(!text2.contains(NEW), "new password is not in the file");
        check(!salt1.equals(line(text2, "salt=")), "a new salt for the new password");
        File other = newFile();
        String text3 = new String(Files.readAllBytes(other.toPath()), StandardCharsets.UTF_8);
        check(!line(text, "hash=").equals(line(text3, "hash=")), "same password, different hash (salt)");
        check(!new File(f.getParentFile(), f.getName() + ".tmp").exists(), "no temp file left");
    }

    private static void shippedFile() throws Exception {
        File shipped = new File(AdminAccount.DEFAULT_FILE);
        check(shipped.isFile(), "admin.dat is in the project folder");
        AdminAccount a = new AdminAccount(shipped);
        check(a.isAvailable(), "the shipped admin.dat is valid");
        String text = new String(Files.readAllBytes(shipped.toPath()), StandardCharsets.UTF_8);
        checkEq("true", line(text, "mustChange="), "the shipped password must be changed on first entry");
    }

    private static String line(String text, String prefix) {
        for (String l : text.split("\n")) {
            if (l.startsWith(prefix)) {
                return l.substring(prefix.length()).trim();
            }
        }
        throw new AssertionError("no " + prefix + " line");
    }
}
