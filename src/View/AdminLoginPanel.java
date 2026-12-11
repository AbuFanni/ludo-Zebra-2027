package View;

import java.awt.ComponentOrientation;

import javax.swing.JButton;
import javax.swing.JPasswordField;
import javax.swing.JTextField;

/**
 * Admin login screen (FR-61): user name and password, and the way into the question wizard.
 * The password is typed in hidden characters, with a button that shows it when the admin asks.
 * The screen only shows; the controller checks.
 *
 * @author Waseem Abu Fanna (Zebra) – Iteration 3, US-11 (FR-61, FR-62)
 */
public class AdminLoginPanel extends AdminFormPanel {

    private static final long serialVersionUID = 1L;

    private final JTextField userField = addField("שם משתמש", new JTextField(18));
    private final JPasswordField passwordField = addPasswordField("סיסמה");
    private final JButton loginButton = UiTheme.primaryButton("כניסה");
    private final JButton backButton = UiTheme.secondaryButton("חזרה לתפריט");

    public AdminLoginPanel() {
        super("כניסת מנהל");
        setSubtitle("אשף ניהול השאלות פתוח רק למנהל המערכת.");
        addButtons(loginButton, backButton);
        // Enter in either field does the same as the login button
        userField.addActionListener(e -> loginButton.doClick());
        passwordField.addActionListener(e -> loginButton.doClick());
        applyComponentOrientation(ComponentOrientation.RIGHT_TO_LEFT);
    }

    /** Empties both fields and the error line, and lets the admin try to log in. */
    public void reset() {
        userField.setText("");
        passwordField.setText("");
        hidePasswords();
        clearError();
        loginButton.setEnabled(true);
        userField.requestFocusInWindow();
    }

    /** Empties only the password, after a wrong login. */
    public void clearPassword() {
        passwordField.setText("");
        passwordField.requestFocusInWindow();
    }

    public String getUser() {
        return userField.getText().trim();
    }

    /** @return the typed password; the caller wipes the array after use */
    public char[] getPassword() {
        return passwordField.getPassword();
    }

    public void setUser(String user) {
        userField.setText(user);
    }

    public void setPassword(String password) {
        passwordField.setText(password);
    }

    public JButton getLoginButton() {
        return loginButton;
    }

    public JButton getBackButton() {
        return backButton;
    }
}
