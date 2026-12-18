package ma.emsi.studymind.exception;

/** Exception contrôlée commune à la couche métier et à la couche DAO. */
public class StudyException extends Exception {
    public StudyException(String message) { super(message); }
    public StudyException(String message, Throwable cause) { super(message, cause); }
}
