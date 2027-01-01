package Controller;

import static Model.Texts.t;

import java.awt.Dialog;
import java.awt.Window;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.util.List;
import javax.swing.JButton;
import javax.swing.SwingUtilities;

import Model.AdminAccount;
import Model.GameSettings;
import Model.HistoryRepository;
import Model.Player;
import Model.QuestionRepository;
import Model.Settings;
import Network.OnlineGame;
import Network.Room;
import View.Dialogs;
import View.GameMode;
import View.MainFrame;
import View.MainMenuPanel;
import View.SoundPlayer;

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
    private final RoomController roomController;
    private final GameController gameController;
    private final HistoryController historyController;
    private final AdminController adminController;
    private final SoundController sounds;
    private final SettingsController settingsController;

    /** The program without sounds, for the tests. */
    public MainController(MainFrame frame, HistoryRepository history, QuestionRepository questions,
            AdminAccount admin) {
        this(frame, history, questions, admin, SoundPlayer.silent(), new Settings(null));
    }

    /**
     * @param player   plays the sounds of the game
     * @param settings what the player chose on the settings page
     */
    public MainController(MainFrame frame, HistoryRepository history, QuestionRepository questions,
            AdminAccount admin, SoundPlayer player, Settings settings) {
        this.frame = frame;
        this.sounds = new SoundController(player);
        this.settingsController = new SettingsController(settings, frame, sounds);
        this.setupController = new SetupController(frame.getSetupPanel(), this);
        this.gameController = new GameController(frame, frame.getGamePanel(), history, questions, this,
                sounds);
        this.roomController = new RoomController(frame.getRoomPanel(), gameController, this);
        this.historyController = new HistoryController(frame.getHistoryPanel(), history);
        this.adminController = new AdminController(frame.getAdminLoginPanel(), frame.getAdminPasswordPanel(),
                frame.getQuestionsPanel(), frame.getQuestionFormPanel(), frame.getQuestionStatsPanel(), admin, questions,
                frame::showCard,
                this::showMenu);
    }

    /** מחבר את הכפתורים ומציג את מסך הפתיחה. */
    public void start() {
        frame.getMenuPanel().getNewGameButton().addActionListener(e -> showSetup());
        frame.getMenuPanel().getHistoryButton().addActionListener(e -> showHistory());
        frame.getMenuPanel().getQuestionsButton().addActionListener(e -> adminController.open());
        frame.getMenuPanel().getSettingsButton().addActionListener(e -> settingsController.open());
        frame.getMenuPanel().getExitButton().addActionListener(e -> requestQuit());
        frame.getSettingsPanel().getBackButton().addActionListener(e -> showMenu());
        frame.getHistoryPanel().getBackButton().addActionListener(e -> showMenu());
        frame.getGamePanel().getExitButton().addActionListener(e -> requestLeaveGame());
        frame.getGameOverPanel().getNewGameButton().addActionListener(e -> {
            if (confirmLeaveUnsaved()) {
                showSetup();
            }
        });
        frame.getGameOverPanel().getMenuButton().addActionListener(e -> {
            if (confirmLeaveUnsaved()) {
                showMenu();
            }
        });
        frame.getGameOverPanel().getRetryButton().addActionListener(e -> gameController.retrySave());
        setupController.bind();
        frame.getSetupPanel().onRoomChosen(this::showGameMode);
        roomController.bind();
        gameController.bind();
        adminController.bind();
        settingsController.bind();
        frame.addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                requestCloseWindow();
            }

            @Override
            public void windowIconified(WindowEvent e) {
                sounds.windowHidden();
            }

            @Override
            public void windowDeiconified(WindowEvent e) {
                sounds.screenShown(frame.getCurrentCard());
            }
        });
        bindSounds();
        showMenu();
        frame.setVisible(true);
    }

    /** Last of all the listeners: Swing calls the newest one first, so a click is heard before its window opens. */
    private void bindSounds() {
        MainMenuPanel menu = frame.getMenuPanel();
        frame.setCardListener(sounds::screenShown);
        menu.setDiceListener(sounds::menuDiceRolled);
        menu.setLogoListener(sounds::logoJumped);
        for (JButton b : new JButton[]{menu.getNewGameButton(), menu.getHistoryButton(), menu.getQuestionsButton(),
                menu.getSettingsButton(), menu.getExitButton()}) {
            sounds.addHoverSound(b);
        }
        sounds.addClickSounds(frame.getContentPane(), frame.getGamePanel().getRollButton());
        sounds.bindSpeakers(frame.getSoundButton(), frame.getGamePanel().getSoundButton());
    }

    /** @param listener runs after another language was chosen on the settings page */
    void onLanguageChanged(Runnable listener) {
        settingsController.onLanguageChanged(listener);
    }

    void showSettings() {
        settingsController.open();
    }

    public void showMenu() {
        roomController.leave();
        gameController.leaveRoom();
        frame.showCard(MainFrame.MENU);
    }

    public void showSetup() {
        gameController.leaveRoom();
        frame.getSetupPanel().reset();
        frame.getRoomPanel().reset(GameMode.OPEN_ROOM);
        frame.showCard(MainFrame.SETUP);
    }

    /** The choice at the top of the New game page: a game on this computer, or a room (bonus, Exercise 7). */
    void showGameMode(GameMode mode) {
        if (mode != GameMode.THIS_COMPUTER) {
            frame.getRoomPanel().showForm(mode);
        }
        String page = mode == GameMode.THIS_COMPUTER ? MainFrame.SETUP : MainFrame.ROOM;
        if (!page.equals(frame.getCurrentCard())) {
            frame.showCard(page);
        }
    }

    public void showHistory() {
        historyController.refresh();
        frame.showCard(MainFrame.HISTORY);
    }

    /**
     * מסך הסיום (FR-54): המקומות, זמן המשחק ורמת הקושי, עם "משחק חדש" ו"לתפריט".
     */
    public void showGameOver(List<Player> ranking, String duration, String difficulty, String saveNote,
                             boolean saveFailed) {
        frame.getGameOverPanel().showResults(ranking, duration, difficulty, saveNote);
        frame.getGameOverPanel().showSaveStatus(saveNote, saveFailed);
        frame.showCard(MainFrame.GAME_OVER);
    }

    /** מעדכן את הודעת השמירה במסך התוצאות, בלי לסגור אותו (FR-57). */
    public void showSaveStatus(String saveNote, boolean saveFailed) {
        frame.getGameOverPanel().showSaveStatus(saveNote, saveFailed);
    }

    /**
     * יציאה ממסך התוצאות כשהמשחק לא נשמר: שואלים קודם, כדי שהתוצאה לא תאבד בטעות.
     *
     * @return true אם אפשר לצאת
     */
    private boolean confirmLeaveUnsaved() {
        if (!gameController.hasUnsavedResult()) {
            return true;
        }
        if (Dialogs.confirm(frame, t("המשחק לא נשמר"),
                t("המשחק לא נשמר בהיסטוריה. לצאת בלי לשמור?"), t("צא בלי לשמור"), t("חזרה"))) {
            gameController.discardUnsavedResult();
            return true;
        }
        return false;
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

    /** Everybody is in the room: opens the game screen (bonus, Exercise 7). */
    public void startOnline(Room room, OnlineGame online) {
        gameController.start(room, online);
        frame.showCard(MainFrame.GAME);
        closeWindows(); // a player who came back: a question of the game from before would be answered twice
    }

    /** The room was closed in the middle of the game: back to the menu, and a message that says why. */
    public void roomClosed(String reason) {
        gameController.stop();
        showMenu();
        closeWindows(); // there is no game any more
        // later, so the code that waited for the closed window ends first
        SwingUtilities.invokeLater(() -> Dialogs.info(frame, t("המשחק נגמר"), reason));
    }

    /** Closes what is open over the game: a question, a surprise or "leave the game?". */
    private void closeWindows() {
        for (Window w : frame.getOwnedWindows()) {
            if (w instanceof Dialog && w.isVisible()) {
                w.dispose();
            }
        }
    }

    /**
     * יציאה מהמשחק לתפריט, רק אחרי אישור (FR-02).
     * <p>
     * בזמן שכלי זז (FR-28, 2.4 שניות לכל היותר) הלחיצה לא עושה כלום, כמו לחיצה על כלי: אחרת הכלי ממשיך
     * לזוז מאחורי שאלת היציאה, וכשהוא נוחת חלון שאלה או הפתעה נפתח מעליה (הערה של נימר על PR #34).
     * בזמן הזה כתוב בשורת ההסבר "הכלי זז...".
     */
    public void requestLeaveGame() {
        if (gameController.isPawnMoving()) {
            return;
        }
        if (confirmLeaveGame()) {
            gameController.stop();
            showMenu();
        }
    }

    private boolean confirmLeaveGame() {
        String question = gameController.endsForOthers()
                ? t("לצאת מהמשחק? הוא ייגמר גם אצל שאר השחקנים, ולא יישמר בהיסטוריה.")
                : gameController.goesOnForOthers()
                ? t("לצאת מהמשחק? אצל שאר השחקנים המחשב ימשיך לשחק במקומך.")
                : t("לצאת מהמשחק? המשחק לא יישמר בהיסטוריה.");
        return Dialogs.confirm(frame, t("יציאה מהמשחק"), question, t("כן, לצאת"), t("המשך לשחק"));
    }

    private boolean confirmCloseDuringGame() {
        String question = gameController.endsForOthers()
                ? t("לסגור את Ludo Zebra? המשחק ייגמר גם אצל שאר השחקנים, ולא יישמר בהיסטוריה.")
                : gameController.goesOnForOthers()
                ? t("לסגור את Ludo Zebra? אצל שאר השחקנים המחשב ימשיך לשחק במקומך.")
                : t("לסגור את Ludo Zebra? המשחק הנוכחי לא יישמר בהיסטוריה.");
        return Dialogs.confirm(frame, t("סגירת התוכנה"), question, t("סגור"), t("המשך לשחק"));
    }

    /**
     * X של החלון. במשחק פעיל שואלים קודם, וההודעה אומרת שכל התוכנה נסגרת (הערה 1 בסקירה של מוחמד על
     * PR #2). בזמן שכלי זז (FR-28) ה-X לא עושה כלום, מאותה סיבה כמו ב-{@link #requestLeaveGame}.
     */
    public void requestCloseWindow() {
        if (MainFrame.GAME.equals(frame.getCurrentCard()) && gameController.isRunning()) {
            if (gameController.isPawnMoving()) {
                return;
            }
            if (confirmCloseDuringGame()) {
                gameController.stop();
                gameController.leaveRoom(); // says goodbye, so nobody waits for this player
                quit();
            }
        } else {
            requestQuit();
        }
    }

    /** סגירת התוכנה, רק אחרי אישור (FR-02). */
    public void requestQuit() {
        if (gameController.hasUnsavedResult()) {
            if (confirmLeaveUnsaved()) {
                quit();
            }
            return;
        }
        if (Dialogs.confirm(frame, t("יציאה"), t("לסגור את Ludo Zebra?"), t("סגור"), t("ביטול"))) {
            quit();
        }
    }

    private void quit() {
        frame.dispose();
        System.exit(0);
    }
}
