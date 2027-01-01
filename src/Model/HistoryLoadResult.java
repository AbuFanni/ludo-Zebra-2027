package Model;

import static Model.Texts.t;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * מה שנקרא מקובץ ההיסטוריה: המשחקים התקינים, מספרי השורות הפגומות שדולגו (FR-60),
 * ומספר המשחק הגדול ביותר שכבר תפוס.
 * <p>
 * מספר שורה נספר כמו בעורך טקסט: שורת הכותרת היא שורה 1, המשחק הראשון שורה 2.
 *
 * @author Nimer Ziad (Zebra) – Iteration 3, US-10
 */
public final class HistoryLoadResult {

    /** מה שמוצג כשאין אף משחק בקובץ (FR-60). */
    public static final String NO_GAMES = "אין משחקים שמורים";

    private final List<GameRecord> records;
    private final List<Integer> skippedLines;
    private final int highestGameId;

    public HistoryLoadResult(List<GameRecord> records, List<Integer> skippedLines, int highestGameId) {
        this.records = Collections.unmodifiableList(new ArrayList<GameRecord>(records));
        this.skippedLines = Collections.unmodifiableList(new ArrayList<Integer>(skippedLines));
        this.highestGameId = highestGameId;
    }

    /** @return המשחקים התקינים, לפי הסדר בקובץ */
    public List<GameRecord> getRecords() {
        return records;
    }

    /** @return מספרי השורות שדולגו כי הן פגומות; ריק אם הכול תקין */
    public List<Integer> getSkippedLines() {
        return skippedLines;
    }

    /** @return מספר המשחק הגדול ביותר בקובץ, גם אם השורה שלו פגומה; 0 אם אין */
    public int getHighestGameId() {
        return highestGameId;
    }

    public boolean hasSkippedLines() {
        return !skippedLines.isEmpty();
    }

    /**
     * @return ההודעה על שורות שדולגו (FR-60), למשל "שורה 5 בקובץ פגומה ולא מוצגת", או ריק אם הכול תקין
     */
    public String getSkippedMessage() {
        if (skippedLines.isEmpty()) {
            return "";
        }
        if (skippedLines.size() == 1) {
            return t("שורה {0} בקובץ פגומה ולא מוצגת", skippedLines.get(0));
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < skippedLines.size(); i++) {
            if (i > 0) {
                sb.append(", ");
            }
            sb.append(skippedLines.get(i));
        }
        return t("שורות {0} בקובץ פגומות ולא מוצגות", sb);
    }
}
