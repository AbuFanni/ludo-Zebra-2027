package View;

import static Model.Texts.t;

import java.awt.Graphics2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;

/**
 * An open door with an arrow: from the game back to the menu (FR-02).
 *
 * @author Waseem Abu Fanna (Zebra) – Exercise 7
 */
final class ExitButton extends RoundButton {

    private static final long serialVersionUID = 1L;

    ExitButton() {
        explain(t("יציאה לתפריט"));
    }

    @Override
    void paintSign(Graphics2D g) {
        Path2D.Double door = new Path2D.Double();
        door.moveTo(-1.5, -7);
        door.lineTo(-7.5, -7);
        door.lineTo(-7.5, 7);
        door.lineTo(-1.5, 7);
        g.draw(door);
        g.draw(new Line2D.Double(-2.5, 0, 8, 0));
        Path2D.Double head = new Path2D.Double();
        head.moveTo(4.2, -4);
        head.lineTo(8.2, 0);
        head.lineTo(4.2, 4);
        g.draw(head);
    }
}
