package Controller;

import static Model.Texts.t;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import javax.swing.Timer;

import Model.AdminAccount;
import Model.AdminFileException;
import Model.Question;
import Model.QuestionBank;
import Model.QuestionFileException;
import Model.QuestionRepository;
import Model.QuestionStat;
import View.AdminLoginPanel;
import View.ChangePasswordPanel;
import View.MainFrame;
import View.QuestionFormPanel;
import View.QuestionStatsPanel;
import View.QuestionWizardPanel;

/**
 * The admin side of the system (US-11): login, the forced password change on the first entry,
 * the question wizard with add, edit and delete, and logging out when the admin leaves it.
 * <p>
 * The wizard opens only from the main menu and only after a login (FR-61, FR-66). The checks of
 * the account itself (who is the admin, blocked attempts, password rule) are in {@link AdminAccount};
 * the rules of the question bank are in {@link QuestionBank}. This class decides which screen
 * is shown and which message the admin sees.
 *
 * @author Waseem Abu Fanna (Zebra) – Iteration 3, US-11 (FR-61–FR-73)
 */
public class AdminController {

    static final String MSG_EMPTY = "הקלידו שם משתמש וסיסמה.";
    /** One message for a wrong user name and for a wrong password (FR-62). */
    static final String MSG_WRONG = "שם המשתמש או הסיסמה שגויים.";
    /** The seconds left are added after this text (FR-62). */
    static final String MSG_BLOCKED = "שלוש כניסות שגויות ברצף. אפשר לנסות שוב בעוד ";
    static final String MSG_SECONDS = " שניות.";
    static final String MSG_NOT_SAME = "שתי הסיסמאות החדשות לא זהות.";
    static final String MSG_WRONG_CURRENT = "הסיסמה הנוכחית שגויה.";
    static final String MSG_SAME = "הסיסמה החדשה זהה לנוכחית.";
    static final String MSG_NOT_SAVED = "לא הצלחנו לשמור את הסיסמה החדשה. הסיסמה הקודמת נשארה.";
    static final String MSG_FILL_ALL = "מלאו את שלושת השדות.";
    static final String MSG_ADDED = "השאלה נוספה ונשמרה.";
    static final String MSG_EDITED = "השינוי נשמר.";
    static final String MSG_DELETED = "השאלה נמחקה.";
    static final String MSG_CHOOSE_ROW = "בחרו שאלה בטבלה.";
    static final String MSG_BANK_NOT_SAVED = "לא הצלחנו לשמור את המאגר, ולכן שום דבר לא השתנה.";
    /** Bonus, Exercise 7 (Nour): the statistics screen. */
    static final String MSG_STATS_RESET = "הנתונים אופסו. הספירה מתחילה מחדש מהמשחק הבא.";
    static final String MSG_STATS_NOT_RESET = "לא הצלחנו לאפס את הנתונים, ולכן שום דבר לא השתנה.";

    private final AdminLoginPanel loginView;
    private final ChangePasswordPanel passwordView;
    private final QuestionWizardPanel wizardView;
    private final QuestionFormPanel formView;
    /** Bonus, Exercise 7 (Nour); null when the window has no statistics screen. */
    private final QuestionStatsPanel statsView;
    private final AdminAccount auth;
    private final QuestionRepository questions;
    private final QuestionBank bank;
    private final Consumer<String> showCard;
    private final Runnable backToMenu;

    /** Updates the seconds left once a second while the login is blocked (FR-62). */
    private final Timer blockTimer = new Timer(1000, e -> tickBlock());

    /** True while the password screen was opened because the first password must be replaced. */
    private boolean forcedChange;

    /**
     * @param showCard   shows a screen of the main window by its card name
     * @param backToMenu returns to the main menu
     */
    public AdminController(AdminLoginPanel loginView, ChangePasswordPanel passwordView,
            QuestionWizardPanel wizardView, QuestionFormPanel formView, AdminAccount auth,
            QuestionRepository questions,
            Consumer<String> showCard, Runnable backToMenu) {
        this(loginView, passwordView, wizardView, formView, null, auth, questions, showCard, backToMenu);
    }

    /**
     * The same, with the statistics screen of the answers (bonus, Exercise 7).
     *
     * @param statsView the statistics screen; null for none
     */
    public AdminController(AdminLoginPanel loginView, ChangePasswordPanel passwordView,
            QuestionWizardPanel wizardView, QuestionFormPanel formView, QuestionStatsPanel statsView,
            AdminAccount auth, QuestionRepository questions,
            Consumer<String> showCard, Runnable backToMenu) {
        this.loginView = loginView;
        this.passwordView = passwordView;
        this.wizardView = wizardView;
        this.formView = formView;
        this.statsView = statsView;
        this.auth = auth;
        this.questions = questions;
        this.bank = new QuestionBank(questions);
        this.showCard = showCard;
        this.backToMenu = backToMenu;
    }

    /** Connects the buttons of the four screens. */
    public void bind() {
        loginView.getLoginButton().addActionListener(e -> login());
        loginView.getBackButton().addActionListener(e -> leave());
        passwordView.getSaveButton().addActionListener(e -> savePassword());
        passwordView.getCancelButton().addActionListener(e -> cancelPassword());
        wizardView.getPasswordButton().addActionListener(e -> openPasswordScreen(false));
        wizardView.getExitButton().addActionListener(e -> leave());
        wizardView.getAddButton().addActionListener(e -> openNewQuestion());
        wizardView.getEditButton().addActionListener(e -> openEditQuestion());
        wizardView.getDeleteButton().addActionListener(e -> deleteQuestion());
        formView.getSaveButton().addActionListener(e -> saveQuestion());
        formView.getCancelButton().addActionListener(e -> backToWizard());
        if (statsView != null) {
            wizardView.getStatsButton().addActionListener(e -> openStats());
            statsView.getBackButton().addActionListener(e -> backToWizard());
            statsView.getResetButton().addActionListener(e -> resetStats());
        } else {
            wizardView.getStatsButton().setVisible(false);
        }
    }

    /**
     * Opens the login screen from the main menu. Every entry starts logged out, so the password
     * is asked again each time (FR-65). When the admin file is missing or damaged the screen
     * says so and the login is closed (FR-67).
     */
    public void open() {
        auth.logout();
        blockTimer.stop();
        loginView.reset();
        try {
            auth.checkFile();
            if (auth.isBlocked()) {
                // a block from a few seconds ago still holds when the admin comes back (FR-62)
                showBlock();
            }
        } catch (AdminFileException e) {
            blockLogin(e);
        }
        showCard.accept(MainFrame.ADMIN_LOGIN);
    }

    /** Checks what was typed, and goes on to the password change or to the wizard. */
    void login() {
        String user = loginView.getUser();
        char[] password = loginView.getPassword();
        try {
            if (user.isEmpty() || password.length == 0) {
                loginView.showError(t(MSG_EMPTY));
                return;
            }
            AdminAccount.LoginResult result = auth.login(user, new String(password));
            if (result != AdminAccount.LoginResult.OK) {
                loginView.clearPassword();
                // the third wrong login in a row already starts the block
                if (auth.isBlocked()) {
                    showBlock();
                } else {
                    loginView.showError(t(MSG_WRONG));
                }
            } else if (auth.mustChangePassword()) {
                loginView.reset();
                openPasswordScreen(true);
            } else {
                loginView.reset();
                showWizard();
            }
        } catch (AdminFileException e) {
            blockLogin(e);
        } finally {
            Arrays.fill(password, '\0');
        }
    }

    /**
     * While the login is blocked the login button is closed, and the message counts the seconds
     * down (FR-62).
     */
    private void showBlock() {
        loginView.getLoginButton().setEnabled(false);
        tickBlock();
        blockTimer.restart();
    }

    /**
     * Called once a second during a block: shows the seconds left, and when the block is over
     * opens the login again.
     */
    void tickBlock() {
        int left = auth.blockedSecondsLeft();
        if (left > 0) {
            loginView.showError(t(MSG_BLOCKED) + left + t(MSG_SECONDS));
            return;
        }
        blockTimer.stop();
        loginView.clearError();
        try {
            auth.checkFile();
            loginView.getLoginButton().setEnabled(true);
        } catch (AdminFileException e) {
            blockLogin(e);
        }
    }

    /** @return true while the seconds of a block are counted down on the login screen */
    boolean isCountingDown() {
        return blockTimer.isRunning();
    }

    /** The admin file is missing or damaged: its message is shown and nobody can log in (FR-67). */
    private void blockLogin(AdminFileException e) {
        loginView.clearPassword();
        loginView.showError(e.getMessage());
        loginView.getLoginButton().setEnabled(false);
    }

    private void openPasswordScreen(boolean forced) {
        forcedChange = forced;
        passwordView.reset(forced);
        showCard.accept(MainFrame.ADMIN_PASSWORD);
    }

    /** Saves the new password when the two copies are the same and the account accepts it. */
    void savePassword() {
        char[] current = passwordView.getCurrent();
        char[] next = passwordView.getNew();
        char[] repeat = passwordView.getRepeat();
        try {
            if (current.length == 0 || next.length == 0 || repeat.length == 0) {
                passwordView.showError(t(MSG_FILL_ALL));
                return;
            }
            if (!Arrays.equals(next, repeat)) {
                passwordView.showError(t(MSG_NOT_SAME));
                return;
            }
            switch (auth.changePassword(new String(current), new String(next))) {
                case OK:
                    passwordView.reset(false);
                    showWizard();
                    break;
                case WRONG_CURRENT:
                    passwordView.showError(t(MSG_WRONG_CURRENT));
                    break;
                case TOO_WEAK:
                    passwordView.showError(t(AdminAccount.PASSWORD_RULE));
                    break;
                case SAME_AS_CURRENT:
                    passwordView.showError(t(MSG_SAME));
                    break;
                default:
                    open();
                    break;
            }
        } catch (AdminFileException e) {
            passwordView.showError(e.getMessage());
        } catch (IOException e) {
            passwordView.showError(t(MSG_NOT_SAVED));
        } finally {
            Arrays.fill(current, '\0');
            Arrays.fill(next, '\0');
            Arrays.fill(repeat, '\0');
        }
    }

    /**
     * Leaving the password screen without saving: back to the wizard, or out to the menu when
     * the change was forced, because the wizard stays closed until the first password is
     * replaced (FR-63).
     */
    void cancelPassword() {
        if (forcedChange) {
            leave();
        } else {
            showWizard();
        }
    }

    /** Shows the wizard with the questions of the bank. Without a login it shows the login screen. */
    void showWizard() {
        if (!mayEdit()) {
            open();
            return;
        }
        try {
            wizardView.showQuestions(bank.load());
        } catch (QuestionFileException e) {
            wizardView.showError(t("לא הצלחנו לקרוא את {0}: {1}", questions.getFile().getName(), e.getMessage()));
        }
        showCard.accept(MainFrame.QUESTIONS);
    }

    /** @return true when the admin is logged in and the first password was replaced (FR-61, FR-63) */
    private boolean mayEdit() {
        try {
            return auth.isLoggedIn() && !auth.mustChangePassword();
        } catch (AdminFileException e) {
            return false;
        }
    }

    /** Opens the empty form for a new question (FR-69). */
    void openNewQuestion() {
        if (!mayEdit()) {
            open();
            return;
        }
        formView.showNew();
        showCard.accept(MainFrame.ADMIN_QUESTION);
    }

    /** Opens the form with the question of the chosen row (FR-70). */
    void openEditQuestion() {
        if (!mayEdit()) {
            open();
            return;
        }
        Question chosen = wizardView.getSelectedQuestion();
        if (chosen == null) {
            wizardView.showRefusal(t(MSG_CHOOSE_ROW));
            return;
        }
        formView.showEdit(chosen);
        showCard.accept(MainFrame.ADMIN_QUESTION);
    }

    /**
     * Saves the form: a new question, or the edited one. A refused question stays on the form
     * with the reason (FR-71, FR-72); a saved one goes back to the table (FR-73).
     */
    void saveQuestion() {
        if (!mayEdit()) {
            open();
            return;
        }
        boolean isNew = formView.getEditedId() == 0;
        try {
            Question saved = isNew
                    ? bank.add(formView.getLevel(), formView.getQuestionText(), formView.getAnswers(),
                            formView.getCorrectIndex())
                    : bank.update(formView.getEditedId(), formView.getLevel(), formView.getQuestionText(),
                            formView.getAnswers(), formView.getCorrectIndex());
            wizardView.refresh(bank.getAll());
            wizardView.select(saved.getId());
            wizardView.showMessage(isNew ? t(MSG_ADDED) : t(MSG_EDITED));
            showCard.accept(MainFrame.QUESTIONS);
        } catch (IllegalArgumentException e) {
            formView.showError(e.getMessage());
        } catch (IOException e) {
            formView.showError(t(MSG_BANK_NOT_SAVED));
        }
    }

    /** Deletes the question of the chosen row, after the admin confirms (FR-70, FR-72). */
    void deleteQuestion() {
        if (!mayEdit()) {
            open();
            return;
        }
        Question chosen = wizardView.getSelectedQuestion();
        if (chosen == null) {
            wizardView.showRefusal(t(MSG_CHOOSE_ROW));
            return;
        }
        try {
            // FR-72 is checked first, so the admin is not asked to confirm a delete that cannot happen
            bank.checkDelete(chosen.getId());
        } catch (IllegalArgumentException e) {
            wizardView.showRefusal(e.getMessage());
            return;
        }
        if (!wizardView.confirmDelete(chosen)) {
            return;
        }
        try {
            bank.delete(chosen.getId());
            wizardView.refresh(bank.getAll());
            wizardView.showMessage(t(MSG_DELETED));
        } catch (IllegalArgumentException e) {
            wizardView.showRefusal(e.getMessage());
        } catch (IOException e) {
            wizardView.showRefusal(t(MSG_BANK_NOT_SAVED));
        }
    }

    /** Leaves the form without saving. */
    void backToWizard() {
        if (!mayEdit()) {
            open();
            return;
        }
        showCard.accept(MainFrame.QUESTIONS);
    }

    /** Logs the admin out and returns to the main menu (FR-65). */
    public void leave() {
        auth.logout();
        blockTimer.stop();
        loginView.reset();
        passwordView.reset(false);
        backToMenu.run();
    }

    // ---------------------------------------------------------------- bonus, Exercise 7 (Nour)

    /**
     * Opens the statistics of the answers: how often each question was asked in a game, how often
     * it was answered right, and whether that fits its level. Only after a login, like the wizard.
     */
    void openStats() {
        if (!mayEdit()) {
            open();
            return;
        }
        try {
            List<Question> all = bank.load();
            Map<Integer, QuestionStat> stats = questions.loadStats();
            statsView.showStats(all, stats);
        } catch (QuestionFileException e) {
            statsView.showError(t("לא הצלחנו לקרוא את {0}: {1}", questions.getFile().getName(), e.getMessage()));
        }
        showCard.accept(MainFrame.QUESTION_STATS);
    }

    /** Deletes the counts after the admin confirms. The questions do not change. */
    void resetStats() {
        if (!mayEdit()) {
            open();
            return;
        }
        if (!statsView.confirmReset()) {
            return;
        }
        try {
            questions.resetStats();
            statsView.showStats(bank.load(), questions.loadStats());
            statsView.showMessage(t(MSG_STATS_RESET));
        } catch (IOException e) { // also a QuestionFileException, which is an IOException
            statsView.showRefusal(t(MSG_STATS_NOT_RESET));
        }
    }
}
