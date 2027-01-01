package View;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.ComponentOrientation;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JTextField;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

import Model.ComputerPlayer;
import Model.Difficulty;
import Model.GameSetupValidator;
import Model.PlayerColor;
import Model.SetupValidationResult;

/**
 * מסך הגדרת משחק: מספר שחקנים, רמה, ושם וצבע לכל שחקן, עם הודעת שגיאה ליד כל שדה שגוי
 * (FR-03 עד FR-06). In the rows after the first also who plays: a person or the computer (Exercise 7).
 * <p>
 * מבוסס על {@code WindowInterface.SettingsPanel} בפרויקט המקור (שדות כינוי ו-ComboBox של צבע לכל
 * שחקן). הבדיקה עצמה עברה ל-{@link GameSetupValidator} במודל, והמסך רק מציג את התוצאה.
 *
 * @author Nour Eldin Khatib (Zebra) – Iteration 1, SDP table 2
 */
public class GameSetupPanel extends WideCardPanel {

    private static final PlayerColor[] DEFAULT_COLORS = {
            PlayerColor.RED, PlayerColor.GREEN, PlayerColor.YELLOW, PlayerColor.BLUE
    };
    /** Width of the form in the card. The letters on Windows are wider than on a Mac: there it needs 731. */
    static final int FORM_WIDTH = 740;
    /** A name field gets narrower than this only in a form that is much too small. */
    private static final int NAME_MIN = 120;
    /** From this height of the screen the form has its larger sizes. */
    private static final int ROOMY_FROM = 770;
    /** Below this height, in the smallest windows, the form is tight, so four players and the buttons still fit. */
    static final int TIGHT_BELOW = 600;
    /** The labels on the side of the form. */
    private static final Font SIDE_LABEL = UiTheme.BUTTON.deriveFont(15f);
    private static final String PERSON = "אדם";
    private static final String COMPUTER = "מחשב";

    /** Where the game is played: on this computer, or over Wi-Fi ({@link RoomPanel}; bonus, Exercise 7). */
    private final JComboBox<GameMode> modeBox = modeBox();
    private final JComponent modeRow = modeRow(modeBox);
    private final JComboBox<Integer> playerCountBox = new JComboBox<Integer>(new Integer[]{2, 3, 4});
    private final Map<Difficulty, JRadioButton> difficultyButtons = new EnumMap<Difficulty, JRadioButton>(Difficulty.class);
    /** Who plays in each row, as two small buttons. The first row is always a person (Exercise 7). */
    private final List<JComboBox<String>> kindBoxes = new ArrayList<JComboBox<String>>();
    private final List<JComponent> kindRows = new ArrayList<JComponent>();
    private final List<JTextField> nameFields = new ArrayList<JTextField>();
    /** What was typed as the name of each row, while the computer plays in the row; otherwise null. */
    private final String[] typedNames = new String[4];
    private final List<JComboBox<PlayerColor>> colorBoxes = new ArrayList<JComboBox<PlayerColor>>();
    /** What the screen shows for each colour list: a slider with the four colours. */
    private final List<ColourSlider> colorSliders = new ArrayList<ColourSlider>();
    private final List<JLabel> nameErrors = new ArrayList<JLabel>();
    private final List<JLabel> colorErrors = new ArrayList<JLabel>();
    private final List<List<Component>> rows = new ArrayList<List<Component>>();
    private final JLabel generalError = UiTheme.label(" ", UiTheme.SMALL, UiTheme.ERROR);
    private final JButton startButton = UiTheme.primaryButton("התחל משחק");
    private final JButton backButton = UiTheme.secondaryButton("חזרה לתפריט");
    /** The numbers of players, as one row of buttons. */
    private final JComponent countRow;
    private final JPanel levels = new JPanel(new GridLayout(1, 3, 8, 0));
    /** Whether the sizes of the form were set for a high screen or a low one; null before the first time. */
    private Boolean roomy;
    private boolean tight;
    /** Height of the row of one player, with its error line. */
    private int rowHeight;

    public GameSetupPanel() {
        // the form is in a card in the middle of the dark screen, like the other screens
        super(FORM_WIDTH);
        content.add(titleWith(modeRow), BorderLayout.NORTH);

        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(3, 8, 3, 8);
        c.anchor = GridBagConstraints.LINE_START;

        int row = 0;
        c.gridx = 0;
        c.gridy = row;
        form.add(UiTheme.label("מספר שחקנים", SIDE_LABEL, UiTheme.INK), c);
        c.gridx = 1;
        // the numbers stand in one row of buttons; the list is not on the screen and only keeps the choice
        countRow = FormStyle.pills(playerCountBox, new Color[playerCountBox.getItemCount()]);
        form.add(countRow, c);
        row++;

        c.gridx = 0;
        c.gridy = row;
        form.add(UiTheme.label("רמת קושי", SIDE_LABEL, UiTheme.INK), c);
        levels.setOpaque(false);
        ButtonGroup group = new ButtonGroup();
        for (Difficulty d : Difficulty.values()) {
            // each level is a small card: its name, and under it what the board of the level has
            JRadioButton rb = FormStyle.option(d.getHebrewName(), boardLabel(d), UiTheme.level(d));
            group.add(rb);
            levels.add(rb);
            difficultyButtons.put(d, rb);
        }
        c.gridx = 1;
        c.gridwidth = 2;
        c.fill = GridBagConstraints.HORIZONTAL;
        form.add(levels, c);
        c.gridwidth = 1;
        row++;

        c.gridx = 1;
        c.gridy = row;
        // the column of the names takes the width that is left
        c.weightx = 1;
        form.add(UiTheme.label("שם (עד 15 תווים)", UiTheme.SMALL, UiTheme.MUTED), c);
        c.gridx = 2;
        c.weightx = 0;
        form.add(UiTheme.label("צבע", UiTheme.SMALL, UiTheme.MUTED), c);
        row++;

        for (int i = 0; i < 4; i++) {
            JLabel playerLabel = UiTheme.label("שחקן " + (i + 1), SIDE_LABEL, UiTheme.INK);
            JTextField name = new JTextField(); // without columns: with them it does not keep the width of fit()
            name.setFont(UiTheme.BODY);
            FormStyle.field(name);
            name.setDisabledTextColor(UiTheme.MUTED); // the name of a computer: locked, but easy to read
            JComboBox<String> kind = new JComboBox<String>(new String[]{PERSON, COMPUTER});
            JComponent kindRow = FormStyle.pills(kind, new Color[kind.getItemCount()]);
            kindRow.setVisible(i > 0);
            JPanel nameRow = new JPanel(new BorderLayout(8, 0));
            nameRow.setOpaque(false);
            nameRow.add(kindRow, BorderLayout.LINE_START);
            nameRow.add(name, BorderLayout.CENTER);
            // the colours stand on a slider; the list is not on the screen and only keeps the choice.
            // They are in the order of the first choices, so the four knobs start one step apart
            JComboBox<PlayerColor> color = new JComboBox<PlayerColor>(DEFAULT_COLORS);
            ColourSlider slider = new ColourSlider(color);
            JLabel nameErr = errorLabel();
            JLabel colorErr = errorLabel();

            c.gridy = row;
            c.gridx = 0;
            form.add(playerLabel, c);
            c.gridx = 1;
            c.weightx = 1;
            JPanel nameStack = stack(nameRow, nameErr);
            form.add(nameStack, c);
            c.gridx = 2;
            c.weightx = 0;
            JPanel colorStack = stack(slider, colorErr);
            form.add(colorStack, c);
            row++;

            kind.addActionListener(e -> updateVisibleRows());
            kindBoxes.add(kind);
            kindRows.add(kindRow);
            nameFields.add(name);
            colorBoxes.add(color);
            colorSliders.add(slider);
            nameErrors.add(nameErr);
            colorErrors.add(colorErr);
            List<Component> parts = new ArrayList<Component>();
            parts.add(playerLabel);
            parts.add(nameStack);
            parts.add(colorStack);
            rows.add(parts);
        }
        c.gridy = row;
        c.gridx = 0;
        c.gridwidth = 3;
        form.add(generalError, c);
        content.add(form, BorderLayout.CENTER);

        // the two buttons are next to each other, together as wide as the fields
        JPanel buttons = new JPanel(new GridLayout(1, 2, 12, 0));
        buttons.setOpaque(false);
        buttons.setBorder(new EmptyBorder(0, 8, 0, 8));
        buttons.add(startButton);
        buttons.add(backButton);
        content.add(buttons, BorderLayout.SOUTH);

        playerCountBox.addActionListener(e -> updateVisibleRows());
        applyComponentOrientation(ComponentOrientation.RIGHT_TO_LEFT);
        reset();
    }

    /** The sizes of the form follow the height of the screen: smaller in a low window. */
    @Override
    protected void fit(int height) {
        boolean wanted = height >= ROOMY_FROM;
        boolean low = height < TIGHT_BELOW;
        if (roomy != null && roomy == wanted && tight == low) {
            return;
        }
        roomy = wanted;
        tight = low;
        int field = wanted ? 46 : low ? 30 : 38;
        int error = wanted ? 18 : low ? 14 : 15;
        for (int i = 0; i < nameFields.size(); i++) {
            size(nameFields.get(i), 200, field);
            FormStyle.height(kindRows.get(i), wanted ? 38 : low ? 28 : 34);
            nameFields.get(i).setMinimumSize(new Dimension(NAME_MIN, field));
            size(colorSliders.get(i), 200, field);
            size(nameErrors.get(i), 240, error);
            size(colorErrors.get(i), 200, error);
            // the label stands at the height of the field, not of the field with its error line
            JLabel label = (JLabel) rows.get(i).get(0);
            label.setBorder(new EmptyBorder(0, 0, 2 + error, 0));
            label.invalidate();
        }
        FormStyle.height(modeRow, wanted ? 40 : low ? 30 : 34);
        FormStyle.height(countRow, wanted ? 40 : low ? 30 : 36);
        size(levels, 10, wanted ? 62 : low ? 46 : 52);
        size(startButton, 10, wanted ? 52 : low ? 36 : 46);
        size(backButton, 10, wanted ? 52 : low ? 36 : 46);
        ((BorderLayout) content.getLayout()).setVgap(wanted ? 16 : low ? 4 : 8);
        // the field, the space under it, the error line, and the space around the row
        rowHeight = field + 2 + error + 6;
    }

    /**
     * The smallest size is the same as the wanted one. If the letters of a computer are so wide that the form
     * has no room, GridBagLayout gives all the parts their smallest size; then only the names get narrower.
     */
    private static void size(Component part, int width, int height) {
        Dimension size = new Dimension(width, height);
        part.setPreferredSize(size);
        part.setMinimumSize(size);
        part.invalidate();
    }

    /** The card keeps the place of the form with four players, so it does not jump when rows are added. */
    @Override
    protected int hiddenHeight() {
        return (rows.size() - getPlayerCount()) * rowHeight;
    }

    /** The height of the form with all its rows, so the card of {@link RoomPanel} stands at the same place. */
    int fullHeight() {
        return content.getPreferredSize().height + hiddenHeight();
    }

    /** The choice at the top of the page; {@link RoomPanel} has the same one. */
    static JComboBox<GameMode> modeBox() {
        return new JComboBox<GameMode>(GameMode.values());
    }

    static JComponent modeRow(JComboBox<GameMode> box) {
        return FormStyle.pills(box, new Color[box.getItemCount()]);
    }

    /** The title of the page, and under it the choice. */
    static JComponent titleWith(JComponent modeRow) {
        JPanel middle = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 0));
        middle.setOpaque(false);
        middle.add(modeRow);
        JPanel top = new JPanel(new BorderLayout(0, 8));
        top.setOpaque(false);
        top.add(title("הגדרת משחק חדש", true), BorderLayout.NORTH);
        top.add(middle, BorderLayout.SOUTH);
        return top;
    }

    static String boardLabel(Difficulty d) {
        switch (d) {
            case EASY:
                return "לוח רגיל";
            case MEDIUM:
                return "מסלול חיצוני נוסף";
            case HARD:
            default:
                return "שני מסלולים חיצוניים";
        }
    }

    private static JPanel stack(Component field, JLabel error) {
        JPanel p = new JPanel(new BorderLayout(0, 2));
        p.setOpaque(false);
        p.add(field, BorderLayout.CENTER);
        p.add(error, BorderLayout.SOUTH);
        return p;
    }

    private static JLabel errorLabel() {
        JLabel l = UiTheme.label(" ", UiTheme.SMALL, UiTheme.ERROR);
        l.setPreferredSize(new Dimension(240, 18));
        return l;
    }

    /** מחזיר לברירת המחדל: 2 שחקנים, רמה קלה, שמות ריקים, צבע שונה לכל שורה. */
    public void reset() {
        playerCountBox.setSelectedItem(2);
        difficultyButtons.get(Difficulty.EASY).setSelected(true);
        for (int i = 0; i < nameFields.size(); i++) {
            kindBoxes.get(i).setSelectedItem(PERSON);
            nameFields.get(i).setText("");
            colorBoxes.get(i).setSelectedItem(DEFAULT_COLORS[i]);
        }
        clearErrors();
        updateVisibleRows();
    }

    private void updateVisibleRows() {
        int count = getPlayerCount();
        showComputers(count);
        for (int i = 0; i < rows.size(); i++) {
            for (Component part : rows.get(i)) {
                part.setVisible(i < count);
            }
        }
        revalidate();
        repaint();
    }

    /**
     * In the row of a computer the name is fixed, and only the colour is chosen. What was typed there comes
     * back when a person plays in the row again.
     */
    private void showComputers(int count) {
        List<Boolean> computers = getComputers();
        Iterator<String> names = ComputerPlayer.names(Collections.frequency(computers.subList(0, count), true)).iterator();
        for (int i = 0; i < computers.size(); i++) {
            JTextField name = nameFields.get(i);
            boolean computer = computers.get(i);
            name.setEnabled(!computer);
            if (computer && typedNames[i] == null) {
                typedNames[i] = name.getText();
            }
            if (computer && i < count) {
                name.setText(names.next());
            } else if (!computer && typedNames[i] != null) {
                String typed = typedNames[i];
                typedNames[i] = null;
                name.setText(typed);
            }
        }
    }

    /** @return for every row, true if the computer plays in it (Exercise 7) */
    public List<Boolean> getComputers() {
        List<Boolean> computers = new ArrayList<Boolean>();
        for (JComboBox<String> kind : kindBoxes) {
            computers.add(COMPUTER.equals(kind.getSelectedItem()));
        }
        return computers;
    }

    public int getPlayerCount() {
        Object v = playerCountBox.getSelectedItem();
        return v instanceof Integer ? (Integer) v : 2;
    }

    /** @return הרמה שנבחרה, או null */
    public Difficulty getDifficulty() {
        for (Map.Entry<Difficulty, JRadioButton> e : difficultyButtons.entrySet()) {
            if (e.getValue().isSelected()) {
                return e.getKey();
            }
        }
        return null;
    }

    public List<String> getNames() {
        List<String> names = new ArrayList<String>();
        for (JTextField f : nameFields) {
            names.add(f.getText());
        }
        return names;
    }

    public List<PlayerColor> getColors() {
        List<PlayerColor> colors = new ArrayList<PlayerColor>();
        for (JComboBox<PlayerColor> b : colorBoxes) {
            colors.add((PlayerColor) b.getSelectedItem());
        }
        return colors;
    }

    /** מנקה את כל הודעות השגיאה. */
    public void clearErrors() {
        for (int i = 0; i < nameErrors.size(); i++) {
            nameErrors.get(i).setText(" ");
            colorErrors.get(i).setText(" ");
            FormStyle.error(nameFields.get(i), false);
            FormStyle.error(colorSliders.get(i), false);
        }
        generalError.setText(" ");
    }

    /** @return true אם מוצגת כרגע הודעת שגיאה כלשהי במסך */
    public boolean hasErrors() {
        for (int i = 0; i < nameErrors.size(); i++) {
            if (!nameErrors.get(i).getText().trim().isEmpty() || !colorErrors.get(i).getText().trim().isEmpty()) {
                return true;
            }
        }
        return !generalError.getText().trim().isEmpty();
    }

    /**
     * רושם פעולה שתרוץ בכל שינוי בשדות: הקלדה בשם, בחירת צבע, מספר שחקנים או רמה.
     * ה-Controller משתמש בזה כדי לעדכן את השגיאות בזמן אמת אחרי שהוצגו (FR-06).
     */
    public void onInputChanged(Runnable action) {
        DocumentListener typing = new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                action.run();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                action.run();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                action.run();
            }
        };
        for (JTextField f : nameFields) {
            f.getDocument().addDocumentListener(typing);
        }
        for (JComboBox<String> b : kindBoxes) {
            b.addActionListener(e -> action.run());
        }
        for (JComboBox<PlayerColor> b : colorBoxes) {
            b.addActionListener(e -> action.run());
        }
        playerCountBox.addActionListener(e -> action.run());
        for (JRadioButton rb : difficultyButtons.values()) {
            rb.addActionListener(e -> action.run());
        }
    }

    /**
     * מציג כל שגיאה ליד השדה שלה ומעביר את הפוקוס לשדה השגוי הראשון (FR-06).
     */
    public void showErrors(SetupValidationResult result) {
        showErrors(result, true);
    }

    /**
     * מציג כל שגיאה ליד השדה שלה (FR-06).
     *
     * @param moveFocus true כדי להעביר את הפוקוס לשדה השגוי הראשון (בלחיצה על "התחל משחק");
     *                  false בעדכון בזמן הקלדה, כדי לא לקפוץ מהשדה שהשחקן מקליד בו
     */
    public void showErrors(SetupValidationResult result, boolean moveFocus) {
        clearErrors();
        // שורה אחרי שורה, שם ואז צבע, כדי שהפוקוס יגיע לשדה השגוי העליון במסך
        // (הערה 2 בסקירה של מוחמד על PR #2)
        Component firstBad = null;
        for (int i = 0; i < nameFields.size(); i++) {
            String nameError = result.getNameErrors().get(i);
            if (nameError != null) {
                nameErrors.get(i).setText(nameError);
                FormStyle.error(nameFields.get(i), true);
                if (firstBad == null) {
                    firstBad = nameFields.get(i);
                }
            }
            String colorError = result.getColorErrors().get(i);
            if (colorError != null) {
                colorErrors.get(i).setText(colorError);
                FormStyle.error(colorSliders.get(i), true);
                if (firstBad == null) {
                    firstBad = colorSliders.get(i);
                }
            }
        }
        if (result.getGeneralError() != null) {
            generalError.setText(result.getGeneralError());
        }
        if (moveFocus && firstBad != null) {
            firstBad.requestFocusInWindow();
        }
    }

    /**
     * Shows the messages that do not wait for the start button, each next to its row, and takes
     * away the ones that were fixed: a colour that two players chose, and a name that was typed and
     * is wrong (the same as another player's, too long, or with a comma). An empty name is told only
     * after a click on the start button, so a new form is not all red.
     */
    public void showEarlyErrors(SetupValidationResult result) {
        for (int i = 0; i < nameErrors.size(); i++) {
            boolean typed = !nameFields.get(i).getText().trim().isEmpty();
            String nameError = typed ? result.getNameErrors().get(i) : null;
            nameErrors.get(i).setText(nameError == null ? " " : nameError);
            FormStyle.error(nameFields.get(i), nameError != null);
            String colorError = result.getColorErrors().get(i);
            colorErrors.get(i).setText(colorError == null ? " " : colorError);
            FormStyle.error(colorSliders.get(i), colorError != null);
        }
    }

    /** @param action opens the page of a room; this page shows its own choice again, for the next time */
    public void onRoomChosen(Consumer<GameMode> action) {
        modeBox.addActionListener(e -> {
            GameMode mode = (GameMode) modeBox.getSelectedItem();
            if (mode != GameMode.THIS_COMPUTER) {
                action.accept(mode);
                modeBox.setSelectedItem(GameMode.THIS_COMPUTER);
            }
        });
    }

    public JButton getStartButton() {
        return startButton;
    }

    public JButton getBackButton() {
        return backButton;
    }
}
