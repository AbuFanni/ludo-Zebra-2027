package Model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.LongSupplier;

/**
 * מצב המשחק וחוקי התור: הטלת קובייה, מהלכים חוקיים, תנועה, אכילה, Double Block, סיום ודירוג
 * (FR-15, FR-19 עד FR-23).
 * <p>
 * החוקים מבוססים על {@code GameplayAndLogic.Gameplay} בפרויקט Ludo-Griniaris-Game (MIT):
 * {@code checkValidMoves()} (בדיקת חסימה משבצת אחר משבצת), {@code mouseClicked()} (תנועה, אכילה
 * והחזרה לטירה, תור נוסף ב-6) ו-{@code isGameFinished()}. שם הכול היה בתוך מאזין עכבר של Swing
 * עם חלונות הודעה; כאן החוקים הם מודל נקי שמחזיר תוצאות ומודיע למאזינים (Observer), והחוקים
 * עצמם הותאמו למסמך הפרויקט שלנו ולתשובות המתרגלים:
 * <ul>
 *   <li>יוצאים מהטירה רק ב-6 (במקור 5). כלי שנאכל חוזר לטירה.</li>
 *   <li>6 נותן הטלה נוספת, גם כשאין מהלך. 6 שלישי ברצף מבוטל והתור עובר.</li>
 *   <li>Double Block (שני כלים או יותר של אותו שחקן) חוסם מעבר ונחיתה של יריבים. אם אין אף כלי
 *       שיכול לזוז את כל הצעדים, כלי שנתקל בבלוק נעצר במשבצת שלפניו.</li>
 *   <li>אין אכילה על משבצת מוגנת (כוכב, #, הפתעה). נכנסים לבית רק בתוצאה מדויקת.</li>
 *   <li>חובה לזוז כשיש מהלך חוקי. כל הטלה מזיזה כלי אחד.</li>
 *   <li>המשחק נגמר כשכל השחקנים חוץ מאחד סיימו; האחרון מקבל את המקום האחרון.</li>
 *   <li>כלי שנוחת על משבצת שאלה עוצר את התור עד שבעליו עונה (שלב {@link GamePhase#QUESTION}),
 *       והתשובה מזיזה אותו קדימה או אחורה (FR-38 עד FR-43).</li>
 *   <li>כלי שנוחת על משבצת הפתעה מעביר את הטיפול ל-{@link SurpriseHandler} (FR-44 עד FR-52). כאן
 *       נשארו רק נקודות החיבור (hooks): הנחיתה, הטלה נוספת ודילוג על תור.</li>
 * </ul>
 */
public class Game {

    /** The 6 in a row that is cancelled (FR-18). */
    private static final int CANCELLED_SIX = 3;

    private final Board board;
    private final List<Player> players;
    private final DiceSet dice;
    private final LongSupplier clock;
    private final List<GameListener> listeners = new CopyOnWriteArrayList<GameListener>();
    private final List<Player> ranking = new ArrayList<Player>();
    private final QuestionDeck questions;
    /** משבצות ההפתעה; כל הלוגיקה שלהן במחלקה משלה (US-8). */
    private final SurpriseHandler surprises;

    private int current;
    private GamePhase phase = GamePhase.ROLL;
    private int lastRoll;
    private DiceRoll lastDice;
    private int sixesInRow;
    private List<Move> legalMoves = Collections.emptyList();
    private final long startMillis;
    private long endMillis = -1;
    private Question pendingQuestion;
    private Pawn questionPawn;

    /**
     * @param board   הלוח
     * @param players השחקנים לפי סדר התורות (FR-07)
     * @param die     הקובייה
     * @param clock   מקור הזמן במילישניות (System::currentTimeMillis, או שעון קבוע בבדיקות)
     */
    public Game(Board board, List<Player> players, Die die, LongSupplier clock) {
        this(board, players, die, clock, null);
    }

    /**
     * @param board     הלוח
     * @param players   השחקנים לפי סדר התורות (FR-07)
     * @param die       הקובייה
     * @param clock     מקור הזמן במילישניות
     * @param questions השאלות של המשחק, או null בלי שאלות (ואז משבצת שאלה מתנהגת כמשבצת רגילה)
     */
    public Game(Board board, List<Player> players, Die die, LongSupplier clock, QuestionDeck questions) {
        this(board, players, die, clock, questions, null);
    }

    /**
     * @param surprises אירועי ההפתעה, או null בלי הפתעות (ואז משבצת הפתעה היא רק משבצת מוגנת)
     */
    public Game(Board board, List<Player> players, Die die, LongSupplier clock, QuestionDeck questions,
                SurpriseDeck surprises) {
        this(board, players, new PlainDice(die), clock, questions, surprises);
    }

    /**
     * A game with the dice of a level (FR-15): {@link DiceSet#forLevel} gives the plain step die, or
     * the step die with a Boost or UltraBoost die. The game only calls {@link DiceSet#roll()}, so it
     * does not know which dice are inside.
     *
     * @param dice the dice that are thrown on every roll
     */
    public Game(Board board, List<Player> players, DiceSet dice, LongSupplier clock, QuestionDeck questions,
                SurpriseDeck surprises) {
        if (players.size() < 2 || players.size() > 4) {
            throw new IllegalArgumentException("Game needs 2 to 4 players");
        }
        this.board = board;
        this.players = Collections.unmodifiableList(new ArrayList<Player>(players));
        this.dice = dice;
        this.clock = clock;
        this.questions = questions;
        this.surprises = new SurpriseHandler(this, surprises);
        this.startMillis = clock.getAsLong();
    }

    // ---------------------------------------------------------------- Observer

    public void addListener(GameListener l) {
        listeners.add(l);
    }

    public void removeListener(GameListener l) {
        listeners.remove(l);
    }

    // ---------------------------------------------------------------- מצב

    public Board getBoard() {
        return board;
    }

    public List<Player> getPlayers() {
        return players;
    }

    public Player getCurrentPlayer() {
        return players.get(current);
    }

    /**
     * The player who has to do something now. Usually the player whose turn it is, but a piece that a
     * surprise sent back can start a question or a surprise of its owner in the turn of another player
     * (FR-27).
     */
    public Player getPlayerToAct() {
        Pawn pawn = null;
        if (phase == GamePhase.MOVE && !legalMoves.isEmpty()) {
            pawn = legalMoves.get(0).getPawn();
        } else if (phase == GamePhase.QUESTION) {
            pawn = questionPawn;
        } else if (phase == GamePhase.SURPRISE) {
            pawn = surprises.getSurprisePawn();
        }
        // there is no pawn before a roll, and while a move, an answer or a surprise is being reported
        return pawn == null ? getCurrentPlayer() : pawn.getOwner();
    }

    public GamePhase getPhase() {
        return phase;
    }

    /** @return התוצאה האחרונה של הקובייה, או 0 לפני ההטלה הראשונה */
    public int getLastRoll() {
        return lastRoll;
    }

    /** @return every die of the last roll and its steps (FR-15, FR-16), or null before the first roll */
    public DiceRoll getLastDice() {
        return lastDice;
    }

    /** @return המהלכים החוקיים של השחקן הנוכחי אחרי ההטלה (ריק אם צריך להטיל) */
    public List<Move> getLegalMoves() {
        return legalMoves;
    }

    /** @return השחקנים לפי סדר הסיום, כולל המקום האחרון בסוף המשחק */
    public List<Player> getRanking() {
        return Collections.unmodifiableList(ranking);
    }

    /** @return השאלה שמחכה לתשובה בשלב {@link GamePhase#QUESTION}, אחרת null */
    public Question getPendingQuestion() {
        return pendingQuestion;
    }

    /** @return הכלי שעל משבצת השאלה; בעליו הוא מי שעונה (FR-27), או null */
    public Pawn getQuestionPawn() {
        return questionPawn;
    }

    /** @return הטיפול במשבצות ההפתעה (FR-44 עד FR-52) */
    public SurpriseHandler getSurprises() {
        return surprises;
    }

    public boolean isOver() {
        return phase == GamePhase.OVER;
    }

    /** @return כמה זמן עבר מתחילת המשחק, עד הסיום אם הסתיים */
    public long getElapsedMillis() {
        long end = endMillis >= 0 ? endMillis : clock.getAsLong();
        return end - startMillis;
    }

    public long getStartMillis() {
        return startMillis;
    }

    /** @return המשבצת שעליה הכלי עומד, או null אם הוא בטירה */
    public Square squareOf(Pawn pawn) {
        if (pawn.isInBase()) {
            return null;
        }
        return board.getPath(pawn.getColor()).get(pawn.getPathIndex());
    }

    /** @return true אם הכלי הגיע לבית הסיום */
    public boolean isFinished(Pawn pawn) {
        return pawn.getPathIndex() == board.getFinishIndex();
    }

    /** @return כל הכלים שעומדים על המשבצת */
    public List<Pawn> pawnsAt(Square square) {
        List<Pawn> result = new ArrayList<Pawn>();
        for (Player p : players) {
            for (Pawn pawn : p.getPawns()) {
                if (squareOf(pawn) == square) {
                    result.add(pawn);
                }
            }
        }
        return result;
    }

    /**
     * @return true אם יש על המשבצת Double Block של יריב של mover: לפחות שני כלים של אותו יריב.
     *         הבלוק חוסם רק יריבים; השחקן עצמו עובר דרכו.
     */
    public boolean isBlockedFor(Square square, Player mover) {
        if (square.isPrivate()) {
            return false;
        }
        Map<Player, Integer> counts = new HashMap<Player, Integer>();
        for (Pawn pawn : pawnsAt(square)) {
            if (pawn.getOwner() != mover) {
                Integer c = counts.get(pawn.getOwner());
                int n = (c == null ? 0 : c) + 1;
                if (n >= 2) {
                    return true;
                }
                counts.put(pawn.getOwner(), n);
            }
        }
        return false;
    }

    // ---------------------------------------------------------------- תור

    /**
     * Rolls the dice for the current player: the step die, and on the medium and hard levels also
     * the multiplier die (FR-15). The steps are step die x (N - 1) (FR-16). If there is no legal
     * move and no extra roll, the turn passes (FR-19); a 6 with no legal move, also with multiplier
     * 0, rolls again (FR-17). A third 6 in a row is cancelled and the turn passes, whatever the
     * multiplier is (FR-18). Every 6 here is a 6 of the step die.
     *
     * @return what was rolled and what happens now
     * @throws IllegalStateException if it is not the roll phase
     */
    public RollResult roll() {
        if (phase != GamePhase.ROLL) {
            throw new IllegalStateException("Not the roll phase: " + phase);
        }
        Player player = getCurrentPlayer();
        surprises.onRoll();
        // FR-15: throw every die once and keep the results for the screen
        DiceRoll roll = dice.roll();
        lastDice = roll;
        lastRoll = roll.getStep();
        // FR-18: count the 6s of the step die this player rolled in a row
        sixesInRow = roll.isSix() ? sixesInRow + 1 : 0;

        RollResult result;
        // FR-18: a third 6 in a row is cancelled and the turn passes
        if (sixesInRow == CANCELLED_SIX) {
            legalMoves = Collections.emptyList();
            result = new RollResult(player, roll, true, false, false);
            fireRolled(result);
            advanceTurn();
            return result;
        }

        // FR-16, FR-20: the pieces on the board move the multiplied steps; only a 6 of the step die
        // opens the castle. A piece on its home path moves by the step die only.
        legalMoves = computeLegalMoves(player, roll.getSteps(), roll.isSix(), roll.getStep());
        if (!legalMoves.isEmpty()) {
            // at least one legal move: wait for the player to pick a piece
            phase = GamePhase.MOVE;
            result = new RollResult(player, roll, false, true, false);
            fireRolled(result);
        } else if (roll.isSix()) {
            // FR-17: a 6 with no legal move, so the same player rolls again
            result = new RollResult(player, roll, false, false, true);
            fireRolled(result);
        } else {
            // FR-19: no legal move and no extra roll, so the turn passes
            result = new RollResult(player, roll, false, false, false);
            fireRolled(result);
            advanceTurn();
        }
        return result;
    }

    /**
     * Finds the legal move of the piece the player clicked (FR-23). Only pieces with a legal move
     * are marked on the screen; a click on any other piece gets an explanation instead of a move.
     *
     * @return the legal move of this piece, or null if it cannot move with the current roll
     */
    public Move legalMoveFor(Pawn pawn) {
        for (Move m : legalMoves) {
            if (m.getPawn() == pawn) {
                return m;
            }
        }
        // FR-20: pieces in the castle are all the same, so one exit move is kept for all of them,
        // and a click on any of them takes a piece out
        if (pawn.isInBase()) {
            for (Move m : legalMoves) {
                if (m.getPawn().isInBase() && m.getPawn().getOwner() == pawn.getOwner()) {
                    return m;
                }
            }
        }
        return null;
    }

    /**
     * Makes a legal move (FR-20 to FR-22): the one piece the player chose moves the whole roll,
     * a single opponent piece on a square that is not safe is captured, finishing and ranking are
     * updated, and a 6 gives another roll.
     * <p>
     * אם הכלי נחת על משבצת שאלה, האכילה קורית קודם (FR-39), המשחק עובר לשלב
     * {@link GamePhase#QUESTION} והתור ממשיך רק אחרי {@link #answer(int)}.
     *
     * @param move one of the moves in {@link #getLegalMoves()}
     * @return what happened
     * @throws IllegalStateException if it is not the move phase
     * @throws IllegalArgumentException if the move is not legal (FR-23)
     */
    public MoveResult move(Move move) {
        if (phase != GamePhase.MOVE) {
            throw new IllegalStateException("Not the move phase: " + phase);
        }
        // FR-23: only a move from the legal list is made; any other move is refused
        if (!legalMoves.contains(move)) {
            throw new IllegalArgumentException("Illegal move: " + move);
        }
        // FR-21: only this piece moves, and the target was already worked out in computeLegalMoves.
        // What happens after it lands is the same for every kind of move (LandingSequence, US-6).
        return new MoveLanding(this, move).run();
    }

    /** A normal move after a roll (Template Method step 1: go to the target of the legal move). */
    private static final class MoveLanding extends LandingSequence<MoveResult> {
        private final Move move;

        MoveLanding(Game game, Move move) {
            // the piece's owner keeps the turn on a 6; after a surprise UltraBoost on an opponent's
            // piece that is the opponent (FR-27), so turnHolder() keeps its default
            super(game, move.getPawn());
            this.move = move;
        }

        @Override
        protected int place() {
            pawn.setPathIndex(move.getTo());
            game.legalMoves = Collections.emptyList();
            return move.getTo();
        }

        @Override
        protected MoveResult reportWaiting(List<Pawn> captured, Question question) {
            return fire(new MoveResult(move, captured, false, false, false, false, question));
        }

        @Override
        protected MoveResult reportDone(List<Pawn> captured, boolean reachedFinish, boolean playerFinished,
                                        boolean extraTurn, boolean gameOver) {
            return fire(new MoveResult(move, captured, reachedFinish, playerFinished, extraTurn, gameOver));
        }

        private MoveResult fire(MoveResult result) {
            for (GameListener l : game.listeners) {
                l.onMoved(result);
            }
            return result;
        }
    }

    /**
     * עונה על השאלה שמחכה (FR-38 עד FR-41) ומזיז את הכלי לפי התשובה: קדימה בתשובה נכונה ואחורה
     * באותו מספר צעדים בתשובה שגויה (1/2/3 לפי רמת השאלה, FR-40).
     * <ul>
     *   <li>קדימה נכנסים לבית רק במספר מדויק; מספר גדול מדי לא מזיז את הכלי (FR-24).</li>
     *   <li>אחורה הכלי חוזר לאורך המסלול שעבר, ולא מעבר למשבצת ההתחלה שלו (FR-26).</li>
     *   <li>הכלי לא נוחת על Double Block של יריב ולא עובר אותו, ונעצר לפניו (FR-33).</li>
     *   <li>במשבצת שהכלי הגיע אליה יש אכילה כרגיל, גם אחורה (FR-29).</li>
     *   <li>אם הכלי נחת על עוד משבצת שאלה, היא מופעלת מיד באותו תור (FR-27).</li>
     * </ul>
     *
     * @param choice האינדקס של התשובה שנבחרה, 0 עד 3
     * @return מה קרה
     * @throws IllegalStateException    אם אין שאלה שמחכה לתשובה
     * @throws IllegalArgumentException אם האינדקס לא בין 0 ל-3
     */
    public AnswerResult answer(int choice) {
        if (phase != GamePhase.QUESTION) {
            throw new IllegalStateException("No question to answer: " + phase);
        }
        AnswerCheck check = pendingQuestion.check(choice);
        Pawn pawn = questionPawn;
        pendingQuestion = null;
        questionPawn = null;
        return new AnswerLanding(this, pawn, check).run();
    }

    /**
     * A move after an answer (Template Method step 1: forward or back by the answer, FR-24, FR-26,
     * FR-33, FR-40).
     */
    private static final class AnswerLanding extends LandingSequence<AnswerResult> {
        private final AnswerCheck check;
        private int from;
        private int to;
        private AnswerResult.Limit limit;

        AnswerLanding(Game game, Pawn pawn, AnswerCheck check) {
            super(game, pawn);
            this.check = check;
        }

        @Override
        protected int place() {
            from = pawn.getPathIndex();
            int[] target = new int[1];
            limit = game.questionTarget(pawn, check.getSignedSteps(), target);
            to = target[0];
            pawn.setPathIndex(to);
            return to;
        }

        @Override
        protected AnswerResult reportWaiting(List<Pawn> captured, Question question) {
            return fire(new AnswerResult(check, pawn, from, to, limit, captured,
                    false, false, false, false, question));
        }

        @Override
        protected AnswerResult reportDone(List<Pawn> captured, boolean reachedFinish, boolean playerFinished,
                                          boolean extraTurn, boolean gameOver) {
            return fire(new AnswerResult(check, pawn, from, to, limit, captured,
                    reachedFinish, playerFinished, extraTurn, gameOver, null));
        }

        private AnswerResult fire(AnswerResult result) {
            game.fireAnswered(result);
            return result;
        }
    }

    // ---------------------------------------------------------------- עזר

    /**
     * The legal moves for this roll (FR-20, FR-21, FR-23). Each move is one piece going the whole
     * roll along its own path. Only if no piece can do that, a piece that meets a Double Block may
     * stop on the square before it (FR-35).
     * <p>
     * The path of each color is built by {@link BoardBuilder}: it goes clockwise, and at each arrow
     * of that color it turns into the next inner track (FR-22). So moving is just going forward on
     * the path, the same way on every level.
     */
    List<Move> computeLegalMoves(Player player, int value) {
        return computeLegalMoves(player, value, value == DiceRoll.SIX);
    }

    /**
     * The legal moves when the number of steps and the 6 of the step die are not the same thing, as
     * with the multiplier dice: 3 x (3 - 1) is 6 steps but not a 6, and 6 x (3 - 1) is a 6 but 12
     * steps (FR-16, FR-20).
     *
     * @param steps    how many steps a piece on the board moves; with 0 no piece on the board moves
     *                 (FR-16)
     * @param mayLeave true if the step die shows 6, so a piece may leave the castle. Leaving does
     *                 not use the multiplier die (FR-20).
     */
    List<Move> computeLegalMoves(Player player, int steps, boolean mayLeave) {
        return computeLegalMoves(player, steps, mayLeave, steps);
    }

    /**
     * The legal moves with the home path rule: a piece already on its home path moves by the step
     * die only, and the multiplier die does not count there. A move that starts before the home path
     * still uses the multiplied steps, also when it ends inside it.
     *
     * @param homeSteps how many steps a piece that is already on its home path moves (the step die)
     */
    List<Move> computeLegalMoves(Player player, int steps, boolean mayLeave, int homeSteps) {
        List<Square> path = board.getPath(player.getColor());
        int finish = board.getFinishIndex();
        List<Move> full = new ArrayList<Move>();
        List<Move> partial = new ArrayList<Move>();
        boolean baseMoveAdded = false;

        for (Pawn pawn : player.getPawns()) {
            // FR-20: a piece in the castle may leave only on a 6, to its start square (#); an
            // opponent's Double Block on that square keeps it in (FR-36). One exit move is enough.
            if (pawn.isInBase()) {
                if (mayLeave && !baseMoveAdded && canLeaveBase(player)) {
                    full.add(new Move(pawn, Pawn.IN_BASE, 0, false));
                    baseMoveAdded = true;
                }
                continue;
            }
            int from = pawn.getPathIndex();
            if (from == finish) {
                continue; // already home: it does not move any more
            }
            int pawnSteps = isOnHomePath(path, from) ? homeSteps : steps;
            if (pawnSteps == 0) {
                continue; // FR-16: multiplier 0, a piece on the board does not move
            }
            // FR-21, FR-22: the piece goes forward the whole roll on its own path
            int to = from + pawnSteps;
            if (to > finish) {
                continue; // FR-24: home only with the exact number
            }
            // FR-33: the piece may not pass or land on an opponent's Double Block
            int blockedAt = -1;
            for (int i = from + 1; i <= to; i++) {
                if (isBlockedFor(path.get(i), player)) {
                    blockedAt = i;
                    break;
                }
            }
            if (blockedAt < 0) {
                full.add(new Move(pawn, from, to, false));
            } else if (blockedAt - 1 > from) {
                // FR-35: stop on the square before the block, if that still moves the piece
                partial.add(new Move(pawn, from, blockedAt - 1, true));
            }
        }
        // FR-35: a piece that can move the whole roll must be moved; stopping early is only
        // allowed when there is no such piece
        return full.isEmpty() ? partial : full;
    }

    /** @return true if this index of the path is a square of the color's home path (not the finish) */
    boolean isOnHomePath(List<Square> path, int index) {
        return index >= 0 && index < path.size() && path.get(index).getKind() == SquareKind.HOME_PATH;
    }

    /** @return true if the piece stands on its home path, where only the step die counts */
    public boolean isOnHomePath(Pawn pawn) {
        return isOnHomePath(board.getPath(pawn.getOwner().getColor()), pawn.getPathIndex());
    }

    /**
     * אכילה אחרי שכלי נחת על משבצת (FR-29, FR-30, FR-31).
     * <ul>
     *   <li>משבצת לא מוגנת: כלי <b>יחיד</b> של יריב חוזר לטירה. שני כלים או יותר של אותו יריב הם
     *       Double Block ולא נאכלים.</li>
     *   <li>משבצת מוגנת ({@link Square#isSafe()}): כוכב, # של כל צבע, הפתעה, מסלול בית וסיום. אין אכילה,
     *       וכלים של שחקנים שונים עומדים בה יחד.</li>
     *   <li>משבצת חץ ומשבצת שאלה אינן מוגנות, ולכן אכילה חלה עליהן (FR-31).</li>
     *   <li>אכילה לא נותנת תור נוסף; רק 6 נותן (זה מטופל ב-{@link #move(Move)}).</li>
     * </ul>
     * <b>כל סוג תזוזה חייב לקרוא לכאן</b>: מהלך רגיל, יציאה מהטירה, וגם תזוזה אחורה או תזוזה בעקבות
     * תשובה לשאלה / הפתעה (איטרציה 2). במשבצת שאלה קוראים לכאן <b>לפני</b> הצגת השאלה: קודם אכילה,
     * אחר כך השאלה.
     *
     * @param mover הכלי שזה עתה נחת; המשבצת שלו היא משבצת היעד
     * @return הכלים שנאכלו (ריק אם לא נאכל אף כלי)
     * @author Nimer Ziad (Zebra) – Iteration 1, SDP table 2
     */
    List<Pawn> captureAt(Pawn mover) {
        List<Pawn> captured = new ArrayList<Pawn>();
        Square target = squareOf(mover);
        if (target == null || target.isSafe()) {
            return captured;
        }
        Map<Player, List<Pawn>> byOwner = new HashMap<Player, List<Pawn>>();
        for (Pawn other : pawnsAt(target)) {
            if (other.getOwner() != mover.getOwner()) {
                List<Pawn> list = byOwner.get(other.getOwner());
                if (list == null) {
                    list = new ArrayList<Pawn>();
                    byOwner.put(other.getOwner(), list);
                }
                list.add(other);
            }
        }
        for (List<Pawn> list : byOwner.values()) {
            if (list.size() == 1) {
                list.get(0).sendToBase();
                captured.add(list.get(0));
            }
        }
        return captured;
    }

    /**
     * אם הכלי על משבצת שאלה ויש שאלות במשחק: שולף שאלה ברמת המשבצת (FR-38) ועובר לשלב השאלה.
     *
     * @return השאלה, או null אם אין שאלה
     */
    Question drawQuestion(Pawn pawn) {
        Square square = squareOf(pawn);
        if (questions == null || !(square instanceof QuestionSquare)) {
            return null;
        }
        pendingQuestion = questions.next(((QuestionSquare) square).getLevel());
        questionPawn = pawn;
        phase = GamePhase.QUESTION;
        return pendingQuestion;
    }

    /**
     * לאן הכלי זז אחרי תשובה (FR-24, FR-26, FR-33).
     *
     * @param steps  חיובי קדימה, שלילי אחורה
     * @param target מקבל את המקום החדש במסלול
     * @return למה הכלי זז פחות מ-steps, או NONE
     */
    AnswerResult.Limit questionTarget(Pawn pawn, int steps, int[] target) {
        List<Square> path = board.getPath(pawn.getColor());
        Player player = pawn.getOwner();
        int from = pawn.getPathIndex();
        target[0] = from;
        if (steps > 0) {
            int to = from + steps;
            if (to > board.getFinishIndex()) {
                return AnswerResult.Limit.FINISH_NOT_EXACT;
            }
            for (int i = from + 1; i <= to; i++) {
                if (isBlockedFor(path.get(i), player)) {
                    target[0] = i - 1;
                    return AnswerResult.Limit.DOUBLE_BLOCK;
                }
            }
            target[0] = to;
            return AnswerResult.Limit.NONE;
        }
        int to = Math.max(0, from + steps);
        for (int i = from - 1; i >= to; i--) {
            if (isBlockedFor(path.get(i), player)) {
                target[0] = i + 1;
                return AnswerResult.Limit.DOUBLE_BLOCK;
            }
        }
        target[0] = to;
        return to == from + steps ? AnswerResult.Limit.NONE : AnswerResult.Limit.START_SQUARE;
    }

    /** אם כל הכלים של השחקן בבית: רושם את המקום שלו בדירוג. */
    boolean recordFinish(Player player) {
        if (!allFinished(player)) {
            return false;
        }
        ranking.add(player);
        player.setPlace(ranking.size());
        return true;
    }

    /** אחרי שהמהלך (והשאלות שבעקבותיו) הסתיים: סיום משחק, הטלה נוספת או מעבר תור. */
    void endMove(boolean gameOver, boolean extraTurn) {
        if (gameOver) {
            phase = GamePhase.OVER;
            endMillis = clock.getAsLong();
            for (GameListener l : listeners) {
                l.onGameOver(getRanking());
            }
        } else if (extraTurn) {
            phase = GamePhase.ROLL;
        } else {
            advanceTurn();
        }
    }

    private void fireAnswered(AnswerResult result) {
        for (GameListener l : listeners) {
            l.onAnswered(result);
        }
    }

    /**
     * האם כלי של השחקן יכול לצאת עכשיו מהטירה למשבצת ההתחלה (#) שלו, בהנחה שיצא 6 (FR-20).
     * <p>
     * זו הנקודה היחידה שמחליטה על יציאה מהטירה. היום היא בודקת רק את FR-36: אי אפשר לצאת כשעל ה-#
     * יש Double Block של יריב. חוקים נוספים ליציאה (למשל באיטרציות הבאות) נכנסים כאן.
     *
     * @param player השחקן שבתור
     * @return true אם מותר להוציא כלי מהטירה
     * @author Nimer Ziad (Zebra) – Iteration 1, SDP table 2 (FR-36 check: Wasim)
     */
    public boolean canLeaveBase(Player player) {
        Square start = board.getPath(player.getColor()).get(0);
        return !isBlockedFor(start, player);
    }

    /**
     * @return true אם יש במהלכים החוקיים גם יציאה מהטירה וגם תזוזה של כלי על הלוח, כלומר השחקן
     *         צריך לבחור (FR-20)
     */
    public boolean hasExitAndBoardChoice() {
        boolean exit = false;
        boolean onBoard = false;
        for (Move m : legalMoves) {
            if (m.getFrom() == Pawn.IN_BASE) {
                exit = true;
            } else {
                onBoard = true;
            }
        }
        return exit && onBoard;
    }

    private boolean allFinished(Player player) {
        for (Pawn pawn : player.getPawns()) {
            if (!isFinished(pawn)) {
                return false;
            }
        }
        return true;
    }

    /** המשחק נגמר כשנשאר רק שחקן אחד שלא סיים; הוא מקבל את המקום האחרון. */
    boolean checkGameOver() {
        List<Player> left = new ArrayList<Player>();
        for (Player p : players) {
            if (!p.isDone()) {
                left.add(p);
            }
        }
        if (left.size() <= 1) {
            for (Player p : left) {
                ranking.add(p);
                p.setPlace(ranking.size());
            }
            return true;
        }
        return false;
    }

    /**
     * Passes the turn to the next player in entry order (FR-07, FR-19). Players who finished are
     * skipped, and the new player's 6s are counted from zero (FR-18).
     */
    private void advanceTurn() {
        sixesInRow = 0;
        legalMoves = Collections.emptyList();
        do {
            current = (current + 1) % players.size();
        } while (players.get(current).isDone() || surprises.skipsTurn(players.get(current)));
        phase = GamePhase.ROLL;
        for (GameListener l : listeners) {
            l.onTurnChanged(getCurrentPlayer());
        }
    }

    // ---------------------------------------------------------------- נקודות חיבור ל-SurpriseHandler

    void setPhase(GamePhase phase) {
        this.phase = phase;
    }

    void setLegalMoves(List<Move> moves) {
        this.legalMoves = moves;
    }

    Die getDie() {
        return dice.stepDie();
    }

    List<GameListener> getListeners() {
        return listeners;
    }

    private void fireRolled(RollResult result) {
        for (GameListener l : listeners) {
            l.onRolled(result);
        }
    }
}
