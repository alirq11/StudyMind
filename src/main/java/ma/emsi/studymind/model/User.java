package ma.emsi.studymind.model;

/** L'identité de session ne contient jamais le mot de passe ni son empreinte. */
public record User(long id, String name, String email) {}
