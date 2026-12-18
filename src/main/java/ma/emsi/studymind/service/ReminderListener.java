package ma.emsi.studymind.service;

import ma.emsi.studymind.model.Task;
import java.util.List;

/** Interface de callback entre le thread et l'interface utilisateur. */
public interface ReminderListener {
    void onReminder(List<Task> tasks);
    void onError(String message);
}
