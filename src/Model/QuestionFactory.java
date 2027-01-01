package Model;

import static Model.Texts.t;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Factory Method: יוצר שאלות לפי רמה (SDP 6.2).
 * <p>
 * לכל רמה יש יוצר משלה ({@link #forLevel(QuestionLevel)}). המתודה {@link #create} בודקת את השאלה
 * באותו אופן לכל הרמות, ואז קוראת ל-Factory Method {@link #newQuestion}, שכל יוצר מממש כדי ליצור את
 * סוג השאלה שלו: {@link EasyQuestion}, {@link MediumQuestion} או {@link HardQuestion}. מי שקורא שאלות (הקובץ, המאגר ההתחלתי, ובאיטרציה 3 אשף
 * המנהל) לא יוצר {@link Question} בעצמו, ולכן אי אפשר שתגיע למשחק שאלה פגומה (FR-43, FR-71).
 * הוספת רמה חדשה משנה רק את {@link QuestionLevel} ואת היוצר שלה.
 *
 * @author Mohamed Shini (Zebra) – Iteration 2, US-7 (FR-38, FR-43)
 */
public abstract class QuestionFactory {

    private static final QuestionFactory EASY = new EasyQuestionFactory();
    private static final QuestionFactory MEDIUM = new MediumQuestionFactory();
    private static final QuestionFactory HARD = new HardQuestionFactory();

    QuestionFactory() {
    }

    /** @return היוצר של השאלות ברמה */
    public static QuestionFactory forLevel(QuestionLevel level) {
        switch (level) {
            case EASY:
                return EASY;
            case MEDIUM:
                return MEDIUM;
            case HARD:
                return HARD;
            default:
                throw new IllegalArgumentException("Unknown level: " + level);
        }
    }

    /**
     * Factory Method: יוצר את סוג השאלה של היוצר הזה. נקרא רק מ-{@link #create}, אחרי שהנתונים נבדקו
     * ונוקו.
     */
    protected abstract Question newQuestion(int id, String text, String[] answers, int correctIndex);

    /**
     * יוצר שאלה ברמה של היוצר, אחרי בדיקה שהיא תקינה.
     *
     * @param id           המזהה במאגר, מספר חיובי
     * @param text         טקסט השאלה
     * @param answers      בדיוק 4 תשובות שונות זו מזו
     * @param correctIndex האינדקס של התשובה הנכונה, 0 עד 3
     * @return שאלה חדשה
     * @throws IllegalArgumentException עם הסבר מה חסר או שגוי
     */
    public final Question create(int id, String text, List<String> answers, int correctIndex) {
        if (id <= 0) {
            throw new IllegalArgumentException(t("מזהה השאלה חייב להיות מספר חיובי"));
        }
        String cleanText = clean(text, t("טקסט השאלה"));
        if (answers == null || answers.size() != Question.ANSWERS) {
            throw new IllegalArgumentException(t("לשאלה צריכות להיות בדיוק 4 תשובות"));
        }
        String[] clean = new String[Question.ANSWERS];
        Set<String> seen = new HashSet<String>();
        for (int i = 0; i < Question.ANSWERS; i++) {
            clean[i] = clean(answers.get(i), t("תשובה {0}", i + 1));
            if (!seen.add(clean[i].toLowerCase())) {
                throw new IllegalArgumentException(t("תשובה {0} זהה לתשובה אחרת", i + 1));
            }
        }
        if (correctIndex < 0 || correctIndex >= Question.ANSWERS) {
            throw new IllegalArgumentException(t("התשובה הנכונה חייבת להיות 1 עד 4"));
        }
        return newQuestion(id, cleanText, clean, correctIndex);
    }

    /** מוריד רווחים מהקצוות ובודק שהשדה לא ריק ושאין בו טאב או ירידת שורה (שמפרידים בקובץ). */
    private static String clean(String value, String field) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException(t("{0} ריק", field));
        }
        if (value.indexOf('\t') >= 0 || value.indexOf('\n') >= 0 || value.indexOf('\r') >= 0) {
            throw new IllegalArgumentException(t("{0} מכיל טאב או ירידת שורה", field));
        }
        return value.trim();
    }

    /** יוצר שאלות קלות: תשובה נכונה מקדמת צעד אחד. */
    static final class EasyQuestionFactory extends QuestionFactory {
        @Override
        protected Question newQuestion(int id, String text, String[] answers, int correctIndex) {
            return new EasyQuestion(id, text, answers, correctIndex);
        }
    }

    /** יוצר שאלות בינוניות: 2 צעדים. */
    static final class MediumQuestionFactory extends QuestionFactory {
        @Override
        protected Question newQuestion(int id, String text, String[] answers, int correctIndex) {
            return new MediumQuestion(id, text, answers, correctIndex);
        }
    }

    /** יוצר שאלות קשות: 3 צעדים. */
    static final class HardQuestionFactory extends QuestionFactory {
        @Override
        protected Question newQuestion(int id, String text, String[] answers, int correctIndex) {
            return new HardQuestion(id, text, answers, correctIndex);
        }
    }
}
