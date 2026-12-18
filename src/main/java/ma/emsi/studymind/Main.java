package ma.emsi.studymind;

import ma.emsi.studymind.dao.*;
import ma.emsi.studymind.db.Database;
import ma.emsi.studymind.exception.StudyException;
import ma.emsi.studymind.service.*;
import ma.emsi.studymind.ui.AuthFrame;
import ma.emsi.studymind.ui.MainFrame;
import javax.swing.*;
import java.nio.file.Path;

/** Point d'entrée de l'application. */
public class Main {
    public static void main(String[] args) {
        Database database = new Database(Path.of(System.getProperty("studymind.db", "data/studymind.db")));
        try {
            database.initialize();
        } catch (StudyException ex) {
            ex.printStackTrace();
            SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(null, ex.getMessage(), "StudyMind — démarrage", JOptionPane.ERROR_MESSAGE));
            return;
        }
        SwingUtilities.invokeLater(() -> {
            try { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()); }
            catch (Exception ignored) { /* Le thème Swing par défaut reste disponible. */ }
            openLogin(database);
        });
    }
    private static void openLogin(Database database) {
        AuthService auth = new AuthService(new JdbcUserDao(database));
        new AuthFrame(auth, user -> {
            // Tous les DAO sont créés avec l'ID du compte authentifié.
            StudyService study = new StudyService(new JdbcTaskDao(database,user.id()), new JdbcSessionDao(database,user.id()));
            GoalService goals = new GoalService(new JdbcWeeklyGoalDao(database,user.id()));
            new MainFrame(study, goals, user, () -> openLogin(database)).setVisible(true);
        }).setVisible(true);
    }
}
