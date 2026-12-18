package ma.emsi.studymind.model;

/** Réservé au service d'authentification. */
public record UserAccount(User user, String passwordHash) {}
