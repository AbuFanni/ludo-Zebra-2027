package View;

import static Model.Texts.t;

import java.awt.ComponentOrientation;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

import Model.Question;
import Model.QuestionLevel;

/**
 * Form of one question in the wizard (FR-69, FR-70): level, text, 4 answers and which answer is
 * correct. The same form adds a new question and edits an old one.
 * <p>
 * The screen only collects what the admin typed. The checks are in the model, and the message of a
 * refused question is shown on the error line (FR-71).
 *
 * @author Waseem Abu Fanna (Zebra) – Iteration 3, US-11 (FR-69–FR-71)
 */
public class QuestionFormPanel extends AdminFormPanel {

    private static final long serialVersionUID = 1L;
    private static final int WIDE = 440;
    private static final String CHOOSE = "בחרו";

    private final JComboBox<String> levelBox = addField(t("רמת קושי"), new JComboBox<String>(), WIDE);
    private final JTextField textField = addField(t("השאלה"), new JTextField(), WIDE);
    private final JTextField[] answerFields = new JTextField[Question.ANSWERS];
    private final JComboBox<String> correctBox;
    private final JButton saveButton = UiTheme.primaryButton(t("שמירה"));
    private final JButton cancelButton = UiTheme.secondaryButton(t("ביטול"));

    /** Id of the question being edited; 0 while a new question is added. */
    private int editedId;

    public QuestionFormPanel() {
        super(t("שאלה חדשה"), false);
        levelBox.addItem(t(CHOOSE));
        for (QuestionLevel level : QuestionLevel.values()) {
            levelBox.addItem(level.getHebrewName());
        }
        for (int i = 0; i < answerFields.length; i++) {
            answerFields[i] = addField(t("תשובה {0}", i + 1), new JTextField(), WIDE);
        }
        correctBox = addField(t("התשובה הנכונה"), new JComboBox<String>(), WIDE);
        correctBox.addItem(t(CHOOSE));
        for (int i = 1; i <= Question.ANSWERS; i++) {
            correctBox.addItem(t("תשובה {0}", i));
        }
        addButtons(saveButton, cancelButton);
        applyComponentOrientation(UiTheme.orientation());
        followText(textField);
        for (JTextField f : answerFields) {
            followText(f);
        }
        showNew();
    }

    /** Makes a field read from the side its text starts from; an empty field starts from the right. */
    private static void followText(JTextField field) {
        field.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                turn();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                turn();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                turn();
            }

            private void turn() {
                // a document may not be changed while it reports a change, so the turn waits its turn
                SwingUtilities.invokeLater(() -> {
                    boolean ltr = TextDirection.startsLeftToRight(field.getText(), false);
                    field.setComponentOrientation(
                            ltr ? ComponentOrientation.LEFT_TO_RIGHT : ComponentOrientation.RIGHT_TO_LEFT);
                });
            }
        });
    }

    /** Empties the form for a new question. */
    public void showNew() {
        editedId = 0;
        setHeading(t("שאלה חדשה"));
        setSubtitle(t("לכל שאלה: טקסט, 4 תשובות שונות, תשובה נכונה אחת ורמת קושי."));
        levelBox.setSelectedIndex(0);
        textField.setText("");
        for (JTextField f : answerFields) {
            f.setText("");
        }
        correctBox.setSelectedIndex(0);
        clearError();
        textField.requestFocusInWindow();
    }

    /** Fills the form with a question of the bank, to edit it. */
    public void showEdit(Question question) {
        editedId = question.getId();
        setHeading(t("עריכת שאלה {0}", question.getId()));
        setSubtitle(t("אפשר לשנות כל שדה. השינוי נשמר מיד ויחול מהמשחק הבא."));
        levelBox.setSelectedIndex(question.getLevel().ordinal() + 1);
        textField.setText(question.getText());
        for (int i = 0; i < answerFields.length; i++) {
            answerFields[i].setText(question.getAnswers().get(i));
        }
        correctBox.setSelectedIndex(question.getCorrectIndex() + 1);
        clearError();
        textField.requestFocusInWindow();
    }

    /** @return id of the question being edited, or 0 when the form adds a new question */
    public int getEditedId() {
        return editedId;
    }

    /** @return the chosen level, or null when none was chosen */
    public QuestionLevel getLevel() {
        int index = levelBox.getSelectedIndex();
        return index <= 0 ? null : QuestionLevel.values()[index - 1];
    }

    public String getQuestionText() {
        return textField.getText();
    }

    /** @return the 4 answers as typed, in the order of the form */
    public List<String> getAnswers() {
        List<String> answers = new ArrayList<String>();
        for (JTextField f : answerFields) {
            answers.add(f.getText());
        }
        return answers;
    }

    /** @return index of the correct answer, 0 to 3, or -1 when none was chosen */
    public int getCorrectIndex() {
        return correctBox.getSelectedIndex() - 1;
    }

    /** Fills the form with values; null level or -1 leaves that choice empty. */
    public void setValues(QuestionLevel level, String text, List<String> answers, int correctIndex) {
        levelBox.setSelectedIndex(level == null ? 0 : level.ordinal() + 1);
        textField.setText(text);
        for (int i = 0; i < answerFields.length; i++) {
            answerFields[i].setText(answers.get(i));
        }
        correctBox.setSelectedIndex(correctIndex + 1);
    }

    public JButton getSaveButton() {
        return saveButton;
    }

    public JButton getCancelButton() {
        return cancelButton;
    }
}
