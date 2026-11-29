package Model;

/**
 * שאלה קשה: תשובה נכונה מקדמת 3 צעדים, ותשובה שגויה מחזירה אותו מספר (FR-40).
 * Concrete Product בתבנית Factory Method: נוצרת רק על ידי {@link QuestionFactory.HardQuestionFactory}.
 *
 * @author Mohamed Shini (Zebra) – Iteration 2, US-7 (FR-38, FR-40)
 */
public final class HardQuestion extends Question {

    HardQuestion(int id, String text, String[] answers, int correctIndex) {
        super(id, text, answers, correctIndex);
    }

    @Override
    public QuestionLevel getLevel() {
        return QuestionLevel.HARD;
    }
}
