package View;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.awt.Point;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

import javax.swing.SwingUtilities;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import Model.BoardBuilder;
import Model.Difficulty;
import Model.Game;
import Model.Pawn;
import Model.Player;
import Model.PlayerColor;

/**
 * JUnit 5 tests of a press on a pawn (FR-23, Exercise 7): JU-W53 to JU-W55. The events are the ones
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
}
