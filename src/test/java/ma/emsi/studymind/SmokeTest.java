package ma.emsi.studymind;

import ma.emsi.studymind.dao.*;
import ma.emsi.studymind.db.Database;
import ma.emsi.studymind.exception.*;
import ma.emsi.studymind.model.*;
import ma.emsi.studymind.service.*;
import java.nio.file.*;
import java.time.*;
import java.sql.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

/** Tests d'intégration exécutables sans JUnit : aucune donnée utilisateur n'est modifiée. */
public class SmokeTest {
    private static void check(boolean ok,String message) {
        if(!ok)throw new AssertionError(message);System.out.println("OK : "+message);
    }
    public static void main(String[] args) throws Exception {
        Path tmp=Files.createTempDirectory("studymind-test-");
        try {
            Database db=new Database(tmp.resolve("test.db"));db.initialize();
            AuthService auth=new AuthService(new JdbcUserDao(db));
            char[] password="test-Password!123".toCharArray();
            User first=auth.register("Ali","Ali@example.test",password,password.clone());
            User second=auth.register("Sara","sara@example.test",password,password.clone());
            check(first.id()!=second.id() && first.email().equals("ali@example.test"),"Inscription et normalisation de l'e-mail");
            check(auth.login(" ALI@example.test ",password).equals(first),"Connexion correcte");
            try {auth.login(first.email(),"wrongpass".toCharArray());throw new AssertionError("Mot de passe incorrect accepté");}
            catch(AuthenticationException expected){check(true,"Refus du mauvais mot de passe");}
            try {auth.login("unknown@example.test",password);throw new AssertionError("Compte inconnu accepté");}
            catch(AuthenticationException expected){check(true,"Refus du compte inconnu");}
            try {auth.register("Double","ALI@example.test",password,password);throw new AssertionError("Doublon accepté");}
            catch(ValidationException expected){check(true,"E-mail unique (insensible à la casse)");}
            try {auth.register("X","invalid-email",password,password);throw new AssertionError("E-mail invalide accepté");}
            catch(ValidationException expected){check(true,"Validation de l'e-mail");}
            try {auth.register("X","x@example.test","court".toCharArray(),"court".toCharArray());throw new AssertionError("Mot de passe court accepté");}
            catch(ValidationException expected){check(true,"Validation mot de passe trop court");}
            try {auth.register("X","x@example.test",password,"different123".toCharArray());throw new AssertionError("Confirmation invalide acceptée");}
            catch(ValidationException expected){check(true,"Confirmation du mot de passe");}
            JdbcUserDao userDao=new JdbcUserDao(db);
            String firstHash=userDao.findByEmail(first.email()).orElseThrow().passwordHash();
            String secondHash=userDao.findByEmail(second.email()).orElseThrow().passwordHash();
            check(firstHash.startsWith("pbkdf2-sha256$") && !firstHash.contains(new String(password)) && !firstHash.equals(secondHash),"PBKDF2 : empreinte et sel distincts, pas de mot de passe en clair");
            Arrays.fill(password,'\0');
            StudyService service=new StudyService(new JdbcTaskDao(db,first.id()),new JdbcSessionDao(db,first.id()));
            StudyService other=new StudyService(new JdbcTaskDao(db,second.id()),new JdbcSessionDao(db,second.id()));
            LocalDate today=LocalDate.now();
            Task a=service.add(new Task(0,"Java d'aujourd'hui","Java",today,60,Priority.HIGH,TaskStatus.TODO,"JDBC"));
            Task b=service.add(new Task(0,"Regex","MongoDB",today.plusDays(6),30,Priority.LOW,TaskStatus.TODO,""));
            check(a.id()>0 && b.id()>a.id() && service.allTasks().size()==2,"INSERT JDBC et clés générées");
            check(service.get(a.id()).title().equals("Java d'aujourd'hui"),"SELECT et apostrophe via PreparedStatement");
            check(other.allTasks().isEmpty(),"Isolation : les tâches de Ali ne sont pas listées par Sara");
            try{other.get(a.id());throw new AssertionError("Lecture étrangère autorisée");}
            catch(NotFoundException expected){check(true,"Isolation : lecture par ID bloquée");}
            try{other.update(a.withStatus(TaskStatus.DONE));throw new AssertionError("Modification étrangère autorisée");}
            catch(NotFoundException expected){check(true,"Isolation : modification par ID bloquée");}
            try{other.delete(a.id());throw new AssertionError("Suppression étrangère autorisée");}
            catch(NotFoundException expected){check(true,"Isolation : suppression par ID bloquée");}
            Task privateTask=other.add(new Task(0,"Exercice privé","Oracle",today,15,Priority.MEDIUM,TaskStatus.TODO,""));
            check(service.allTasks().size()==2&&other.allTasks().size()==1,"Création : chaque compte retrouve uniquement ses tâches");
            service.update(new Task(b.id(),"Agrégation","MongoDB",b.dueDate(),40,b.priority(),TaskStatus.IN_PROGRESS,""));
            check(service.get(b.id()).estimatedMinutes()==40 && service.get(b.id()).status()==TaskStatus.IN_PROGRESS,"UPDATE JDBC");
            try {
                service.add(new Task(0," ","Java",today,20,Priority.LOW,TaskStatus.TODO,""));
                throw new AssertionError("ValidationException attendue");
            }catch(ValidationException expected){check(true,"Exception personnalisée : titre vide");}
            try {
                service.delete(9876543L);throw new AssertionError("NotFoundException attendue");
            }catch(NotFoundException expected){check(true,"Exception personnalisée : ID inexistant");}
            PlannerService planner=new PlannerService();
            List<PlanItem> plan=planner.generate(service.allTasks(),75,today);
            check(plan.size()==2 && plan.get(0).task().id()==a.id() && plan.get(0).minutes()==60 && plan.get(1).minutes()==15 && plan.get(1).isPartial(),"Planning : priorité et budget partiel");
            service.markDone(b.id());
            check(planner.generate(service.allTasks(),120,today).size()==1,"Planning exclut les tâches terminées");

            CountDownLatch alert=new CountDownLatch(1);
            ReminderThread thread=new ReminderThread(service,new ReminderListener(){
                public void onReminder(List<Task> tasks){if(tasks.stream().anyMatch(t->t.id()==a.id()))alert.countDown();}
                public void onError(String message){throw new AssertionError(message);}
            },100);
            thread.start();check(alert.await(2,TimeUnit.SECONDS),"Thread rappel détecte l'échéance urgente");
            thread.interrupt();thread.join(1000);check(!thread.isAlive(),"Arrêt propre du thread de rappel");

            CountDownLatch finished=new CountDownLatch(1);
            AtomicInteger count=new AtomicInteger();
            try(FocusTimer timer=new FocusTimer(s -> {if(s.state()==FocusTimer.State.FINISHED){count.incrementAndGet();finished.countDown();}})){
                timer.start(2);Thread.sleep(150);timer.pause();int remain=timer.snapshot().remainingSeconds();
                Thread.sleep(1100);
                check(timer.snapshot().state()==FocusTimer.State.PAUSED && timer.snapshot().remainingSeconds()==remain,"Thread Pomodoro : pause conserve la durée");
                timer.resume();check(finished.await(4,TimeUnit.SECONDS),"Thread Pomodoro : reprise et fin");
                Thread.sleep(150);check(count.get()==1,"Fin émise exactement une fois");
                timer.reset();check(timer.snapshot().state()==FocusTimer.State.IDLE,"Réinitialisation du minuteur");
                timer.start(1);timer.reset();Thread.sleep(1300);check(count.get()==1,"Annulation sans session terminée");
            }
            service.saveSession(a.id(),a.title(),25);
            check(service.allSessions().size()==1 && service.allSessions().get(0).minutes()==25,"Sauvegarde de session JDBC");
            check(other.allSessions().isEmpty(),"Isolation : l'historique de Ali n'est pas visible par Sara");
            StudySession privateSession=other.saveSession(a.id(),"Session libre",10);
            check(privateSession.taskId()==null && service.allSessions().size()==1 && other.allSessions().size()==1,"Session : association inter-compte impossible");
            GoalService goals=new GoalService(new JdbcWeeklyGoalDao(db,first.id()));
            GoalService otherGoals=new GoalService(new JdbcWeeklyGoalDao(db,second.id()));
            goals.saveForWeek(today,100);
            GoalProgress gp=goals.progress(service.allSessions()).get(0);
            check(gp.studiedMinutes()==25&&gp.percent()==25&&gp.remainingMinutes()==75,"Objectif : calcul des minutes, pourcentage et reste");
            check(otherGoals.progress(other.allSessions()).isEmpty(),"Isolation des objectifs");
            goals.saveForWeek(today,20);
            gp=goals.progress(service.allSessions()).get(0);
            check(gp.reached()&&gp.remainingMinutes()==0&&gp.percent()==125&&goals.progress(service.allSessions()).size()==1,"Objectif modifiable sans doublon, dépassement autorisé");
            goals.saveForWeek(today.minusWeeks(1),50);
            check(goals.progress(service.allSessions()).size()==2 && goals.progress(service.allSessions()).get(1).studiedMinutes()==0,"Les semaines de révision sont séparées");
            check(GoalService.weekStart(LocalDate.of(2026,12,20)).equals(LocalDate.of(2026,12,14)),"Période semaine : du lundi au dimanche");
            try{goals.saveForWeek(today,0);throw new AssertionError("Objectif nul accepté");}
            catch(ValidationException expected){check(true,"Validation de l'objectif");}
            service.delete(a.id());
            check(service.allTasks().size()==1 && service.allSessions().get(0).taskId()==null,"DELETE et historique conservé (ON DELETE SET NULL)");
            StudySession afterDelete=service.saveSession(a.id(),"Tâche supprimée pendant le minuteur",10);
            check(afterDelete.taskId()==null,"Retour de CREATE respecte la clé étrangère supprimée");
            check(service.allSessions().size()==2 && service.allSessions().stream().anyMatch(s->s.minutes()==10 && s.taskId()==null),"Session conservée après suppression de sa tâche");
            Database reopened=new Database(tmp.resolve("test.db"));reopened.initialize();
            StudyService persisted=new StudyService(new JdbcTaskDao(reopened,first.id()),new JdbcSessionDao(reopened,first.id()));
            check(persisted.allTasks().size()==1 && persisted.allSessions().size()==2,"Persistance après réouverture de la base");
            check(new GoalService(new JdbcWeeklyGoalDao(reopened,first.id())).progress(persisted.allSessions()).size()==2,"Persistance des objectifs");
            check(new AuthService(new JdbcUserDao(reopened)).login(first.email(),"test-Password!123".toCharArray()).id()==first.id(),"Persistance de l'authentification");

            // Migration depuis le schéma de la première version (sans table users ni user_id).
            Database legacy=new Database(tmp.resolve("legacy.db"));
            try(Connection con=legacy.connect(); Statement st=con.createStatement()){
                st.execute("CREATE TABLE tasks(id INTEGER PRIMARY KEY AUTOINCREMENT,title TEXT,subject TEXT,due_date TEXT,estimated_minutes INTEGER,priority TEXT,status TEXT,notes TEXT)");
                st.execute("CREATE TABLE study_sessions(id INTEGER PRIMARY KEY AUTOINCREMENT,task_id INTEGER REFERENCES tasks(id) ON DELETE SET NULL,title TEXT,minutes INTEGER,ended_at TEXT)");
                st.execute("INSERT INTO tasks(title,subject,due_date,estimated_minutes,priority,status,notes) VALUES('Revisions V1','Java','2026-12-18',60,'HIGH','TODO','')");
                st.execute("INSERT INTO study_sessions(task_id,title,minutes,ended_at) VALUES(1,'Session V1',25,'2026-12-18T11:00:00')");
            }
            legacy.initialize();
            AuthService migratedAuth=new AuthService(new JdbcUserDao(legacy));
            char[] p="legacyPass!123".toCharArray();
            User migrated=migratedAuth.register("Premier","first@example.test",p,p);
            User next=migratedAuth.register("Deuxième","next@example.test",p,p);
            StudyService migratedService=new StudyService(new JdbcTaskDao(legacy,migrated.id()),new JdbcSessionDao(legacy,migrated.id()));
            StudyService nextService=new StudyService(new JdbcTaskDao(legacy,next.id()),new JdbcSessionDao(legacy,next.id()));
            check(migratedService.allTasks().size()==1&&migratedService.allSessions().size()==1&&migratedService.allSessions().get(0).taskId()==1,"Migration V1 : conservation des anciennes tâches et sessions");
            check(nextService.allTasks().isEmpty()&&nextService.allSessions().isEmpty(),"Migration V1 : seul le premier compte reçoit les données");
            legacy.initialize();
            check(migratedService.allTasks().size()==1,"Migration réexécutée sans perte ni doublon");
            System.out.println("Tous les tests sont réussis.");
        } finally {
            try(var walk=Files.walk(tmp)){
                for(Path p:walk.sorted(Comparator.reverseOrder()).toList())Files.deleteIfExists(p);
            }
        }
    }
}
