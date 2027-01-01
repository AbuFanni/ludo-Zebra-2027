package View;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.util.ArrayList;
import java.util.List;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import Model.DefaultQuestions;

/**
 * JUnit 5 test of the form of a question (US-11): JU-N34. No window is shown.
 *
 * @author Nimer Ziad (Zebra) – Exercise 7
 */
class QuestionFormLayoutTest {

    private static void layOut(Container c) {
        c.doLayout();
        for (Component child : c.getComponents()) {
            if (child instanceof Container) {
                layOut((Container) child);
            }
        }
    }

    private static List<JTextField> textFields(Container c) {
        List<JTextField> found = new ArrayList<JTextField>();
        for (Component child : c.getComponents()) {
            if (child instanceof JTextField) {
                found.add((JTextField) child);
            } else if (child instanceof Container) {
                found.addAll(textFields((Container) child));
            }
        }
        return found;
    }

    @Test
    @DisplayName("JU-N34 the fields of a question stay wide, also when the form misses a few pixels")
    void fieldsStayWide() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            QuestionFormPanel form = new QuestionFormPanel();
            for (int[] size : new int[][]{{884, 601}, {1264, 721}, {1904, 1011}}) {
                for (boolean edit : new boolean[]{false, true}) {
                    if (edit) {
                        form.showEdit(DefaultQuestions.all().get(0));
                    } else {
                        form.showNew();
                    }
                    form.setSize(size[0], size[1]);
                    layOut(form);
                    List<JTextField> fields = textFields(form);
                    assertEquals(5, fields.size(), "the question and its four answers");
                    Container rows = fields.get(0).getParent();
                    // on Windows the rows got 1 to 3 pixels less than they asked for
                    rows.setSize(rows.getPreferredSize().width - 3, rows.getHeight());
                    layOut(rows);
                    for (JTextField field : fields) {
                        String where = size[0] + "x" + size[1] + (edit ? " edit" : " new");
                        assertTrue(field.getWidth() >= 400, where + ": the width is " + field.getWidth());
                        assertTrue(field.getHeight() >= 24, where + ": the height is " + field.getHeight());
                    }
                }
            }
        });
    }
}
