package ma.emsi.studymind.service;

import ma.emsi.studymind.exception.StudyException;
import ma.emsi.studymind.model.Task;
import java.time.LocalDate;
import java.util.*;

/** Vérifie en arrière-plan les échéances d'aujourd'hui/demain et celles dépassées. */
public class ReminderThread extends Thread {
    private final StudyService service;
    private final ReminderListener listener;
    private final long interval;
    private final Set<String> notified = new HashSet<>();
    private LocalDate lastDay;

    public ReminderThread(StudyService service, ReminderListener listener, long intervalMillis) {
        super("studymind-reminders");
        if (intervalMillis <= 0) throw new IllegalArgumentException("Intervalle invalide");
        this.service = service;
        this.listener = listener;
        this.interval = intervalMillis;
        setDaemon(true);
    }
    @Override public void run() {
        boolean errorReported = false;
        while (!isInterrupted()) {
            try {
                LocalDate today = LocalDate.now();
                if (!today.equals(lastDay)) { notified.clear(); lastDay = today; }
                List<Task> alerts = service.allTasks().stream()
                        .filter(Task::isPending).filter(t -> !t.dueDate().isAfter(today.plusDays(1)))
                        .filter(t -> notified.add(t.id() + ":" + t.dueDate())).toList();
                if (!alerts.isEmpty()) listener.onReminder(alerts);
                errorReported = false;
            } catch (StudyException ex) {
                if (!errorReported) listener.onError(ex.getMessage());
                errorReported = true;
            }
            try { Thread.sleep(interval); }
            catch (InterruptedException ex) { interrupt(); }
        }
    }
}
