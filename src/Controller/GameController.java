package Controller;

import static Model.Texts.t;

import java.awt.Dialog;
import java.awt.Window;
import java.io.IOException;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

import Model.AnswerCheck;
import Model.AnswerResult;

import Model.Board;
import Model.BoardBuilder;
import Model.ComputerPlayer;
import Model.DiceRoll;
import Model.DiceSet;
import Model.Difficulty;
import Model.Game;
import Model.GameListener;
import Model.GamePhase;
import Model.GameRecord;
import Model.GameSettings;
import Model.HistoryRepository;
import Model.Move;
import Model.MoveResult;
import Model.Pawn;
import Model.Player;
import Model.Question;
import Model.QuestionDeck;
import Model.QuestionFileException;
import Model.QuestionRepository;
import Model.RollResult;
import Model.SurpriseDeck;
import Model.SurpriseEvent;
import Model.SurpriseHandler;
import Model.SurpriseResult;
import Model.Texts;
import Network.OnlineGame;
import Network.Room;
import View.Dialogs;
import View.GameScreenPanel;
import View.MainFrame;
import View.PauseWindow;
import View.QuestionDialog;
import View.SurpriseDialog;

/**
 * מחבר בין מסך המשחק למודל: הטלת קובייה, בחירת כלי, השעון, יומן הפעולות ושמירת ההיסטוריה בסוף
 * (FR-12, FR-13, FR-15, FR-19 עד FR-23), שאלות על משבצת {@code ?} (FR-38 עד FR-43), הפתעות על
 * משבצת {@code !} (FR-44 עד FR-52) ומסך הסיום (FR-53, FR-54).
 * <p>
 * במקור ({@code GamePanel} ו-{@code Gameplay} בפרויקט Ludo-Griniaris-Game) המאזינים של הכפתורים
 * הכילו את החוקים עצמם. כאן ה-Controller רק מעביר את הפעולה למודל ומעדכן את המסך לפי
 * ההודעות שהמודל שולח (GameListener).
 */
public class GameController implements GameListener {

    private static final String ROLL_HINT = "לחצו כאן כדי להטיל";
    /** The computer waits before every action, so the player can follow what it does. */
    private static final int COMPUTER_MILLIS = 700;
    /** A surprise of the computer has no window, so its note on the board stays longer. */
    private static final int COMPUTER_READ_MILLIS = 1500;
    /** How soon to look again while the dice roll, a piece moves or a window is open. */
    private static final int COMPUTER_RETRY_MILLIS = 100;
    /** How often to look for something that another player did, in a game over Wi-Fi. */
    private static final int OTHERS_MILLIS = 30;

    private final MainFrame frame;
    private final GameScreenPanel view;
    private final HistoryRepository history;
    private final QuestionRepository questions;
    private final MainController main;
    private final SoundController sounds;
    private final Random random = new Random();
    private final Timer clock;
    private final Timer computerTimer = new Timer(COMPUTER_MILLIS, e -> computerActs());
    /** The choices of all the computers of the game, or null in a game without them. */
    private ComputerPlayer computer;
    private boolean instantComputer;
    /** How long the question of the computer is on the screen before its answer, and after it. */
    private int thinkMillis = 2000;
    private int answerMillis = 3500;
    private Game game;
    /** The room and the game over Wi-Fi (bonus, Exercise 7), or null when everybody plays on this computer. */
    private Room room;
    private OnlineGame online;
    private final Timer others = new Timer(OTHERS_MILLIS, e -> showOthers());
    /** Who left the game over Wi-Fi, so the computer plays in their place. */
    private final Set<Player> gone = new HashSet<Player>();
    /** The window over the game while it waits for a player who lost the connection, or null. */
    private PauseWindow pause;
    /** true while the computer answers a question: then nobody gets the seat back in the middle. */
    private boolean computerAnswers;
    private boolean asking;
    /** הודעת סיום המשחק, אם המשחק נגמר בזמן שחלון שאלה פתוח; מוצגת אחרי שהוא נסגר. */
    private Runnable gameOverAfterQuestion;
    /** משחק שנגמר והשמירה שלו בהיסטוריה נכשלה; נשמר כאן עד "נסה שוב" (FR-57). */
    private Game unsaved;
    /** שורת ההטלה, עד שהמהלך שלה מתווסף אליה. */
    private String rolled;
    private String saveNote = "";
    private boolean saveFailed;

    public GameController(MainFrame frame, GameScreenPanel view, HistoryRepository history,
                          QuestionRepository questions, MainController main, SoundController sounds) {
        this.frame = frame;
        this.view = view;
        this.history = history;
        this.questions = questions;
        this.main = main;
        this.sounds = sounds;
        this.clock = new Timer(1000, e -> updateClock());
        computerTimer.setRepeats(false);
        // otherwise Swing drops the next wait if it ends while this action still runs, and the computer stops
        computerTimer.setCoalesce(false);
    }

    void bind() {
        view.getRollButton().addActionListener(e -> onRoll());
        view.getBoardPanel().setPawnClickListener(this::onPawnClicked);
        view.getBoardPanel().setStepListener(sounds::pawnStepped);
    }

    /**
     * @return true בזמן שכלי זז על הלוח (FR-28, 2.4 שניות לכל היותר). המהלך עוד לא בוצע במודל, ולכן
     *         יציאה מהמשחק מחכה עד שהכלי נוחת ({@link MainController#requestLeaveGame}).
     */
    public boolean isPawnMoving() {
        return view.getBoardPanel().isAnimating();
    }

    public boolean isRunning() {
        return game != null && !game.isOver();
    }

    /**
     * מתחיל משחק חדש עם לוח חדש לרמה (המשבצות המיוחדות מוגרלות מחדש). השאלות נקראות מהקובץ בכל
     * משחק, כך ששינויים במאגר חלים מהמשחק הבא (FR-73).
     *
     * @return false אם המשחק לא התחיל, כי קובץ השאלות חסר או פגום ברמה בינונית או קשה (FR-43)
     */
    public boolean start(GameSettings settings) {
        List<Question> all = questionsFor(settings.getDifficulty());
        if (all == null) {
            return false;
        }
        QuestionDeck deck = all.isEmpty() ? null : new QuestionDeck(all, random);
        stop();
        Board board = BoardBuilder.build(settings.getDifficulty(), random);
        List<Player> players = settings.createPlayers();
        computer = settings.hasComputers() ? new ComputerPlayer(settings.getDifficulty(), random) : null;
        // FR-15: the step die, and on the medium and hard levels also Boost or UltraBoost
        begin(new Game(board, players, DiceSet.forLevel(settings.getDifficulty(), random),
                System::currentTimeMillis, deck, new SurpriseDeck(random)));
        return true;
    }

    /**
     * The questions of a level. If the file is missing or damaged, the player is told (FR-43).
     *
     * @return the questions, an empty list on a level without questions, or null if they cannot be read
     */
    List<Question> questionsFor(Difficulty level) {
        if (level.getQuestionsPerLevel() == 0) {
            return Collections.emptyList();
        }
        try {
            return questions.loadAll();
        } catch (QuestionFileException e) {
            Dialogs.error(frame, t("קובץ השאלות"), t("{0}\nאי אפשר להתחיל משחק ברמה {1}. אפשר לשחק ברמה קלה, שאין בה שאלות.",
                    e.getMessage(), level.getHebrewName()));
            return null;
        }
    }

    /** Starts a game over Wi-Fi, when everybody is in the room (bonus, Exercise 7). */
    public void start(Room room, OnlineGame online) {
        stop();
        this.room = room;
        this.online = online;
        computer = new ComputerPlayer(online.getGame().getBoard().getDifficulty(), random);
        begin(online.getGame());
        others.start();
    }

    /** Shows the new game, and the first player can roll. */
    private void begin(Game newGame) {
        game = newGame;
        game.addListener(sounds);
        game.addListener(this);
        view.showGame(game);
        view.getBoardPanel().setOnlyPlayer(online == null ? null : online.getMe());
        Difficulty level = game.getBoard().getDifficulty();
        view.appendLog(t("המשחק התחיל ברמה {0}. יוצאים מהטירה ב-6.", level.getHebrewName()));
        if (level.getMultiplierFaces() > 0) {
            view.appendLog(t("מספר הצעדים: קוביית הצעדים כפול המקדם ({0} פחות 1).", multiplierName()));
        }
        resume();
        updateClock();
        clock.start();
    }

    /** עוצר את המשחק הנוכחי (יציאה לתפריט). */
    public void stop() {
        clock.stop();
        computerTimer.stop();
        others.stop();
        if (game != null) {
            game.removeListener(this);
            game.removeListener(sounds);
        }
        game = null;
        online = null;
        computer = null;
        gone.clear();
        closePause();
    }

    // ------------------------------------------------------------ over Wi-Fi (bonus, Exercise 7)

    /**
     * Leaves the room. Not when the game ends, but when the player leaves the last page, because the others
     * may still be waiting for the last move.
     */
    public void leaveRoom() {
        if (room != null) {
            room.close();
            room = null;
        }
    }

    /** @return true if the computer plays on for this player on the other computers, when this player leaves now */
    public boolean goesOnForOthers() {
        return online != null && online.goesOnWithoutMe();
    }

    /** @return true if leaving now ends the game on the other computers too */
    public boolean endsForOthers() {
        return online != null && online.endsWithoutMe();
    }

    /** @return true when a person at this computer has to act: not the computer, and not a player of another computer */
    private boolean isMyTurn() {
        return online == null ? !isComputerToAct() : online.isMyTurn();
    }

    /**
     * Shows the next thing that another player did, when nothing else happens on the screen. That somebody
     * left, or is back, does not wait for an open window.
     */
    private void showOthers() {
        if (online != null && !view.isBusy() && !isPawnMoving()
                && (online.isNewsNext() ? !computerAnswers : !asking && !isWindowOpen())) {
            online.showNext(this::animate, this::heard);
        }
    }

    /** Something happened to a player of the game over Wi-Fi: lost the connection, came back, or left. */
    private void heard(Player who, OnlineGame.News what) {
        closePause();
        if (what == OnlineGame.News.BACK) {
            gone.remove(who);
            view.appendLog(t("{0} חזר למשחק.", who.getName()));
        } else if (who.isComputer()) {
            gone.add(who);
            view.appendLog(t("{0} יצא מהמשחק או התנתק. מעכשיו המחשב משחק במקומו.", who.getName()));
        }
        if (online.getLost().isEmpty()) {
            resume();
        } else {
            pause();
        }
    }

    /** The game stops for everybody. Who opened the room can go on without waiting. */
    private void pause() {
        StringBuilder names = new StringBuilder();
        boolean me = false;
        for (Player p : online.getLost()) {
            names.append(names.length() == 0 ? "" : ", ").append(p.getName());
            me |= p.getTurnOrder() == 0; // the connection to the host was lost, so it is this computer that tries to come back
        }
        view.setRollEnabled(false);
        view.setHint(t("המשחק בהפסקה"));
        String title = me ? t("החיבור לחדר נותק") : t("מחכים ל-{0}", names);
        String text = me ? t("מנסים להתחבר שוב. כשזה יצליח, המשחק ימשיך מאותו מקום.")
                : online.isHost() ? t("החיבור נותק. אם הזמן נגמר, המחשב ימשיך לשחק.")
                : t("החיבור נותק. מי שפתח את החדר יכול להמשיך בלי לחכות.");
        final Room waitingRoom = room;
        pause = new PauseWindow(frame, title, text, Room.WAIT_SECONDS,
                me ? t("לא לחכות") : online.isHost() ? t("להמשיך עם המחשב") : null, waitingRoom::playOn);
    }

    private void closePause() {
        if (pause != null) {
            pause.close();
            pause = null;
        }
    }

    /** Whoever has to act can act: at the start of a game, and after a pause. */
    private void resume() {
        GamePhase phase = game.getPhase();
        view.setRollEnabled(phase == GamePhase.ROLL && isMyTurn());
        showHint(t(phase == GamePhase.ROLL ? ROLL_HINT : phase == GamePhase.MOVE ? "בחרו כלי מסומן{0}"
                : phase == GamePhase.QUESTION ? "ענו על השאלה" : "הפתעה!", ""));
        if ((phase == GamePhase.QUESTION || phase == GamePhase.SURPRISE) && !asking) {
            SwingUtilities.invokeLater(this::askPendingQuestions);
        }
        view.getBoardPanel().repaint();
        wakeComputer();
    }

    /** @return true while a window waits for the player, such as "leave the game?"; the others wait too */
    private boolean isWindowOpen() {
        for (Window w : frame.getOwnedWindows()) {
            if (w instanceof Dialog && w.isVisible() && (pause == null || !pause.is(w))) {
                return true;
            }
        }
        return false;
    }

    /** What the player has to do now, or who we are waiting for. */
    private void showHint(String hint) {
        Player who = game.getPlayerToAct();
        String others = gone.contains(who) ? t("המחשב משחק במקום {0}", who.getName())
                : who.isComputer() ? t("{0} משחק...", who.getName()) : t("ממתינים ל-{0}", who.getName());
        view.setHint(isMyTurn() ? hint : others);
    }

    /** The dice are ready, if it is the turn of a person at this computer. */
    private void offerRoll(String hint) {
        view.setRollEnabled(isMyTurn());
        showHint(hint);
        wakeComputer();
    }

    // ------------------------------------------------------------ what the player does

    private void onRoll() {
        if (game == null || game.getPhase() != GamePhase.ROLL || !isMyTurn()) {
            return;
        }
        game.roll();
    }

    // ------------------------------------------------------------ the computer (Exercise 7)

    private boolean isComputerToAct() {
        if (online != null) {
            return online.playsForComputers();
        }
        return computer != null && !game.isOver() && game.getPlayerToAct().isComputer();
    }

    /** For the tests: the computer does not wait before its actions. */
    void setInstantComputer(boolean instant) {
        instantComputer = instant;
    }

    /**
     * Called after everything that happens in the game. If the computer has to act now it does so in a
     * moment; the timer looks at the game only then, so it does not matter which message came last.
     */
    private void wakeComputer() {
        if (computer != null) {
            waitForComputer(COMPUTER_MILLIS);
        }
    }

    private void waitForComputer(int millis) {
        computerTimer.setInitialDelay(instantComputer ? 0 : millis);
        computerTimer.restart();
    }

    /** One action of the computer: a roll, a move, an answer or a surprise, by the phase of the game. */
    private void computerActs() {
        if (game == null || !isComputerToAct()) {
            return;
        }
        if (asking || view.isBusy() || isPawnMoving() || isWindowOpen()) {
            waitForComputer(COMPUTER_RETRY_MILLIS);
            return;
        }
        switch (game.getPhase()) {
            case ROLL:
                game.roll();
                break;
            case MOVE:
                animate(computer.chooseMove(game));
                break;
            case QUESTION:
                answerForComputer();
                break;
            case SURPRISE:
                resolveComputerSurprise(game.getSurprises());
                break;
            default:
                break;
        }
    }

    /** The question is shown also when the computer answers it, so everybody can follow. */
    private void answerForComputer() {
        final Game current = game;
        Question question = current.getPendingQuestion();
        int answer = computer.chooseAnswer(question);
        if (instantComputer) {
            current.answer(answer);
            return;
        }
        asking = true;
        computerAnswers = true;
        try {
            sounds.questionOpens();
            QuestionDialog.watch(frame, question, current.getQuestionPawn().getOwner(), answer, current::answer,
                    thinkMillis, answerMillis);
        } catch (RuntimeException e) {
            // as with the question of a person: without the window the game still goes on
            System.err.println("Question window of the computer failed: " + e);
            if (current.getPhase() == GamePhase.QUESTION && current.getPendingQuestion() == question) {
                current.answer(answer);
            }
        } finally {
            asking = false;
            computerAnswers = false;
        }
        showGameOverAfterQuestion();
    }

    private void resolveComputerSurprise(SurpriseHandler surprises) {
        SurpriseEvent event = surprises.getPendingSurprise();
        Pawn target = event == SurpriseEvent.MOVE_OPPONENT ? computer.chooseTarget(surprises) : null;
        if (target != null) {
            surprises.moveOpponent(target);
        } else if (event == SurpriseEvent.ULTRA_BOOST) {
            surprises.rollUltraBoost();
        } else {
            surprises.resolveSurprise();
        }
    }

    /**
     * לחיצה על כלי: מזיז אותו אם המהלך חוקי, ואחרת מסביר למה לא (FR-23). הלוח מראה קודם את הכלי
     * זז משבצת אחרי משבצת (FR-28), ורק אז המודל מבצע את המהלך, כך שאכילה, שאלה או הפתעה מופיעות
     * כשהכלי כבר נחת.
     */
    private void onPawnClicked(Pawn pawn) {
        if (game == null || game.getPhase() != GamePhase.MOVE || view.getBoardPanel().isAnimating() || !isMyTurn()) {
            return;
        }
        final Move move = game.legalMoveFor(pawn);
        if (move == null) {
            view.explain(pawn, reasonCannotMove(pawn));
            return;
        }
        animate(move);
    }

    /** Shows the pawn walking, and makes the move in the game when it lands (FR-28). */
    private void animate(Move move) {
        final Game current = game;
        view.setHint(t("הכלי זז..."));
        sounds.moveStarts(move);
        view.getBoardPanel().animateMove(move, () -> {
            // המשחק יכול להיגמר באמצע (יציאה לתפריט); אז לא מבצעים את המהלך
            if (game == current && current.getPhase() == GamePhase.MOVE) {
                current.move(move);
            }
        });
    }

    private String reasonCannotMove(Pawn pawn) {
        // אחרי הטלת UltraBoost של הפתעה זזים לפי הצעדים שלה (FR-51)
        int special = game.getSurprises().getSpecialSteps();
        int roll = special >= 0 ? special : game.getLastDice().getSteps();
        if (game.isOnHomePath(pawn)) {
            // on the home path only the step die counts, not the multiplier
            roll = special >= 0 ? game.getSurprises().getSpecialStep() : game.getLastDice().getStep();
        }
        if (pawn.isInBase()) {
            // FR-20: leaving depends only on the step die, not on the number of steps
            boolean six = special >= 0 ? special == DiceRoll.SIX : game.getLastDice().isSix();
            return six ? t("משבצת ההתחלה חסומה ב-Double Block") : t("יוצאים מהטירה רק ב-6");
        }
        if (game.isFinished(pawn)) {
            return t("הכלי הזה כבר בבית");
        }
        if (roll == 0) {
            return t("המקדם 0: כלי על הלוח לא זז"); // FR-16
        }
        int left = game.getBoard().getFinishIndex() - pawn.getPathIndex();
        if (roll > left) {
            return t("כדי להיכנס לבית צריך בדיוק {0}", left);
        }
        return t("Double Block חוסם את הדרך – הזיזו כלי אחר");
    }

    /** The name of the multiplier die of this level, or "" on the easy level (FR-15). */
    private String multiplierName() {
        return game.getBoard().getDifficulty().getMultiplierName();
    }

    private static String stepsText(int steps) {
        return Texts.steps(steps);
    }

    private void updateClock() {
        if (game != null) {
            view.setClock(HistoryRepository.formatDuration(game.getElapsedMillis()));
        }
    }

    // ------------------------------------------------------------ GameListener

    @Override
    public void onRolled(RollResult r) {
        DiceRoll dice = r.getDice();
        view.showRoll(dice);
        String who = r.getPlayer().getName();
        String value = String.valueOf(r.getValue());
        rolled = t("{0} הטיל {1}", who, value);
        String steps = "";
        if (dice.hasMultiplierDie()) {
            steps = " (" + stepsText(dice.getSteps()) + ")";
            value = GameScreenPanel.leftToRight(
                    dice.getStep() + " × (" + dice.getMultiplierDie() + " − 1) = " + dice.getSteps());
            rolled = t("{0} הטיל {1}", who, value);
        }
        if (r.isCancelledThirdSix()) {
            view.appendLog(t("{0} הטיל 6 בפעם השלישית ברצף – ההטלה בוטלה והתור עובר.", who));
        } else if (r.hasMoves()) {
            view.appendLog(rolled);
            view.setRollEnabled(false);
            wakeComputer();
            if (game.hasExitAndBoardChoice()) {
                // FR-20: ב-6 השחקן בוחר בין הוצאת כלי מהטירה לבין הזזת כלי שכבר על הלוח
                showHint(steps.isEmpty() ? t("יצא 6: הוציאו כלי מהטירה או הזיזו כלי על הלוח")
                        : t("יצא 6: הוציאו כלי או הזיזו כלי{0}", steps));
            } else if (dice.isZero()) {
                showHint(game.getLegalMoves().stream().anyMatch(m -> m.getFrom() != Pawn.IN_BASE)
                        ? t("המקדם 0: רק כלי במסלול הבית זז, לפי קוביית הצעדים")
                        : t("המקדם 0: אפשר רק להוציא כלי מהטירה")); // FR-16, FR-20
            } else {
                showHint(t("בחרו כלי מסומן{0}", steps));
            }
        } else if (r.isRollAgain()) {
            view.appendLog(t("{0} ואין מהלך חוקי – מטילים שוב.", rolled));
            offerRoll(t("יצא 6: מטילים שוב"));
        } else {
            view.appendLog(t("{0} ואין מהלך חוקי – התור עובר.", rolled));
        }
        view.getBoardPanel().repaint();
    }

    @Override
    public void onMoved(MoveResult r) {
        Move m = r.getMove();
        Player p = m.getPawn().getOwner();
        String moved = t("זז {0}", stepsText(m.getTo() - m.getFrom()));
        if (m.getFrom() == Pawn.IN_BASE) {
            moved = t("הוציא כלי מהטירה");
        } else if (m.isStoppedByBlock()) {
            moved = t("זז {0} ונעצר לפני Double Block", stepsText(m.getTo() - m.getFrom()));
        }
        if (rolled == null) { // המהלך של UltraBoost מהפתעה
            view.appendLog(p.getName() + " " + moved + ".");
        } else {
            view.replaceLastLog(t("{0} ו{1}.", rolled, moved));
        }
        rolled = null;
        for (Pawn eaten : r.getCaptured()) {
            view.appendLog(t("{0} אכל כלי של {1}, והוא חזר לטירה.", p.getName(), eaten.getOwner().getName()));
        }
        if (r.isReachedFinish()) {
            view.appendLog(t("כלי של {0} הגיע לבית.", p.getName()));
        }
        if (r.isPlayerFinished()) {
            view.appendLog(t("{0} סיים במקום {1}!", p.getName(), p.getPlace()));
        }
        if (r.isExtraTurn()) {
            view.appendLog(t("יצא 6: {0} מטיל שוב.", p.getName()));
            offerRoll(t("יצא 6: מטילים שוב"));
        }
        if (r.getQuestion() != null) {
            announceQuestion(p, r.getQuestion());
        }
        view.getBoardPanel().repaint();
    }

    // ------------------------------------------------------------ שאלות

    private void announceQuestion(Player p, Question q) {
        view.appendLog(t("{0} נחת על משבצת שאלה {1}.", p.getName(), q.getLevel().getHebrewName()));
        view.setRollEnabled(false);
        showHint(t("ענו על השאלה"));
        if (p.isComputer()) {
            wakeComputer();
            return;
        }
        if (!asking) {
            // אחרי שהמסך מתעדכן, כדי שרואים איפה הכלי נחת
            SwingUtilities.invokeLater(this::askPendingQuestions);
        }
    }

    // ------------------------------------------------------------ הפתעות

    @Override
    public void onSurprise(SurpriseEvent event, Pawn pawn) {
        view.appendLog(t("{0} נחת על משבצת הפתעה: {1}!", pawn.getOwner().getName(), event.getHebrewName()));
        view.setRollEnabled(false);
        showHint(t("הפתעה!"));
        view.getBoardPanel().repaint();
        if (pawn.getOwner().isComputer()) {
            view.explain(pawn, t("הפתעה: {0}", event.getHebrewName()));
            waitForComputer(COMPUTER_READ_MILLIS);
            return;
        }
        if (!asking) {
            SwingUtilities.invokeLater(this::askPendingQuestions);
        }
    }

    /** מציג את חלון ההפתעה (FR-44) ומעביר לו את הפעולות במשחק. */
    private void showSurprise() {
        final SurpriseHandler current = game.getSurprises();
        Map<Player, List<Pawn>> opponents = new LinkedHashMap<Player, List<Pawn>>();
        for (Player p : current.surpriseOpponents()) {
            opponents.put(p, current.surpriseTargets(p));
        }
        SurpriseDialog.show(frame, current.getPendingSurprise(), current.getSurprisePawn(), opponents,
                new SurpriseDialog.Actions() {
                    @Override
                    public SurpriseResult resolve() {
                        return current.resolveSurprise();
                    }

                    @Override
                    public SurpriseResult moveOpponent(Pawn target) {
                        return current.moveOpponent(target);
                    }

                    @Override
                    public SurpriseResult rollUltraBoost() {
                        return current.rollUltraBoost();
                    }
                });
    }

    @Override
    public void onSurpriseResolved(SurpriseResult r) {
        if (r.getStepRoll() > 0) {
            view.showDice(r.getStepRoll(), r.getUltraBoostRoll());
        }
        view.appendLog(SurpriseDialog.describe(r));
        Player owner = r.getPawn().getOwner();
        if (r.hasMoves()) {
            view.setRollEnabled(false);
            wakeComputer();
            showHint(t(r.getStepRoll() == 6 ? "{0}: בחרו כלי מסומן ({1}, או הוצאה מהטירה)"
                    : "{0}: בחרו כלי מסומן ({1})", owner.getName(), stepsText(r.getUltraBoostSteps())));
        } else if (r.isContinues() && game != null && game.getPhase() == GamePhase.QUESTION) {
            announceQuestion(game.getQuestionPawn().getOwner(), game.getPendingQuestion());
        } else if (r.isExtraTurn()) {
            offerRoll(t("יצא 6: מטילים שוב"));
        }
        view.getBoardPanel().repaint();
    }

    @Override
    public void onTurnSkipped(Player player) {
        view.appendLog(t("{0} מפסיד את התור הזה (הפתעה).", player.getName()));
    }

    /**
     * מציג את השאלה שמחכה, ושולח את התשובה למודל. אם הכלי נחת על עוד משבצת שאלה, שואלים שוב באותו
     * תור (FR-27).
     */
    private void askPendingQuestions() {
        if (asking) {
            return;
        }
        asking = true;
        try {
            // over Wi-Fi the window opens only on the computer of the player who has to answer
            while (game != null && isMyTurn()
                    && (game.getPhase() == GamePhase.QUESTION || game.getPhase() == GamePhase.SURPRISE)) {
                if (game.getPhase() == GamePhase.SURPRISE) {
                    sounds.surpriseOpens();
                    showSurprise(); // FR-27: גם הפתעה אחרי שאלה, או שאלה אחרי הפתעה, באותו תור
                    continue;
                }
                Question q = game.getPendingQuestion();
                Player answerer = game.getQuestionPawn().getOwner();
                final Game current = game;
                sounds.questionOpens();
                try {
                    QuestionDialog.ask(frame, q, answerer, current::answer);
                } catch (RuntimeException e) {
                    // רשת ביטחון: אם חלון השאלה לא נבנה, המשחק לא נתקע בשלב השאלה
                    System.err.println("Question window failed, using the plain one: " + e);
                    askPlain(current, q, answerer);
                }
            }
        } finally {
            asking = false;
        }
        showGameOverAfterQuestion();
    }

    private void showGameOverAfterQuestion() {
        if (gameOverAfterQuestion != null) {
            Runnable show = gameOverAfterQuestion;
            gameOverAfterQuestion = null;
            SwingUtilities.invokeLater(show);
        }
    }

    /**
     * חלון שאלה פשוט (טקסט רגיל, בלי HTML), למקרה שחלון השאלה הרגיל נכשל. אי אפשר לסגור אותו
     * בלי לבחור תשובה (FR-39).
     */
    private void askPlain(Game current, Question q, Player answerer) {
        if (current.getPhase() != GamePhase.QUESTION || current.getPendingQuestion() != q) {
            return; // התשובה כבר נקלטה לפני התקלה
        }
        String[] options = new String[Question.ANSWERS];
        for (int i = 0; i < options.length; i++) {
            options[i] = (i + 1) + ". " + q.getAnswers().get(i);
        }
        int choice = -1;
        while (choice < 0) {
            choice = JOptionPane.showOptionDialog(frame, q.getText(),
                    t("שאלה {0} – עונה: {1}", q.getLevel().getHebrewName(), answerer.getName()),
                    JOptionPane.DEFAULT_OPTION, JOptionPane.QUESTION_MESSAGE, null, options, null);
        }
        AnswerResult r = current.answer(choice);
        JOptionPane.showMessageDialog(frame, r.getCheck().isCorrect() ? t("תשובה נכונה!")
                : t("תשובה שגויה. התשובה הנכונה: {0}", r.getCheck().getCorrectAnswer()));
    }

    @Override
    public void onAnswered(AnswerResult r) {
        AnswerCheck check = r.getCheck();
        Player p = r.getPawn().getOwner();
        // the statistics are about people: how hard a question is for them. Over Wi-Fi only the host counts,
        // because every computer hears the answer, and only the host has the numbers of the questions
        if (!p.isComputer() && (online == null || online.isHost())) {
            recordAnswer(check);
        }
        String level = check.getQuestion().getLevel().getHebrewName();
        if (check.isCorrect()) {
            view.appendLog(t("{0} ענה נכון על שאלה {1}.", p.getName(), level));
        } else {
            view.appendLog(t("{0} טעה בשאלה {1}. התשובה הנכונה: {2}.", p.getName(), level, check.getCorrectAnswer()));
        }
        view.appendLog(QuestionDialog.describeMove(r));
        for (Pawn eaten : r.getCaptured()) {
            view.appendLog(t("{0} אכל כלי של {1}, והוא חזר לטירה.", p.getName(), eaten.getOwner().getName()));
        }
        if (r.isReachedFinish()) {
            view.appendLog(t("כלי של {0} הגיע לבית.", p.getName()));
        }
        if (r.isPlayerFinished()) {
            view.appendLog(t("{0} סיים במקום {1}!", p.getName(), p.getPlace()));
        }
        if (r.getNextQuestion() != null) {
            announceQuestion(p, r.getNextQuestion());
        } else if (r.isExtraTurn()) {
            view.appendLog(t("יצא 6: {0} מטיל שוב.", p.getName()));
            offerRoll(t("יצא 6: מטילים שוב"));
        }
        view.getBoardPanel().repaint();
    }

    /**
     * Bonus, Exercise 7 (Nour): counts the answer in the statistics of the question bank. A
     * failure to write (the file is open in another copy of the game, for example) does not stop
     * the game: the answer is just not counted.
     */
    private void recordAnswer(AnswerCheck check) {
        if (questions == null) {
            return;
        }
        try {
            questions.recordAnswer(check.getQuestion().getId(), check.isCorrect());
        } catch (IOException | RuntimeException e) {
            System.err.println("The answer was not counted in the statistics: " + e.getMessage());
        }
    }

    @Override
    public void onTurnChanged(Player current) {
        view.showTurn(current);
        offerRoll(t(ROLL_HINT));
        view.getBoardPanel().repaint();
    }

    @Override
    public void onGameOver(List<Player> ranking) {
        clock.stop();
        updateClock();
        view.setRollEnabled(false);
        view.appendLog(t("המשחק נגמר: {0} נשאר אחרון.", ranking.get(ranking.size() - 1).getName()));
        final List<Player> places = ranking;
        final String duration = HistoryRepository.formatDuration(game.getElapsedMillis());
        final String difficulty = game.getBoard().getDifficulty().getHebrewName();
        saveResult(game);
        final String note = saveNote;
        final boolean failed = saveFailed;
        // מסך הסיום (FR-54): המקומות, הזמן והרמה, עם "משחק חדש" ו"לתפריט"
        Runnable show = () -> {
            stop();
            main.showGameOver(places, duration, difficulty, note, failed);
        };
        if (asking) {
            // המשחק נגמר מתשובה לשאלה: ההודעה מחכה עד שחלון השאלה נסגר, ולא נפתחת מעליו
            gameOverAfterQuestion = show;
        } else {
            SwingUtilities.invokeLater(show);
        }
    }

    /**
     * שומר משחק שנגמר בהיסטוריה (FR-55). אם השמירה נכשלה, המשחק נשמר בזיכרון כדי שאפשר יהיה
     * לנסות שוב מאותו מסך תוצאות (FR-57). הכתיבה הבטוחה (NFR-12) משאירה את הקובץ כמו שהיה,
     * ולכן ניסיון נוסף לא יוצר שורה כפולה.
     */
    private void saveResult(Game finished) {
        try {
            GameRecord rec = history.save(finished);
            unsaved = null;
            saveFailed = false;
            saveNote = t("נשמר בהיסטוריה כמשחק מס' {0}.", rec.getGameId());
        } catch (IOException e) {
            unsaved = finished;
            saveFailed = true;
            saveNote = HistoryRepository.saveErrorMessage(history.getFile().getName());
        }
    }

    /** "נסה שוב" במסך התוצאות: שומר שוב את המשחק שלא נשמר, ומעדכן את ההודעה בלי לסגור את המסך. */
    public void retrySave() {
        if (unsaved == null) {
            return;
        }
        saveResult(unsaved);
        main.showSaveStatus(saveNote, saveFailed);
    }

    /** @return true אם יש משחק שנגמר ועדיין לא נשמר בהיסטוריה */
    public boolean hasUnsavedResult() {
        return unsaved != null;
    }

    /** השחקן בחר לצאת בלי לשמור: התוצאה נזנחת. */
    public void discardUnsavedResult() {
        unsaved = null;
    }
}
