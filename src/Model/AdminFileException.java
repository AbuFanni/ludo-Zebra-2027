package Model;

import java.io.IOException;

/**
 * קובץ המנהל ({@value AdminAccount#DEFAULT_FILE}) חסר או פגום (FR-67). כל עוד הקובץ לא תקין,
 * אי אפשר להיכנס לאשף, והמערכת לא יוצרת מנהל ברירת מחדל במקומו. ההודעה בעברית ומיועדת להצגה
 * למשתמש.
 *
 * @author Nor Eldin Khatib (Zebra) – Iteration 3, US-11 (FR-67)
 */
public class AdminFileException extends IOException {

    private static final long serialVersionUID = 1L;

    public AdminFileException(String message) {
        super(message);
    }

    public AdminFileException(String message, Throwable cause) {
        super(message, cause);
    }
}
