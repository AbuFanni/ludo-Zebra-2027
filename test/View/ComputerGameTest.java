package View;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.awt.Window;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.concurrent.Callable;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.AbstractButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestReporter;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

import Controller.GameController;
import Controller.MainController;
import Model.AdminAccount;
import Model.BoardBuilder;
import Model.ComputerPlayer;
import Model.DefaultQuestions;
import Model.DiceSet;
import Model.Difficulty;
import Model.Game;
import Model.GameListener;
import Model.GamePhase;
import Model.GameRecord;
import Model.GameSetupValidator;
import Model.HistoryRepository;
import Model.Pawn;
import Model.Player;
import Model.PlayerColor;
import Model.QuestionDeck;
import Model.QuestionRepository;
import Model.RollResult;
import Model.SurpriseDeck;
import Model.SurpriseEvent;

/**
 * JUnit 5 tests of the game against the computer, the screens and the controllers (Exercise 7, bonus):
 * JU-M28 to JU-M34, JU-M38 to JU-M40 with two and three computers, JU-W85 to JU-W87 with the question
 * window of the computer, the statistics and a mix of people and computers, and JU-W89 with wide letters. The real program runs, but its
 * main window is not shown.
 *
 * @author Mohamed Shini (Zebra), JU-W85 to JU-W87 and JU-W89: Waseem Abu Fanna – Exercise 7
 */
@Timeout(value = 40, unit = TimeUnit.SECONDS)
class ComputerGameTest {

    @TempDir
    Path dir;
    private MainFrame frame;
    private MainController main;
    private GameController controller;
    private HistoryRepository history;

    // ------------------------------------------------------------------ help

    private static <T> T onEdt(Callable<T> body) throws Exception {
        AtomicReference<T> result = new AtomicReference<T>();
        AtomicReference<Exception> error = new AtomicReference<Exception>();
        SwingUtilities.invokeAndWait(() -> {
            try {
                result.set(body.call());
            } catch (Exception e) {
                error.set(e);
            }
        });
        if (error.get() != null) {
            throw error.get();
        }
        return result.get();
    }

    private static Object field(Object of, String name) throws Exception {
        Field f = of.getClass().getDeclaredField(name);
        f.setAccessible(true);
        return f.get(of);
    }

    private static void setField(Object of, String name, Object value) throws Exception {
        Field f = of.getClass().getDeclaredField(name);
        f.setAccessible(true);
        f.set(of, value);
    }

    private static void call(Object of, String name, Class<?>[] types, Object... values) throws Exception {
        Method m = of.getClass().getDeclaredMethod(name, types);
        m.setAccessible(true);
        try {
            m.invoke(of, values);
        } catch (InvocationTargetException e) {
            throw new AssertionError(e.getCause());
        }
    }

    @BeforeEach
    void open() throws Exception {
        onEdt(() -> {
            frame = new MainFrame();
            history = new HistoryRepository(dir.resolve(HistoryRepository.DEFAULT_FILE).toFile());
            QuestionRepository questions = new QuestionRepository(dir.resolve(QuestionRepository.DEFAULT_FILE).toFile());
            questions.createIfMissing(DefaultQuestions.all());
            main = new MainController(frame, history, questions,
                    new AdminAccount(dir.resolve(AdminAccount.DEFAULT_FILE).toFile()));
            controller = (GameController) field(main, "gameController");
            frame.getGamePanel().getBoardPanel().setFastPawns(true);
            call(controller, "bind", new Class<?>[0]);
            call(field(main, "setupController"), "bind", new Class<?>[0]);
            call(controller, "setInstantComputer", new Class<?>[]{boolean.class}, true);
            return null;
        });
    }

    @AfterEach
    void close() throws Exception {
        onEdt(() -> {
            controller.stop();
            frame.getGamePanel().getBoardPanel().setGame(null);
            frame.dispose();
            return null;
        });
    }

    private Game game() throws Exception {
        return (Game) field(controller, "game");
    }

    /** Puts a game of our own in the running program, so its dice and pieces are known. */
    private void use(Game g, Difficulty level) throws Exception {
        controller.stop();
        setField(controller, "game", g);
        setField(controller, "computer", new ComputerPlayer(level, new Random(3)));
        g.addListener(controller);
        frame.getGamePanel().showGame(g);
        frame.showCard(MainFrame.GAME);
    }

    private static List<Player> players(boolean firstIsComputer) {
        return Arrays.asList(new Player("Dana", PlayerColor.RED, 0, firstIsComputer),
                new Player(ComputerPlayer.NAME, PlayerColor.BLUE, 1, true));
    }

    private void wake() throws Exception {
        onEdt(() -> {
            call(controller, "wakeComputer", new Class<?>[0]);
            return null;
        });
    }

    private static void put(Pawn p, int at) throws Exception {
        Method m = Pawn.class.getDeclaredMethod("setPathIndex", int.class);
        m.setAccessible(true);
        m.invoke(p, at);
    }

    /** Waits until the condition is true, for up to 15 seconds. */
    private static void waitFor(String what, Callable<Boolean> condition) throws Exception {
        long end = System.currentTimeMillis() + 15000;
        while (!onEdt(condition)) {
            assertTrue(System.currentTimeMillis() < end, "waited for: " + what);
            Thread.sleep(5);
        }
    }

    private static void layOut(Container c) {
        c.doLayout();
        for (Component k : c.getComponents()) {
            if (k instanceof Container) {
                layOut((Container) k);
            }
        }
    }

    private static AbstractButton button(Container c, String text) {
        for (Component k : c.getComponents()) {
            if (k instanceof AbstractButton && text.equals(((AbstractButton) k).getText())) {
                return (AbstractButton) k;
            }
            AbstractButton b = k instanceof Container ? button((Container) k, text) : null;
            if (b != null) {
                return b;
            }
        }
        return null;
    }

    private static JDialog openWindow() {
        for (Window w : Window.getWindows()) {
            if (w instanceof JDialog && w.isShowing()) {
                return (JDialog) w;
            }
        }
        return null;
    }

    @SuppressWarnings("unchecked")
    private JTextField nameField(int i) throws Exception {
        return ((List<JTextField>) field(frame.getSetupPanel(), "nameFields")).get(i);
    }

    /** Clicks in the setup page: one person in the first row, and a computer in each of the next ones. */
    @SuppressWarnings("unchecked")
    private void chooseComputers(int computers) throws Exception {
        GameSetupPanel setup = frame.getSetupPanel();
        ((JComboBox<?>) field(setup, "playerCountBox")).setSelectedItem(1 + computers);
        for (int i = 1; i < 4; i++) {
            button(kindRow(i), i <= computers ? "מחשב" : "אדם").doClick(0);
        }
    }

    @SuppressWarnings("unchecked")
    private Container kindRow(int i) throws Exception {
        return ((List<Container>) field(frame.getSetupPanel(), "kindRows")).get(i);
    }

    // ------------------------------------------------------------------ the setup page

    @Test
    @DisplayName("JU-M28 setup: the name of a computer is locked, and a typed name comes back when a person plays again")
    void setupPage() throws Exception {
        onEdt(() -> {
            GameSetupPanel setup = frame.getSetupPanel();
            setup.reset();
            assertFalse(kindRow(0).isVisible(), "the first row is always a person");
            nameField(1).setText("Ben");
            button(kindRow(1), "מחשב").doClick(0);
            assertEquals(Arrays.asList(false, true, false, false), setup.getComputers());
            assertEquals(2, setup.getPlayerCount());
            assertEquals(ComputerPlayer.NAME, nameField(1).getText());
            assertFalse(nameField(1).isEnabled());
            button(kindRow(1), "אדם").doClick(0);
            assertEquals("Ben", nameField(1).getText());
            assertTrue(nameField(1).isEnabled());
            button(kindRow(1), "מחשב").doClick(0);
            setup.reset();
            assertFalse(setup.getComputers().contains(true));
            assertEquals("", nameField(1).getText());
            assertTrue(nameField(1).isEnabled());
            return null;
        });
    }

    @Test
    @DisplayName("JU-M29 setup: the start button starts a game against the computer on each of the three levels")
    void startsOnEveryLevel() throws Exception {
        for (Difficulty d : Difficulty.values()) {
            onEdt(() -> {
                GameSetupPanel setup = frame.getSetupPanel();
                main.showSetup();
                chooseComputers(1);
                nameField(0).setText("Dana");
                ((AbstractButton) ((java.util.Map<?, ?>) field(setup, "difficultyButtons")).get(d)).doClick(0);
                setup.getStartButton().doClick(0);
                assertEquals(MainFrame.GAME, frame.getCurrentCard());
                assertEquals(d, game().getBoard().getDifficulty());
                assertFalse(game().getPlayers().get(0).isComputer());
                assertTrue(game().getPlayers().get(1).isComputer());
                assertTrue(frame.getGamePanel().getRollButton().isEnabled(), "the player starts");
                return null;
            });
        }
    }

    @Test
    @DisplayName("JU-M34 setup: with the choice in every row all the fields have their full size, in a low window and a high one")
    void setupFits() throws Exception {
        onEdt(() -> {
            for (int[] size : new int[][]{{900, 640}, {1280, 760}, {1920, 1080}}) {
                GameSetupPanel setup = new GameSetupPanel();
                ((JComboBox<?>) field(setup, "playerCountBox")).setSelectedItem(4);
                setup.setSize(size[0], size[1]);
                for (int i = 0; i < 3; i++) { // the sizes of the form follow the height of the page
                    layOut(setup);
                }
                String where = size[0] + "x" + size[1];
                List<Object> parts = new ArrayList<Object>(Arrays.asList(field(setup, "levels"), field(setup, "countRow")));
                parts.addAll((List<?>) field(setup, "colorSliders"));
                parts.addAll(((List<?>) field(setup, "kindRows")).subList(1, 4));
                fullSize(where, parts, (List<?>) field(setup, "nameFields"));
            }
            return null;
        });
    }

    /** All the parts have at least the size they want. A name can be narrower, but there is room to write in it. */
    private static void fullSize(String where, List<?> parts, List<?> names) {
        for (Object part : parts) {
            Component c = (Component) part;
            String actual = where + ": " + c.getClass().getSimpleName() + " " + c.getSize();
            assertTrue(c.getWidth() >= c.getPreferredSize().width, actual);
            assertTrue(c.getHeight() >= c.getPreferredSize().height, actual);
        }
        for (Object name : names) {
            Component c = (Component) name;
            assertTrue(c.getWidth() >= 120 && c.getHeight() >= c.getPreferredSize().height, where + ": name " + c.getSize());
        }
    }

    @Test
    @DisplayName("JU-W89 setup: with wider letters, as on Windows, only the names get narrower and nothing else shrinks")
    void wideLetters() throws Exception {
        onEdt(() -> {
            for (float letters : new float[]{18f, 21f, 24f}) { // the labels at the side have 15
                GameSetupPanel setup = new GameSetupPanel();
                ((JComboBox<?>) field(setup, "playerCountBox")).setSelectedItem(4);
                List<?> rows = (List<?>) field(setup, "rows");
                for (Object row : rows) {
                    Component label = (Component) ((List<?>) row).get(0);
                    label.setFont(label.getFont().deriveFont(2 * letters));
                }
                setup.setSize(900, 640);
                for (int i = 0; i < 3; i++) {
                    layOut(setup);
                }
                List<Object> parts = new ArrayList<Object>(Arrays.asList(field(setup, "levels"), field(setup, "countRow")));
                parts.addAll((List<?>) field(setup, "colorSliders"));
                parts.addAll(((List<?>) field(setup, "kindRows")).subList(1, 4));
                fullSize("letters of " + letters, parts, (List<?>) field(setup, "nameFields"));
            }
            return null;
        });
    }

    // ------------------------------------------------------------------ the turns

    @Test
    @DisplayName("JU-M30 in the turn of the computer the dice are locked, it plays alone, and the turn comes back")
    void turns() throws Exception {
        List<String> rolls = new ArrayList<String>();
        onEdt(() -> {
            // no 6, so nobody leaves the castle: the turns just change
            use(new Game(BoardBuilder.build(Difficulty.EASY, new Random(7)), players(false), () -> 3, () -> 0L),
                    Difficulty.EASY);
            game().addListener(new GameListener() {
                @Override
                public void onRolled(RollResult r) {
                    rolls.add(r.getPlayer().getName());
                }
            });
            frame.getGamePanel().getRollButton().setEnabled(true);
            frame.getGamePanel().getRollButton().doClick(0);
            assertTrue(game().getCurrentPlayer().isComputer());
            assertFalse(frame.getGamePanel().getRollButton().isEnabled(), "locked");
            call(controller, "onRoll", new Class<?>[0]); // also when the click comes in another way
            assertEquals(1, rolls.size(), "the player cannot roll for the computer");
            return null;
        });
        waitFor("the turn of the player", () -> !game().getCurrentPlayer().isComputer());
        assertEquals(Arrays.asList("Dana", ComputerPlayer.NAME), rolls);
        assertTrue(onEdt(() -> frame.getGamePanel().getRollButton().isEnabled()), "open again");
        Thread.sleep(150);
        assertEquals(2, rolls.size(), "the computer never rolls for the player");
    }

    @Test
    @DisplayName("JU-M31 the computer waits while the exit window is open, and goes on after \"keep playing\"")
    void waitsForWindow() throws Exception {
        onEdt(() -> {
            use(new Game(BoardBuilder.build(Difficulty.EASY, new Random(7)), players(false), () -> 3, () -> 0L),
                    Difficulty.EASY);
            game().roll();
            // before the timer of the computer can act; the window itself keeps the events running
            SwingUtilities.invokeLater(main::requestLeaveGame);
            ((javax.swing.Timer) field(controller, "computerTimer")).stop();
            return null;
        });
        waitFor("the exit window", () -> openWindow() != null);
        wake();
        Thread.sleep(400);
        assertTrue(onEdt(() -> game().getCurrentPlayer().isComputer()), "it did not play behind the window");
        onEdt(() -> {
            button(openWindow(), "המשך לשחק").doClick(0);
            return null;
        });
        waitFor("the turn of the player", () -> !game().getCurrentPlayer().isComputer());
    }

    @Test
    @DisplayName("JU-M32 FR-44: every surprise of the computer is done without a window")
    void noWindowsForComputer() throws Exception {
        for (SurpriseEvent event : SurpriseEvent.values()) {
            Game g = onEdt(() -> {
                Random random = new Random(11);
                Game made = new Game(BoardBuilder.build(Difficulty.HARD, random), players(true), () -> 2, () -> 0L,
                        new QuestionDeck(DefaultQuestions.all(), random), new SurpriseDeck(() -> event, () -> 2));
                int index = 0;
                for (int i = 3; i < 150 && index == 0; i++) {
                    boolean here = made.getBoard().getPath(PlayerColor.RED).get(i) instanceof Model.SurpriseSquare;
                    index = here ? i : 0;
                }
                put(made.getPlayers().get(0).getPawns().get(0), index - 2);
                put(made.getPlayers().get(1).getPawns().get(0), 5);
                use(made, Difficulty.HARD);
                return made;
            });
            boolean[] resolved = {false};
            g.addListener(new GameListener() {
                @Override
                public void onSurpriseResolved(Model.SurpriseResult r) {
                    resolved[0] = r.getEvent() == event;
                }
            });
            wake();
            waitFor(event + " is done", () -> resolved[0]);
            assertNull(onEdt(ComputerGameTest::openWindow), event + ": no window");
            onEdt(() -> {
                controller.stop();
                return null;
            });
        }
    }

    @Test
    @DisplayName("JU-M33 on every level the end of a game against the computer shows the winners and is saved")
    void playsToTheEnd(TestReporter report) throws Exception {
        int number = 0;
        for (Difficulty d : Difficulty.values()) {
            Game g = onEdt(() -> {
                Random random = new Random(21);
                Game made = new Game(BoardBuilder.build(d, random), players(true), DiceSet.forLevel(d, random),
                        System::currentTimeMillis, new QuestionDeck(DefaultQuestions.all(), random),
                        new SurpriseDeck(random));
                int finish = made.getBoard().getFinishIndex();
                for (Player p : made.getPlayers()) { // near the end, so the test is short
                    for (Pawn pawn : p.getPawns()) {
                        put(pawn, pawn.getNumber() == 0 ? finish - 12 : finish);
                    }
                }
                use(made, d);
                return made;
            });
            wake();
            waitFor("the end of the game, " + d, () -> MainFrame.GAME_OVER.equals(frame.getCurrentCard()));
            assertEquals(GamePhase.OVER, g.getPhase());
            GameRecord saved = history.load().getRecords().get(number);
            assertEquals(d.getCsvName(), saved.getDifficulty());
            assertEquals(g.getRanking().get(0).getName(), saved.getPlace(1));
            assertTrue(saved.getPlaces().contains(ComputerPlayer.NAME));
            number++;
        }
        report.publishEntry("actual", number + " games ended and were saved");
    }

    // ------------------------------------------------------------------ two and three computers

    @Test
    @DisplayName("JU-M38 setup: with 2 and 3 computers their names are locked, and every typed name comes back")
    void setupSeveral() throws Exception {
        onEdt(() -> {
            GameSetupPanel setup = frame.getSetupPanel();
            setup.reset();
            JComboBox<?> count = (JComboBox<?>) field(setup, "playerCountBox");
            count.setSelectedItem(4);
            String[] typed = {"Dana", "Ben", "Gil", "Noa"};
            for (int i = 0; i < 4; i++) {
                nameField(i).setText(typed[i]);
            }
            // up, down, and up again: the names of the computers are never kept as typed names
            for (int computers : new int[]{1, 3, 2, 1, 3}) {
                chooseComputers(computers);
                assertEquals(1 + computers, setup.getPlayerCount());
                List<String> names = ComputerPlayer.names(computers);
                for (int i = 0; i < 4; i++) {
                    boolean computer = i >= 1 && i <= computers;
                    assertEquals(computer ? names.get(i - 1) : typed[i], nameField(i).getText(), computers + " computers");
                    assertEquals(!computer, nameField(i).isEnabled(), computers + " computers");
                }
            }
            // a computer between two people, and a row that is hidden and comes back
            button(kindRow(1), "אדם").doClick(0);
            button(kindRow(3), "אדם").doClick(0);
            assertEquals(Arrays.asList("Dana", "Ben", ComputerPlayer.NAME, "Noa"), setup.getNames());
            count.setSelectedItem(2);
            count.setSelectedItem(3);
            assertEquals(Arrays.asList(false, false, true, false), setup.getComputers());
            assertEquals(ComputerPlayer.NAME, nameField(2).getText());
            button(kindRow(2), "אדם").doClick(0);
            assertEquals(Arrays.asList(typed), setup.getNames());
            return null;
        });
    }

    @Test
    @DisplayName("JU-M39 on every level, with 2 and 3 computers: they all play in turn, and the turn comes back")
    void severalPlayInTurn() throws Exception {
        for (Difficulty d : Difficulty.values()) {
            for (int n = 2; n <= 3; n++) {
                final int computers = n;
                List<Integer> rolls = new ArrayList<Integer>();
                onEdt(() -> {
                    GameSetupPanel setup = frame.getSetupPanel();
                    main.showSetup();
                    chooseComputers(computers);
                    nameField(0).setText("Dana");
                    ((AbstractButton) ((java.util.Map<?, ?>) field(setup, "difficultyButtons")).get(d)).doClick(0);
                    setup.getStartButton().doClick(0);
                    assertEquals(MainFrame.GAME, frame.getCurrentCard());
                    assertEquals(d, game().getBoard().getDifficulty());
                    List<Player> players = game().getPlayers();
                    assertEquals(1 + computers, players.size());
                    assertFalse(players.get(0).isComputer());
                    // the same players on dice without a 6, so nobody leaves the castle
                    use(new Game(game().getBoard(), players, () -> 3, () -> 0L), d);
                    game().addListener(new GameListener() {
                        @Override
                        public void onRolled(RollResult r) {
                            rolls.add(r.getPlayer().getTurnOrder());
                        }
                    });
                    frame.getGamePanel().getRollButton().setEnabled(true);
                    frame.getGamePanel().getRollButton().doClick(0);
                    assertFalse(frame.getGamePanel().getRollButton().isEnabled(), "locked");
                    return null;
                });
                waitFor("the turn of the player", () -> !game().getCurrentPlayer().isComputer());
                assertEquals(Arrays.asList(0, 1, 2, 3).subList(0, 1 + n), onEdt(() -> new ArrayList<Integer>(rolls)));
                assertTrue(onEdt(() -> frame.getGamePanel().getRollButton().isEnabled()), "open again");
            }
        }
    }

    @Test
    @DisplayName("JU-M40 when the player is home first, 2 and 3 computers finish the game alone and it is saved")
    void severalFinishAlone() throws Exception {
        int number = 0;
        for (Difficulty d : Difficulty.values()) {
            for (int n = 2; n <= 3; n++) {
                final int computers = n;
                Game g = onEdt(() -> {
                    Random random = new Random(21);
                    List<Player> players = new ArrayList<Player>();
                    players.add(new Player("Dana", PlayerColor.values()[0], 0));
                    for (String name : ComputerPlayer.names(computers)) {
                        int i = players.size();
                        players.add(new Player(name, PlayerColor.values()[i], i, true));
                    }
                    int[] rolls = {0};
                    Game made = new Game(BoardBuilder.build(d, random), players,
                            () -> rolls[0]++ == 0 ? 1 : 1 + random.nextInt(6), System::currentTimeMillis,
                            new QuestionDeck(DefaultQuestions.all(), random), new SurpriseDeck(random));
                    int finish = made.getBoard().getFinishIndex();
                    for (Player p : players) {
                        for (Pawn pawn : p.getPawns()) {
                            int left = p.isComputer() ? 3 : 1; // near the end, so the test is short
                            put(pawn, pawn.getNumber() == 0 ? finish - left : finish);
                        }
                    }
                    use(made, d);
                    made.roll();
                    made.move(made.getLegalMoves().get(0));
                    assertEquals(1, players.get(0).getPlace());
                    return made;
                });
                waitFor("the end of the game, " + d, () -> MainFrame.GAME_OVER.equals(frame.getCurrentCard()));
                assertEquals(GamePhase.OVER, g.getPhase());
                GameRecord saved = history.load().getRecords().get(number);
                assertEquals("Dana", saved.getPlace(1));
                assertTrue(saved.getPlaces().containsAll(ComputerPlayer.names(n)));
                number++;
            }
        }
    }

    // ------------------------------------------------------------------ questions, statistics and mixes

    /** A hard game in which the next move of the first player lands on a question. */
    private Game beforeQuestion(List<Player> players) throws Exception {
        Random random = new Random(11);
        Game made = new Game(BoardBuilder.build(Difficulty.HARD, random), players, () -> 2, () -> 0L,
                new QuestionDeck(DefaultQuestions.all(), random), null);
        List<Model.Square> path = made.getBoard().getPath(players.get(0).getColor());
        int index = 2;
        while (!(path.get(index) instanceof Model.QuestionSquare)) {
            index++;
        }
        put(players.get(0).getPawns().get(0), index - 2);
        return made;
    }

    @Test
    @DisplayName("JU-W85 FR-39: the question of the computer is shown, a click does not answer it, and the window closes alone")
    void showsQuestionOfComputer() throws Exception {
        List<Integer> answers = new ArrayList<Integer>();
        onEdt(() -> {
            call(controller, "setInstantComputer", new Class<?>[]{boolean.class}, false);
            setField(controller, "thinkMillis", 700);
            setField(controller, "answerMillis", 300);
            use(beforeQuestion(players(true)), Difficulty.HARD);
            game().addListener(new GameListener() {
                @Override
                public void onAnswered(Model.AnswerResult r) {
                    answers.add(r.getCheck().getChosenIndex());
                }
            });
            call(controller, "wakeComputer", new Class<?>[0]);
            return null;
        });
        waitFor("the question window", () -> openWindow() != null);
        onEdt(() -> {
            int clicked = 0;
            for (AbstractButton b : buttons(openWindow())) {
                if (b.isVisible()) {
                    b.doClick(0);
                    clicked++;
                }
            }
            assertEquals(4, clicked, "the four answers; there is no other button before the computer answers");
            assertEquals(0, answers.size(), "a click does not answer for the computer");
            assertTrue(openWindow() != null, "and does not close the window");
            return null;
        });
        waitFor("the answer of the computer", () -> answers.size() == 1);
        assertTrue(onEdt(() -> openWindow() != null), "the answer is shown");
        waitFor("the window is closed", () -> openWindow() == null);
        assertEquals(1, onEdt(answers::size), "one answer");
        waitFor("the game goes on", () -> game().getPhase() != GamePhase.QUESTION);
    }

    private static List<AbstractButton> buttons(Container c) {
        List<AbstractButton> all = new ArrayList<AbstractButton>();
        for (Component k : c.getComponents()) {
            if (k instanceof AbstractButton) {
                all.add((AbstractButton) k);
            } else if (k instanceof Container) {
                all.addAll(buttons((Container) k));
            }
        }
        return all;
    }

    @Test
    @DisplayName("JU-W86 the statistics of the questions count the answers of people, and not of the computer")
    void countsOnlyPeople() throws Exception {
        QuestionRepository questions = (QuestionRepository) field(controller, "questions");
        for (boolean computer : new boolean[]{true, false}) {
            int asked = onEdt(() -> {
                use(beforeQuestion(players(computer)), Difficulty.HARD);
                // without the timers and the window of the question: only what is counted is checked here
                ((javax.swing.Timer) field(controller, "computerTimer")).stop();
                setField(controller, "asking", true);
                game().roll();
                game().move(game().getLegalMoves().get(0));
                assertEquals(GamePhase.QUESTION, game().getPhase());
                game().answer(0);
                ((javax.swing.Timer) field(controller, "computerTimer")).stop();
                setField(controller, "asking", false);
                int sum = 0;
                for (Model.QuestionStat stat : questions.loadStats().values()) {
                    sum += stat.getAsked();
                }
                return sum;
            });
            assertEquals(computer ? 0 : 1, asked, computer ? "the computer" : "a person");
        }
    }

    @Test
    @DisplayName("JU-W87 two people and two computers, one after the other: each person rolls alone, each computer by itself")
    void peopleAndComputers() throws Exception {
        List<Integer> rolls = new ArrayList<Integer>();
        onEdt(() -> {
            main.showSetup();
            ((JComboBox<?>) field(frame.getSetupPanel(), "playerCountBox")).setSelectedItem(4);
            button(kindRow(1), "מחשב").doClick(0);
            button(kindRow(3), "מחשב").doClick(0);
            nameField(0).setText("Dana");
            nameField(2).setText("Ben");
            frame.getSetupPanel().getStartButton().doClick(0);
            assertEquals(MainFrame.GAME, frame.getCurrentCard());
            List<Player> players = game().getPlayers();
            assertEquals(Arrays.asList("Dana", "מחשב 1", "Ben", "מחשב 2"),
                    Arrays.asList(players.get(0).getName(), players.get(1).getName(), players.get(2).getName(),
                            players.get(3).getName()));
            // the same players on dice without a 6, so nobody leaves the castle
            use(new Game(game().getBoard(), players, () -> 3, () -> 0L), Difficulty.EASY);
            game().addListener(new GameListener() {
                @Override
                public void onRolled(RollResult r) {
                    rolls.add(r.getPlayer().getTurnOrder());
                }
            });
            frame.getGamePanel().getRollButton().setEnabled(true);
            return null;
        });
        for (int person : new int[]{0, 2, 0}) {
            waitFor("the turn of person " + person, () -> game().getCurrentPlayer().getTurnOrder() == person
                    && frame.getGamePanel().getRollButton().isEnabled());
            onEdt(() -> {
                frame.getGamePanel().getRollButton().doClick(0);
                return null;
            });
        }
        waitFor("the turn of the second person", () -> game().getCurrentPlayer().getTurnOrder() == 2);
        assertEquals(Arrays.asList(0, 1, 2, 3, 0, 1), onEdt(() -> new ArrayList<Integer>(rolls)));
    }
}
