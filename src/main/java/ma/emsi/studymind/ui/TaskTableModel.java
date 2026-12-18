package ma.emsi.studymind.ui;

import ma.emsi.studymind.model.Task;
import javax.swing.table.AbstractTableModel;
import java.time.format.DateTimeFormatter;
import java.util.List;

final class TaskTableModel extends AbstractTableModel {
    private static final String[] COLUMNS = {"Tâche", "Matière", "Échéance", "Durée", "Priorité", "Statut"};
    private List<Task> tasks = List.of();
    void setTasks(List<Task> tasks) { this.tasks = List.copyOf(tasks); fireTableDataChanged(); }
    Task at(int row) { return tasks.get(row); }
    @Override public int getRowCount() { return tasks.size(); }
    @Override public int getColumnCount() { return COLUMNS.length; }
    @Override public String getColumnName(int column) { return COLUMNS[column]; }
    @Override public Object getValueAt(int row, int col) {
        Task t = tasks.get(row);
        return switch (col) {
            case 0 -> t.title(); case 1 -> t.subject();
            case 2 -> t.dueDate().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));
            case 3 -> t.estimatedMinutes() + " min";
            case 4 -> t.priority().toString(); case 5 -> t.status().toString();
            default -> "";
        };
    }
}
