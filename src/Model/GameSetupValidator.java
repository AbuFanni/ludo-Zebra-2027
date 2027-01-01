package Model;

import static Model.Texts.t;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * בודק את מסך הגדרת המשחק (FR-03 עד FR-07). הבדיקה כולה במודל, כך שאפשר לבדוק אותה בלי מסך;
 * ה-View רק מציג את השגיאות (FR-06).
 * <ul>
 *   <li>2 עד 4 שחקנים ורמת קושי.</li>
 *   <li>שם: 1 עד 15 תווים אחרי הסרת רווחים, בלי פסיק (כדי לא לשבור את קובץ ה-CSV), ושונה משמות
 *       שאר השחקנים בלי הבדל בין אותיות גדולות לקטנות.</li>
 *   <li>צבע לכל שחקן, בלי כפילות.</li>
 *   <li>In every row a person or the computer plays, and at least one of them is a person (Exercise 7).</li>
 * </ul>
 * מבוסס על בדיקת הקלט ב-{@code SettingsPanel.wrongInput()/isUniqueUsersName()} בפרויקט המקור,
 * שהציגה חלון שגיאה אחד; כאן כל שגיאה נשמרת ליד השדה שלה.
 */
public final class GameSetupValidator {

    /** אורך שם מקסימלי. */
    public static final int MAX_NAME_LENGTH = 15;
    public static final String COMPUTER_NAME = "השם הזה שמור למחשב";

    private GameSetupValidator() {
    }

    /** A game between people only. */
    public static SetupValidationResult validate(int playerCount, Difficulty difficulty,
                                                 List<String> names, List<PlayerColor> colors) {
        return validate(playerCount, difficulty, names, colors, Collections.nCopies(Math.max(0, playerCount), false));
    }

    /**
     * @param playerCount מספר השחקנים שנבחר
     * @param difficulty  הרמה שנבחרה, או null
     * @param names       השמות לפי סדר השורות (לפחות playerCount)
     * @param colors      הצבעים לפי סדר השורות (null לצבע שלא נבחר)
     * @param computers   for every row, true if the computer plays in it (Exercise 7). Its name is fixed, so
     *                    what is written in the row is not checked; only its colour is
     * @return השגיאות, או הגדרות תקינות
     */
    public static SetupValidationResult validate(int playerCount, Difficulty difficulty, List<String> names,
                                                 List<PlayerColor> colors, List<Boolean> computers) {
        SetupValidationResult result = new SetupValidationResult();
        if (playerCount < 2 || playerCount > 4) {
            result.setGeneralError(t("יש לבחור 2 עד 4 שחקנים"));
            return result;
        }
        if (difficulty == null) {
            result.setGeneralError(t("יש לבחור רמת קושי"));
        }
        List<Boolean> playing = computers.subList(0, playerCount);
        if (!playing.contains(false)) {
            result.setGeneralError(t("לפחות שחקן אחד צריך להיות אדם"));
        }
        List<String> computerNames = ComputerPlayer.names(Collections.frequency(playing, true));

        List<String> clean = new ArrayList<String>();
        for (int i = 0; i < playerCount; i++) {
            String raw = i < names.size() ? names.get(i) : null;
            if (playing.get(i)) {
                clean.add(computerNames.get(Collections.frequency(playing.subList(0, i), true)));
            } else {
                String name = cleanName(raw);
                String error = nameError(name, clean, computerNames);
                if (error != null) {
                    result.addNameError(i, error);
                }
                clean.add(name);
            }

            PlayerColor color = i < colors.size() ? colors.get(i) : null;
            if (color == null) {
                result.addColorError(i, t("יש לבחור צבע"));
            } else {
                for (int j = 0; j < i; j++) {
                    if (j < colors.size() && colors.get(j) == color) {
                        result.addColorError(i, t("הצבע כבר נבחר ע\"י שחקן {0}", j + 1));
                        break;
                    }
                }
            }
        }

        if (result.getGeneralError() == null && result.getNameErrors().isEmpty()
                && result.getColorErrors().isEmpty()) {
            result.setSettings(new GameSettings(difficulty, clean, colors.subList(0, playerCount), playing));
        }
        return result;
    }

    /**
     * In a room over Wi-Fi the computers come only at the start, when everybody already has a name.
     *
     * @return true if this is the name of a computer in some game, so a person in a room cannot take it
     */
    public static boolean isComputerName(String name) {
        String clean = cleanName(name);
        for (Language l : Language.values()) { // over Wi-Fi every player can have another language
            if (Texts.in(l, () -> ComputerPlayer.names(1).contains(clean)
                    || ComputerPlayer.names(ComputerPlayer.MAX_COMPUTERS).contains(clean))) {
                return true;
            }
        }
        return false;
    }

    /**
     * @param before        the names in the rows above this one
     * @param computerNames the names of the computers in this game. A person cannot take one of them; it is
     *                      told here, because the name of a computer cannot be changed
     * @return what is wrong with the name of a person, or null (FR-04)
     */
    private static String nameError(String name, List<String> before, List<String> computerNames) {
        if (name.isEmpty()) {
            return t("יש להזין שם");
        }
        if (nameLength(name) > MAX_NAME_LENGTH) {
            return t("השם ארוך מדי – עד {0} תווים", MAX_NAME_LENGTH);
        }
        if (name.contains(",")) {
            return t("אסור להשתמש בפסיק בשם");
        }
        if (computerNames.contains(name)) {
            return t(COMPUTER_NAME);
        }
        for (int j = 0; j < before.size(); j++) {
            if (before.get(j).toLowerCase(Locale.ROOT).equals(name.toLowerCase(Locale.ROOT))) {
                return t("השם כבר נבחר ע\"י שחקן {0}", j + 1);
            }
        }
        return null;
    }

    /**
     * אורך השם בתווים כפי שהשחקן רואה אותם (FR-04). {@code String.length()} סופר תווים מסוימים
     * (למשל אימוג'י) כשניים, ולכן שם של 15 תווים כאלה היה נדחה בטעות.
     *
     * @param name השם אחרי הסרת רווחים
     * @return מספר התווים בשם
     */
    static int nameLength(String name) {
        return name.codePointCount(0, name.length());
    }

    /**
     * מנקה שם לפני הבדיקה (FR-04). {@code trim()} מסיר רק רווחים רגילים, ולכן שם שכולו רווח קשיח
     * ({@code \u00A0}) או סימן כיוון ({@code \u200E}, {@code \u200F} – קל להקליד במקלדת עברית) עבר
     * את הבדיקה ונראה ריק. כאן מוסרים תווים בלתי נראים מכל השם, ורווחים מכל סוג מהקצוות.
     * (הערה 3 בסקירה של מוחמד על PR #2.)
     *
     * @param raw השם כפי שהוקלד, או null
     * @return השם הנקי; מחרוזת ריקה אם לא נשאר בו שום תו גלוי
     */
    static String cleanName(String raw) {
        if (raw == null) {
            return "";
        }
        StringBuilder sb = new StringBuilder(raw.length());
        raw.codePoints()
                .filter(cp -> Character.getType(cp) != Character.FORMAT)
                .forEach(sb::appendCodePoint);
        int start = 0;
        int end = sb.length();
        while (start < end && isBlank(sb.charAt(start))) {
            start++;
        }
        while (end > start && isBlank(sb.charAt(end - 1))) {
            end--;
        }
        return sb.substring(start, end);
    }

    /** רווח מכל סוג: רגיל, טאב, רווח קשיח ושאר רווחי Unicode. */
    private static boolean isBlank(char c) {
        return Character.isWhitespace(c) || Character.isSpaceChar(c);
    }
}
