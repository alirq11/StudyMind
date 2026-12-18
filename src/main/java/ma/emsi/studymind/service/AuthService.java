package ma.emsi.studymind.service;

import ma.emsi.studymind.dao.UserDao;
import ma.emsi.studymind.exception.*;
import ma.emsi.studymind.model.*;
import java.util.Locale;
import java.util.Optional;

public class AuthService {
    private final UserDao users;
    public AuthService(UserDao users) { this.users = users; }

    public User register(String name, String email, char[] password, char[] confirmation) throws StudyException {
        String normalized = normalize(email);
        if (name == null || name.isBlank() || name.strip().length() > 80)
            throw new ValidationException("Le nom doit contenir entre 1 et 80 caractères.");
        if (normalized.length() > 254 || !normalized.matches("[^\\s@]+@[^\\s@.]+(?:\\.[^\\s@.]+)+"))
            throw new ValidationException("Saisis une adresse e-mail valide.");
        if (password == null || password.length < 8 || password.length > 128)
            throw new ValidationException("Le mot de passe doit contenir entre 8 et 128 caractères.");
        if (!java.util.Arrays.equals(password, confirmation))
            throw new ValidationException("Les mots de passe ne correspondent pas.");
        if (users.findByEmail(normalized).isPresent())
            throw new ValidationException("Cet e-mail est déjà utilisé.");
        return users.create(name.strip(), normalized, PasswordHasher.hash(password));
    }

    public User login(String email, char[] password) throws StudyException {
        String normalized = normalize(email);
        if (normalized.isEmpty() || normalized.length() > 254 || password == null || password.length == 0 || password.length > 128)
            throw new AuthenticationException("E-mail ou mot de passe incorrect.");
        Optional<UserAccount> account = users.findByEmail(normalized);
        // Effectue aussi un calcul pour un compte absent ; même erreur dans les deux cas.
        String hash = account.map(UserAccount::passwordHash)
            .orElse("pbkdf2-sha256$600000$AAAAAAAAAAAAAAAAAAAAAA==$AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=");
        boolean valid = PasswordHasher.verify(password, hash);
        if (account.isEmpty() || !valid) throw new AuthenticationException("E-mail ou mot de passe incorrect.");
        return account.get().user();
    }

    private String normalize(String email) { return email == null ? "" : email.strip().toLowerCase(Locale.ROOT); }
}
