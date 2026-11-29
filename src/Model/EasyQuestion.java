package Model;

/**
 * שאלה קלה: תשובה נכונה מקדמת צעד אחד, ותשובה שגויה מחזירה אותו מספר (FR-40).
 * Concrete Product בתבנית Factory Method: נוצרת רק על ידי {@link QuestionFactory.EasyQuestionFactory}.
 *
 * @author Mohamed Shini (Zebra) – Iteration 2, US-7 (FR-38, FR-40)
 */
public final class EasyQuestion extends Question {

    EasyQuestion(int id, String text, String[] answers, int correctIndex) {
        super(id, text, answers, correctIndex);
    }

    @Override
    public QuestionLevel getLevel() {
        return QuestionLevel.EASY;
    }
}
