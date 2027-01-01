package Model;

import static Model.Texts.t;

import java.util.Comparator;

/**
 * העמודות של טבלת ההיסטוריה, באותו סדר כמו בקובץ ה-CSV, וסדר המיון של כל אחת (FR-59).
 * <p>
 * כל עמודה ממוינת לפי המשמעות שלה ולא כטקסט: מספר המשחק כמספר, הרמה לפי קל → בינוני → קשה,
 * התאריך לפי הזמן (ולא לפי היום בחודש), והמשך לפי מספר השניות.
 *
 * @author Nimer Ziad (Zebra) – Iteration 3, US-10
 */
public enum HistoryColumn {

    GAME_ID("מס'") {
        @Override
        int compare(GameRecord a, GameRecord b) {
            return Integer.compare(a.getGameId(), b.getGameId());
        }
    },
    DIFFICULTY("רמה") {
        @Override
        int compare(GameRecord a, GameRecord b) {
            return Integer.compare(levelOrder(a), levelOrder(b));
        }
    },
    TIMESTAMP("תאריך ושעה") {
        @Override
        int compare(GameRecord a, GameRecord b) {
            return timeKey(a.getTimestamp()).compareTo(timeKey(b.getTimestamp()));
        }
    },
    PLACE_1("מקום 1") {
        @Override
        int compare(GameRecord a, GameRecord b) {
            return compareNames(a.getPlace(1), b.getPlace(1));
        }
    },
    PLACE_2("מקום 2") {
        @Override
        int compare(GameRecord a, GameRecord b) {
            return compareNames(a.getPlace(2), b.getPlace(2));
        }
    },
    PLACE_3("מקום 3") {
        @Override
        int compare(GameRecord a, GameRecord b) {
            return compareNames(a.getPlace(3), b.getPlace(3));
        }
    },
    PLACE_4("מקום 4") {
        @Override
        int compare(GameRecord a, GameRecord b) {
            return compareNames(a.getPlace(4), b.getPlace(4));
        }
    },
    DURATION("משך") {
        @Override
        int compare(GameRecord a, GameRecord b) {
            return Long.compare(seconds(a.getDuration()), seconds(b.getDuration()));
        }
    };

    private final String title;

    HistoryColumn(String title) {
        this.title = title;
    }

    /** @return כותרת העמודה במסך */
    public String getTitle() {
        return t(title);
    }

    /** השוואה בסדר עולה, לפי העמודה הזאת בלבד. */
    abstract int compare(GameRecord a, GameRecord b);

    /**
     * @param ascending סדר עולה או יורד
     * @return השוואה לפי העמודה; שם ריק (מקום בלי שחקן) תמיד בסוף, בשני הכיוונים
     */
    public Comparator<GameRecord> comparator(final boolean ascending) {
        return new Comparator<GameRecord>() {
            @Override
            public int compare(GameRecord a, GameRecord b) {
                int place = placeNumber();
                if (place > 0) {
                    boolean emptyA = a.getPlace(place).isEmpty();
                    boolean emptyB = b.getPlace(place).isEmpty();
                    if (emptyA != emptyB) {
                        return emptyA ? 1 : -1;
                    }
                }
                int c = HistoryColumn.this.compare(a, b);
                return ascending ? c : -c;
            }
        };
    }

    /** @return מספר המקום (1 עד 4) לעמודות השמות, אחרת 0 */
    private int placeNumber() {
        switch (this) {
            case PLACE_1: return 1;
            case PLACE_2: return 2;
            case PLACE_3: return 3;
            case PLACE_4: return 4;
            default: return 0;
        }
    }

    private static int levelOrder(GameRecord r) {
        Difficulty d = Difficulty.fromCsvName(r.getDifficulty());
        return d == null ? Integer.MAX_VALUE : d.ordinal();
    }

    /** שמות לפי סדר אלפביתי, בלי הבדל בין אות גדולה לקטנה. */
    private static int compareNames(String a, String b) {
        int c = a.compareToIgnoreCase(b);
        return c != 0 ? c : a.compareTo(b);
    }

    /** "19/10/2026;12:01:00" → "20261019120100", כדי שהשוואת טקסט תהיה השוואת זמן. */
    static String timeKey(String timestamp) {
        String t = timestamp.trim();
        if (t.length() != 19) {
            return t;
        }
        return t.substring(6, 10) + t.substring(3, 5) + t.substring(0, 2)
                + t.substring(11, 13) + t.substring(14, 16) + t.substring(17, 19);
    }

    /** "01:05:30" → 3930 */
    static long seconds(String duration) {
        String[] p = duration.trim().split(":");
        if (p.length != 3) {
            return 0;
        }
        try {
            return Long.parseLong(p[0]) * 3600 + Long.parseLong(p[1]) * 60 + Long.parseLong(p[2]);
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
