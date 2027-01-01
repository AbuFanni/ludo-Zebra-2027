package View;

import static Model.Texts.t;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.ComponentOrientation;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.Icon;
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

import Model.Difficulty;
import Model.PlayerColor;
import Model.Texts;

/**
 * The New game page for a game over Wi-Fi (bonus, Exercise 7). It looks like {@link GameSetupPanel} and has
 * the same choice at the top, so for the player it is one page. It shows one of three things:
 * <ul>
 *   <li>opening a room: the number of players, the level, and the name and the colour of this player;</li>
 *   <li>joining a room: its code, and the name and the colour of this player;</li>
 *   <li>waiting: who is already in the room, and for the player who opened it also the code.</li>
 * </ul>
 * It only shows. What a click does is in {@code RoomController}.
 *
 * @author Nimer Ziad (Zebra) – Exercise 7
 */
public class RoomPanel extends WideCardPanel {

    private static final long serialVersionUID = 1L;
    /** The same height as in {@link GameSetupPanel}: from here the fields have their larger sizes. */
    private static final int ROOMY_FROM = 770;
    private static final int MAX_PLAYERS = 4;
    private static final Font SIDE_LABEL = UiTheme.BUTTON.deriveFont(15f);
    private static final Font CODE = new Font(Font.MONOSPACED, Font.BOLD, 26);
    private static final Color CODE_BACKGROUND = new Color(0xF5ECDC);
    private static final Color NOBODY = new Color(0xD5D5CD);
    private static final String COPY = "העתקת הקוד";

    /** The page of a game on this computer; this card stands at the same place, so a change of the choice moves nothing. */
    private final GameSetupPanel setup;
    private final JComboBox<GameMode> modeBox = GameSetupPanel.modeBox();
    private final JComponent modeRow = GameSetupPanel.modeRow(modeBox);
    private final JComponent formTitle;
    private final JComponent waitingTitle = title(t("מחכים לשחקנים"), true);

    private final JPanel form = new JPanel(new GridBagLayout());
    private final JComboBox<Integer> countBox = new JComboBox<Integer>(new Integer[]{2, 3, 4});
    private final JComponent countRow = FormStyle.pills(countBox, new Color[countBox.getItemCount()]);
    private final Map<Difficulty, JRadioButton> levelButtons = new EnumMap<Difficulty, JRadioButton>(Difficulty.class);
    private final JPanel levels = new JPanel(new GridLayout(1, 3, 8, 0));
    private final CodeField codeField = new CodeField();
    private final JTextField nameField = new JTextField();
    private final JComboBox<PlayerColor> colorBox = new JComboBox<PlayerColor>(new PlayerColor[]{
            PlayerColor.RED, PlayerColor.GREEN, PlayerColor.YELLOW, PlayerColor.BLUE});
    private final ColourSlider colorSlider = new ColourSlider(colorBox);
    private final JLabel codeError = errorLabel();
    private final JLabel nameError = errorLabel();
    private final JLabel generalError = errorLabel();
    private final List<Component> openRows = new ArrayList<Component>();
    private final List<Component> joinRows = new ArrayList<Component>();
    private final JButton startButton = UiTheme.primaryButton(" ");
    private final JButton backButton = UiTheme.secondaryButton(t("חזרה לתפריט"));
    private final JPanel formButtons = buttons(startButton, backButton);

    private final JPanel waiting = new JPanel(new BorderLayout(0, 14));
    private final JPanel codeCard = new JPanel(new BorderLayout(0, 8));
    private final JLabel codeFirst = codeLabel();
    private final JLabel codeSecond = codeLabel();
    private final JButton copyButton = UiTheme.secondaryButton(t(COPY));
    private final List<JLabel> seats = new ArrayList<JLabel>();
    /** For the player who opened the room: who plays in each free place, if the game starts before everybody came. */
    private final List<JComboBox<String>> placeBoxes = new ArrayList<JComboBox<String>>();
    private final List<JComponent> placeRows = new ArrayList<JComponent>();
    private final JLabel status = UiTheme.label(" ", UiTheme.BODY, UiTheme.MUTED);
    private final JButton leaveButton = UiTheme.secondaryButton(t("יציאה מהחדר"));
    private final JButton startNowButton = UiTheme.primaryButton(t("התחל עכשיו"));
    private final JPanel waitingButtons = buttons(leaveButton);

    private String code = "";
    /** How many people are in the room, and how many places it has. */
    private int here;
    private int places;
    /** true while the page itself changes the choice, and not the player. */
    private boolean changing;
    /** true when the player chose a colour: then it stays. */
    private boolean colourChosen;
    private Boolean roomy;
    private boolean tight;

    /** @param setup the page of a game on this computer */
    public RoomPanel(GameSetupPanel setup) {
        super(GameSetupPanel.FORM_WIDTH);
        this.setup = setup;
        formTitle = GameSetupPanel.titleWith(modeRow);
        buildForm();
        buildWaiting();
        for (JPanel part : new JPanel[]{form, waiting, formButtons, waitingButtons}) {
            part.applyComponentOrientation(UiTheme.orientation());
        }
        for (JComponent part : new JComponent[]{formTitle, waitingTitle}) {
            part.applyComponentOrientation(UiTheme.orientation());
        }
        applyComponentOrientation(UiTheme.orientation());
        codeField.setComponentOrientation(ComponentOrientation.LEFT_TO_RIGHT); // the digits
        reset(GameMode.OPEN_ROOM);
    }

    private void buildForm() {
        form.setOpaque(false);
        levels.setOpaque(false);
        ButtonGroup group = new ButtonGroup();
        for (Difficulty d : Difficulty.values()) {
            JRadioButton rb = FormStyle.option(d.getHebrewName(), GameSetupPanel.boardLabel(d), UiTheme.level(d));
            group.add(rb);
            levels.add(rb);
            levelButtons.put(d, rb);
        }
        nameField.setFont(UiTheme.BODY);
        FormStyle.field(nameField);
        addRow(0, t("מספר שחקנים"), countRow, null, openRows);
        addRow(1, t("רמת קושי"), levels, null, openRows);
        addRow(2, t("קוד החדר"), codeField, codeError, joinRows);
        addRow(3, t("השם שלי"), nameField, nameError, new ArrayList<Component>());
        addRow(4, t("הצבע שלי"), colorSlider, null, new ArrayList<Component>());
        GridBagConstraints c = new GridBagConstraints();
        c.gridy = 5;
        c.gridwidth = 2;
        c.insets = new Insets(3, 8, 3, 8);
        c.fill = GridBagConstraints.HORIZONTAL;
        form.add(generalError, c);

        // a message goes away when its field is changed
        whenTyped(codeField, () -> showError(codeField, codeError, null));
        whenTyped(nameField, () -> showError(nameField, nameError, null));
        codeField.addActionListener(e -> startButton.doClick());
        colorBox.addActionListener(e -> colourChosen |= !changing);
        nameField.addActionListener(e -> startButton.doClick());
    }

    /** One row: the label on the side, the field, and under it the line of its error when it has one. */
    private void addRow(int row, String text, JComponent field, JLabel error, List<Component> group) {
        JLabel label = UiTheme.label(text, SIDE_LABEL, UiTheme.INK);
        GridBagConstraints c = new GridBagConstraints();
        c.gridy = row;
        c.insets = new Insets(4, 8, 4, 8);
        c.anchor = GridBagConstraints.LINE_START;
        form.add(label, c);
        c.gridx = 1;
        c.weightx = 1;
        c.fill = field == countRow ? GridBagConstraints.NONE : GridBagConstraints.HORIZONTAL;
        JComponent part = field;
        if (error != null) {
            part = new JPanel(new BorderLayout(0, 2));
            part.setOpaque(false);
            part.add(field, BorderLayout.CENTER);
            part.add(error, BorderLayout.SOUTH);
            label.setBorder(new EmptyBorder(0, 0, 20, 0)); // at the height of the field, without the error line
        }
        form.add(part, c);
        group.add(label);
        group.add(part);
    }

    private void buildWaiting() {
        waiting.setOpaque(false);
        waiting.setBorder(new EmptyBorder(4, 8, 4, 8));
        JPanel lines = new JPanel(new GridLayout(2, 1, 0, 2));
        lines.setOpaque(false);
        lines.add(codeFirst);
        lines.add(codeSecond);
        JLabel how = UiTheme.label(t("שלחו את הקוד לשאר השחקנים. כל המחשבים צריכים להיות באותו Wi-Fi."),
                UiTheme.SMALL, UiTheme.MUTED);
        how.setHorizontalAlignment(JLabel.CENTER);
        JPanel copy = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 0));
        copy.setOpaque(false);
        UiTheme.size(copyButton, 170, 40);
        copy.add(copyButton);
        codeCard.setBackground(CODE_BACKGROUND);
        codeCard.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));
        codeCard.add(how, BorderLayout.NORTH);
        codeCard.add(lines, BorderLayout.CENTER);
        codeCard.add(copy, BorderLayout.SOUTH);
        waiting.add(codeCard, BorderLayout.NORTH);

        JPanel list = new JPanel(new GridLayout(MAX_PLAYERS, 1, 0, 6));
        list.setOpaque(false);
        for (int i = 0; i < MAX_PLAYERS; i++) {
            JLabel seat = UiTheme.label(" ", UiTheme.SUBTITLE, UiTheme.TEXT);
            seat.setIconTextGap(12);
            seats.add(seat);
            JComboBox<String> box = new JComboBox<String>(
                    Texts.all(GameSetupPanel.PERSON, GameSetupPanel.COMPUTER));
            JComponent choice = FormStyle.pills(box, new Color[box.getItemCount()]);
            box.addActionListener(e -> {
                if (!changing) {
                    showPlaces();
                }
            });
            placeBoxes.add(box);
            placeRows.add(choice);
            JPanel row = new JPanel(new BorderLayout(12, 0));
            row.setOpaque(false);
            row.add(seat, BorderLayout.CENTER);
            row.add(choice, BorderLayout.LINE_END);
            list.add(row);
        }
        waiting.add(list, BorderLayout.CENTER);
        waiting.add(status, BorderLayout.SOUTH);
    }

    private static JPanel buttons(JButton... all) {
        JPanel p = new JPanel(new GridLayout(1, all.length, 12, 0));
        p.setOpaque(false);
        p.setBorder(new EmptyBorder(0, 8, 0, 8));
        for (JButton b : all) {
            p.add(b);
        }
        return p;
    }

    private static JLabel codeLabel() {
        JLabel l = UiTheme.label(" ", CODE, UiTheme.INK);
        l.setHorizontalAlignment(JLabel.CENTER);
        return l;
    }

    private static JLabel errorLabel() {
        return UiTheme.label(" ", UiTheme.SMALL, UiTheme.ERROR);
    }

    private static void whenTyped(JTextField field, Runnable action) {
        field.getDocument().addDocumentListener(new DocumentListener() {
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
        });
    }

    // ------------------------------------------------------------ the place of the card

    @Override
    protected void fit(int height) {
        boolean wanted = height >= ROOMY_FROM;
        boolean low = height < GameSetupPanel.TIGHT_BELOW;
        if (roomy != null && roomy == wanted && tight == low) {
            return;
        }
        roomy = wanted;
        tight = low;
        int field = wanted ? 46 : 38;
        height(codeField, field);
        height(nameField, field);
        height(colorSlider, field);
        FormStyle.height(modeRow, wanted ? 40 : low ? 30 : 34);
        FormStyle.height(countRow, wanted ? 40 : low ? 30 : 36);
        height(levels, wanted ? 62 : low ? 46 : 52);
        for (JButton b : new JButton[]{startButton, backButton, leaveButton, startNowButton}) {
            height(b, wanted ? 52 : low ? 36 : 46);
        }
        for (JComponent choice : placeRows) {
            FormStyle.height(choice, wanted ? 36 : low ? 26 : 32);
        }
        ((BorderLayout) content.getLayout()).setVgap(wanted ? 16 : low ? 4 : 8);
    }

    private static void height(JComponent part, int height) {
        part.setPreferredSize(new Dimension(10, height));
        part.invalidate();
    }

    @Override
    protected int hiddenHeight() {
        return Math.max(0, setup.fullHeight() - content.getPreferredSize().height);
    }

    // ------------------------------------------------------------ what it shows

    /** An empty form: the same first choices as in a game on this computer. */
    public void reset(GameMode mode) {
        countBox.setSelectedItem(2);
        levelButtons.get(Difficulty.EASY).setSelected(true);
        codeField.setText("");
        nameField.setText("");
        colourChosen = false;
        clearErrors();
        showForm(mode);
    }

    /** Shows the form of opening a room or of joining one. What was typed stays. */
    public void showForm(GameMode mode) {
        boolean join = mode == GameMode.JOIN_ROOM;
        changing = true;
        modeBox.setSelectedItem(mode);
        if (!colourChosen) {
            // the first choices are different, so two players who did not choose can play together
            colorBox.setSelectedIndex(join ? 1 : 0);
        }
        changing = false;
        for (Component c : openRows) {
            c.setVisible(!join);
        }
        for (Component c : joinRows) {
            c.setVisible(join);
        }
        startButton.setText(join ? t("הצטרפות") : t("פתיחת החדר"));
        put(formTitle, form, formButtons);
    }

    /** @param code the code of the room on the computer that opened it; null on the others */
    public void showWaiting(String code) {
        this.code = code == null ? "" : code;
        codeCard.setVisible(code != null);
        if (code != null) {
            // 28 digits are too long for one line: four groups, and under them three
            int middle = code.length() / 2 + 2;
            codeFirst.setText(code.substring(0, middle));
            codeSecond.setText(code.substring(middle + 1));
        }
        copyButton.setText(t(COPY));
        here = 0;
        places = 0;
        changing = true;
        for (int i = 0; i < seats.size(); i++) {
            seats.get(i).setVisible(false);
            placeRows.get(i).setVisible(false);
            placeBoxes.get(i).setSelectedIndex(0);
        }
        changing = false;
        waitingButtons.removeAll();
        if (code != null) {
            waitingButtons.add(startNowButton);
        }
        waitingButtons.add(leaveButton);
        ((GridLayout) waitingButtons.getLayout()).setColumns(waitingButtons.getComponentCount());
        status.setText(code == null ? t("מחפשים את החדר...") : " ");
        put(waitingTitle, waiting, waitingButtons);
    }

    /** Who is in the room now. The first player opened it. */
    public void showPlayers(List<String> names, List<PlayerColor> colours, int of) {
        int computers = Math.min(getComputers(), of - names.size());
        here = names.size();
        places = of;
        changing = true;
        for (int i = 0; i < seats.size(); i++) {
            JLabel seat = seats.get(i);
            seat.setVisible(i < of);
            // a player who joins takes a place without a computer first, so the choices of the host stay
            placeBoxes.get(i).setSelectedIndex(i >= of - computers && i < of ? 1 : 0);
            if (i < here) {
                seat.setIcon(new Dot(UiTheme.toAwt(colours.get(i))));
                seat.setForeground(UiTheme.TEXT);
                seat.setText(i == 0 ? t("{0} (פתח/ה את החדר)", names.get(i)) : names.get(i));
            }
        }
        changing = false;
        showPlaces();
    }

    /** The free places, what can be chosen for them, and what we are waiting for. */
    private void showPlaces() {
        boolean host = codeCard.isVisible();
        for (int i = 0; i < seats.size(); i++) {
            placeRows.get(i).setVisible(host && i >= here && i < places);
            if (i >= here) {
                seats.get(i).setIcon(new Dot(NOBODY));
                seats.get(i).setForeground(UiTheme.MUTED);
                seats.get(i).setText(isComputer(i) ? t("מחשב") : t("מקום פנוי"));
            }
        }
        int missing = places - here - getComputers();
        boolean canStart = host && here + getComputers() > 1;
        startNowButton.setEnabled(canStart);
        String waitingFor = missing == 1 ? t("מחכים לעוד שחקן אחד.") : t("מחכים לעוד {0} שחקנים.", missing);
        if (missing == 0) {
            status.setText(t("אפשר להתחיל."));
        } else if (canStart) {
            status.setText(t("{0} אפשר גם להתחיל עכשיו, בלי המקומות הפנויים.", waitingFor));
        } else if (host) {
            status.setText(t("{0} אפשר גם לבחור מחשב ולהתחיל עכשיו.", waitingFor));
        } else {
            status.setText(t("{0} גם מי שפתח את החדר יכול להתחיל את המשחק.", waitingFor));
        }
        revalidate();
        repaint();
    }

    private boolean isComputer(int place) {
        return placeBoxes.get(place).getSelectedIndex() == 1;
    }

    /** @return in how many of the free places the host chose a computer */
    public int getComputers() {
        int computers = 0;
        for (int i = here; i < places; i++) {
            computers += codeCard.isVisible() && isComputer(i) ? 1 : 0;
        }
        return computers;
    }

    public JButton getStartNowButton() {
        return startNowButton;
    }

    private void put(JComponent north, JComponent center, JComponent south) {
        content.removeAll();
        content.add(north, BorderLayout.NORTH);
        content.add(center, BorderLayout.CENTER);
        content.add(south, BorderLayout.SOUTH);
        revalidate();
        repaint();
    }

    public void showCopied() {
        copyButton.setText(t("הקוד הועתק"));
    }

    // ------------------------------------------------------------ errors

    public void clearErrors() {
        showError(codeField, codeError, null);
        showError(nameField, nameError, null);
        generalError.setText(" ");
    }

    public void showCodeError(String text) {
        showError(codeField, codeError, text);
        codeField.requestFocusInWindow();
    }

    public void showNameError(String text) {
        showError(nameField, nameError, text);
        nameField.requestFocusInWindow();
    }

    /** A message about the room and not about one field: no network, a wrong code, a colour that is taken. */
    public void showGeneralError(String text) {
        generalError.setText(text);
    }

    private static void showError(JComponent field, JLabel label, String text) {
        label.setText(text == null ? " " : text);
        FormStyle.error(field, text != null);
    }

    // ------------------------------------------------------------ what the controller needs

    /** @param action what happens when the player chooses another way to play */
    public void onModeChosen(Consumer<GameMode> action) {
        modeBox.addActionListener(e -> {
            if (!changing) {
                action.accept(getMode());
            }
        });
    }

    public GameMode getMode() {
        return (GameMode) modeBox.getSelectedItem();
    }

    public int getPlayerCount() {
        return (Integer) countBox.getSelectedItem();
    }

    public Difficulty getDifficulty() {
        for (Map.Entry<Difficulty, JRadioButton> e : levelButtons.entrySet()) {
            if (e.getValue().isSelected()) {
                return e.getKey();
            }
        }
        return Difficulty.EASY;
    }

    public String getCodeText() {
        return codeField.getText();
    }

    public String getPlayerName() {
        return nameField.getText();
    }

    public PlayerColor getColor() {
        return (PlayerColor) colorBox.getSelectedItem();
    }

    /** @return the code that is on the screen, or an empty text when there is none */
    public String getShownCode() {
        return code;
    }

    public JButton getStartButton() {
        return startButton;
    }

    public JButton getBackButton() {
        return backButton;
    }

    public JButton getCopyButton() {
        return copyButton;
    }

    public JButton getLeaveButton() {
        return leaveButton;
    }

    /** The colour of a player, before the name. */
    private static final class Dot implements Icon {

        private static final int SIZE = 16;
        private final Color colour;

        Dot(Color colour) {
            this.colour = colour;
        }

        @Override
        public void paintIcon(Component c, Graphics g, int x, int y) {
            Graphics2D g2 = (Graphics2D) g.create();
            ZebraArt.smooth(g2);
            g2.setColor(colour);
            g2.fillOval(x, y, SIZE - 1, SIZE - 1);
            g2.setColor(UiTheme.mix(colour, UiTheme.INK, 0.25));
            g2.drawOval(x, y, SIZE - 1, SIZE - 1);
            g2.dispose();
        }

        @Override
        public int getIconWidth() {
            return SIZE;
        }

        @Override
        public int getIconHeight() {
            return SIZE;
        }
    }
}
