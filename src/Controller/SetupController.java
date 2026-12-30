package Controller;

import Model.GameSetupValidator;
import Model.SetupValidationResult;
import View.GameSetupPanel;

/**
 * מסך ההגדרה: שולח את השדות לבדיקה במודל, ומציג את השגיאות או מתחיל משחק (FR-03 עד FR-08).
 *
 * @author Nour Eldin Khatib (Zebra) – Iteration 1, SDP table 2
 */
public class SetupController {

    private final GameSetupPanel view;
    private final MainController main;
    /**
     * true while the messages on the screen are the early ones, shown before a click on the start
     * button: a colour that two players chose, and a wrong name that was typed.
     */
    private boolean early;

    public SetupController(GameSetupPanel view, MainController main) {
        this.view = view;
        this.main = main;
    }

    void bind() {
        view.getStartButton().addActionListener(e -> onStart());
        view.getBackButton().addActionListener(e -> main.showMenu());
        view.onInputChanged(this::onInputChanged);
    }

    /**
     * אחרי שהוצגו שגיאות, כל שינוי בשדות בודק שוב ומעדכן את ההודעות, כך שהודעה נעלמת ברגע
     * שהשדה תוקן (FR-06). לפני הלחיצה הראשונה על "התחל משחק" לא מציגים שגיאות על טופס ריק.
     *
     * @author Nimer Ziad (Zebra) – Iteration 1, SDP table 2
     */
    private void onInputChanged() {
        SetupValidationResult result = validate();
        if (!view.hasErrors() || early) {
            // a colour that two players chose and a wrong name are told while typing, without a
            // click on the start button; an empty name still waits for that click
            view.showEarlyErrors(result);
            early = true;
            return;
        }
        if (result.isValid()) {
            view.clearErrors();
        } else {
            view.showErrors(result, false);
        }
    }

    private SetupValidationResult validate() {
        if (view.isAgainstComputer()) {
            return GameSetupValidator.validateAgainstComputer(view.getDifficulty(), view.getNames().get(0),
                    view.getComputerCount(), view.getColors());
        }
        return GameSetupValidator.validate(
                view.getPlayerCount(), view.getDifficulty(), view.getNames(), view.getColors());
    }

    private void onStart() {
        SetupValidationResult result = validate();
        if (result.isValid()) {
            view.clearErrors();
            main.startGame(result.getSettings());
        } else {
            early = false;
            view.showErrors(result);
        }
    }
}
