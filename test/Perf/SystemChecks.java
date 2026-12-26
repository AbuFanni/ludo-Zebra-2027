package Perf;

import java.awt.AWTEvent;
import java.awt.Component;
import java.awt.Container;
import java.awt.Frame;
import java.awt.Graphics2D;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.event.WindowEvent;
import java.awt.image.BufferedImage;
import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ManagementFactory;
import java.lang.management.MemoryPoolMXBean;
import java.lang.management.MemoryType;
import java.lang.management.MemoryUsage;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Stream;
import javax.management.NotificationEmitter;
import javax.management.openmbean.CompositeData;
import javax.swing.AbstractButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.SwingUtilities;

import com.sun.management.GarbageCollectionNotificationInfo;
import com.sun.management.GcInfo;

import Controller.Main;
import Controller.MainController;
import Model.AdminAccount;
import Model.Difficulty;
import Model.Game;
import Model.GamePhase;
import Model.GameSettings;
import Model.GameSetupValidator;
import Model.HistoryRepository;
import Model.Move;
import Model.PlayerColor;
import Model.QuestionRepository;
import View.MainFrame;

/**
 * בדיקות המערכת של ה-SRS (NFR-02 עד NFR-04) על קובץ ההרצה האמיתי: זמני תגובה, זיכרון ודיסק.
 * <p>
 * מריצים אחרי {@code ./build.sh} עם {@code system-checks.sh} (או {@code system-checks.bat}), שמעתיק את
 * Ludo-Zebra.jar לתיקייה נקייה ומריץ את הכלי עם {@code -Xmx512m}. הכלי לא בדיקת JUnit (אין {@code @Test}),
 * ולכן הוא לא רץ ב-build: הוא פותח חלונות ומשחק משחקים אמיתיים, ולוקח בערך דקה.
 * <ul>
 *   <li>NFR-02: מסך הפתיחה תוך 5 שניות מההפעלה (JVM חדש, 3 פעמים, הראשונה גם יוצרת את מאגר השאלות),
 *       ולוח חדש תוך 2 שניות מ"התחל משחק" (כל רמה).</li>
 *   <li>NFR-03: תוצאת הטלה תוך שנייה מהלחיצה; חלון שאלה או הפתעה תוך שנייה מסוף תנועת הכלי;
 *       מסך ההיסטוריה תוך 2 שניות (עם 5,000 משחקים בקובץ).</li>
 *   <li>NFR-04: הכול רץ עם 512MB זיכרון לכל היותר; קובץ ההרצה וקבצי הנתונים תופסים עד 100MB.</li>
 * </ul>
 * כל זמן נמדד עד שהמסך צויר (הציור נעשה לתמונה בתוך אותה פעולה), כדי למדוד מה שהשחקן רואה ולא רק את הלוגיקה.
 *
 * @author Nimer Ziad (Zebra) – Iteration 3, Scrum Master (NFR-02, NFR-03, NFR-04)
 */
public final class SystemChecks {

    private static final long START_LIMIT = 5000;
    private static final long BOARD_LIMIT = 2000;
    private static final long ROLL_LIMIT = 1000;
    private static final long WINDOW_LIMIT = 1000;
    private static final long HISTORY_LIMIT = 2000;
    private static final long MEMORY_LIMIT_MB = 512;
    private static final long DISK_LIMIT_MB = 100;
    private static final int HISTORY_ROWS = 5000;
    private static final int ACTIONS_PER_LEVEL = 600;

    private final List<String> rows = new ArrayList<String>();
    private boolean allPassed = true;

    private SystemChecks() {
    }

    public static void main(String[] args) throws Exception {
        if (args.length > 0 && args[0].equals("--startup")) {
            startupOnce();
            return;
        }
        try {
            new SystemChecks().runAll();
        } catch (Throwable t) {
            t.printStackTrace();
            System.exit(2);
        }
    }

    // ------------------------------------------------------------------ NFR-02: הפעלה

    /** תהליך בן: מודד מהפעלת ה-JVM עד שמסך הפתיחה מוצג ומצויר, ומדפיס את המספר. */
    private static void startupOnce() throws Exception {
        long jvmStart = ManagementFactory.getRuntimeMXBean().getStartTime();
        Main.main(new String[0]);
        while (true) {
            final MainFrame[] shown = new MainFrame[1];
            SwingUtilities.invokeAndWait(() -> {
                for (Frame f : Frame.getFrames()) {
                    if (f instanceof MainFrame && f.isShowing() && MainFrame.MENU.equals(((MainFrame) f).getCurrentCard())) {
                        paint(((MainFrame) f).getRootPane());
                        shown[0] = (MainFrame) f;
                    }
                }
            });
            if (shown[0] != null) {
                System.out.println("STARTUP_MS " + (System.currentTimeMillis() - jvmStart));
                System.exit(0);
            }
            Thread.sleep(5);
        }
    }

    private List<Long> measureStartups(File appDir, int times) throws Exception {
        List<Long> out = new ArrayList<Long>();
        String java = new File(System.getProperty("java.home"), "bin/java").getPath();
        for (int i = 0; i < times; i++) {
            Process p = new ProcessBuilder(java, "-Xmx512m", "-cp", System.getProperty("java.class.path"),
                    SystemChecks.class.getName(), "--startup").directory(appDir).redirectErrorStream(true).start();
            long ms = -1;
            try (BufferedReader in = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = in.readLine()) != null) {
                    if (line.startsWith("STARTUP_MS ")) {
                        ms = Long.parseLong(line.substring(11).trim());
                    }
                }
            }
            p.waitFor();
            out.add(ms);
        }
        return out;
    }

    // ------------------------------------------------------------------ הכול

    private void runAll() throws Exception {
        File jar = new File(Main.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        File appDir = jar.isFile() ? jar.getParentFile() : new File(System.getProperty("user.dir"));
        watchMemory();
        System.out.println("Ludo Zebra – system checks (NFR-02 to NFR-04)");
        System.out.println(machine());
        System.out.println("folder: " + appDir.getAbsolutePath());
        System.out.println();

        // NFR-02 הפעלה: הפעם הראשונה גם יוצרת את מאגר השאלות בתיקייה הנקייה
        List<Long> starts = measureStartups(appDir, 3);
        row("NFR-02", "start -> main menu shown (first run, creates the question database)", starts.get(0), START_LIMIT);
        row("NFR-02", "start -> main menu shown (2nd and 3rd run, worst)", Math.max(starts.get(1), starts.get(2)), START_LIMIT);

        // מכאן הכול בתהליך הזה, עם אותם קבצים כמו התוכנה
        Toolkit.getDefaultToolkit().addAWTEventListener(e -> {
            if (e.getID() == WindowEvent.WINDOW_OPENED && e.getSource() instanceof JDialog) {
                dialogOpened.set(System.nanoTime());
            }
        }, AWTEvent.WINDOW_EVENT_MASK);
        HistoryRepository history = new HistoryRepository(new File(appDir, HistoryRepository.DEFAULT_FILE));
        QuestionRepository questions = new QuestionRepository(new File(appDir, QuestionRepository.DEFAULT_FILE));
        final MainFrame[] frame = new MainFrame[1];
        final MainController[] main = new MainController[1];
        SwingUtilities.invokeAndWait(() -> {
            frame[0] = new MainFrame();
            main[0] = new MainController(frame[0], history, questions,
                    new AdminAccount(new File(appDir, AdminAccount.DEFAULT_FILE))); // since #29, like Main
            main[0].start();
        });
        Thread bot = new Thread(this::dialogBot, "dialog-bot");
        bot.setDaemon(true);
        bot.start();

        Random random = new Random(2027);
        for (Difficulty d : Difficulty.values()) {
            List<Long> boards = new ArrayList<Long>();
            for (int i = 0; i < 5; i++) {
                boards.add(timeStart(frame[0], main[0], d));
            }
            row("NFR-02", "\"start game\" -> new " + d.getCsvName() + " board drawn (worst of 5)", Collections.max(boards), BOARD_LIMIT);
            play(frame[0], main[0], d, random);
        }
        row("NFR-03", "roll click -> result drawn (worst of " + rollTimes.size() + " rolls, all levels)",
                rollTimes.isEmpty() ? -1 : Collections.max(rollTimes), ROLL_LIMIT);
        row("NFR-03", "piece stops -> question / surprise window open (worst of " + windowTimes.size() + ")",
                windowTimes.isEmpty() ? -1 : Collections.max(windowTimes), WINDOW_LIMIT);
        System.out.println("  (games finished while playing: " + gamesFinished + ")");

        // NFR-03 היסטוריה: קובץ גדול
        writeHistory(history.getFile(), HISTORY_ROWS);
        List<Long> hist = new ArrayList<Long>();
        for (int i = 0; i < 3; i++) {
            final long[] t = new long[1];
            SwingUtilities.invokeAndWait(() -> {
                long t0 = System.nanoTime();
                main[0].showHistory();
                paint(frame[0].getRootPane());
                t[0] = (System.nanoTime() - t0) / 1_000_000;
                main[0].showMenu();
            });
            hist.add(t[0]);
        }
        row("NFR-03", "history screen with " + HISTORY_ROWS + " games shown (worst of 3)", Collections.max(hist), HISTORY_LIMIT);

        // NFR-04 זיכרון ודיסק
        long max = Runtime.getRuntime().maxMemory() / (1024 * 1024);
        long peak = Math.max(peakHeap.get(), ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed()) / (1024 * 1024);
        rowMb("NFR-04", "Java memory limit for this run (-Xmx)", max, MEMORY_LIMIT_MB);
        rowMb("NFR-04", "peak heap during all of the above (includes garbage not yet collected)", peak, MEMORY_LIMIT_MB);
        rowMb("NFR-04", "highest memory still in use right after a garbage collection", peakAfter.get() / (1024 * 1024), MEMORY_LIMIT_MB);
        System.gc();
        long live = (Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()) / (1024 * 1024);
        rowMb("NFR-04", "memory still in use after garbage collection, game screen open", live, MEMORY_LIMIT_MB);
        long jarMb = jar.isFile() ? jar.length() : 0;
        long disk = folderSize(appDir.toPath());
        System.out.println(String.format(Locale.ROOT, "  (Ludo-Zebra.jar: %.1f MB, with the data files: %.1f MB)",
                jarMb / 1048576.0, disk / 1048576.0));
        rowMb("NFR-04", "disk: Ludo-Zebra.jar + the files the game created next to it", (disk + 1048575) / 1048576, DISK_LIMIT_MB);

        System.out.println();
        System.out.println(allPassed ? "ALL SYSTEM CHECKS PASSED" : "SOME SYSTEM CHECKS FAILED");
        try (PrintWriter w = new PrintWriter(new File(appDir, "system-checks-result.txt"), "UTF-8")) {
            w.println("Ludo Zebra – system checks (NFR-02 to NFR-04)");
            w.println(machine());
            for (String r : rows) {
                w.println(r);
            }
            w.println(allPassed ? "ALL SYSTEM CHECKS PASSED" : "SOME SYSTEM CHECKS FAILED");
        }
        SwingUtilities.invokeAndWait(() -> frame[0].dispose());
        System.exit(allPassed ? 0 : 1);
    }

    // ------------------------------------------------------------------ NFR-04: זיכרון

    private final AtomicLong peakHeap = new AtomicLong();
    private final AtomicLong peakAfter = new AtomicLong();

    /** רושם את כל הזיכרון ברגע אחד, לפני כל ניקוי ואחריו. השיא של כל אזור לבד הוא ברגע אחר, ולכן לא מחברים אותם. */
    private void watchMemory() {
        for (GarbageCollectorMXBean gc : ManagementFactory.getGarbageCollectorMXBeans()) {
            ((NotificationEmitter) gc).addNotificationListener((n, o) -> {
                if (GarbageCollectionNotificationInfo.GARBAGE_COLLECTION_NOTIFICATION.equals(n.getType())) {
                    GcInfo info = GarbageCollectionNotificationInfo.from((CompositeData) n.getUserData()).getGcInfo();
                    peakHeap.accumulateAndGet(heap(info.getMemoryUsageBeforeGc()), Math::max);
                    peakAfter.accumulateAndGet(heap(info.getMemoryUsageAfterGc()), Math::max);
                }
            }, null, null);
        }
    }

    private static long heap(Map<String, MemoryUsage> pools) {
        long sum = 0;
        for (MemoryPoolMXBean pool : ManagementFactory.getMemoryPoolMXBeans()) {
            if (pool.getType() == MemoryType.HEAP && pools.containsKey(pool.getName())) {
                sum += pools.get(pool.getName()).getUsed();
            }
        }
        return sum;
    }

    // ------------------------------------------------------------------ NFR-02: לוח חדש

    private long timeStart(MainFrame frame, MainController main, Difficulty d) throws Exception {
        GameSettings s = GameSetupValidator.validate(4, d, Arrays.asList("Nimer", "Nour", "Wasim", "Mohamed"),
                Arrays.asList(PlayerColor.RED, PlayerColor.BLUE, PlayerColor.GREEN, PlayerColor.YELLOW)).getSettings();
        final long[] t = new long[1];
        SwingUtilities.invokeAndWait(() -> {
            long t0 = System.nanoTime();
            main.startGame(s);
            paint(frame.getRootPane());
            t[0] = (System.nanoTime() - t0) / 1_000_000;
        });
        return t[0];
    }

    // ------------------------------------------------------------------ NFR-03: משחק אמיתי

    private final List<Long> rollTimes = Collections.synchronizedList(new ArrayList<Long>());
    private final List<Long> windowTimes = Collections.synchronizedList(new ArrayList<Long>());
    private final AtomicLong dialogOpened = new AtomicLong();
    private volatile long moveEnded;
    private int gamesFinished;

    /** משחק בפועל: הטלה בלחיצה על הכפתור, ומהלך אקראי מבין החוקיים, עד סוף המשחק או מספר פעולות. */
    private void play(MainFrame frame, MainController main, Difficulty d, Random random) throws Exception {
        int actions = 0;
        while (actions < ACTIONS_PER_LEVEL) {
            waitQuiet(frame);
            Game game = currentGame(main);
            if (game == null) {
                break;
            }
            if (game.isOver() || MainFrame.GAME_OVER.equals(frame.getCurrentCard())) {
                gamesFinished++;
                timeStart(frame, main, d);
                continue;
            }
            final GamePhase phase = game.getPhase();
            if (phase == GamePhase.ROLL) {
                final long[] t = new long[1];
                SwingUtilities.invokeAndWait(() -> {
                    long t0 = System.nanoTime();
                    frame.getGamePanel().getRollButton().doClick(0);
                    paint(frame.getRootPane());
                    t[0] = (System.nanoTime() - t0) / 1_000_000;
                });
                rollTimes.add(t[0]);
            } else if (phase == GamePhase.MOVE) {
                List<Move> moves = game.getLegalMoves();
                if (moves.isEmpty()) {
                    break;
                }
                final Move m = moves.get(random.nextInt(moves.size()));
                dialogOpened.set(0);
                SwingUtilities.invokeAndWait(() -> {
                    game.move(m);
                    paint(frame.getRootPane());
                });
                moveEnded = System.nanoTime();
                // חלון שאלה או הפתעה נפתח באירוע הבא של המסך; מחכים לו עד 3 שניות
                if (game.getPhase() == GamePhase.QUESTION || game.getPhase() == GamePhase.SURPRISE) {
                    long deadline = System.nanoTime() + 3_000_000_000L;
                    while (dialogOpened.get() == 0 && System.nanoTime() < deadline) {
                        Thread.sleep(1);
                    }
                    long opened = dialogOpened.get();
                    windowTimes.add(opened == 0 ? 3000 : Math.max(0, (opened - moveEnded) / 1_000_000));
                }
            }
            actions++;
        }
    }

    /** מחכה שאין חלון פתוח והמשחק מחכה להטלה או למהלך. */
    private void waitQuiet(MainFrame frame) throws Exception {
        long deadline = System.currentTimeMillis() + 20000;
        while (System.currentTimeMillis() < deadline) {
            final boolean[] busy = new boolean[1];
            SwingUtilities.invokeAndWait(() -> busy[0] = openDialog() != null);
            if (!busy[0]) {
                SwingUtilities.invokeAndWait(() -> { });
                if (openDialog() == null) {
                    return;
                }
            }
            Thread.sleep(10);
        }
        final String[] what = new String[1];
        SwingUtilities.invokeAndWait(() -> {
            JDialog d = openDialog();
            what[0] = d == null ? "?" : describe(d);
        });
        throw new IllegalStateException("a window stayed open for 20 seconds: " + what[0]);
    }

    /** "בוט" שעונה על חלונות שאלה והפתעה: לוחץ על הכפתור הזמין הראשון, כמו שחקן. */
    private void dialogBot() {
        while (true) {
            try {
                Thread.sleep(40);
                SwingUtilities.invokeAndWait(() -> {
                    JDialog d = openDialog();
                    if (d == null) {
                        return;
                    }
                    // כמו שחקן: אחרי שענו, "המשך"; לפני כן, התשובה או הפעולה הראשונה
                    AbstractButton b = findButton(d.getContentPane(), "המשך");
                    if (b == null) {
                        b = firstButton(d.getContentPane());
                    }
                    if (b != null) {
                        b.doClick(0);
                    }
                });
            } catch (Exception e) {
                // ממשיכים: חלון שנסגר באמצע הוא לא תקלה
            }
        }
    }

    /** @return החלון הפתוח החדש ביותר (חלון שנפתח מתוך חלון אחר הוא האחרון ברשימה), או null */
    private static JDialog openDialog() {
        JDialog newest = null;
        for (Window w : Window.getWindows()) {
            if (w instanceof JDialog && w.isShowing()) {
                newest = (JDialog) w;
            }
        }
        return newest;
    }

    /** מה יש בחלון שנתקע, כדי לדעת למה. */
    private static String describe(JDialog d) {
        StringBuilder sb = new StringBuilder("window \"" + d.getTitle() + "\" buttons:");
        describeButtons(d.getContentPane(), sb);
        return sb.toString();
    }

    private static void describeButtons(Container c, StringBuilder sb) {
        for (Component x : c.getComponents()) {
            if (x instanceof AbstractButton) {
                AbstractButton b = (AbstractButton) x;
                sb.append(" [").append(b.getText()).append(b.isShowing() ? "" : " hidden").append(b.isEnabled() ? "" : " disabled").append(']');
            }
            if (x instanceof Container) {
                describeButtons((Container) x, sb);
            }
        }
    }

    private static AbstractButton findButton(Container c, String text) {
        for (Component x : c.getComponents()) {
            if (x instanceof AbstractButton && x.isShowing() && x.isEnabled()
                    && text.equals(((AbstractButton) x).getText())) {
                return (AbstractButton) x;
            }
            if (x instanceof Container) {
                AbstractButton b = findButton((Container) x, text);
                if (b != null) {
                    return b;
                }
            }
        }
        return null;
    }

    private static AbstractButton firstButton(Container c) {
        for (Component x : c.getComponents()) {
            if (x instanceof AbstractButton && x.isShowing() && x.isEnabled()
                    && !"יריב אחר".equals(((AbstractButton) x).getText())) {
                return (AbstractButton) x;
            }
            if (x instanceof Container) {
                AbstractButton b = firstButton((Container) x);
                if (b != null) {
                    return b;
                }
            }
        }
        return null;
    }

    private static Game currentGame(MainController main) throws Exception {
        Field gc = MainController.class.getDeclaredField("gameController");
        gc.setAccessible(true);
        Object controller = gc.get(main);
        Field g = controller.getClass().getDeclaredField("game");
        g.setAccessible(true);
        return (Game) g.get(controller);
    }

    // ------------------------------------------------------------------ עזר

    /** מצייר את המסך לתמונה, כך שהזמן כולל את מה שהשחקן רואה. */
    private static void paint(JComponent c) {
        c.validate();
        int w = Math.max(1, c.getWidth());
        int h = Math.max(1, c.getHeight());
        // the same sharpness as the real screen: 2 on a Retina display
        double scale = c.getGraphicsConfiguration() == null ? 1
                : c.getGraphicsConfiguration().getDefaultTransform().getScaleX();
        BufferedImage img = new BufferedImage((int) Math.ceil(w * scale), (int) Math.ceil(h * scale), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.scale(scale, scale);
        c.paint(g);
        g.dispose();
    }

    private static void writeHistory(File f, int count) throws IOException {
        StringBuilder sb = new StringBuilder(HistoryRepository.HEADER).append("\r\n");
        String[] levels = {"easy", "medium", "hard"};
        for (int i = 1; i <= count; i++) {
            sb.append(i).append(',').append(levels[i % 3]).append(',')
                    .append(String.format(Locale.ROOT, "%02d/%02d/2026;%02d:%02d:00", 1 + i % 28, 1 + i % 12, i % 24, i % 60))
                    .append(",Nimer,Nour,Wasim,Mohamed,00:").append(String.format(Locale.ROOT, "%02d", 10 + i % 50)).append(":00\r\n");
        }
        Files.write(f.toPath(), sb.toString().getBytes(StandardCharsets.UTF_8));
    }

    private static long folderSize(Path dir) throws IOException {
        try (Stream<Path> s = Files.walk(dir)) {
            return s.filter(Files::isRegularFile).mapToLong(p -> p.toFile().length()).sum();
        }
    }

    private static String machine() {
        return "machine: " + System.getProperty("os.name") + " " + System.getProperty("os.version") + ", "
                + Runtime.getRuntime().availableProcessors() + " cores, Java " + System.getProperty("java.version");
    }

    private void row(String nfr, String what, long ms, long limit) {
        boolean ok = ms >= 0 && ms <= limit;
        allPassed &= ok;
        String r = String.format(Locale.ROOT, "%-6s %-80s %6d ms  (limit %d ms)  %s", nfr, what, ms, limit, ok ? "PASS" : "FAIL");
        rows.add(r);
        System.out.println(r);
    }

    private void rowMb(String nfr, String what, long mb, long limit) {
        boolean ok = mb <= limit;
        allPassed &= ok;
        String r = String.format(Locale.ROOT, "%-6s %-80s %6d MB  (limit %d MB)  %s", nfr, what, mb, limit, ok ? "PASS" : "FAIL");
        rows.add(r);
        System.out.println(r);
    }
}
