package View;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import javax.swing.AbstractButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import Model.Language;
import Model.Player;
import Model.PlayerColor;
import Model.Texts;

/**
 * JUnit 5 tests of the screens in another language (bonus, Exercise 7): JU-N29 to JU-N31 and JU-N35. No window is shown.
 *
 * @author Nour Eldin Khatib (Zebra) – Exercise 7
 */
class LanguageScreensTest {

    @AfterEach
    void backToHebrew() {
        Texts.setLanguage(Language.HEBREW);
    }

    private static List<JPanel> screens() {
        return Arrays.asList(new MainMenuPanel(), new GameSetupPanel(), new GameScreenPanel(), new HistoryPanel(),
                new SettingsPanel(), new GameOverPanel(), new AdminLoginPanel(), new ChangePasswordPanel(),
                new QuestionWizardPanel(), new QuestionFormPanel(), new QuestionStatsPanel(),
                new RoomPanel(new GameSetupPanel()));
    }

    /** Collects every text of a screen, with the headings of its tables, its lists and its explanations. */
    private static void texts(Component c, List<String> out) {
        if (c instanceof JLabel) {
            out.add(((JLabel) c).getText());
        } else if (c instanceof AbstractButton) {
            out.add(((AbstractButton) c).getText());
        } else if (c instanceof JTable) {
            for (int i = 0; i < ((JTable) c).getColumnCount(); i++) {
                out.add(((JTable) c).getColumnName(i));
            }
        } else if (c instanceof JComboBox) {
            for (int i = 0; i < ((JComboBox<?>) c).getItemCount(); i++) {
                out.add(String.valueOf(((JComboBox<?>) c).getItemAt(i)));
            }
        }
        if (c instanceof JComponent) {
            out.add(((JComponent) c).getToolTipText());
            out.add(c.getAccessibleContext() == null ? null : c.getAccessibleContext().getAccessibleName());
        }
        if (c instanceof Container) {
            for (Component child : ((Container) c).getComponents()) {
                texts(child, out);
            }
        }
    }

    @Test
    @DisplayName("JU-N29 no Hebrew is left on the screens in English, and they go from left to right")
    void noHebrewInEnglish() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            Texts.setLanguage(Language.ENGLISH);
            for (JPanel screen : screens()) {
                List<String> all = new ArrayList<String>();
                texts(screen, all);
                for (String text : all) {
                    // the name of the language itself is always written in that language
                    if (text != null && !text.contains(Language.HEBREW.toString())) {
                        assertFalse(text.codePoints().anyMatch(ch -> ch >= 0x0590 && ch <= 0x05FF),
                                screen.getClass().getSimpleName() + ": " + text);
                    }
                }
            }
            assertTrue(new SettingsPanel().getComponentOrientation().isLeftToRight());
        });
    }

    @Test
    @DisplayName("JU-N30 in Hebrew and in Arabic the screens go from right to left")
    void rightToLeft() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            for (Language l : new Language[]{Language.HEBREW, Language.ARABIC}) {
                Texts.setLanguage(l);
                assertFalse(new SettingsPanel().getComponentOrientation().isLeftToRight(), l.name());
            }
        });
    }

    @Test
    @DisplayName("JU-N31 the list of moves finds the names of the players in every language")
    void namesInTheMoves() {
        Player nour = new Player("נור", PlayerColor.RED, 0);
        List<Player> players = Arrays.asList(nour);
        for (Language l : Language.values()) {
            Texts.setLanguage(l);
            String line = Texts.t("כלי של {0} הגיע לבית.", "נור");
            if (l != Language.ARABIC || line.contains("נור")) {
                assertSame(nour, MovesPanel.nameAt(line, line.indexOf("נור"), players), line);
            }
        }
        assertEquals(3, Language.values().length);
    }

    @Test
    @DisplayName("JU-N35 a text that was first used in one language is translated again after a change of the language")
    void everyChange() {
        for (Language from : Language.values()) {
            Texts.setLanguage(from);
            GameMode.THIS_COMPUTER.toString();
            Texts.setLanguage(Language.HEBREW);
            assertEquals("במחשב הזה", GameMode.THIS_COMPUTER.toString(), "after " + from);
            Texts.setLanguage(Language.ENGLISH);
            assertEquals("This computer", GameMode.THIS_COMPUTER.toString(), "after " + from);
            assertEquals("Join a room", GameMode.JOIN_ROOM.toString(), "after " + from);
        }
    }
}
