package Model;

import java.io.File;
import java.sql.Connection;

/**
 * תהליך עזר לבדיקה T11.21: פותח את בסיס הנתונים של השאלות ומחזיק אותו פתוח, כמו עותק שני
 * של המשחק, עד שהתהליך שהפעיל אותו סוגר את הקלט.
 *
 * @author Nor Eldin Khatib (Zebra) – Iteration 3, US-11 (NFR-14)
 */
final class QuestionDbHolder {

    private QuestionDbHolder() {
    }

    public static void main(String[] args) throws Exception {
        try (Connection c = new QuestionRepository(new File(args[0])).connect(false)) {
            System.out.println("ready");
            System.out.flush();
            while (System.in.read() != -1) {
                // מחכים עד שהקלט נסגר
            }
        }
    }
}
