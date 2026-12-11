package Controller;

import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.List;

import Model.AdminAccount;
import Model.GameSettings;
import Model.HistoryRepository;
import Model.Player;
import Model.QuestionRepository;
import View.Dialogs;
import View.MainFrame;

/**
 * הניווט בין המסכים ואישור היציאה (FR-01, FR-02).
 * <p>
 * מחליף את המאזינים של {@code WindowInterface.WindowInterf} בפרויקט המקור (מעבר בין פאנלים
 * וסגירת החלון). כאן כל ההחלטות על מעברים נמצאות ב-Controller, והמסכים רק מציגים.
 *
 * @author Nour Eldin Khatib (Zebra) – Iteration 1, SDP table 2
 */
public class MainController {

    private final MainFrame frame;
    private final SetupController setupController;
    private final GameController gameController;
    private final HistoryController historyController;
    private final AdminController adminController;

    public MainController(MainFrame frame, HistoryRepository history, QuestionRepository questions,
            AdminAccount admin) {
        this.frame = frame;
        this.setupController = new SetupController(frame.getSetupPanel(), this);
        this.gameController = new GameController(frame, frame.getGamePanel(), history, questions, this);
        this.historyController = new HistoryController(frame.getHistoryPanel(), history);
        this.adminController = new AdminController(frame.getAdminLoginPanel(), frame.getAdminPasswordPanel(),
                frame.getQuestionsPanel(), frame.getQuestionFormPanel(), admin, questions, frame::showCard,
                this::showMenu);
    }

    /** מחבר את הכפתורים ומציג את מסך הפתיחה. */
    public void start() {
        frame.getMenuPanel().getNewGameButton().addActionListener(e -> showSetup());
        frame.getMenuPanel().getHistoryButton().addActionListener(e -> showHistory());
        frame.getMenuPanel().getQuestionsButton().addActionListener(e -> adminController.open());
        frame.getMenuPanel().getExitButton().addActionListener(e -> requestQuit());
        frame.getHistoryPanel().getBackButton().addActionListener(e -> showMenu());
        frame.getGamePanel().getExitButton().addActionListener(e -> requestLeaveGame());
        frame.getGameOverPanel().getNewGameButton().addActionListener(e -> showSetup());
        frame.getGameOverPanel().getMenuButton().addActionListener(e -> showMenu());
        setupController.bind();
        gameController.bind();
        adminController.bind();
        frame.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                if (MainFrame.GAME.equals(frame.getCurrentCard()) && gameController.isRunning()) {
                    // X סוגר את כל התוכנה, ולכן ההודעה אומרת זאת (הערה 1 בסקירה של מוחמד על PR #2)
                    if (confirmCloseDuringGame()) {
                        gameController.stop();
                        quit();
                    }
                } else {
                    requestQuit();
                }
            }
        });
        showMenu();
        frame.setVisible(true);
    }

    public void showMenu() {
        frame.showCard(MainFrame.MENU);
    }

    public void showSetup() {
        frame.getSetupPanel().reset();
        frame.showCard(MainFrame.SETUP);
    }

    public void showHistory() {
        historyController.refresh();
        frame.showCard(MainFrame.HISTORY);
    }

    /**
     * מסך הסיום (FR-54): המקומות, זמן המשחק ורמת הקושי, עם "משחק חדש" ו"לתפריט".
     */
    public void showGameOver(List<Player> ranking, String duration, String difficulty, String saveNote) {
        frame.getGameOverPanel().showResults(ranking, duration, difficulty, saveNote);
        frame.showCard(MainFrame.GAME_OVER);
    }

    /**
     * מתחיל משחק בהגדרות התקינות ועובר למסך המשחק. אם קובץ השאלות חסר או פגום, נשארים במסך ההגדרה
     * (FR-43).
     */
    public void startGame(GameSettings settings) {
        if (gameController.start(settings)) {
            frame.showCard(MainFrame.GAME);
        }
    }

    /** יציאה מהמשחק לתפריט, רק אחרי אישור (FR-02). */
    public void requestLeaveGame() {
        if (confirmLeaveGame()) {
            gameController.stop();
            showMenu();
        }
    }

    private boolean confirmLeaveGame() {
        return Dialogs.confirm(frame, "יציאה מהמשחק",
                "לצאת מהמשחק? המשחק לא יישמר בהיסטוריה.", "כן, לצאת", "המשך לשחק");
    }

    private boolean confirmCloseDuringGame() {
        return Dialogs.confirm(frame, "סגירת התוכנה",
                "לסגור את Ludo Zebra? המשחק הנוכחי לא יישמר בהיסטוריה.", "סגור", "המשך לשחק");
    }

    /** סגירת התוכנה, רק אחרי אישור (FR-02). */
    public void requestQuit() {
        if (Dialogs.confirm(frame, "יציאה", "לסגור את Ludo Zebra?", "סגור", "ביטול")) {
            quit();
        }
    }

    private void quit() {
        frame.dispose();
        System.exit(0);
    }
}
