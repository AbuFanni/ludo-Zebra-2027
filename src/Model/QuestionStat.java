package Model;

import static Model.Texts.t;

/**
 * כמה פעמים שאלה אחת נשאלה במשחק, וכמה פעמים ענו עליה נכון (בונוס, מטלה 7).
 * <p>
 * הרעיון: הרמה של שאלה (קלה, בינונית, קשה) נקבעת על ידי מי שכתב אותה, לפני שמישהו ענה עליה.
 * אחרי כמה משחקים אפשר לראות אם הרמה מתאימה למציאות: שאלה "קשה" שכמעט כולם עונים עליה נכון
 * היא בעצם קלה, ולהפך. המחלקה הזאת מחשבת את אחוז ההצלחה ומחליטה אם הוא מתאים לרמה.
 * <p>
 * הכלל (טווח אחוז ההצלחה שמתאים לכל רמה):
 * <ul>
 * <li>קלה: {@value #EASY_MIN}% ומעלה. פחות מזה: "קשה מהצפוי".</li>
 * <li>בינונית: בין {@value #MEDIUM_MIN}% ל-{@value #MEDIUM_MAX}%. מתחת: "קשה מהצפוי", מעל: "קלה מהצפוי".</li>
 * <li>קשה: עד {@value #HARD_MAX}%. יותר מזה: "קלה מהצפוי".</li>
 * </ul>
 * עד {@value #MIN_ANSWERS} תשובות אין מספיק נתונים, ולכן לא קובעים כלום ("מעט תשובות").
 *
 * @author Nor Eldin Khatib (Zebra) – בונוס, מטלה 7: סטטיסטיקת שאלות
 */
public final class QuestionStat {

    /** מתחת למספר הזה של תשובות אחוז ההצלחה לא אומר הרבה, ולכן לא קובעים התאמה. */
    public static final int MIN_ANSWERS = 5;
    public static final int EASY_MIN = 60;
    public static final int MEDIUM_MIN = 30;
    public static final int MEDIUM_MAX = 85;
    public static final int HARD_MAX = 60;

    /** האם אחוז ההצלחה מתאים לרמה של השאלה. */
    public enum Verdict {
        FEW_ANSWERS("מעט תשובות"),
        FITS("מתאימה לרמה"),
        HARDER("קשה מהצפוי"),
        EASIER("קלה מהצפוי");

        private final String hebrewName;

        Verdict(String hebrewName) {
            this.hebrewName = hebrewName;
        }

        public String getHebrewName() {
            return t(hebrewName);
        }

        /** @return true כשכדאי למנהל לבדוק את הרמה של השאלה */
        public boolean isMismatch() {
            return this == HARDER || this == EASIER;
        }
    }

    private final int questionId;
    private final int asked;
    private final int correct;

    /**
     * @throws IllegalArgumentException אם המספרים שליליים, או אם יש יותר תשובות נכונות מפעמים שנשאלה
     */
    public QuestionStat(int questionId, int asked, int correct) {
        if (asked < 0 || correct < 0 || correct > asked) {
            throw new IllegalArgumentException("ספירה לא תקינה: נשאלה " + asked + ", נכון " + correct);
        }
        this.questionId = questionId;
        this.asked = asked;
        this.correct = correct;
    }

    /** @return שאלה שעוד לא נשאלה אף פעם */
    public static QuestionStat none(int questionId) {
        return new QuestionStat(questionId, 0, 0);
    }

    public int getQuestionId() {
        return questionId;
    }

    /** @return כמה פעמים השאלה נשאלה */
    public int getAsked() {
        return asked;
    }

    /** @return כמה פעמים ענו נכון */
    public int getCorrect() {
        return correct;
    }

    /** @return אחוז התשובות הנכונות, מעוגל למספר שלם, או -1 אם השאלה עוד לא נשאלה */
    public int getSuccessRate() {
        if (asked == 0) {
            return -1;
        }
        return (int) Math.round(100.0 * correct / asked);
    }

    /** @return האם אחוז ההצלחה מתאים לרמה, לפי הכלל שבתיאור המחלקה */
    public Verdict verdict(QuestionLevel level) {
        if (asked < MIN_ANSWERS) {
            return Verdict.FEW_ANSWERS;
        }
        int rate = getSuccessRate();
        switch (level) {
            case EASY:
                return rate < EASY_MIN ? Verdict.HARDER : Verdict.FITS;
            case MEDIUM:
                if (rate < MEDIUM_MIN) {
                    return Verdict.HARDER;
                }
                return rate > MEDIUM_MAX ? Verdict.EASIER : Verdict.FITS;
            case HARD:
                return rate > HARD_MAX ? Verdict.EASIER : Verdict.FITS;
            default:
                throw new IllegalArgumentException("רמה לא מוכרת: " + level);
        }
    }

    @Override
    public String toString() {
        return "שאלה " + questionId + ": " + correct + "/" + asked;
    }
}
