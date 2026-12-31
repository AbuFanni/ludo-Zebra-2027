package View;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.util.Arrays;
import javax.swing.JPanel;

import Model.PlayerColor;

/**
 * A plate with a small title and a large word: the level of the game, or the player whose turn it is.
 * The plate of the turn has the colour of the player (FR-13).
 *
 * @author Waseem Abu Fanna (Zebra) – Exercise 7
 */
final class Plaque extends JPanel {

    private static final long serialVersionUID = 1L;
    /** The place around the plate for its shadow. */
    static final int AROUND = 14;
    private static final double FADE_SECONDS = .30;

    private transient GameArt.Print print = new GameArt.Print();
    private transient GameArt.Print printBefore = new GameArt.Print();
    private String title = "";
    private String word = "";
    private PlayerColor color;
    private double unit = 1;
    private long since;
    private boolean moving;

    Plaque() {
        setOpaque(false);
    }

    /** @param color the colour of the plate, or null for a black one */
    void show(String title, String word, PlayerColor color) {
        if (!word.equals(this.word) || color != this.color) {
            GameArt.Print old = printBefore;
            printBefore = print;
            print = old;
            since = System.nanoTime();
        }
        this.title = title;
        this.word = word;
        this.color = color;
        getAccessibleContext().setAccessibleName(title + " " + word);
        repaint();
    }

    String getWord() {
        return word;
    }

    /** @param unit 1 is the size of the plate on a large screen */
    void setUnit(double unit) {
        this.unit = unit;
    }

    static double height(double unit) {
        return titleSize(unit) * 1.25 + wordSize(unit) * 1.22 + 20 * unit;
    }

    private static double titleSize(double unit) {
        return Math.max(13.5, 19 * unit);
    }

    private static double wordSize(double unit) {
        return Math.max(22, 38 * unit);
    }

    void tick(boolean moving) {
        this.moving = moving;
        if (seconds() < FADE_SECONDS + .1) {
            repaint();
        }
    }

    private double seconds() {
        return (System.nanoTime() - since) / 1e9;
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = GameArt.smooth(g0);
        double shown = moving ? Math.min(1, seconds() / FADE_SECONDS) : 1;
        if (shown < 1) {
            printBefore.again(g);
            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) shown));
        }
        print.draw(g, getWidth(), getHeight(), GameArt.scale(g), Arrays.asList(title, word, color, unit), this::paintPlate);
        g.dispose();
    }

    private void paintPlate(Graphics2D g) {
        double w = getWidth() - 2 * AROUND;
        double h = getHeight() - 2 * AROUND;
        double mid = getWidth() / 2.0;
        double inset = Math.max(3.5, 5 * unit);
        Color text = color == null ? GameArt.IVORY : GameArt.textOn(color);
        GameArt.plate(g, AROUND, AROUND, w, h, color == null ? GameArt.NIGHT : GameArt.of(color),
                color == null ? new Color(255, 255, 255, 26) : GameArt.alpha(GameArt.INK, 30),
                color == null ? GameArt.BRASS : GameArt.alpha(text, 215), inset, color == null ? 9L : 40 + color.ordinal());
        double most = w - 4 * inset - 10 * unit;
        double titleSize = titleSize(unit);
        GameArt.centered(g, title, GameArt.BOLD, titleSize, GameArt.alpha(text, 225), mid, AROUND + 10 * unit + titleSize * .98, most);
        GameArt.centered(g, word, GameArt.TITLE, wordSize(unit), text, mid, AROUND + h - 13 * unit - wordSize(unit) * .14, most);
    }
}
