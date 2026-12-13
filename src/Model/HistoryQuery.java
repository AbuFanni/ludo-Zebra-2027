package Model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * הסינון והמיון של מסך ההיסטוריה (FR-58, FR-59): איזו רמה מוצגת, לפי איזו עמודה ממיינים ובאיזה כיוון.
 * <p>
 * ברירת המחדל היא כל הרמות, מהמשחק החדש לישן (FR-58). אובייקט קבוע (immutable): כל שינוי מחזיר שאילתה חדשה,
 * כך שהמסך תמיד יודע מה בדיוק מוצג.
 *
 * @author Nimer Ziad (Zebra) – Iteration 3, US-10
 */
public final class HistoryQuery {

    /** כל הרמות, מהחדש לישן. */
    public static final HistoryQuery DEFAULT = new HistoryQuery(null, HistoryColumn.GAME_ID, false);

    private final Difficulty level;
    private final HistoryColumn column;
    private final boolean ascending;

    /**
     * @param level     הרמה שמוצגת, או null לכל הרמות
     * @param column    עמודת המיון
     * @param ascending סדר עולה (true) או יורד (false)
     */
    public HistoryQuery(Difficulty level, HistoryColumn column, boolean ascending) {
        if (column == null) {
            throw new IllegalArgumentException("column");
        }
        this.level = level;
        this.column = column;
        this.ascending = ascending;
    }

    /** @return הרמה שמוצגת, או null לכל הרמות */
    public Difficulty getLevel() {
        return level;
    }

    public HistoryColumn getColumn() {
        return column;
    }

    public boolean isAscending() {
        return ascending;
    }

    /** @return אותה שאילתה עם רמה אחרת (null = כל הרמות) */
    public HistoryQuery withLevel(Difficulty newLevel) {
        return new HistoryQuery(newLevel, column, ascending);
    }

    /**
     * לחיצה על כותרת עמודה: עמודה חדשה ממוינת בסדר עולה, ולחיצה נוספת על אותה עמודה הופכת את הכיוון.
     *
     * @return השאילתה אחרי הלחיצה
     */
    public HistoryQuery sortBy(HistoryColumn newColumn) {
        if (newColumn == column) {
            return new HistoryQuery(level, column, !ascending);
        }
        return new HistoryQuery(level, newColumn, true);
    }

    /**
     * @param records כל המשחקים מהקובץ, לפי הסדר בקובץ (הרשימה לא משתנה)
     * @return רק המשחקים ברמה שנבחרה, ממוינים לפי העמודה. בשוויון: המשחק החדש קודם.
     */
    public List<GameRecord> apply(List<GameRecord> records) {
        List<GameRecord> out = new ArrayList<GameRecord>();
        for (GameRecord r : records) {
            if (level == null || level == Difficulty.fromCsvName(r.getDifficulty())) {
                out.add(r);
            }
        }
        // מיון יציב: קודם מהחדש לישן, ואז לפי העמודה, כך ששורות שוות נשארות מהחדש לישן
        Collections.sort(out, HistoryColumn.GAME_ID.comparator(false));
        Collections.sort(out, column.comparator(ascending));
        return out;
    }
}
