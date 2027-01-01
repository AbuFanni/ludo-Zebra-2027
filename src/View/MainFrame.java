package View;

import java.awt.CardLayout;
import java.awt.Dimension;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.util.Locale;
import java.util.function.Consumer;
import javax.swing.JFrame;
import javax.swing.JLayeredPane;
import javax.swing.JPanel;
import javax.swing.WindowConstants;

/**
 * החלון הראשי. מחזיק את כל המסכים ב-CardLayout ומחליף ביניהם לפי בקשת ה-Controller.
 * <p>
 * מחליף את {@code WindowInterface.WindowInterf} בפרויקט המקור, שבו החלון גם הכיל את הלוגיקה של
 * המעברים; כאן החלון רק מציג, וה-Controller מחליט לאן עוברים.
 *
 * @author Nour Eldin Khatib (Zebra) – Iteration 1, SDP table 2
 */
public class MainFrame extends JFrame {

    private static final long serialVersionUID = 1L;

    public static final String MENU = "menu";
    public static final String SETUP = "setup";
    /** The New game page for a game over Wi-Fi (bonus, Exercise 7). */
    public static final String ROOM = "room";
    public static final String GAME = "game";
    public static final String SETTINGS = "settings";
    public static final String HISTORY = "history";
    public static final String QUESTIONS = "questions";
    public static final String ADMIN_LOGIN = "adminLogin";
    public static final String ADMIN_PASSWORD = "adminPassword";
    public static final String ADMIN_QUESTION = "adminQuestion";
    /** בונוס, מטלה 7: סטטיסטיקת השאלות של המנהל. */
    public static final String QUESTION_STATS = "questionStats";
    public static final String GAME_OVER = "gameOver";

    private final CardLayout cards = new CardLayout();
    private final JPanel root = new JPanel(cards);
    private final PageTransition transition = new PageTransition(root);
    private final MainMenuPanel menuPanel = new MainMenuPanel();
    private final GameSetupPanel setupPanel = new GameSetupPanel();
    private final RoomPanel roomPanel = new RoomPanel(setupPanel);
    private final GameScreenPanel gamePanel = new GameScreenPanel();
    private final HistoryPanel historyPanel = new HistoryPanel();
    private final SettingsPanel settingsPanel = new SettingsPanel();
    private final GameOverPanel gameOverPanel = new GameOverPanel();
    private final AdminLoginPanel adminLoginPanel = new AdminLoginPanel();
    private final ChangePasswordPanel adminPasswordPanel = new ChangePasswordPanel();
    private final QuestionWizardPanel questionsPanel = new QuestionWizardPanel();
    private final QuestionFormPanel questionFormPanel = new QuestionFormPanel();
    private final QuestionStatsPanel questionStatsPanel = new QuestionStatsPanel();
    /** The speaker in the corner of all the pages. The game has its own in the same place. */
    private final SoundButton soundButton = new SoundButton();
    private String currentCard = MENU;
    private boolean opened;
    private transient Consumer<String> cardListener = name -> { };

    public MainFrame() {
        super("Ludo Zebra");
        setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        root.add(menuPanel, MENU);
        root.add(setupPanel, SETUP);
        root.add(roomPanel, ROOM);
        root.add(gamePanel, GAME);
        root.add(historyPanel, HISTORY);
        root.add(settingsPanel, SETTINGS);
        root.add(questionsPanel, QUESTIONS);
        root.add(adminLoginPanel, ADMIN_LOGIN);
        root.add(adminPasswordPanel, ADMIN_PASSWORD);
        root.add(questionFormPanel, ADMIN_QUESTION);
        root.add(questionStatsPanel, QUESTION_STATS);
        root.add(gameOverPanel, GAME_OVER);
        setContentPane(root);
        soundButton.setFocusable(false); // the keyboard starts at the first field of the page, and not here
        getLayeredPane().add(soundButton, JLayeredPane.PALETTE_LAYER);
        getLayeredPane().addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                placeSoundButton();
            }
        });
        placeSoundButton();
        applyComponentOrientation(UiTheme.orientation());
        setIconImages(ZebraArt.windowIcons());
        root.setBackground(UiTheme.BACKGROUND);
        Dimension screen = Toolkit.getDefaultToolkit().getScreenSize();
        int w = Math.min(1280, Math.max(900, screen.width - 80));
        int h = Math.min(860, Math.max(640, screen.height - 80));
        setSize(w, h);
        setMinimumSize(new Dimension(900, 640));
        setLocationRelativeTo(null);
        // the window opens as large as the screen; the size above is the one it gets when it is made smaller
        setExtendedState(MAXIMIZED_BOTH);
    }

    /** Opens at the same place and in the same size as another window (when the language changes). */
    public void takePlaceOf(MainFrame old) {
        int state = old.getExtendedState();
        setExtendedState(NORMAL);
        setBounds(old.getBounds());
        setExtendedState(state);
    }

    /** The first time the window is shown on a Mac, it goes to the full screen of the system. */
    @Override
    public void setVisible(boolean visible) {
        boolean first = visible && !opened;
        opened = opened || visible;
        super.setVisible(visible);
        if (first) {
            fullScreenOnMac();
        }
    }

    /**
     * On a Mac a maximized window still leaves the menu bar and the Dock on the screen, so there the
     * game asks for the full screen of the system (the same as the green button of the window).
     * The JAR allows this call with the Add-Exports line of its manifest (see build.sh); anywhere
     * else the call is refused and the window just stays maximized.
     */
    private void fullScreenOnMac() {
        if (!System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("mac")) {
            return;
        }
        try {
            Class<?> type = Class.forName("com.apple.eawt.Application");
            Object application = type.getMethod("getApplication").invoke(null);
            type.getMethod("requestToggleFullScreen", Window.class).invoke(application, this);
        } catch (ReflectiveOperationException | RuntimeException e) {
            // no full screen of the system here: the window stays maximized
        }
    }

    /** Top left on every page: outside the cards, also in the smallest window, where it is smaller. */
    void placeSoundButton() {
        boolean low = getLayeredPane().getHeight() < WideCardPanel.LOGO_FROM;
        int size = low ? 30 : 42;
        int gap = low ? 3 : 14;
        soundButton.setBounds(gap, gap, size, size);
    }

    /** @return the speaker of all the pages except the game */
    public SoundButton getSoundButton() {
        return soundButton;
    }

    /** עובר למסך. */
    public void showCard(String name) {
        transition.start(currentCard, name);
        currentCard = name;
        cards.show(root, name);
        soundButton.setVisible(!GAME.equals(name));
        cardListener.accept(name);
    }

    /** @param listener gets the name of every screen that is shown (for the music) */
    public void setCardListener(Consumer<String> listener) {
        cardListener = listener;
    }

    /** @return שם המסך שמוצג עכשיו */
    public String getCurrentCard() {
        return currentCard;
    }

    public MainMenuPanel getMenuPanel() {
        return menuPanel;
    }

    public GameSetupPanel getSetupPanel() {
        return setupPanel;
    }

    public RoomPanel getRoomPanel() {
        return roomPanel;
    }

    public GameScreenPanel getGamePanel() {
        return gamePanel;
    }

    public HistoryPanel getHistoryPanel() {
        return historyPanel;
    }

    public SettingsPanel getSettingsPanel() {
        return settingsPanel;
    }

    /** Turns the animations of all the pages on or off. The moves of the pawns are always shown (FR-28). */
    public void setAnimations(boolean on) {
        SurpriseDialog.animate = on && !Boolean.getBoolean("ludo.noAnimations");
    }

    /** @return מסך הסיום (FR-54) */
    public GameOverPanel getGameOverPanel() {
        return gameOverPanel;
    }

    /** @return the question wizard of the admin (FR-68) */
    public QuestionWizardPanel getQuestionsPanel() {
        return questionsPanel;
    }

    /** @return the admin login screen (FR-61) */
    public AdminLoginPanel getAdminLoginPanel() {
        return adminLoginPanel;
    }

    /** @return the form that adds or edits one question (FR-69, FR-70) */
    public QuestionFormPanel getQuestionFormPanel() {
        return questionFormPanel;
    }

    /** @return the password change screen of the admin (FR-63, FR-64) */
    public ChangePasswordPanel getAdminPasswordPanel() {
        return adminPasswordPanel;
    }

    /** @return מסך הסטטיסטיקה של השאלות (בונוס, מטלה 7) */
    public QuestionStatsPanel getQuestionStatsPanel() {
        return questionStatsPanel;
    }
}
