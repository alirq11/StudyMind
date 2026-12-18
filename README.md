# StudyMind 2.0 — Smart Study Planner

Application de bureau Java destinée à un étudiant qui souhaite organiser ses révisions.
Projet académique : JDBC, exceptions, interfaces, programmation orientée objet et multithreading.

## 1. Démarrer (Windows)

1. Extraire tout le ZIP, pas seulement le JAR.
2. Installer/configurer un JDK 17 ou plus récent (par exemple JDK 25).
3. Ouvrir le dossier **StudyMind**.
4. Double-cliquer sur **Lancer_StudyMind.bat**. Les dépendances JDBC nécessaires sont déjà dans `dist/lib`.
5. Au premier lancement, la base SQLite est créée automatiquement dans `data/studymind.db`.
6. Clique sur **Créer un compte**, renseigne ton nom, ton e-mail et un mot de passe d’au moins 8 caractères, confirme-le, puis connecte-toi.

Si Windows ne trouve pas `java`, vérifier dans PowerShell : `java -version` et ajouter le dossier `bin` du JDK au PATH.
Il est aussi possible de lancer depuis PowerShell, dans le dossier StudyMind :

```powershell
java -jar dist/StudyMind.jar
```

Le programme nécessite un compte **local StudyMind**, créé gratuitement dans l’application. Aucun serveur, Internet, compte en ligne ni XAMPP n’est nécessaire.

### Migrer depuis StudyMind 1.0

Si tu as déjà utilisé la V1, ferme-la et sauvegarde son dossier `data`. Place une **copie** de ce dossier dans la racine de StudyMind 2.0 avant le premier démarrage. La migration conserve les anciennes tâches et sessions, les attribue au premier compte créé (crée donc d’abord ton propre compte) et laisse les autres comptes vides. Ne remplace pas une base V2 déjà utilisée par une base V1.

### Ouvrir et modifier dans IntelliJ IDEA

1. File → Open → sélectionner le fichier `pom.xml` (ou le dossier StudyMind), puis Open as Project.
2. File → Project Structure → Project SDK : choisir un JDK >= 17.
3. Attendre la synchronisation Maven (une connexion Internet peut être requise au premier import).
4. Ouvrir `src/main/java/ma/emsi/studymind/Main.java` et cliquer sur Run.
5. Si IntelliJ demande le working directory, sélectionner le dossier racine StudyMind.

Sans Maven : importer le dossier comme projet Java, marquer `src/main/java` comme Sources, `src/main/resources` comme Resources et ajouter les trois JAR de `dist/lib` comme bibliothèques de module. Il existe également le script `Compiler_StudyMind.bat` pour compiler hors ligne avec le JDK, puis `Lancer_StudyMind.bat`.

## 2. Fonctionnalités

- **Authentification locale** : inscription avec nom, e-mail unique (non sensible à la casse), mot de passe et confirmation ; connexion et déconnexion ; empreinte PBKDF2 avec sel aléatoire. Chaque compte possède son espace privé dans l’application.
- **Mes objectifs** : définir ou modifier un objectif de temps de révision hebdomadaire (heures et minutes), afficher le temps réalisé, le temps restant, le pourcentage et l’historique. La semaine commence le lundi et se termine le dimanche. Seules les sessions Pomodoro terminées comptent, selon leur date de fin. L’objectif est facultatif.

- **Tableau de bord** : tâches actives, terminées, échéances urgentes (incluant les retards), minutes d'étude des sept derniers jours, graphique et progression.
- **Mes tâches** : création, lecture, modification, suppression, changement de statut, recherche et filtre. Chaque tâche contient un titre, une matière, une échéance, une durée estimée, une priorité, un statut et des notes.
- **Planning intelligent** : saisir un budget de temps (1 à 720 minutes) ; le programme trie les tâches actives puis affecte les minutes à chaque bloc. Le dernier bloc peut être partiel. Sélectionner un bloc pour lancer une session.
- **Mode concentration** : choisir une tâche ou une session libre ; durée de 1 à 120 minutes (25 min par défaut). Démarrer, mettre en pause, reprendre, réinitialiser. Seules les sessions intégralement terminées sont enregistrées. Une pause entre les sessions est à l'initiative de l'étudiant.
- **Rappels** : un thread vérifie toutes les 15 secondes les tâches non terminées dont l'échéance est aujourd'hui, demain ou dépassée. Le bouton Rappels ouvre la liste. Une notification de statut est émise une fois par tâche/échéance/par jour pendant l'exécution.
- **Données persistantes** : les tâches et l'historique restent disponibles après fermeture. Les données sont locales et le fichier de base n'est pas envoyé en ligne.

Le bouton « Charger un exemple » dans le tableau de bord ajoute quatre tâches de démonstration lorsque la liste est vide. Les statistiques ne contiennent pas de fausses sessions.

## 3. Architecture des packages

```
StudyMind/
├── pom.xml
├── src/main/java/ma/emsi/studymind/
│   ├── Main.java
│   ├── model/      Task, StudySession, PlanItem, Priority, TaskStatus,
│   │               User, UserAccount, WeeklyGoal, GoalProgress
│   ├── db/         Database
│   ├── dao/        CrudDao, TaskDao, SessionDao, UserDao, WeeklyGoalDao,
│   │               JdbcTaskDao, JdbcSessionDao, JdbcUserDao, JdbcWeeklyGoalDao
│   ├── exception/ StudyException, ValidationException,
│   │               DataAccessException, NotFoundException, AuthenticationException
│   ├── service/   StudyService, PlannerService, FocusTimer,
│   │               ReminderThread, ReminderListener, AuthService,
│   │               PasswordHasher, GoalService
│   └── ui/        MainFrame, TaskDialog, TaskTableModel,
│                   Theme, WeeklyChart, TimerDial, AuthFrame, GoalsPanel
├── src/main/resources/schema.sql
├── src/test/java/ma/emsi/studymind/SmokeTest.java
├── dist/StudyMind.jar + lib/
├── Lancer_StudyMind.bat
├── Compiler_StudyMind.bat
└── Tester_StudyMind.bat
```

Flux de données :

```
Utilisateur -> AuthFrame -> AuthService -> UserDao -> SQLite
Compte authentifié (user.id) -> Vue Swing -> StudyService -> interface TaskDao
                                             |
                                             v
                                     JdbcTaskDao -> Database -> SQLite

                   GoalService -> WeeklyGoalDao -> SQLite
                   PlannerService (calcul de score et allocation)
                   FocusTimer (Runnable) -> callback -> Swing EDT
                   ReminderThread (Thread) -> StudyService -> DAO -> callback -> Swing EDT
```

Le service manipule des interfaces ; il ne connaît pas la classe JDBC concrète. La vue ne contient pas de SQL. Le DAO effectue l'accès aux données, et Database crée des connexions distinctes pour les opérations.

## 4. Base de données

Fichier SQLite local : `data/studymind.db` ; le schéma est dans `src/main/resources/schema.sql`.

- `users` : id (PK), name, email (unique), password_hash, created_at.
- `tasks` : id (PK), user_id (FK), title, subject, due_date, estimated_minutes, priority, status, notes.
- `study_sessions` : id (PK), user_id (FK), task_id (FK nullable), title, minutes, ended_at.
- `weekly_goals` : user_id (FK), week_start (lundi), target_minutes ; clé primaire composée (user_id, week_start).

Un utilisateur possède plusieurs tâches, sessions et objectifs. Chaque DAO de données personnelles reçoit l’identifiant du compte connecté et le vérifie dans ses requêtes SQL (SELECT, UPDATE, DELETE et INSERT). Il n’y a pas d’ID d’utilisateur saisi dans les formulaires.

Relation : une tâche peut avoir zéro à plusieurs sessions. Une session peut être libre (task_id NULL).
La suppression d'une tâche conserve l'historique grâce à `ON DELETE SET NULL`.
Les dates sont stockées au format ISO, par exemple 2026-12-18. Chaque connexion active les clés étrangères.

**JDBC** : `DriverManager.getConnection`, `Connection`, `PreparedStatement`, `ResultSet`, méthodes `executeUpdate()` et `executeQuery()`, try-with-resources. Pas d'ORM.

## 5. Les notions du cours utilisées

| Notion | Classes / méthodes | Rôle |
|---|---|---|
| JDBC | Database, JdbcTaskDao, JdbcSessionDao | CRUD, requêtes paramétrées, relation SQL |
| Interface générique | CrudDao<T> | Contrat CRUD réutilisable |
| Interfaces DAO | TaskDao, SessionDao, UserDao, WeeklyGoalDao | Séparer le contrat de l'implémentation |
| Interface callback | ReminderListener, FocusTimer.Listener | Transmettre le résultat des threads |
| Exceptions | StudyException, ValidationException, DataAccessException, NotFoundException, AuthenticationException | Erreurs métier/SQL contrôlées |
| try/catch / throw / throws | StudyService, DAO, TaskDialog | Validation, propagation, affichage de messages |
| Thread | ReminderThread extends Thread | Surveillance en arrière-plan |
| Runnable | FocusTimer implements Runnable | Compte à rebours en arrière-plan |
| Synchronisation | synchronized, wait, notifyAll | État du minuteur partagé sans accès concurrent non protégé |
| Interruption | interrupt() / InterruptedException | Arrêt des workers lors de la fermeture |
| SwingWorker | AuthFrame | Exécuter le calcul PBKDF2 et la connexion JDBC hors de l’interface |
| Hachage | PasswordHasher | Vérifier une empreinte avec PBKDF2-HMAC-SHA256, sel aléatoire et 600 000 itérations |
| EDT Swing | SwingUtilities.invokeLater | Mettre à jour l'interface graphique sur son thread |
| Collections / enum / records | Liste de tâches, statut, priorité, modèles | Données typées, tri et filtrage |

Les modèles Java sont des `record` (classes immuables avec accesseurs, par exemple `task.title()`), disponibles depuis Java 16.

## 6. Algorithme de planning

Il s'agit d'une **heuristique déterministe**, pas d'un modèle IA entraîné.

Score = poids de priorité + urgence.
- Priorité : basse = 10, normale = 25, haute = 40.
- Urgence : retard = 100, aujourd'hui = 70, demain = 50, dans 2–3 jours = 30, dans 4–7 jours = 15, plus tard = 0.

1. Exclure toutes les tâches terminées.
2. Trier par score décroissant ; en cas d'égalité : échéance croissante, puis identifiant.
3. Pour chaque tâche, allouer `min(durée estimée, temps disponible restant)`.
4. Continuer jusqu'à épuisement du budget ou de la liste.

Exemple : Java, priorité haute, aujourd'hui, 60 minutes → score 110.
MongoDB, priorité basse, dans 6 jours, 40 minutes → score 25.
Avec 75 minutes disponibles : Java 60 min, MongoDB 15 min (partiel).

Le planning est une suggestion calculée à la demande. Il ne modifie pas la durée estimée en base et ne termine pas automatiquement une tâche.

## 7. Objectif hebdomadaire : formule

- Temps réalisé = somme des minutes des sessions terminées pendant la semaine (lundi–dimanche).
- Progression = temps réalisé / objectif × 100 (arrondie ; peut dépasser 100 %).
- Temps restant = max(0, objectif − temps réalisé).
- Le seuil atteint est vrai lorsque le temps réalisé est supérieur ou égal à l'objectif.
- Les objectifs sont enregistrés par semaine et par utilisateur : changer la cible met à jour la ligne existante sans doublon.

Exemple : objectif 5 h (300 min), 3 sessions de 60 min achevées → 180 min réalisées, 60 %, 120 min restantes. Le passage à la semaine suivante conserve les anciennes cibles dans l'historique.

## 8. Tester et démontrer

- Exécuter `Tester_StudyMind.bat` (JDK requis) ou lancer `SmokeTest.main` dans IntelliJ, avec le classpath du projet. Le test utilise une base temporaire, jamais la base personnelle.
- Les tests couvrent inscription, login, e-mail unique, refus de mot de passe incorrect, hachage avec sel, isolation entre deux comptes, objectifs, migration V1, CRUD, clés générées, valeurs contenant une apostrophe, validation, tâche inexistante, planning partiel, exclusion des tâches terminées, thread de rappel, pause/reprise/réinitialisation du minuteur, session abandonnée, sauvegarde de session, clé étrangère et persistance.

Scénario de soutenance :
0. Créer deux comptes, tenter un mot de passe incorrect puis se connecter au premier.
1. Charger l'exemple, ouvrir une nouvelle tâche et tester un titre vide (ValidationException).
2. Ajouter une tâche valide puis la modifier et filtrer la liste.
3. Générer un planning de 75 minutes et expliquer le score.
4. Démarrer une session d'une minute, la mettre en pause puis la reprendre. Pendant le décompte, naviguer vers les tâches pour démontrer que l'interface reste disponible.
5. Attendre la fin, observer l'historique puis marquer la tâche comme terminée.
6. Dans Mes objectifs, définir une cible de 5 minutes, terminer une session de 1 minute et vérifier que la progression augmente de 20 points si l’objectif est de 5 minutes.
7. Se déconnecter, se connecter au deuxième compte et vérifier que les tâches/objectifs du premier ne sont pas visibles. Revenir sur le premier compte pour retrouver ses données.
8. Fermer et relancer pour montrer la persistance SQLite.

Voir aussi GUIDE_SOUTENANCE.md.

## 9. Limites et décisions

- SQLite et Swing ont été choisis pour une application locale et simple à installer, sans serveur de base de données.
- Plusieurs comptes locaux sont possibles, mais un seul est connecté par fenêtre. Pas de compte en ligne, de vérification e-mail, de récupération de mot de passe, de partage ou de notification lorsque le programme est fermé.
- L’authentification contrôle l’accès dans l’application. Le fichier SQLite n’est pas chiffré : un utilisateur disposant d’un accès direct au fichier peut lire les données de révision. Les mots de passe sont hachés, pas stockés en clair.
- Le temps restant de l’objectif se met à jour automatiquement ; la durée estimée de chaque tâche ne diminue pas automatiquement. Pas de synchronisation cloud.
- Le code est prévu pour Java 17+. Les classes distribuées ont été compilées en bytecode Java 17 avec l'environnement Java 21. Les tests métier et JDBC ont été exécutés dans cet environnement ; l'affichage complet sous Windows doit être vérifié à l'ouverture dans IntelliJ.
- Les bibliothèques fournies sont SQLite JDBC 3.46.1.0 (Xerial) et SLF4J 1.7.36 ; les licences sont incluses dans les JAR.
