package View;

import static Model.Texts.t;


import javax.swing.JButton;
import javax.swing.JPasswordField;

import Model.AdminAccount;

/**
 * Password change screen of the admin (FR-63, FR-64): the current password, and the new one
 * twice. On the first entry the change is forced, and the wizard opens only after it.
 *
 * @author Waseem Abu Fanna (Zebra) – Iteration 3, US-11 (FR-63, FR-64)
 */
public class ChangePasswordPanel extends AdminFormPanel {

    private static final long serialVersionUID = 1L;

    private final JPasswordField currentField = addPasswordField(t("סיסמה נוכחית"));
    private final JPasswordField newField = addPasswordField(t("סיסמה חדשה"));
    private final JPasswordField repeatField = addPasswordField(t("סיסמה חדשה שוב"));
    private final JButton saveButton = UiTheme.primaryButton(t("שמירה"));
    private final JButton cancelButton = UiTheme.secondaryButton(t("ביטול"));

    public ChangePasswordPanel() {
        super(t("החלפת סיסמה"));
        addButtons(saveButton, cancelButton);
        repeatField.addActionListener(e -> saveButton.doClick());
        reset(false);
        applyComponentOrientation(UiTheme.orientation());
    }

    /**
     * Empties the fields and sets the explanation.
     *
     * @param forced true on the first entry, when the first password must be replaced (FR-63)
     */
    public void reset(boolean forced) {
        currentField.setText("");
        newField.setText("");
        repeatField.setText("");
        hidePasswords();
        clearError();
        setSubtitle((forced ? t("בכניסה הראשונה צריך להחליף את הסיסמה הראשונית.") + " " : "") + t(AdminAccount.PASSWORD_RULE));
        cancelButton.setText(forced ? t("חזרה לתפריט") : t("ביטול"));
        currentField.requestFocusInWindow();
    }

    /** @return the typed current password; the caller wipes the array after use */
    public char[] getCurrent() {
        return currentField.getPassword();
    }

    /** @return the new password; the caller wipes the array after use */
    public char[] getNew() {
        return newField.getPassword();
    }

    /** @return the new password typed again; the caller wipes the array after use */
    public char[] getRepeat() {
        return repeatField.getPassword();
    }

    public void setValues(String current, String next, String repeat) {
        currentField.setText(current);
        newField.setText(next);
        repeatField.setText(repeat);
    }

    public JButton getSaveButton() {
        return saveButton;
    }

    public JButton getCancelButton() {
        return cancelButton;
    }
}
