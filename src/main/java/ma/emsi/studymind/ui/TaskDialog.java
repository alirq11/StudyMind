package ma.emsi.studymind.ui;

import ma.emsi.studymind.exception.StudyException;
import ma.emsi.studymind.model.*;
import ma.emsi.studymind.service.StudyService;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;

final class TaskDialog extends JDialog {
    private boolean saved;
    private final JTextField title = new JTextField(25);
    private final JTextField subject = new JTextField(25);
    private final JTextField date = new JTextField(12);
    private final JSpinner duration = new JSpinner(new SpinnerNumberModel(60, 1, 600, 5));
    private final JComboBox<Priority> priority = new JComboBox<>(Priority.values());
    private final JComboBox<TaskStatus> status = new JComboBox<>(TaskStatus.values());
    private final JTextArea notes = new JTextArea(4, 25);

    TaskDialog(JFrame parent, StudyService service, Task existing) {
        super(parent, existing == null ? "Nouvelle tâche" : "Modifier la tâche", true);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        JPanel content = new JPanel(new BorderLayout(12, 18)); content.setBackground(Theme.CARD);
        content.setBorder(new EmptyBorder(22, 24, 20, 24));
        content.add(Theme.title(existing == null ? "Créer une tâche" : "Modifier la tâche"), BorderLayout.NORTH);
        JPanel form = Theme.transparent(new GridBagLayout());
        GridBagConstraints c = new GridBagConstraints(); c.insets = new Insets(6,0,6,12); c.anchor=GridBagConstraints.NORTHWEST;
        date.setText(LocalDate.now().plusDays(1).toString());
        priority.setSelectedItem(Priority.MEDIUM);
        notes.setLineWrap(true); notes.setWrapStyleWord(true);
        addField(form,c,0,"Titre",title);
        addField(form,c,1,"Matière",subject);
        addField(form,c,2,"Échéance (AAAA-MM-JJ)",date);
        addField(form,c,3,"Durée estimée (min)",duration);
        addField(form,c,4,"Priorité",priority);
        addField(form,c,5,"Statut",status);
        addField(form,c,6,"Notes",Theme.scroll(notes));
        if (existing != null) {
            title.setText(existing.title()); subject.setText(existing.subject()); date.setText(existing.dueDate().toString());
            duration.setValue(existing.estimatedMinutes()); priority.setSelectedItem(existing.priority());
            status.setSelectedItem(existing.status()); notes.setText(existing.notes());
        }
        JPanel actions = Theme.transparent(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        JButton cancel = Theme.button("Annuler", false), save = Theme.button("Enregistrer", true);
        cancel.addActionListener(e -> dispose());
        save.addActionListener(e -> {
            try {
                duration.commitEdit();
                Task task = new Task(existing == null ? 0 : existing.id(), title.getText(), subject.getText(),
                        LocalDate.parse(date.getText().trim()), (Integer) duration.getValue(),
                        (Priority) priority.getSelectedItem(), (TaskStatus) status.getSelectedItem(), notes.getText());
                if (existing == null) service.add(task); else service.update(task);
                saved = true; dispose();
            } catch (DateTimeParseException ex) { showError("Date invalide. Exemple : " + LocalDate.now()); }
              catch (java.text.ParseException ex) { showError("La durée doit être un nombre entier valide."); }
              catch (StudyException ex) { showError(ex.getMessage()); }
        });
        actions.add(cancel); actions.add(save); content.add(form, BorderLayout.CENTER); content.add(actions, BorderLayout.SOUTH);
        setContentPane(content); getRootPane().setDefaultButton(save); pack(); setMinimumSize(new Dimension(500, getHeight()));
        setLocationRelativeTo(parent);
    }
    private void addField(JPanel form, GridBagConstraints c, int row, String text, Component field) {
        c.gridy=row; c.gridx=0; c.weightx=0; c.fill=GridBagConstraints.NONE;
        form.add(Theme.label(text, 13, Font.BOLD, Theme.INK), c);
        c.gridx=1; c.weightx=1; c.fill=GridBagConstraints.HORIZONTAL;
        form.add(field,c);
    }
    private void showError(String message) { JOptionPane.showMessageDialog(this,message,"Saisie invalide",JOptionPane.WARNING_MESSAGE); }
    boolean wasSaved() { return saved; }
}
