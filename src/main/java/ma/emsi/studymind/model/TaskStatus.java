package ma.emsi.studymind.model;

public enum TaskStatus {
    TODO("À faire"), IN_PROGRESS("En cours"), DONE("Terminée");
    private final String label;
    TaskStatus(String label) { this.label = label; }
    @Override public String toString() { return label; }
}
