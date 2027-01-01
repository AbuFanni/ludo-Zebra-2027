package Controller;

import static Model.Texts.t;

import java.io.IOException;
import java.util.List;

import Model.Difficulty;
import Model.GameRecord;
import Model.HistoryColumn;
import Model.HistoryLoadResult;
import Model.HistoryQuery;
import Model.HistoryRepository;
import View.HistoryPanel;

/**
 * מסך ההיסטוריה: קורא את קובץ ה-CSV, ומציג אותו לפי הסינון והמיון שהשחקן בחר (FR-58 עד FR-60).
 */
public class HistoryController {

    private final HistoryPanel view;
    private final HistoryRepository history;
    private HistoryLoadResult loaded = new HistoryLoadResult(
            java.util.Collections.<GameRecord>emptyList(), java.util.Collections.<Integer>emptyList(), 0);
    private HistoryQuery query = HistoryQuery.DEFAULT;
    /** true בזמן שהמסך מעדכן את רשימת הרמות בעצמו, כדי לא לטפל בזה כבחירה של השחקן. */
    private boolean updating;

    public HistoryController(HistoryPanel view, HistoryRepository history) {
        this.view = view;
        this.history = history;
        view.getLevelBox().addActionListener(e -> {
            if (!updating) {
                int i = view.getLevelBox().getSelectedIndex();
                query = query.withLevel(i <= 0 ? null : Difficulty.values()[i - 1]);
                show();
            }
        });
        view.onHeaderClick(column -> {
            query = query.sortBy(HistoryColumn.values()[column]);
            show();
        });
    }

    /** טוען מחדש את הקובץ. כל כניסה למסך מתחילה מכל הרמות, מהחדש לישן (FR-58). */
    public void refresh() {
        query = HistoryQuery.DEFAULT;
        try {
            loaded = history.load();
            show();
        } catch (IOException e) {
            view.showError(t("לא הצלחנו לקרוא את {0}: {1}", history.getFile().getName(), e.getMessage()));
        }
    }

    private void show() {
        List<GameRecord> all = loaded.getRecords();
        List<GameRecord> rows = query.apply(all);
        String empty = t(HistoryLoadResult.NO_GAMES);
        if (!all.isEmpty() && rows.isEmpty()) {
            empty = t("אין משחקים שמורים ברמה {0}", query.getLevel().getHebrewName());
        }
        String status = all.isEmpty() ? history.getFile().getName()
                : (query.getLevel() == null ? t("{0} משחקים", all.size()) : t("{0} מתוך {1} משחקים",
                        rows.size(), all.size()))
                + " · " + history.getFile().getName();
        updating = true;
        try {
            view.showRecords(rows, query, empty, status, loaded.getSkippedMessage());
        } finally {
            updating = false;
        }
    }
}
