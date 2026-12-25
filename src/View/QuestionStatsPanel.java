package View;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.ComponentOrientation;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableCellRenderer;

import Model.Question;
import Model.QuestionLevel;
import Model.QuestionStat;

/**
 * מסך הסטטיסטיקה של המנהל (בונוס, מטלה 7): לכל שאלה כמה פעמים נשאלה, כמה ענו נכון, אחוז
 * ההצלחה, והאם הוא מתאים לרמה שלה.
 * <p>
 * שאלות שהרמה שלהן לא מתאימה לתשובות (קשה או קלה מהצפוי) מופיעות ראשונות ובצבע, כי אותן כדאי
 * למנהל לבדוק. אחריהן השאלות שנשאלו הכי הרבה, ובסוף שאלות שעוד לא נשאלו.
 * <p>
 * המסך רק מציג. ה-Controller קורא את הנתונים ומחליט מה קורה בלחיצה על הכפתורים.
 *
 * @author Nor Eldin Khatib (Zebra) – בונוס, מטלה 7: סטטיסטיקת שאלות
 */
public class QuestionStatsPanel extends WideCardPanel {

    private static final long serialVersionUID = 1L;
    private static final String[] COLUMNS = {"מס'", "רמה", "שאלה", "נשאלה", "ענו נכון", "הצלחה", "התאמה לרמה"};
    private static final int LEVEL_COLUMN = 1;
    private static final int TEXT_COLUMN = 2;
    private static final int VERDICT_COLUMN = 6;
    /** כתום-אדום רך לשורה של שאלה שהרמה שלה לא מתאימה. */
    private static final Color MISMATCH = new Color(0xFBE0CC);

    private final DefaultTableModel model = new DefaultTableModel(COLUMNS, 0) {
        private static final long serialVersionUID = 1L;

        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable table = new FormStyle.Table(model) {
        private static final long serialVersionUID = 1L;

        @Override
        public Component prepareRenderer(TableCellRenderer renderer, int row, int column) {
            Component c = super.prepareRenderer(renderer, row, column);
            if (isMismatch(row)) {
                c.setBackground(MISMATCH); // אחרי הפסים של הטבלה, כדי שהצבע יישאר
            }
            return c;
        }
    };
    private final JLabel summary = UiTheme.label(" ", UiTheme.SMALL, UiTheme.MUTED);
    private final JLabel message = UiTheme.label(" ", UiTheme.SMALL, UiTheme.MUTED);
    private final JButton resetButton = UiTheme.secondaryButton("איפוס הנתונים");
    private final JButton backButton = UiTheme.primaryButton("חזרה לשאלות");

    /** השורות שמוצגות, לפי הסדר שבטבלה. */
    private final List<Row> rows = new ArrayList<Row>();

    public QuestionStatsPanel() {
        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.add(title("סטטיסטיקת שאלות", false), BorderLayout.LINE_START);
        JLabel rule = UiTheme.label("<html>מתאימה לרמה: קלה " + QuestionStat.EASY_MIN + "% ומעלה · בינונית "
                + QuestionStat.MEDIUM_MIN + "% עד " + QuestionStat.MEDIUM_MAX + "% · קשה עד " + QuestionStat.HARD_MAX
                + "%<br>קובעים רק אחרי " + QuestionStat.MIN_ANSWERS + " תשובות לפחות</html>",
                UiTheme.SMALL, UiTheme.MUTED);
        JPanel ruleRow = new JPanel(new BorderLayout());
        ruleRow.setOpaque(false);
        ruleRow.add(rule, BorderLayout.SOUTH);
        top.add(ruleRow, BorderLayout.LINE_END);
        content.add(top, BorderLayout.NORTH);

        table.setComponentOrientation(ComponentOrientation.RIGHT_TO_LEFT);
        table.setDefaultRenderer(Object.class, new CellRenderer());
        table.setRowSelectionAllowed(false);
        int[] widths = {56, 96, 520, 80, 86, 80, 140};
        for (int i = 0; i < widths.length; i++) {
            table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        }
        JScrollPane scroll = new JScrollPane(table);
        scroll.setComponentOrientation(ComponentOrientation.RIGHT_TO_LEFT);
        FormStyle.scroll(scroll);
        content.add(scroll, BorderLayout.CENTER);

        JPanel buttons = new JPanel(new GridLayout(1, 2, 10, 0));
        buttons.setOpaque(false);
        for (JButton b : new JButton[]{backButton, resetButton}) {
            b.setPreferredSize(new Dimension(170, 46));
            buttons.add(b);
        }
        JPanel buttonRow = new JPanel(new BorderLayout());
        buttonRow.setOpaque(false);
        buttonRow.add(buttons, BorderLayout.LINE_START);

        JPanel status = new JPanel(new BorderLayout());
        status.setOpaque(false);
        status.add(summary, BorderLayout.LINE_START);
        status.add(message, BorderLayout.LINE_END);

        JPanel bottom = new JPanel(new GridLayout(2, 1, 0, 10));
        bottom.setOpaque(false);
        bottom.add(status);
        bottom.add(buttonRow);
        content.add(bottom, BorderLayout.SOUTH);

        applyComponentOrientation(ComponentOrientation.RIGHT_TO_LEFT);
    }

    /**
     * מציג את כל השאלות של המאגר עם הנתונים שלהן.
     *
     * @param questions כל השאלות של המאגר
     * @param stats     הנתונים לפי מספר שאלה; שאלה שלא מופיעה עוד לא נשאלה
     */
    public void showStats(List<Question> questions, Map<Integer, QuestionStat> stats) {
        rows.clear();
        for (Question q : questions) {
            QuestionStat s = stats.get(q.getId());
            rows.add(new Row(q, s == null ? QuestionStat.none(q.getId()) : s));
        }
        Collections.sort(rows, ORDER);
        model.setRowCount(0);
        int asked = 0;
        int answers = 0;
        int mismatches = 0;
        for (Row r : rows) {
            int rate = r.stat.getSuccessRate();
            model.addRow(new Object[]{r.question.getId(), r.question.getLevel().getHebrewName(), r.question.getText(),
                    r.stat.getAsked(), r.stat.getCorrect(), rate < 0 ? "–" : rate + "%",
                    r.verdict().getHebrewName()});
            if (r.stat.getAsked() > 0) {
                asked++;
            }
            answers += r.stat.getAsked();
            if (r.verdict().isMismatch()) {
                mismatches++;
            }
        }
        summary.setForeground(mismatches > 0 ? UiTheme.ERROR : UiTheme.MUTED);
        summary.setText("נשאלו " + asked + " מתוך " + rows.size() + " שאלות  ·  " + answers + " תשובות  ·  "
                + (mismatches == 0 ? "כל השאלות שנבדקו מתאימות לרמה" : mismatches + " לבדיקה: הרמה לא מתאימה"));
        message.setForeground(UiTheme.MUTED);
        message.setText(" ");
        resetButton.setEnabled(answers > 0);
    }

    /** מציג שגיאת קריאה במקום הטבלה. */
    public void showError(String text) {
        rows.clear();
        model.setRowCount(0);
        message.setText(" ");
        resetButton.setEnabled(false);
        summary.setForeground(UiTheme.ERROR);
        summary.setText(text);
    }

    /** כותב מה הפעולה האחרונה עשתה. */
    public void showMessage(String text) {
        message.setForeground(UiTheme.MUTED);
        message.setText(text);
    }

    /** כותב למה הפעולה האחרונה לא הצליחה. */
    public void showRefusal(String text) {
        message.setForeground(UiTheme.ERROR);
        message.setText(text);
    }

    /** @return true אם המנהל אישר למחוק את כל הנתונים */
    public boolean confirmReset() {
        return Dialogs.confirm(this, "איפוס הסטטיסטיקה",
                "למחוק את כל הנתונים על התשובות? השאלות עצמן לא ישתנו. אי אפשר לבטל את האיפוס.", "איפוס", "ביטול");
    }

    /** @return מספרי השאלות לפי סדר השורות בטבלה */
    public List<Integer> getShownIds() {
        List<Integer> ids = new ArrayList<Integer>();
        for (Row r : rows) {
            ids.add(r.question.getId());
        }
        return ids;
    }

    /** @return הטקסט שמתחת לטבלה: הסיכום או השגיאה */
    public String getSummaryText() {
        return summary.getText();
    }

    /** @return התוכן של תא בטבלה, כמו שהוא מוצג */
    public Object getValueAt(int row, int column) {
        return model.getValueAt(row, column);
    }

    public int getRowCount() {
        return model.getRowCount();
    }

    public JButton getResetButton() {
        return resetButton;
    }

    public JButton getBackButton() {
        return backButton;
    }

    private boolean isMismatch(int row) {
        return row >= 0 && row < rows.size() && rows.get(row).verdict().isMismatch();
    }

    /** שאלה והנתונים שלה. */
    private static final class Row {
        final Question question;
        final QuestionStat stat;

        Row(Question question, QuestionStat stat) {
            this.question = question;
            this.stat = stat;
        }

        QuestionStat.Verdict verdict() {
            return stat.verdict(question.getLevel());
        }
    }

    /** קודם שאלות לבדיקה, אחר כך לפי כמה פעמים נשאלו (מהרבה למעט), ובתיקו לפי המספר. */
    private static final Comparator<Row> ORDER = new Comparator<Row>() {
        @Override
        public int compare(Row a, Row b) {
            boolean ma = a.verdict().isMismatch();
            boolean mb = b.verdict().isMismatch();
            if (ma != mb) {
                return ma ? -1 : 1;
            }
            if (a.stat.getAsked() != b.stat.getAsked()) {
                return b.stat.getAsked() - a.stat.getAsked();
            }
            return a.question.getId() - b.question.getId();
        }
    };

    /** הרמה על פס בצבע של משבצות השאלה שלה, ושורה לבדיקה בצבע כתום רך. */
    private final class CellRenderer extends FormStyle.Cell {

        private static final long serialVersionUID = 1L;

        @Override
        public Component getTableCellRendererComponent(JTable t, Object value, boolean selected,
                boolean focus, int row, int column) {
            super.getTableCellRendererComponent(t, value, false, false, row, column);
            String text = String.valueOf(value);
            if (column == TEXT_COLUMN) {
                setHorizontalAlignment(TextDirection.startsLeftToRight(text, true) ? LEFT : RIGHT);
                setToolTipText(text);
            } else {
                setHorizontalAlignment(CENTER);
                setToolTipText(null);
            }
            patch = null;
            if (column == LEVEL_COLUMN) {
                for (QuestionLevel level : QuestionLevel.values()) {
                    if (level.getHebrewName().equals(text)) {
                        patch = UiTheme.question(level);
                    }
                }
            }
            setFont(column == VERDICT_COLUMN && isMismatch(row) ? UiTheme.BODY.deriveFont(Font.BOLD) : UiTheme.BODY);
            return this;
        }
    }
}
