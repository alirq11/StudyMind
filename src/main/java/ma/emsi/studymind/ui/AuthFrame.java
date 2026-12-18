package ma.emsi.studymind.ui;

import ma.emsi.studymind.exception.StudyException;
import ma.emsi.studymind.model.User;
import ma.emsi.studymind.service.AuthService;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.*;
import java.util.Arrays;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;

/** Écran de connexion et inscription ; PBKDF2/JDBC sont exécutés hors de l'EDT. */
public final class AuthFrame extends JFrame {
    private final AuthService auth;
    private final Consumer<User> onLogin;
    private final JTextField name = new JTextField(24);
    private final JTextField email = new JTextField(24);
    private final JPasswordField password = new JPasswordField(24);
    private final JPasswordField confirmation = new JPasswordField(24);
    private final JLabel title = Theme.title("Connexion");
    private final JLabel subtitle = Theme.muted("Accède à ton espace de révision.");
    private final JLabel message = Theme.label(" ", 12, Font.PLAIN, Theme.MUTED);
    private final JButton submit = Theme.button("Se connecter", true);
    private final JButton toggle = Theme.button("Créer un compte", false);
    private JPanel nameRow, confirmationRow;
    private final JLabel hint = Theme.muted(" ");
    private boolean registration, busy;

    public AuthFrame(AuthService auth, Consumer<User> onLogin) {
        super("StudyMind • Authentification");
        this.auth = auth; this.onLogin = onLogin;
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent e) { if (!busy) dispose(); }
        });
        JPanel root = new JPanel(new BorderLayout()); root.setBackground(Theme.BG);
        root.add(brandPanel(), BorderLayout.WEST);
        JPanel formArea = new JPanel(new GridBagLayout()); formArea.setOpaque(false);
        formArea.setBorder(new EmptyBorder(22, 24, 22, 24));
        formArea.add(formPanel());
        root.add(formArea, BorderLayout.CENTER);
        setContentPane(root);
        setMinimumSize(new Dimension(810, 635));
        setSize(930, 660);
        setLocationRelativeTo(null);
        getRootPane().setDefaultButton(submit);
        setMode(false);
    }

    private JPanel brandPanel() {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBackground(Theme.NAV); panel.setPreferredSize(new Dimension(325, 0));
        panel.setBorder(new EmptyBorder(35, 30, 35, 22));
        JPanel column = Theme.vertical();
        Theme.addVertical(column, Theme.label("StudyMind", 34, Font.BOLD, Color.WHITE), 8);
        Theme.addVertical(column, Theme.label("Smart Study Planner", 14, Font.PLAIN, new Color(170,201,197)), 40);
        Theme.addVertical(column, Theme.label("Révise à ton rythme.", 21, Font.BOLD, Color.WHITE), 13);
        Theme.addVertical(column, Theme.label("Planifie tes tâches", 14, Font.PLAIN, new Color(207,228,224)), 10);
        Theme.addVertical(column, Theme.label("Concentre-toi avec Pomodoro", 14, Font.PLAIN, new Color(207,228,224)), 10);
        Theme.addVertical(column, Theme.label("Atteins tes objectifs", 14, Font.PLAIN, new Color(207,228,224)), 0);
        panel.add(column);
        return panel;
    }

    private JPanel formPanel() {
        JPanel card = Theme.card(new BorderLayout());
        JPanel form = Theme.vertical();
        Theme.addVertical(form, title, 6);
        Theme.addVertical(form, subtitle, 18);
        nameRow = field("Nom complet", name); Theme.addVertical(form, nameRow, 8);
        Theme.addVertical(form, field("Adresse e-mail", email), 8);
        Theme.addVertical(form, field("Mot de passe", password), 8);
        confirmationRow = field("Confirmer le mot de passe", confirmation); Theme.addVertical(form, confirmationRow, 6);
        hint.setFont(Theme.font(11, Font.PLAIN)); Theme.addVertical(form, hint, 8);
        message.setPreferredSize(new Dimension(330, 23)); message.setMaximumSize(new Dimension(330, 23));
        Theme.addVertical(form, message, 6);
        submit.setMaximumSize(new Dimension(Integer.MAX_VALUE, 42));
        toggle.setMaximumSize(new Dimension(Integer.MAX_VALUE, 39));
        Theme.addVertical(form, submit, 8);
        Theme.addVertical(form, toggle, 0);
        submit.addActionListener(e -> submit());
        toggle.addActionListener(e -> setMode(!registration));
        card.add(form, BorderLayout.CENTER);
        return card;
    }

    private JPanel field(String label, JTextField input) {
        JPanel row = Theme.vertical();
        Theme.addVertical(row, Theme.label(label, 12, Font.BOLD, Theme.INK), 4);
        input.setFont(Theme.font(14, Font.PLAIN));
        input.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(Theme.LINE), new EmptyBorder(7,9,7,9)));
        input.setPreferredSize(new Dimension(330,36)); input.setMaximumSize(new Dimension(Integer.MAX_VALUE,36));
        Theme.addVertical(row, input, 0);
        return row;
    }

    private void setMode(boolean registration) {
        if (busy) return;
        this.registration = registration;
        title.setText(registration ? "Créer un compte" : "Connexion");
        subtitle.setText(registration ? "Commence avec ton espace personnel." : "Accède à ton espace de révision.");
        nameRow.setVisible(registration); confirmationRow.setVisible(registration);
        hint.setText(registration ? "Mot de passe : 8 caractères minimum." : " ");
        submit.setText(registration ? "S'inscrire" : "Se connecter");
        toggle.setText(registration ? "J'ai déjà un compte" : "Créer un compte");
        password.setText(""); confirmation.setText("");
        showMessage(" ", false);
        revalidate(); repaint();
        (registration ? name : email).requestFocusInWindow();
    }

    private void setBusy(boolean active) {
        busy = active;
        for (JComponent c : new JComponent[]{name,email,password,confirmation,submit,toggle}) c.setEnabled(!active);
        submit.setText(active ? "Veuillez patienter…" : registration ? "S'inscrire" : "Se connecter");
    }
    private void showMessage(String text, boolean error) {
        message.setText(text); message.setToolTipText(" ".equals(text) ? null : text);
        message.setForeground(error ? Theme.RED : Theme.ACCENT);
    }

    private void submit() {
        if (busy) return;
        final boolean create = registration;
        final String enteredName = name.getText(), enteredEmail = email.getText();
        final char[] pass = password.getPassword(), confirm = confirmation.getPassword();
        password.setText(""); confirmation.setText("");
        setBusy(true); showMessage(" ", false);
        new SwingWorker<User,Void>() {
            @Override protected User doInBackground() throws StudyException {
                try { return create ? auth.register(enteredName, enteredEmail, pass, confirm) : auth.login(enteredEmail, pass); }
                finally { Arrays.fill(pass, '\0'); Arrays.fill(confirm, '\0'); }
            }
            @Override protected void done() {
                setBusy(false);
                try {
                    User user = get();
                    if (create) {
                        setMode(false);
                        email.setText(user.email());
                        showMessage("Compte créé ! Connecte-toi.", false);
                        password.requestFocusInWindow();
                    } else {
                        dispose();
                        onLogin.accept(user);
                    }
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt(); showMessage("Action interrompue.", true);
                } catch (ExecutionException ex) {
                    Throwable cause = ex.getCause();
                    String msg = cause instanceof StudyException ? cause.getMessage() : "Une erreur est survenue.";
                    showMessage(msg, true);
                    // Les messages longs restent lisibles, même sur un écran étroit.
                    if (msg.length() > 45) JOptionPane.showMessageDialog(AuthFrame.this, msg, "StudyMind", JOptionPane.WARNING_MESSAGE);
                }
            }
        }.execute();
    }
}
