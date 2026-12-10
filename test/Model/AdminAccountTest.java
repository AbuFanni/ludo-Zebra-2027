package Model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicLong;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * בדיקות יחידה ב-JUnit 5 למחלקה {@link AdminAccount} (מטלה 6, סעיף 2c): JU-N01 עד JU-N12.
 * <p>
 * כל בדיקה מקבלת תיקייה זמנית משלה עם קובץ מנהל חדש (admin / Zebra2027, חובה להחליף), ושעון מזויף,
 * כדי לבדוק את חסימת 60 השניות בלי לחכות באמת.
 *
 * @author Nor Eldin Khatib (Zebra) – Iteration 3, US-11
 */
class AdminAccountTest {

    private static final String USER = "admin";
    private static final String FIRST = "Zebra2027";

    @TempDir
    Path dir;

    private File file;
    private AtomicLong now;
    private AdminAccount admin;

    @BeforeEach
    void setUp() throws Exception {
        file = dir.resolve(AdminAccount.DEFAULT_FILE).toFile();
        AdminAccount.createInitialFile(file, USER, FIRST);
        now = new AtomicLong(1_000_000L);
        admin = new AdminAccount(file, now::get);
    }

    @Test
    @DisplayName("JU-N01 FR-61: right user and password log in")
    void rightLogin() throws Exception {
        assertEquals(AdminAccount.LoginResult.OK, admin.login(USER, FIRST));
        assertTrue(admin.isLoggedIn());
    }

    @Test
    @DisplayName("JU-N02 FR-62: wrong password gives the same WRONG as a wrong user")
    void wrongIsGeneric() throws Exception {
        assertEquals(AdminAccount.LoginResult.WRONG, admin.login(USER, "Zebra2028"));
        assertEquals(AdminAccount.LoginResult.WRONG, admin.login("root", FIRST));
        assertFalse(admin.isLoggedIn());
    }

    @Test
    @DisplayName("JU-N03 FR-62: 3 wrong in a row block even the right password")
    void blockAfterThree() throws Exception {
        for (int i = 0; i < AdminAccount.MAX_FAILED; i++) {
            assertEquals(AdminAccount.LoginResult.WRONG, admin.login(USER, "bad" + i));
        }
        assertTrue(admin.isBlocked());
        assertEquals(AdminAccount.LoginResult.BLOCKED, admin.login(USER, FIRST));
        assertEquals(60, admin.blockedSecondsLeft());
    }

    @Test
    @DisplayName("JU-N04 FR-62: the block ends after 60 seconds")
    void blockEnds() throws Exception {
        for (int i = 0; i < AdminAccount.MAX_FAILED; i++) {
            admin.login(USER, "bad");
        }
        now.addAndGet(AdminAccount.BLOCK_MILLIS - 1);
        assertEquals(AdminAccount.LoginResult.BLOCKED, admin.login(USER, FIRST));
        now.addAndGet(1);
        assertEquals(AdminAccount.LoginResult.OK, admin.login(USER, FIRST));
    }

    @Test
    @DisplayName("JU-N05 FR-62: a good login resets the wrong count")
    void successResetsCount() throws Exception {
        admin.login(USER, "bad");
        admin.login(USER, "bad");
        assertEquals(AdminAccount.LoginResult.OK, admin.login(USER, FIRST));
        admin.logout();
        admin.login(USER, "bad");
        admin.login(USER, "bad");
        assertFalse(admin.isBlocked());
    }

    @Test
    @DisplayName("JU-N06 FR-63: the first password must be changed")
    void mustChangeFirst() throws Exception {
        assertFalse(admin.mustChangePassword());
        admin.login(USER, FIRST);
        assertTrue(admin.mustChangePassword());
    }

    @Test
    @DisplayName("JU-N07 FR-64: password rule - 8+ characters with a letter and a digit")
    void passwordRule() {
        assertTrue(AdminAccount.isStrongEnough("abcdefg1"));
        assertTrue(AdminAccount.isStrongEnough("שלוםעולם7"));
        assertFalse(AdminAccount.isStrongEnough("abcdef1"));
        assertFalse(AdminAccount.isStrongEnough("abcdefgh"));
        assertFalse(AdminAccount.isStrongEnough("12345678"));
        assertFalse(AdminAccount.isStrongEnough(""));
        assertFalse(AdminAccount.isStrongEnough(null));
    }

    @Test
    @DisplayName("JU-N08 FR-64: change needs the right current password and a strong new one")
    void changeChecks() throws Exception {
        admin.login(USER, FIRST);
        assertEquals(AdminAccount.ChangeResult.WRONG_CURRENT, admin.changePassword("nope", "NewPass99"));
        assertEquals(AdminAccount.ChangeResult.TOO_WEAK, admin.changePassword(FIRST, "short1"));
        assertEquals(AdminAccount.ChangeResult.SAME_AS_CURRENT, admin.changePassword(FIRST, FIRST));
        assertTrue(admin.mustChangePassword());
    }

    @Test
    @DisplayName("JU-N09 FR-63, FR-64: a changed password is saved and the old one stops working")
    void changeSaved() throws Exception {
        admin.login(USER, FIRST);
        assertEquals(AdminAccount.ChangeResult.OK, admin.changePassword(FIRST, "NewPass99"));
        assertFalse(admin.mustChangePassword());
        AdminAccount again = new AdminAccount(file, now::get);
        assertEquals(AdminAccount.LoginResult.WRONG, again.login(USER, FIRST));
        assertEquals(AdminAccount.LoginResult.OK, again.login(USER, "NewPass99"));
        assertFalse(again.mustChangePassword());
    }

    @Test
    @DisplayName("JU-N10 FR-65: logout ends the session, and change needs a login")
    void logout() throws Exception {
        admin.login(USER, FIRST);
        admin.logout();
        assertFalse(admin.isLoggedIn());
        assertEquals(AdminAccount.ChangeResult.NOT_LOGGED_IN, admin.changePassword(FIRST, "NewPass99"));
    }

    @Test
    @DisplayName("JU-N11 FR-67: missing file blocks login and no default admin is created")
    void missingFile() throws Exception {
        Files.delete(file.toPath());
        assertFalse(admin.isAvailable());
        assertThrows(AdminFileException.class, () -> admin.login(USER, FIRST));
        assertFalse(file.exists());
    }

    @Test
    @DisplayName("JU-N12 NFR-13, FR-67: no plain password in the file, and a damaged file is rejected")
    void fileSafety() throws Exception {
        String text = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
        assertFalse(text.contains(FIRST));
        Files.write(file.toPath(), "zebra-admin-v1\nuser=admin\n".getBytes(StandardCharsets.UTF_8));
        assertThrows(AdminFileException.class, () -> admin.checkFile());
        assertThrows(AdminFileException.class, () -> admin.login(USER, FIRST));
    }
}
