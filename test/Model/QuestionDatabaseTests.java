package Model;

import static Model.ModelTests.check;
import static Model.ModelTests.checkEq;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Arrays;
import java.util.List;

/**
 * בדיקות של בסיס הנתונים המוצפן של השאלות (US-11, NFR-14): T11.16–T11.22.
 * הבדיקות של ה-API עצמו (קריאה, כתיבה, רשומה פגומה) נמצאות ב-{@link QuestionTests}.
 *
 * @author Nor Eldin Khatib (Zebra) – Iteration 3, US-11 (NFR-14)
 */
final class QuestionDatabaseTests {

    private QuestionDatabaseTests() {
    }

    static void runAll() {
        ModelTests.run("T11.16 NFR-14 the database file shows no question or answer text", QuestionDatabaseTests::noPlainText);
        ModelTests.run("T11.17 NFR-14 the database cannot be opened without the key", QuestionDatabaseTests::needsKey);
        ModelTests.run("T11.18 NFR-14 an unencrypted database is rejected as damaged", QuestionDatabaseTests::plainRejected);
        ModelTests.run("T11.19 FR-73 saving again replaces all questions and keeps their order", QuestionDatabaseTests::replaceKeepsOrder);
        ModelTests.run("T11.20 no lock or log files are left next to the database", QuestionDatabaseTests::noLeftovers);
        ModelTests.run("T11.21 database open in a second copy of the game gives a clear message", QuestionDatabaseTests::inUse);
        ModelTests.run("T11.22 a folder path with ';' gives a clear message, not a URL error", QuestionDatabaseTests::semicolonPath);
    }

    private static File newFile() throws Exception {
        File dir = Files.createTempDirectory("zebra-db").toFile();
        dir.deleteOnExit();
        return new File(dir, QuestionRepository.DEFAULT_FILE);
    }

    private static Question q(int id, QuestionLevel level, String text, String... answers) {
        return QuestionFactory.forLevel(level).create(id, text, Arrays.asList(answers), 0);
    }

    private static List<Question> sample() {
        return Arrays.asList(
                q(1, QuestionLevel.EASY, "SecretQuestionAlpha", "SecretAnswerOne", "b", "c", "d"),
                q(2, QuestionLevel.MEDIUM, "שאלה סודית בעברית", "תשובה סודית", "b", "c", "d"),
                q(3, QuestionLevel.HARD, "SecretQuestionGamma", "SecretAnswerThree", "b", "c", "d"));
    }

    private static boolean contains(byte[] data, String text) {
        for (java.nio.charset.Charset cs : new java.nio.charset.Charset[] {
                StandardCharsets.UTF_8, StandardCharsets.UTF_16BE, StandardCharsets.UTF_16LE}) {
            byte[] needle = text.getBytes(cs);
            outer:
            for (int i = 0; i + needle.length <= data.length; i++) {
                for (int j = 0; j < needle.length; j++) {
                    if (data[i + j] != needle[j]) {
                        continue outer;
                    }
                }
                return true;
            }
        }
        return false;
    }

    private static void noPlainText() throws Exception {
        File f = newFile();
        new QuestionRepository(f).saveAll(sample());
        byte[] data = Files.readAllBytes(f.toPath());
        check(data.length > 0, "database written");
        for (String secret : new String[] {"SecretQuestionAlpha", "SecretAnswerOne", "שאלה סודית", "תשובה סודית",
                "SecretAnswerThree", "QUESTIONS", "ANSWER1"}) {
            check(!contains(data, secret), "file must not show <" + secret + ">");
        }
        checkEq(3, new QuestionRepository(f).loadAll().size(), "still readable with the key");
    }

    private static void needsKey() throws Exception {
        File f = newFile();
        new QuestionRepository(f).saveAll(sample());
        String base = f.getAbsolutePath().substring(0, f.getAbsolutePath().length() - QuestionRepository.DB_SUFFIX.length());
        String[][] attempts = {
                {"jdbc:h2:file:" + base + ";IFEXISTS=TRUE", "zebra"},
                {"jdbc:h2:file:" + base + ";CIPHER=AES;IFEXISTS=TRUE", "wrong-key zebra-questions"},
        };
        for (String[] a : attempts) {
            try (Connection c = DriverManager.getConnection(a[0], "zebra", a[1])) {
                throw new AssertionError("opened without the key: " + a[0]);
            } catch (SQLException expected) {
                // ok
            }
        }
    }

    private static void plainRejected() throws Exception {
        File f = newFile();
        String base = f.getAbsolutePath().substring(0, f.getAbsolutePath().length() - QuestionRepository.DB_SUFFIX.length());
        try (Connection c = DriverManager.getConnection("jdbc:h2:file:" + base, "zebra", "zebra-questions");
             Statement s = c.createStatement()) {
            s.execute("CREATE TABLE QUESTIONS (ID INT PRIMARY KEY, LEVEL VARCHAR(10), TEXT VARCHAR(100), "
                    + "ANSWER1 VARCHAR(100), ANSWER2 VARCHAR(100), ANSWER3 VARCHAR(100), ANSWER4 VARCHAR(100), "
                    + "CORRECT INT, POS INT)");
        }
        check(f.isFile(), "plain database created");
        try {
            new QuestionRepository(f).loadAll();
            throw new AssertionError("an unencrypted database was accepted");
        } catch (QuestionFileException expected) {
            check(expected.getMessage().contains("פגום"), "message says damaged: " + expected.getMessage());
        }
    }

    private static void replaceKeepsOrder() throws Exception {
        File f = newFile();
        QuestionRepository repo = new QuestionRepository(f);
        repo.saveAll(sample());
        List<Question> second = Arrays.asList(
                q(30, QuestionLevel.HARD, "h", "a", "b", "c", "d"),
                q(10, QuestionLevel.EASY, "e", "a", "b", "c", "d"),
                q(20, QuestionLevel.MEDIUM, "m", "a", "b", "c", "d"));
        repo.saveAll(second);
        List<Question> loaded = repo.loadAll();
        checkEq(3, loaded.size(), "only the new questions");
        checkEq(30, loaded.get(0).getId(), "order kept 1");
        checkEq(10, loaded.get(1).getId(), "order kept 2");
        checkEq(20, loaded.get(2).getId(), "order kept 3");
    }

    private static void noLeftovers() throws Exception {
        File f = newFile();
        QuestionRepository repo = new QuestionRepository(f);
        repo.createIfMissing(DefaultQuestions.all());
        repo.loadAll();
        String[] names = f.getParentFile().list();
        checkEq(1, names.length, "only the database file: " + Arrays.toString(names));
        checkEq(QuestionRepository.DEFAULT_FILE, names[0], "file name");
    }

    /** עותק שני של המשחק (תהליך Java נפרד) מחזיק את בסיס הנתונים פתוח. */
    private static void inUse() throws Exception {
        File f = newFile();
        QuestionRepository repo = new QuestionRepository(f);
        repo.saveAll(sample());
        String javaExe = System.getProperty("java.home") + File.separator + "bin" + File.separator + "java";
        Process other = new ProcessBuilder(javaExe, "-cp", System.getProperty("java.class.path"),
                "Model.QuestionDbHolder", f.getAbsolutePath()).redirectErrorStream(true).start();
        try {
            java.io.BufferedReader out = new java.io.BufferedReader(
                    new java.io.InputStreamReader(other.getInputStream(), StandardCharsets.UTF_8));
            String line;
            long until = System.currentTimeMillis() + 30_000L;
            while (!"ready".equals(line = out.readLine())) {
                check(line != null && System.currentTimeMillis() < until, "second copy opened the database: " + line);
            }
            try {
                repo.loadAll();
                throw new AssertionError("read a database that is open in another process");
            } catch (QuestionFileException expected) {
                check(expected.getMessage().contains("פתוח בעותק אחר"), "message: " + expected.getMessage());
            }
            try {
                repo.saveAll(sample());
                throw new AssertionError("saved to a database that is open in another process");
            } catch (java.io.IOException expected) {
                check(expected.getMessage().contains("פתוח בעותק אחר"), "message: " + expected.getMessage());
            }
        } finally {
            other.getOutputStream().close();
            check(other.waitFor(30, java.util.concurrent.TimeUnit.SECONDS), "second copy closed");
        }
        checkEq(3, repo.loadAll().size(), "readable again once the other copy closes");
    }

    private static void semicolonPath() throws Exception {
        File dir = new File(Files.createTempDirectory("zebra-db").toFile(), "a;b");
        File f = new File(dir, QuestionRepository.DEFAULT_FILE);
        QuestionRepository repo = new QuestionRepository(f);
        try {
            repo.createIfMissing(sample());
            throw new AssertionError("saved under a path with ';'");
        } catch (java.io.IOException expected) {
            check(expected.getMessage().contains("';'"), "save message: " + expected.getMessage());
            check(!expected.getMessage().contains("URL"), "no URL error: " + expected.getMessage());
        }
        try {
            repo.loadAll();
            throw new AssertionError("read under a path with ';'");
        } catch (QuestionFileException expected) {
            check(expected.getMessage().contains("';'"), "load message: " + expected.getMessage());
        }
        check(!f.exists(), "nothing created");
    }
}
