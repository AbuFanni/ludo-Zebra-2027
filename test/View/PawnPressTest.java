package View;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.awt.Point;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;
import java.util.Random;

import javax.swing.SwingUtilities;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import Model.Board;
import Model.BoardBuilder;
import Model.Difficulty;
import Model.Game;
import Model.GamePhase;
import Model.Pawn;
import Model.Player;
import Model.PlayerColor;
import Model.Square;
import Model.SurpriseDeck;
import Model.SurpriseEvent;
import Model.SurpriseSquare;

/**
 * JUnit 5 tests of a press on a pawn (FR-23, Exercise 7): JU-W53 to JU-W55, JU-W67. The events are the ones
 * that Java sends on a Mac: there is no "clicked" event when the mouse moves between the press and the
 * release.
 *
 * @author Waseem Abu Fanna (Zebra) – Exercise 7
 */
class PawnPressTest {

    private final List<Pawn> pressed = new ArrayList<Pawn>();
    private BoardPanel board;
    private Player red;

    /** The first roll is 6, so the four red pawns can leave the base. */
    @BeforeEach
    void rollSix() throws Exception {
        red = new Player("A", PlayerColor.RED, 0);
        Game game = new Game(BoardBuilder.build(Difficulty.EASY, new Random(7)),
                Arrays.asList(red, new Player("B", PlayerColor.BLUE, 1)), () -> 6, System::currentTimeMillis);
        SwingUtilities.invokeAndWait(() -> {
            board = new BoardPanel();
            board.setSize(640, 640);
            board.setGame(game);
            board.setPawnClickListener(pressed::add);
            game.roll();
            board.paint(new BufferedImage(640, 640, BufferedImage.TYPE_INT_ARGB).createGraphics());
        });
    }

    private Point middle(Pawn pawn) {
        return board.baseSlotCenter(pawn.getColor(), pawn.getNumber());
    }

    private void send(int id, int button, int x, int y) throws Exception {
        int mask = button == MouseEvent.BUTTON1 ? InputEvent.BUTTON1_DOWN_MASK : InputEvent.BUTTON3_DOWN_MASK;
        SwingUtilities.invokeAndWait(() -> board.dispatchEvent(new MouseEvent(board, id, 0,
                id == MouseEvent.MOUSE_PRESSED || id == MouseEvent.MOUSE_DRAGGED ? mask : 0, x, y, 1, false, button)));
    }

    @Test
    @DisplayName("JU-W53: a press counts at once and one time, also when the mouse moves before the release")
    void movedPress() throws Exception {
        Pawn pawn = red.getPawns().get(0);
        Point p = middle(pawn);
        send(MouseEvent.MOUSE_PRESSED, MouseEvent.BUTTON1, p.x, p.y);
        send(MouseEvent.MOUSE_DRAGGED, MouseEvent.BUTTON1, p.x + 1, p.y);
        send(MouseEvent.MOUSE_RELEASED, MouseEvent.BUTTON1, p.x + 1, p.y);
        assertEquals(Arrays.asList(pawn), pressed);
        send(MouseEvent.MOUSE_PRESSED, MouseEvent.BUTTON1, p.x, p.y);
        send(MouseEvent.MOUSE_RELEASED, MouseEvent.BUTTON1, p.x, p.y);
        send(MouseEvent.MOUSE_CLICKED, MouseEvent.BUTTON1, p.x, p.y);
        assertEquals(2, pressed.size(), "a still mouse also sends clicked, and it is not counted again");
    }

    @Test
    @DisplayName("JU-W54: a pawn with the ring around it can be pressed, and a press outside it does nothing")
    void circle() throws Exception {
        double square = 640.0 / BoardBuilder.build(Difficulty.EASY, new Random(7)).getSize();
        for (Pawn pawn : red.getPawns()) {
            Point p = middle(pawn);
            // the two sides of the ring, the head and the foot
            for (double[] at : new double[][] {{-.60, .09}, {.60, .09}, {0, -.75}, {0, .60}}) {
                pressed.clear();
                send(MouseEvent.MOUSE_PRESSED, MouseEvent.BUTTON1, (int) (p.x + at[0] * square), (int) (p.y + at[1] * square));
                assertEquals(Arrays.asList(pawn), pressed, "pawn " + pawn.getNumber() + " at " + at[0] + " " + at[1]);
            }
        }
        pressed.clear();
        send(MouseEvent.MOUSE_PRESSED, MouseEvent.BUTTON1, 320, 320);
        assertEquals(0, pressed.size());
    }

    @Test
    @DisplayName("JU-W55: only the left button moves a pawn")
    void rightButton() throws Exception {
        Point p = middle(red.getPawns().get(0));
        send(MouseEvent.MOUSE_PRESSED, MouseEvent.BUTTON3, p.x, p.y);
        assertEquals(0, pressed.size());
    }

    @Test
    @DisplayName("JU-W67 FR-27, FR-51: a player whose pawn was pushed onto a surprise and got UltraBoost can press a pawn, "
            + "in the turn of a person and of the computer")
    void pushedPawn() throws Exception {
        pushedInTurnOf(false);
        pressed.clear();
        pushedInTurnOf(true);
    }

    private void pushedInTurnOf(boolean computer) throws Exception {
        Board map = BoardBuilder.build(Difficulty.HARD, new Random(3));
        Player blue = new Player("B", PlayerColor.BLUE, 1);
        // the roll of red, then the push of blue (half of 3 is 2 squares back), then the UltraBoost of blue
        Deque<Integer> die = new ArrayDeque<Integer>(Arrays.asList(3, 3, 6));
        Deque<SurpriseEvent> events = new ArrayDeque<SurpriseEvent>(
                Arrays.asList(SurpriseEvent.MOVE_OPPONENT, SurpriseEvent.ULTRA_BOOST));
        red = new Player("A", PlayerColor.RED, 0, computer);
        Game game = new Game(map, Arrays.asList(red, blue), die::poll, System::currentTimeMillis, null,
                new SurpriseDeck(events::poll, () -> 2));
        List<Square> redPath = map.getPath(PlayerColor.RED);
        List<Square> bluePath = map.getPath(PlayerColor.BLUE);
        int first = 3;
        while (!(redPath.get(first) instanceof SurpriseSquare)) {
            first++;
        }
        int second = 1;
        while (!(bluePath.get(second) instanceof SurpriseSquare) || bluePath.get(second) == redPath.get(first)) {
            second++;
        }
        put(red.getPawns().get(0), first - 3);
        put(blue.getPawns().get(0), second + 2);
        SwingUtilities.invokeAndWait(() -> {
            board.setGame(game);
            game.roll();
            game.move(game.legalMoveFor(red.getPawns().get(0)));
            game.getSurprises().moveOpponent(blue.getPawns().get(0));
            game.getSurprises().rollUltraBoost();
            board.paint(new BufferedImage(640, 640, BufferedImage.TYPE_INT_ARGB).createGraphics());
        });
        assertEquals(GamePhase.MOVE, game.getPhase());
        assertEquals(red, game.getCurrentPlayer(), "it is still the turn of red");
        Point p = middle(blue.getPawns().get(1));
        send(MouseEvent.MOUSE_PRESSED, MouseEvent.BUTTON1, p.x, p.y);
        assertEquals(Arrays.asList(blue.getPawns().get(1)), pressed, "a 6 also takes a pawn out of the castle");
        p = middle(red.getPawns().get(1));
        send(MouseEvent.MOUSE_PRESSED, MouseEvent.BUTTON1, p.x, p.y);
        assertEquals(1, pressed.size(), "red has nothing to move now");
    }

    /** Only the model itself moves pawns, so a test of the screen has to ask for it this way. */
    private static void put(Pawn pawn, int index) throws Exception {
        java.lang.reflect.Method set = Pawn.class.getDeclaredMethod("setPathIndex", int.class);
        set.setAccessible(true);
        set.invoke(pawn, index);
    }
}
