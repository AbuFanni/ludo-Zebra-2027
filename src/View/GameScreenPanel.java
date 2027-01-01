package View;

import static Model.Texts.t;

import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.HierarchyEvent;
import java.util.ArrayDeque;
import java.util.Deque;
import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.Timer;

import Model.DiceRoll;
import Model.Difficulty;
import Model.Game;
import Model.Pawn;
import Model.Player;

/**
 * מסך המשחק (FR-12, FR-13): הלוח באמצע, מימין השחקן שתורו והקוביות, ומשמאל הרמה, השעון והמהלכים האחרונים.
 * <p>
 * המסך רק מציג; ה-Controller מעדכן אותו ומאזין לכפתורים. במקום טקסט שמסביר מה לעשות, מה שאפשר ללחוץ
 * עליו עכשיו זז קצת: הקובייה כשצריך להטיל, והכלים שיכולים לזוז כשצריך לבחור.
 * <p>
 * המודל מחשב את התוצאה של הטלה מיד, והקובייה מתגלגלת עוד רגע על המסך. כל שינוי שמגיע בינתיים מחכה
 * ב-{@link #waiting} עד שהקובייה נוחתת, כדי שהמסך לא יגלה את התוצאה לפניה.
 */
public class GameScreenPanel extends JPanel {

    private static final int FRAME_MILLIS = 33;
    /** כשהתור עובר ישר אחרי הטלה, רואים את התוצאה עוד רגע לפני שהמגש מתחלף. */
    private static final int LOOK_MILLIS = 700;
    private static final int RESIZE_MILLIS = 160;
    /** הרוחב הקטן ביותר של כל צד ליד הלוח. */
    private static final int SIDE = 186;
    private static final int CORNER = 14;
    private static final int CORNER_BUTTON = 42;

    private final GameArt.Print table = new GameArt.Print();
    private final BoardPanel boardPanel = new BoardPanel();
    private final Plaque levelPlaque = new Plaque();
    private final Plaque turnPlaque = new Plaque();
    private final ClockFace clock = new ClockFace();
    private final MovesPanel moves = new MovesPanel();
    private final DiceTray tray = new DiceTray();
    private final SoundButton soundButton = new SoundButton();
    private final ExitButton exitButton = new ExitButton();
    private final Timer resized = new Timer(RESIZE_MILLIS, e -> setRough(false));
    private boolean rough;
    private final Timer pulse = new Timer(FRAME_MILLIS, e -> tick());

    private final Deque<Runnable> waiting = new ArrayDeque<Runnable>();
    private final Timer look = new Timer(LOOK_MILLIS, e -> catchUp());
    /** true מתחילת ההטלה ועד שכל השינויים שחיכו לה מוצגים. */
    private boolean busy;

    public GameScreenPanel() {
        loadArt();
        // Java מעבירה את המקלדת מכפתור כבוי לכפתור הבא, והקוביות כבויות בזמן הטלה.
        // בלי השורות האלה לחיצה שנייה על רווח פותחת את חלון היציאה.
        soundButton.setFocusable(false);
        exitButton.setFocusable(false);
        setLayout(null);
        setOpaque(true);
        setBackground(UiTheme.INK);
        look.setRepeats(false);
        resized.setRepeats(false);
        addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                if (isShowing()) {
                    setRough(true);
                    resized.restart();
                }
            }
        });
        add(tray); // ראשון, כדי שהזוהר שלו יהיה מעל השלט
        add(boardPanel);
        add(turnPlaque);
        add(levelPlaque);
        add(clock);
        add(moves);
        add(soundButton);
        add(exitButton);
        addHierarchyListener(e -> {
            if ((e.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0) {
                if (isShowing()) {
                    pulse.start();
                } else {
                    pulse.stop();
                }
            }
        });
    }

    /**
     * קורא את הגופנים והתמונות של המשחק ברקע, בזמן שהתפריט מוצג. ה-Thread נוצר כאן ולא ב-{@link GameArt}, כי
     * Java קוראת את הקבצים של המחלקה כבר בפנייה הראשונה אליה, ואז המסך היה מחכה להם.
     */
    private static void loadArt() {
        Thread art = new Thread(() -> GameArt.warmUp(), "game-art");
        art.setDaemon(true);
        art.start();
    }

    /** בזמן שמשנים את גודל החלון, השולחן והלוח רק נמתחים. */
    private void setRough(boolean rough) {
        this.rough = rough;
        boardPanel.setRough(rough);
        repaint();
    }

    private void tick() {
        boolean moving = SurpriseDialog.animate;
        boardPanel.tick(moving);
        tray.tick(moving);
        turnPlaque.tick(moving);
    }

    // ------------------------------------------------------------ סידור וציור

    @Override
    public void doLayout() {
        int w = getWidth();
        int h = getHeight();
        double margin = Math.max(14, h * .03);
        int size = (int) Math.max(100, Math.min(h - 2 * margin - 4, w - 2 * SIDE));
        int left = (w - size) / 2;
        int top = (h - size - 4) / 2;
        boardPanel.setBounds(left, top, size, size);

        double round = Math.min(left * .80, h * .34);
        double unit = Math.max(.62, round / 246);
        double middle = top + size / 2.0;
        double wide = Math.min(left - 16, Math.max(round * 1.08, 170));
        double leftX = left / 2.0 - 1;
        double rightX = w - left / 2.0 + 3;
        double plate = Plaque.height(unit);
        double plateY = middle - round / 2 - 20 * unit - plate;
        for (Plaque p : new Plaque[]{levelPlaque, turnPlaque}) {
            p.setUnit(unit);
            around(p, p == levelPlaque ? leftX : rightX, plateY + plate / 2, wide + 2 * Plaque.AROUND, plate + 2 * Plaque.AROUND);
        }
        around(clock, leftX, middle, round * DiceTray.PICTURE, round * DiceTray.PICTURE);
        around(tray, rightX, middle, round * (1 + 2 * DiceTray.AROUND), round * (1 + 2 * DiceTray.AROUND));
        double movesY = middle + round / 2 + 24 * unit;
        double movesH = Math.max(0, h - margin - movesY);
        moves.setTextSize(Math.max(13, 16.5 * unit));
        around(moves, leftX, movesY + movesH / 2, wide, movesH);

        boolean low = h < WideCardPanel.LOGO_FROM; // כמו הרמקול של שאר המסכים
        int button = low ? 30 : CORNER_BUTTON;
        int gap = low ? 3 : CORNER;
        soundButton.setBounds(gap, gap, button, button);
        exitButton.setBounds(w - gap - button, gap, button, button);
    }

    private static void around(java.awt.Component c, double x, double y, double w, double h) {
        c.setBounds((int) Math.round(x - w / 2), (int) Math.round(y - h / 2), (int) Math.round(w), (int) Math.round(h));
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = GameArt.smooth(g0);
        if (rough && table.isReady()) {
            table.stretch(g, getWidth(), getHeight());
        } else {
            table.draw(g, getWidth(), getHeight(), GameArt.scale(g), boardPanel.getBounds(), this::paintTable);
        }
        g.dispose();
    }

    private void paintTable(Graphics2D g) {
        ZebraArt.paintDarkSide(g, getWidth(), getHeight()); // the same background as the other pages
        BoardArt.paintShadow(g, boardPanel.getX(), boardPanel.getY(), boardPanel.getWidth());
    }

    // ------------------------------------------------------------ מה שמחכה לקובייה

    /** מריץ את השינוי עכשיו, או אחרי שהקובייה נוחתת. */
    private void whenDiceLand(Runnable change) {
        if (busy) {
            waiting.add(change);
        } else {
            change.run();
        }
    }

    /** מראה לפי הסדר את מה שחיכה לקובייה; לפני מעבר תור יש עוד רגע לראות את התוצאה. */
    private void catchUp() {
        while (!waiting.isEmpty()) {
            Runnable next = waiting.poll();
            if (next instanceof TurnChange && ((TurnChange) next).wait) {
                ((TurnChange) next).wait = false;
                waiting.addFirst(next);
                look.start();
                return;
            }
            next.run();
        }
        busy = false;
        boardPanel.setHeld(false);
    }

    private final class TurnChange implements Runnable {
        private final Player player;
        private boolean wait = true;

        TurnChange(Player player) {
            this.player = player;
        }

        @Override
        public void run() {
            turnPlaque.show(t("התור של"), player.getName(), player.getColor());
            tray.setPlayer(player.getColor());
            boardPanel.setTurn(player.getColor());
        }
    }

    // ------------------------------------------------------------ מה שה-Controller מעדכן

    /** מכין את המסך למשחק חדש. */
    public void showGame(Game game) {
        waiting.clear();
        look.stop();
        busy = false;
        Difficulty d = game.getBoard().getDifficulty();
        boardPanel.setGame(game);
        levelPlaque.show(t("רמת קושי"), d.getHebrewName(), null);
        moves.start(game.getPlayers());
        tray.start(d.getMultiplierFaces() > 0);
        showTurn(game.getCurrentPlayer());
    }

    /** @return true while the dice roll, or while their result waits to be shown */
    public boolean isBusy() {
        return busy;
    }

    /** מציג את השחקן שתורו. */
    public void showTurn(Player player) {
        whenDiceLand(new TurnChange(player));
    }

    /**
     * מציג את ההטלה של הפתעה בלי לגלגל אותה, כי היא כבר התגלגלה בחלון של ההפתעה.
     *
     * @param ultraBoost תוצאת קוביית ה-UltraBoost, או 0 כשהוטלה רק קוביית הצעדים: אז היא לבד על המגש
     */
    public void showDice(int step, int ultraBoost) {
        whenDiceLand(() -> tray.show(step, ultraBoost));
    }

    /** מגלגל את הקוביות עד שהן נעצרות על התוצאה (FR-15). כשהאנימציות כבויות התוצאה מופיעה מיד. */
    public void showRoll(DiceRoll roll) {
        if (!SurpriseDialog.animate || !isShowing()) {
            tray.show(roll.getStep(), roll.getMultiplierDie());
            return;
        }
        busy = true;
        boardPanel.setHeld(true);
        tray.setEnabled(false);
        tray.roll(roll.getStep(), roll.getMultiplierDie(), this::catchUp);
    }

    /** מוסיף אירוע למהלכים האחרונים. */
    public void appendLog(String line) {
        whenDiceLand(() -> moves.add(line));
    }

    /** מחליף את הטקסט של האירוע האחרון, למשל כשההטלה והמהלך שלה הופכים לשורה אחת. */
    public void replaceLastLog(String line) {
        whenDiceLand(() -> moves.replaceNewest(line));
    }

    /** @return חשבון או מספרים שנקראים משמאל לימין, גם בתוך שורה בעברית */
    public static String leftToRight(String text) {
        return MovesPanel.leftToRight(text);
    }

    public void setClock(String text) {
        clock.setTime(text);
    }

    /** מה עושים עכשיו: מופיע כשהעכבר עומד על הקוביות. */
    public void setHint(String text) {
        whenDiceLand(() -> tray.setToolTipText(text));
    }

    /** מסביר ליד הכלי למה אי אפשר להזיז אותו (FR-23). */
    public void explain(Pawn pawn, String text) {
        boardPanel.showNote(pawn, text);
    }

    public void setRollEnabled(boolean enabled) {
        whenDiceLand(() -> tray.setEnabled(enabled));
    }

    public BoardPanel getBoardPanel() {
        return boardPanel;
    }

    /** @return המגש של הקוביות, שהוא גם הכפתור שמטיל אותן */
    public JButton getRollButton() {
        return tray;
    }

    public SoundButton getSoundButton() {
        return soundButton;
    }

    public JButton getExitButton() {
        return exitButton;
    }
}
