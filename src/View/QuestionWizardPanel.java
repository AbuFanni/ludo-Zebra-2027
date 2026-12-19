package View;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.ComponentOrientation;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;

import Model.Question;
import Model.QuestionLevel;

/**
 * Question wizard of the admin (FR-68–FR-70): every question of the bank in one table, a filter
 * by level, the number of questions in each level, and the buttons to add, edit and delete.
 * <p>
 * The screen only shows. It gets the list from the controller and keeps it to filter the rows;
 * the controller does the changes and tells the screen what to show after each one.
 * <p>
 * Everything is in one wide card in the middle of the dark screen, like the other admin screens.
 *
 * @author Waseem Abu Fanna (Zebra) – Iteration 3, US-11 (FR-68–FR-70)
 */
public class QuestionWizardPanel extends WideCardPanel {

    private static final long serialVersionUID = 1L;
    private static final String ALL_LEVELS = "כל הרמות";
    private static final String[] COLUMNS = {"מס'", "רמה", "שאלה", "תשובה נכונה"};
    private static final int TEXT_COLUMN = 2;

    private final DefaultTableModel model = new DefaultTableModel(COLUMNS, 0) {
        private static final long serialVersionUID = 1L;

        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable table = new FormStyle.Table(model);
    private final JComboBox<String> levelFilter = new JComboBox<String>();
    private final JLabel counts = UiTheme.label(" ", UiTheme.SMALL, UiTheme.MUTED);
    private final JLabel message = UiTheme.label(" ", UiTheme.SMALL, UiTheme.MUTED);
    private final JButton addButton = UiTheme.primaryButton("הוספה");
    private final JButton editButton = UiTheme.secondaryButton("עריכה");
    private final JButton deleteButton = UiTheme.secondaryButton("מחיקה");
    private final JButton passwordButton = UiTheme.secondaryButton("החלפת סיסמה");
    private final JButton exitButton = UiTheme.secondaryButton("יציאה מהאשף");

    private final List<Question> all = new ArrayList<Question>();
    private final List<Question> shown = new ArrayList<Question>();

    public QuestionWizardPanel() {
        levelFilter.addItem(ALL_LEVELS);
        for (QuestionLevel level : QuestionLevel.values()) {
            levelFilter.addItem(level.getHebrewName());
        }
        levelFilter.setFont(UiTheme.BODY);
        levelFilter.setPreferredSize(new Dimension(170, 40));
        FormStyle.combo(levelFilter);
        levelFilter.addActionListener(e -> fill());

        JPanel filter = new JPanel(new BorderLayout(8, 0));
        filter.setOpaque(false);
        filter.add(UiTheme.label("רמה:", UiTheme.BODY, UiTheme.TEXT), BorderLayout.LINE_START);
        filter.add(levelFilter, BorderLayout.CENTER);
        // the filter stands at the bottom of the title row, next to the table
        JPanel filterRow = new JPanel(new BorderLayout());
        filterRow.setOpaque(false);
        filterRow.add(filter, BorderLayout.SOUTH);

        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.add(title("ניהול שאלות"), BorderLayout.LINE_START);
        top.add(filterRow, BorderLayout.LINE_END);
        content.add(top, BorderLayout.NORTH);

        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setComponentOrientation(ComponentOrientation.RIGHT_TO_LEFT);
        table.setDefaultRenderer(Object.class, new CellRenderer());
        table.getColumnModel().getColumn(0).setPreferredWidth(56);
        table.getColumnModel().getColumn(1).setPreferredWidth(96);
        table.getColumnModel().getColumn(TEXT_COLUMN).setPreferredWidth(560);
        table.getColumnModel().getColumn(3).setPreferredWidth(300);
        JScrollPane scroll = new JScrollPane(table);
        scroll.setComponentOrientation(ComponentOrientation.RIGHT_TO_LEFT);
        FormStyle.scroll(scroll);
        content.add(scroll, BorderLayout.CENTER);

        // edit and delete work on the chosen row, so they wait for a choice
        table.getSelectionModel().addListSelectionListener(e -> updateRowButtons());
        updateRowButtons();

        // the two groups stand on the two edges of the table; a grid has no space on its own edges
        JPanel changes = new JPanel(new GridLayout(1, 3, 10, 0));
        changes.setOpaque(false);
        for (JButton b : new JButton[]{addButton, editButton, deleteButton}) {
            b.setPreferredSize(new Dimension(116, 46));
            changes.add(b);
        }
        JPanel account = new JPanel(new GridLayout(1, 2, 10, 0));
        account.setOpaque(false);
        for (JButton b : new JButton[]{passwordButton, exitButton}) {
            b.setPreferredSize(new Dimension(160, 46));
            account.add(b);
        }
        JPanel buttons = new JPanel(new BorderLayout());
        buttons.setOpaque(false);
        buttons.add(changes, BorderLayout.LINE_START);
        buttons.add(account, BorderLayout.LINE_END);

        JPanel status = new JPanel(new BorderLayout());
        status.setOpaque(false);
        status.add(counts, BorderLayout.LINE_START);
        status.add(message, BorderLayout.LINE_END);

        JPanel bottom = new JPanel(new GridLayout(2, 1, 0, 10));
        bottom.setOpaque(false);
        bottom.add(status);
        bottom.add(buttons);
        content.add(bottom, BorderLayout.SOUTH);

        applyComponentOrientation(ComponentOrientation.RIGHT_TO_LEFT);
    }

    /** Shows the questions of the bank, with the filter back on all levels and no message. */
    public void showQuestions(List<Question> questions) {
        all.clear();
        all.addAll(questions);
        message.setText(" ");
        addButton.setEnabled(true);
        levelFilter.setSelectedIndex(0);
        fill();
    }

    /** Shows the bank after a change. The chosen level stays, so the admin keeps the same view. */
    public void refresh(List<Question> questions) {
        all.clear();
        all.addAll(questions);
        fill();
    }

    /** Says what the last action did, next to the counts. */
    public void showMessage(String text) {
        message.setForeground(UiTheme.MUTED);
        message.setText(text);
    }

    /** Says why the last action was refused, next to the counts. */
    public void showRefusal(String text) {
        message.setForeground(UiTheme.ERROR);
        message.setText(text);
    }

    /** @return the text next to the counts; empty when there is none */
    public String getMessageText() {
        return message.getText().trim();
    }

    /** @return the question of the chosen row, or null when no row is chosen */
    public Question getSelectedQuestion() {
        int row = table.getSelectedRow();
        return row < 0 || row >= shown.size() ? null : shown.get(row);
    }

    /** Chooses the row of the question with this id, when it is shown. */
    public void select(int id) {
        for (int i = 0; i < shown.size(); i++) {
            if (shown.get(i).getId() == id) {
                table.setRowSelectionInterval(i, i);
                table.scrollRectToVisible(table.getCellRect(i, 0, true));
                return;
            }
        }
        table.clearSelection();
    }

    /**
     * Asks the admin to confirm the delete of one question (FR-70).
     *
     * @return true when the admin said yes
     */
    public boolean confirmDelete(Question question) {
        return Dialogs.confirm(this, "מחיקת שאלה",
                "למחוק את שאלה " + question.getId() + "? אי אפשר לבטל את המחיקה.", "מחיקה", "ביטול");
    }

    private void updateRowButtons() {
        boolean chosen = table.getSelectedRow() >= 0;
        editButton.setEnabled(chosen);
        deleteButton.setEnabled(chosen);
    }

    /** Shows a reading error instead of the table rows. Nothing can be added to a bank that was not read. */
    public void showError(String text) {
        all.clear();
        shown.clear();
        model.setRowCount(0);
        message.setText(" ");
        addButton.setEnabled(false);
        counts.setForeground(UiTheme.ERROR);
        counts.setText(text);
    }

    /** Fills the table by the chosen level, and writes how many questions each level has. */
    private void fill() {
        QuestionLevel wanted = getSelectedLevel();
        shown.clear();
        model.setRowCount(0);
        for (Question q : all) {
            if (wanted == null || q.getLevel() == wanted) {
                shown.add(q);
                model.addRow(new Object[]{
                        q.getId(), q.getLevel().getHebrewName(), q.getText(), q.getCorrectAnswer()});
            }
        }
        StringBuilder text = new StringBuilder();
        for (QuestionLevel level : QuestionLevel.values()) {
            text.append(level.getHebrewName()).append(": ").append(count(level)).append("  ·  ");
        }
        text.append("סך הכול: ").append(all.size());
        if (wanted != null) {
            text.append("  ·  מוצגות: ").append(shown.size());
        }
        counts.setForeground(UiTheme.MUTED);
        counts.setText(text.toString());
    }

    /** @return number of questions of one level in the whole bank (not only the shown rows) */
    public int count(QuestionLevel level) {
        int n = 0;
        for (Question q : all) {
            if (q.getLevel() == level) {
                n++;
            }
        }
        return n;
    }

    /** @return the level chosen in the filter, or null for all levels */
    public QuestionLevel getSelectedLevel() {
        int index = levelFilter.getSelectedIndex();
        return index <= 0 ? null : QuestionLevel.values()[index - 1];
    }

    /** Chooses a level in the filter; null shows all levels. */
    public void setSelectedLevel(QuestionLevel level) {
        levelFilter.setSelectedIndex(level == null ? 0 : level.ordinal() + 1);
    }

    /** @return the questions in the table now, in the order of the rows */
    public List<Question> getShownQuestions() {
        return new ArrayList<Question>(shown);
    }

    /** @return the text under the table: the counts, or the error */
    public String getStatusText() {
        return counts.getText();
    }

    public JButton getAddButton() {
        return addButton;
    }

    public JButton getEditButton() {
        return editButton;
    }

    public JButton getDeleteButton() {
        return deleteButton;
    }

    public JButton getPasswordButton() {
        return passwordButton;
    }

    public JButton getExitButton() {
        return exitButton;
    }

    /**
     * Number and level in the middle, and the level on a small patch in the colour of its question
     * squares on the board. A text cell starts on the side its language starts from, so an English
     * question reads from the left and a Hebrew one from the right. Text with no letters, like the
     * answer "3", starts from the left.
     */
    private static final class CellRenderer extends DefaultTableCellRenderer {

        private static final long serialVersionUID = 1L;
        private static final int LEVEL_COLUMN = 1;

        /** The colour of the patch behind the level; null in the other columns. */
        private Color patch;

        @Override
        public Component getTableCellRendererComponent(JTable t, Object value, boolean selected,
                boolean focus, int row, int column) {
            super.getTableCellRendererComponent(t, value, selected, focus, row, column);
            String text = String.valueOf(value);
            if (column < TEXT_COLUMN) {
                setHorizontalAlignment(CENTER);
            } else {
                setHorizontalAlignment(TextDirection.startsLeftToRight(text, true) ? LEFT : RIGHT);
            }
            setToolTipText(column >= TEXT_COLUMN ? text : null);
            patch = null;
            if (column == LEVEL_COLUMN) {
                for (QuestionLevel level : QuestionLevel.values()) {
                    if (level.getHebrewName().equals(text)) {
                        patch = UiTheme.question(level);
                    }
                }
            }
            return this;
        }

        @Override
        protected void paintComponent(Graphics g) {
            if (patch == null) {
                super.paintComponent(g);
                return;
            }
            Graphics2D g2 = (Graphics2D) g.create();
            ZebraArt.smooth(g2);
            g2.setColor(getBackground());
            g2.fillRect(0, 0, getWidth(), getHeight());
            g2.setFont(getFont());
            FontMetrics fm = g2.getFontMetrics();
            double width = fm.stringWidth(getText()) + 24;
            double height = 26;
            g2.setColor(patch);
            g2.fill(new RoundRectangle2D.Double((getWidth() - width) / 2, (getHeight() - height) / 2, width, height,
                    height, height));
            g2.setColor(UiTheme.INK);
            g2.drawString(getText(), (float) ((getWidth() - width) / 2 + 12),
                    (float) ((getHeight() - fm.getHeight()) / 2.0 + fm.getAscent()));
            g2.dispose();
        }
    }
}
