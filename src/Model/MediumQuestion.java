package Model;

/**
 * שאלה בינונית: תשובה נכונה מקדמת 2 צעדים, ותשובה שגויה מחזירה אותו מספר (FR-40).
 * Concrete Product בתבנית Factory Method: נוצרת רק על ידי {@link QuestionFactory.MediumQuestionFactory}.
 *
 * @author Mohamed Shini (Zebra) – Iteration 2, US-7 (FR-38, FR-40)
 */
public final class MediumQuestion extends Question {

    MediumQuestion(int id, String text, String[] answers, int correctIndex) {
        super(id, text, answers, correctIndex);
    }

    @Override
    public QuestionLevel getLevel() {
        return QuestionLevel.MEDIUM;
    }
}
