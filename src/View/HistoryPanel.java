package View;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.ComponentOrientation;
import java.awt.FlowLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.List;
import java.util.function.IntConsumer;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;

import Model.Difficulty;
import Model.GameRecord;
import Model.HistoryColumn;
import Model.HistoryQuery;

/**
 * מסך היסטוריית המשחקים: טבלה של המשחקים שנשמרו בקובץ ה-CSV (FR-58), סינון לפי רמה,
 * ומיון בלחיצה על כותרת עמודה (FR-59), "אין משחקים שמורים" והודעה על שורה פגומה (FR-60).
 * <p>
 * המסך רק מציג: איזה משחקים ובאיזה סדר מחליט {@link HistoryQuery} שב-Model.
 */
public class HistoryPanel extends JPanel {

    private static final String TABLE = "table";
    private static final String EMPTY = "empty";
    /** האפשרות הראשונה ברשימת הרמות. */
    public static final String ALL_LEVELS = "כל הרמות";

    private final DefaultTableModel model = new DefaultTableModel(titles(), 0) {
        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final JTable table = new JTable(model);
    private final JComboBox<String> levelBox = new JComboBox<String>();
    private final CardLayout cards = new CardLayout();
    private final JPanel center = new JPanel(cards);
    private final JLabel emptyLabel = UiTheme.label(" ", UiTheme.SUBTITLE, UiTheme.MUTED);
    private final JLabel status = UiTheme.label(" ", UiTheme.SMALL, UiTheme.MUTED);
    private final JLabel warning = UiTheme.label(" ", UiTheme.SMALL, UiTheme.ERROR);
    private final JButton backButton = UiTheme.secondaryButton("חזרה לתפריט");

    public HistoryPanel() {
        setLayout(new BorderLayout(0, 12));
        setBackground(UiTheme.BACKGROUND);
        setBorder(new EmptyBorder(24, 40, 24, 40));

        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.add(UiTheme.label("היסטוריית משחקים", UiTheme.HEADING, UiTheme.PRIMARY), BorderLayout.LINE_START);
        JPanel filter = new JPanel(new FlowLayout(FlowLayout.LEADING, 8, 0));
        filter.setOpaque(false);
        filter.add(UiTheme.label("רמה:", UiTheme.BODY, UiTheme.TEXT));
        levelBox.addItem(ALL_LEVELS);
        for (Difficulty d : Difficulty.values()) {
            levelBox.addItem(d.getHebrewName());
        }
        levelBox.setFont(UiTheme.BODY);
        filter.add(levelBox);
        top.add(filter, BorderLayout.LINE_END);
        add(top, BorderLayout.NORTH);

        table.setFont(UiTheme.BODY);
        table.setRowHeight(28);
        table.getTableHeader().setFont(UiTheme.BODY.deriveFont(java.awt.Font.BOLD));
        table.getTableHeader().setReorderingAllowed(false);
        table.getTableHeader().setToolTipText("לחצו על כותרת כדי למיין; לחיצה נוספת הופכת את הכיוון");
        table.setComponentOrientation(ComponentOrientation.RIGHT_TO_LEFT);
        DefaultTableCellRenderer centered = new DefaultTableCellRenderer();
        centered.setHorizontalAlignment(JLabel.CENTER);
        table.setDefaultRenderer(Object.class, centered);
        table.getColumnModel().getColumn(0).setPreferredWidth(50);
        table.getColumnModel().getColumn(2).setPreferredWidth(200);
        JScrollPane scroll = new JScrollPane(table);
        scroll.setComponentOrientation(ComponentOrientation.RIGHT_TO_LEFT);

        emptyLabel.setHorizontalAlignment(JLabel.CENTER);
        JPanel emptyPanel = new JPanel(new BorderLayout());
        emptyPanel.setBackground(UiTheme.SURFACE);
        emptyPanel.add(emptyLabel, BorderLayout.CENTER);
        center.setOpaque(false);
        center.add(scroll, TABLE);
        center.add(emptyPanel, EMPTY);
        add(center, BorderLayout.CENTER);

        JPanel bottom = new JPanel(new BorderLayout());
        bottom.setOpaque(false);
        JPanel texts = new JPanel(new java.awt.GridLayout(2, 1));
        texts.setOpaque(false);
        texts.add(status);
        texts.add(warning);
        bottom.add(texts, BorderLayout.LINE_START);
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        buttons.setOpaque(false);
        buttons.add(backButton);
        bottom.add(buttons, BorderLayout.LINE_END);
        add(bottom, BorderLayout.SOUTH);
        applyComponentOrientation(ComponentOrientation.RIGHT_TO_LEFT);
    }

    private static Object[] titles() {
        HistoryColumn[] cols = HistoryColumn.values();
        Object[] t = new Object[cols.length];
        for (int i = 0; i < cols.length; i++) {
            t[i] = cols[i].getTitle();
        }
        return t;
    }

    /**
     * ממלא את הטבלה בדיוק בסדר שקיבל, ומסמן את עמודת המיון בחץ.
     *
     * @param rows       המשחקים להצגה, כבר מסוננים וממוינים
     * @param query      הסינון והמיון הנוכחיים
     * @param emptyText  הטקסט במקום הטבלה כשאין שורות, למשל "אין משחקים שמורים"
     * @param statusText שורת המצב, למשל "3 מתוך 7 משחקים"
     * @param warningText הודעה על שורות פגומות, או ריק
     */
    public void showRecords(List<GameRecord> rows, HistoryQuery query, String emptyText,
                            String statusText, String warningText) {
        model.setRowCount(0);
        for (GameRecord r : rows) {
            Difficulty d = Difficulty.fromCsvName(r.getDifficulty());
            model.addRow(new Object[]{
                    r.getGameId(), d == null ? r.getDifficulty() : d.getHebrewName(), r.getTimestamp().replace(";", "  "),
                    r.getPlace(1), r.getPlace(2), r.getPlace(3), r.getPlace(4), r.getDuration()
            });
        }
        HistoryColumn[] cols = HistoryColumn.values();
        for (int i = 0; i < cols.length; i++) {
            String arrow = cols[i] == query.getColumn() ? (query.isAscending() ? " ▲" : " ▼") : "";
            table.getColumnModel().getColumn(table.convertColumnIndexToView(i)).setHeaderValue(cols[i].getTitle() + arrow);
        }
        table.getTableHeader().repaint();
        levelBox.setSelectedIndex(query.getLevel() == null ? 0 : query.getLevel().ordinal() + 1);
        emptyLabel.setText(emptyText);
        cards.show(center, rows.isEmpty() ? EMPTY : TABLE);
        status.setText(statusText);
        warning.setText(warningText == null || warningText.isEmpty() ? " " : warningText);
    }

    /** מציג שגיאת קריאה של הקובץ. */
    public void showError(String message) {
        model.setRowCount(0);
        emptyLabel.setText(" ");
        cards.show(center, EMPTY);
        status.setText(" ");
        warning.setText(message);
    }

    /** @return רשימת הרמות: אינדקס 0 הוא "כל הרמות", ואחריו הרמות לפי הסדר של {@link Difficulty} */
    public JComboBox<String> getLevelBox() {
        return levelBox;
    }

    /** @param onColumn מקבל את מספר העמודה (לפי הסדר של {@link HistoryColumn}) שהכותרת שלה נלחצה */
    public void onHeaderClick(final IntConsumer onColumn) {
        table.getTableHeader().addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                int view = table.columnAtPoint(e.getPoint());
                if (view >= 0) {
                    onColumn.accept(table.convertColumnIndexToModel(view));
                }
            }
        });
    }

    public JButton getBackButton() {
        return backButton;
    }
}
