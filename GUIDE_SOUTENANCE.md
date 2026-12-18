# StudyMind 2.0 — Guide de soutenance

## Présentation (30 secondes)

StudyMind est une application desktop de planification de révisions. L'étudiant crée un compte local, se connecte et enregistre ses tâches et leurs échéances. Le système propose un ordre de révision à partir de la priorité et de l'urgence, puis un minuteur de concentration enregistre les sessions achevées. Il peut fixer un objectif hebdomadaire et mesurer sa progression en fonction des sessions réalisées. Les données sont stockées dans SQLite via JDBC et séparées par utilisateur. L'intérêt académique est d'appliquer les interfaces, les exceptions et les threads dans un projet concret.

## 1. Pourquoi JDBC ?

JDBC permet d'échanger des données entre Java et une base SQL. Dans JdbcTaskDao.create(), on construit le SQL INSERT avec des paramètres ?, on obtient la connexion avec Database.connect(), puis on utilise PreparedStatement.setString(), setInt(), etc. executeUpdate() exécute la modification. Pour SELECT, executeQuery() fournit un ResultSet.

PreparedStatement protège la frontière entre la requête SQL et les données de saisie ; il facilite les requêtes paramétrées. Le try-with-resources ferme automatiquement les ressources JDBC.

Pourquoi une connexion par opération ? Les deux threads peuvent utiliser des opérations JDBC indépendantes sans se partager un Connection mutable.

## 2. Pourquoi une interface ?

CrudDao<T> définit les opérations create, findById, findAll, update et delete. TaskDao hérite de ce contrat pour Task. JdbcTaskDao implémente TaskDao. StudyService reçoit une interface dans son constructeur, pas la classe JdbcTaskDao : on pourrait remplacer SQLite par un autre DAO sans réécrire le service, sous réserve d'adapter le stockage.

Exemple de polymorphisme : TaskDao dao = new JdbcTaskDao(database, user.id()).

ReminderListener est une interface de callback, qui permet au thread de signaler les rappels à la vue sans dépendre directement de Swing.

## 3. Pourquoi les exceptions ?

ValidationException : l'utilisateur fournit un titre vide, une durée hors limites ou un statut manquant.
DataAccessException : une SQLException est interceptée et encapsulée avec sa cause.
NotFoundException : une modification ou suppression cible un identifiant inexistant ou appartenant à un autre compte.
AuthenticationException : l’adresse e-mail ou le mot de passe est incorrect.

Ces exceptions héritent de StudyException (elle-même héritant de Exception). Ce sont donc des exceptions contrôlées. Les méthodes déclarent throws, le service ou le DAO fait throw lorsque nécessaire, et la vue catch pour présenter une erreur claire.

Exemple : StudyService.validate() contrôle les règles métier avant la requête SQL ; TaskDialog affiche le message et reste ouvert pour corriger le formulaire.

## 4. Pourquoi les threads ?

Il y a trois rôles principaux :

- EDT (Event Dispatch Thread) de Swing : traite les boutons et l'affichage.
- ReminderThread extends Thread : vérifie périodiquement les échéances ; Thread.sleep(15000) évite une boucle infinie consommant inutilement du CPU.
- SwingWorker : l’authentification (JDBC et dérivation de mot de passe) s’exécute en arrière-plan ; done() revient sur l’EDT.
- FocusTimer implements Runnable : compte le temps en arrière-plan via un Thread dédié. System.nanoTime() mesure une durée monotone.

Thread.start() démarre une exécution indépendante ; appeler run() directement ferait exécuter la méthode par le thread appelant. La méthode synchronized (ou un bloc synchronized) protège l'état partagé entre l'EDT et le worker. wait() permet au worker d'attendre quand il est au repos ou en pause ; notifyAll() le réveille lorsqu'un contrôle change son état.

Swing n'est pas thread-safe : les callbacks passent par SwingUtilities.invokeLater() pour modifier les composants dans l'EDT. Les accès JDBC courts déclenchés par les formulaires restent synchrones ; le thread de rappels réalise ses propres consultations en arrière-plan.

À la déconnexion ou à la fermeture : timer.close() et reminderThread.interrupt() demandent l'arrêt propre. InterruptedException interrompt l'attente en cours.

## 5. Questions possibles du professeur

**Pourquoi ne pas utiliser simplement Statement ?**  
PreparedStatement sépare valeurs et texte SQL, et permet d'associer chaque variable à un paramètre typé.

**Quelle est la différence entre throw et throws ?**  
throw déclenche une exception ; throws indique dans la signature qu'une exception contrôlée peut être propagée.

**Pourquoi ne pas lancer le minuteur sur le thread de la vue ?**  
Le compte à rebours bloquerait les interactions si l'on attendait sur l'EDT.

**Pourquoi un synchronized ?**  
Le thread du minuteur et les boutons peuvent lire/modifier simultanément la durée restante et l'état. Un verrou assure une modification cohérente.

**Le score est-il de l'intelligence artificielle ?**  
Non : c'est une heuristique à règles fixes (urgences et priorités) qui produit une suggestion. Elle n'apprend pas sur des données.

**Quelle est la relation entre tâche et session ?**  
One-to-Many (une tâche, plusieurs sessions) avec clé étrangère nullable. Une tâche supprimée ne supprime pas l'historique.

**Différence entre interface et classe ?**  
Une interface décrit un contrat ; une classe fournit une implémentation et peut manipuler un état.

**Pourquoi DAO ?**  
Pour isoler le SQL de la logique métier et de l'affichage. Le même service peut utiliser une autre implémentation du contrat DAO.

## 6. Authentification et séparation des données

Inscription : AuthFrame transmet le nom, l’e-mail, le mot de passe et sa confirmation à AuthService. Le service contrôle les saisies, vérifie l’unicité de l’e-mail et appelle PasswordHasher.hash(). JdbcUserDao insère ensuite le compte en base. Le mot de passe n’est jamais enregistré en clair.

Connexion : AuthService.login() recherche le compte par e-mail via UserDao. PasswordHasher.verify() recalcule l’empreinte PBKDF2-HMAC-SHA256 avec le sel et les paramètres stockés et compare le résultat. Si le compte est absent ou le mot de passe incorrect, AuthenticationException est levée. Le User renvoyé au MainFrame ne contient ni mot de passe ni hash.

Isolation : Main instancie JdbcTaskDao, JdbcSessionDao et JdbcWeeklyGoalDao avec l’identifiant de User. Exemple de requête : SELECT * FROM tasks WHERE user_id=?. Les opérations par identifiant de tâche ajoutent aussi user_id=? pour empêcher la modification des données d’un autre compte. À la déconnexion, l’ancienne fenêtre est fermée, les threads sont arrêtés et un nouvel écran de connexion apparaît.

Le hashing est à sens unique ; il ne s’agit pas de chiffrement, et il n’y a pas de récupération de mot de passe dans cette version locale. Un accès direct au fichier SQLite reste possible hors de l’application.

## 7. Objectifs hebdomadaires

WeeklyGoalDao définit l’enregistrement et la lecture des objectifs. JdbcWeeklyGoalDao utilise une clé composée user_id + week_start. Une mise à jour de la cible courante ne crée pas de doublon. GoalService regroupe les sessions achevées par semaine de leur date de fin (lundi au dimanche). La progression est calculée : minutes réalisées / minutes visées × 100.

Exemple : objectif 300 min, sessions terminées 25 + 35 + 60 = 120 min, progression 40 %, reste 180 min.

## 8. Diagramme de classes simplifié

```mermaid
classDiagram
    Main --> AuthFrame
    AuthFrame --> AuthService
    AuthService --> UserDao
    AuthService --> PasswordHasher
    UserDao <|.. JdbcUserDao
    JdbcUserDao --> Database
    JdbcUserDao --> User
    Main --> MainFrame
    MainFrame --> GoalsPanel
    GoalsPanel --> GoalService
    GoalService --> WeeklyGoalDao
    WeeklyGoalDao <|.. JdbcWeeklyGoalDao
    JdbcWeeklyGoalDao --> Database
    JdbcWeeklyGoalDao --> WeeklyGoal
    User "1" --> "0..*" Task
    User "1" --> "0..*" StudySession
    User "1" --> "0..*" WeeklyGoal
    MainFrame --> StudyService
    MainFrame --> PlannerService
    MainFrame --> FocusTimer
    MainFrame --> ReminderThread
    StudyService --> TaskDao
    StudyService --> SessionDao
    CrudDao <|-- TaskDao
    TaskDao <|.. JdbcTaskDao
    SessionDao <|.. JdbcSessionDao
    JdbcTaskDao --> Database
    JdbcSessionDao --> Database
    JdbcTaskDao --> Task
    JdbcSessionDao --> StudySession
    Task "0..1" --> "0..*" StudySession
    PlannerService --> PlanItem
    Thread <|-- ReminderThread
    Runnable <|.. FocusTimer
    ReminderThread --> ReminderListener
    StudyException <|-- ValidationException
    StudyException <|-- NotFoundException
    StudyException <|-- DataAccessException
    StudyException <|-- AuthenticationException
```
