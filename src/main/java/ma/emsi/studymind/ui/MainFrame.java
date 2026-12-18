package ma.emsi.studymind.ui;

import ma.emsi.studymind.exception.*;
import ma.emsi.studymind.model.*;
import ma.emsi.studymind.service.*;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.*;

public final class MainFrame extends JFrame {
    private static final String DASH="dashboard", TASKS="tasks", PLAN="plan", FOCUS="focus", GOALS="goals";
    private final StudyService service;
    private final User user;
    private final Runnable onLogout;
    private final GoalsPanel goalsPanel;
    private final PlannerService planner = new PlannerService();
    private final CardLayout cards = new CardLayout();
    private final JPanel pages = Theme.transparent(cards);
    private final Map<String,JButton> nav = new LinkedHashMap<>();
    private final JLabel pageTitle = Theme.title("Tableau de bord");
    private final JLabel pageSubtitle = Theme.muted("");
    private final JLabel status = Theme.muted("Base de données connectée");
    private final JButton reminders = Theme.button("Rappels (0)", false);
    private final LinkedHashMap<String,Task> alertTasks = new LinkedHashMap<>();
    private List<Task> tasks = List.of();
    private List<StudySession> sessions = List.of();

    private final JLabel taskCount = metricValue();
    private final JLabel doneCount = metricValue();
    private final JLabel urgentCount = metricValue();
    private final JLabel minutesCount = metricValue();
    private final JLabel completionLabel = Theme.muted("0 % terminées");
    private final JProgressBar completion = new JProgressBar(0,100);
    private final JLabel upcomingLabel = Theme.muted("Aucune tâche à venir.");
    private final TaskTableModel upcomingModel = new TaskTableModel();
    private final WeeklyChart weeklyChart = new WeeklyChart();
    private final JButton seed = Theme.button("Charger un exemple", false);
    private final JTextField search = new JTextField(20);
    private final JComboBox<String> filter = new JComboBox<>(new String[]{"Tous les statuts","À faire","En cours","Terminée"});
    private final TaskTableModel tasksModel = new TaskTableModel();
    private final JTable taskTable = new JTable(tasksModel);
    private final JLabel taskListLabel = Theme.muted("0 tâche");

    private final JSpinner budget = new JSpinner(new SpinnerNumberModel(120,1,720,15));
    private final DefaultTableModel planModel = readOnlyModel("Ordre","Tâche","Matière","Temps","Échéance","Score","Allocation");
    private final JTable planTable = new JTable(planModel);
    private List<PlanItem> planItems = List.of();
    private final JLabel planSummary = Theme.muted("Choisis ton temps disponible, puis génère un planning.");

    private final JComboBox<Object> focusTask = new JComboBox<>();
    private final JSpinner focusMinutes = new JSpinner(new SpinnerNumberModel(25,1,120,5));
    private final TimerDial dial = new TimerDial();
    private final JButton start = Theme.button("Démarrer", true);
    private final JButton pause = Theme.button("Pause", false);
    private final JButton reset = Theme.button("Réinitialiser", false);
    private final JLabel focusInfo = Theme.muted("Une session terminée est enregistrée dans l'historique.");
    private final DefaultTableModel historyModel = readOnlyModel("Session","Durée","Terminée le");
    private final FocusTimer timer;
    private final ReminderThread reminderThread;
    private long focusGeneration, savedGeneration=-1;
    private int totalSeconds = 1500;
    private Long activeTaskId;
    private String activeTitle = "Session libre";

    public MainFrame(StudyService service, GoalService goals, User user, Runnable onLogout) {
        super("StudyMind • Smart Study Planner");
        this.service=service; this.user=user; this.onLogout=onLogout;
        this.goalsPanel = new GoalsPanel(goals, status::setText);
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        setMinimumSize(new Dimension(1000,730)); setSize(1220,820);
        setLocationRelativeTo(null);

        JPanel root = new JPanel(new BorderLayout()); root.setBackground(Theme.BG);
        root.add(sidebar(),BorderLayout.WEST);
        JPanel main = new JPanel(new BorderLayout(0,16)); main.setOpaque(false); main.setBorder(new EmptyBorder(22,26,14,26));
        main.add(header(),BorderLayout.NORTH);
        pages.add(dashboard(),DASH); pages.add(taskPage(),TASKS);
        pages.add(plannerPage(),PLAN); pages.add(focusPage(),FOCUS); pages.add(goalsPanel,GOALS);
        main.add(pages,BorderLayout.CENTER);
        JPanel foot=Theme.transparent(new BorderLayout()); foot.add(status,BorderLayout.CENTER);
        foot.add(Theme.muted("StudyMind"),BorderLayout.EAST); main.add(foot,BorderLayout.SOUTH);
        root.add(main,BorderLayout.CENTER); setContentPane(root);

        timer=new FocusTimer(snapshot -> SwingUtilities.invokeLater(() -> {
            if (isDisplayable()) onFocusSnapshot(snapshot);
        }));
        reminderThread = new ReminderThread(service, new ReminderListener() {
            @Override public void onReminder(List<Task> found) {
                SwingUtilities.invokeLater(() -> {
                    if (!isDisplayable()) return;
                    for (Task t: found) alertTasks.put(t.id()+":"+t.dueDate(),t);
                    updateReminderButton();
                    status.setText(found.size()+" échéance(s) urgente(s). Consulte les rappels.");
                });
            }
            @Override public void onError(String message) {
                SwingUtilities.invokeLater(() -> { if(isDisplayable()) status.setText("Rappels : "+message); });
            }
        }, 15_000L);
        addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent e) { closeApp(); }
        });

        refreshData();
        navigate(DASH);
        reminderThread.start();
    }

    private static DefaultTableModel readOnlyModel(String... columns) {
        return new DefaultTableModel(columns,0) { @Override public boolean isCellEditable(int row,int col) { return false; } };
    }
    private static JLabel metricValue() { return Theme.label("0", 30, Font.BOLD, Theme.INK); }

    private JPanel sidebar() {
        JPanel side=new JPanel(new BorderLayout()); side.setBackground(Theme.NAV);
        side.setPreferredSize(new Dimension(207,0)); side.setBorder(new EmptyBorder(28,15,20,15));
        JPanel brand=Theme.vertical();
        JLabel logo=Theme.label("StudyMind",24,Font.BOLD,Color.WHITE);
        JLabel desc=Theme.label("Smart Study Planner",11,Font.PLAIN,new Color(166,194,191));
        Theme.addVertical(brand,logo,4); Theme.addVertical(brand,desc,36);
        JPanel menu=Theme.vertical();
        addNav(menu,DASH,"Tableau de bord"); addNav(menu,TASKS,"Mes tâches");
        addNav(menu,PLAN,"Planning intelligent"); addNav(menu,FOCUS,"Mode concentration"); addNav(menu,GOALS,"Mes objectifs");
        Theme.addVertical(brand,menu,0);
        side.add(brand,BorderLayout.NORTH);
        JPanel bottom=Theme.vertical();
        Theme.addVertical(bottom,Theme.label("ESPACE DE TRAVAIL",10,Font.BOLD,new Color(140,178,172)),5);
        JLabel person=Theme.label(user.name().length()>19?user.name().substring(0,17)+"…":user.name(),15,Font.BOLD,Color.WHITE);
        person.setToolTipText(user.email()); Theme.addVertical(bottom,person,10);
        JButton logout=Theme.button("Se déconnecter",false); logout.setMaximumSize(new Dimension(Integer.MAX_VALUE,39));
        logout.addActionListener(e -> logout()); Theme.addVertical(bottom,logout,0);
        side.add(bottom,BorderLayout.SOUTH);
        return side;
    }
    private void addNav(JPanel menu,String key,String title) {
        JButton b=new JButton(title);
        b.setHorizontalAlignment(SwingConstants.LEFT); b.setForeground(new Color(207,228,224)); b.setBackground(Theme.NAV);
        b.setFont(Theme.font(13,Font.BOLD)); b.setFocusPainted(false); b.setOpaque(true); b.setBorder(new EmptyBorder(13,12,13,10));
        b.setMaximumSize(new Dimension(Integer.MAX_VALUE,44)); b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.addActionListener(e -> navigate(key)); nav.put(key,b);
        Theme.addVertical(menu,b,5);
    }
    private JPanel header() {
        JPanel p=Theme.transparent(new BorderLayout(10,0)); JPanel text=Theme.vertical();
        Theme.addVertical(text,pageTitle,5); Theme.addVertical(text,pageSubtitle,0);
        p.add(text,BorderLayout.CENTER);
        JPanel right=Theme.transparent(new FlowLayout(FlowLayout.RIGHT,8,0));
        reminders.addActionListener(e -> showReminders()); right.add(reminders);
        JButton fresh=Theme.button("+ Nouvelle tâche",true); fresh.addActionListener(e -> editTask(null)); right.add(fresh);
        p.add(right,BorderLayout.EAST); return p;
    }
    private void navigate(String key) {
        String[] labels=switch(key) {
            case TASKS -> new String[]{"Mes tâches","Organise tes matières, révisions et échéances."};
            case PLAN -> new String[]{"Planning intelligent","Répartis ton temps selon l'urgence et la priorité."};
            case FOCUS -> new String[]{"Mode concentration","Une session à la fois, sans interruption."};
            case GOALS -> new String[]{"Mes objectifs","Fixe un objectif hebdomadaire et suis ta progression."};
            default -> new String[]{"Tableau de bord",LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE d MMMM yyyy",Locale.FRENCH))};
        };
        pageTitle.setText(labels[0]);pageSubtitle.setText(labels[1]); cards.show(pages,key);
        if (GOALS.equals(key)) {
            try { goalsPanel.refresh(sessions); } catch (StudyException ex) { showError(ex); }
        }
        nav.forEach((k,b) -> { b.setBackground(k.equals(key)?Theme.NAV_ACTIVE:Theme.NAV);b.setForeground(k.equals(key)?Color.WHITE:new Color(207,228,224)); });
    }
    private JPanel metric(String name,JLabel value,String detail) {
        JPanel p=Theme.card(new BorderLayout(0,7)); p.add(Theme.muted(name),BorderLayout.NORTH);
        p.add(value,BorderLayout.CENTER);p.add(Theme.muted(detail),BorderLayout.SOUTH);return p;
    }

    private JPanel dashboard() {
        JPanel panel=Theme.transparent(new BorderLayout(0,15));
        JPanel top=Theme.transparent(new BorderLayout(0,14));
        JPanel metrics=Theme.transparent(new GridLayout(1,4,12,0));
        metrics.add(metric("Tâches actives",taskCount,"À faire / en cours"));
        metrics.add(metric("Terminées",doneCount,"Toutes les matières"));
        metrics.add(metric("Échéances urgentes",urgentCount,"Aujourd'hui et demain"));
        metrics.add(metric("Temps d'étude",minutesCount,"7 derniers jours"));
        top.add(metrics,BorderLayout.NORTH);

        JPanel analytics=Theme.transparent(new GridLayout(1,2,12,0));
        JPanel chart=Theme.card(new BorderLayout(0,6));
        chart.add(Theme.label("Activité des 7 derniers jours",15,Font.BOLD,Theme.INK),BorderLayout.NORTH);
        chart.add(weeklyChart,BorderLayout.CENTER);
        JPanel progress=Theme.card(new BorderLayout(0,13));
        progress.add(Theme.label("Progression globale",15,Font.BOLD,Theme.INK),BorderLayout.NORTH);
        JPanel center=Theme.vertical(); JLabel label=Theme.label("Avancement des tâches",14,Font.PLAIN,Theme.INK);
        Theme.addVertical(center,label,12);
        completion.setForeground(Theme.ACCENT);completion.setBackground(Theme.LIGHT);completion.setBorderPainted(false);
        completion.setStringPainted(true);completion.setFont(Theme.font(12,Font.BOLD));
        completion.setMaximumSize(new Dimension(Integer.MAX_VALUE,23));
        Theme.addVertical(center,completion,12); Theme.addVertical(center,completionLabel,0);
        progress.add(center,BorderLayout.CENTER);
        JButton action=Theme.button("Générer mon planning",true);action.addActionListener(e -> navigate(PLAN));
        progress.add(action,BorderLayout.SOUTH);
        analytics.add(chart);analytics.add(progress); top.add(analytics,BorderLayout.CENTER);
        panel.add(top,BorderLayout.NORTH);
        JPanel upcoming=Theme.card(new BorderLayout(0,10));
        JPanel row=Theme.transparent(new BorderLayout());
        JPanel headings=Theme.vertical();
        Theme.addVertical(headings,Theme.label("Prochaines échéances",16,Font.BOLD,Theme.INK),3);
        Theme.addVertical(headings,upcomingLabel,0);row.add(headings,BorderLayout.CENTER);
        JPanel actions=Theme.transparent(new FlowLayout(FlowLayout.RIGHT,5,0));
        seed.addActionListener(e -> seedData());actions.add(seed);
        JButton more=Theme.button("Toutes les tâches",false);more.addActionListener(e -> navigate(TASKS));actions.add(more);row.add(actions,BorderLayout.EAST);
        upcoming.add(row,BorderLayout.NORTH);
        JTable t=new JTable(upcomingModel);Theme.styleTable(t); setTaskWidths(t);
        JScrollPane scroll=Theme.scroll(t); scroll.setPreferredSize(new Dimension(700,190));
        upcoming.add(scroll,BorderLayout.CENTER);panel.add(upcoming,BorderLayout.CENTER);
        return panel;
    }
    private JPanel taskPage() {
        JPanel panel=Theme.card(new BorderLayout(0,16));
        JPanel tools=Theme.transparent(new BorderLayout(12,6));
        JPanel left=Theme.transparent(new FlowLayout(FlowLayout.LEFT,8,0));
        left.add(Theme.muted("Rechercher")); left.add(search);left.add(filter);tools.add(left,BorderLayout.CENTER);
        tools.add(taskListLabel,BorderLayout.EAST);
        panel.add(tools,BorderLayout.NORTH);
        Theme.styleTable(taskTable);setTaskWidths(taskTable);
        panel.add(Theme.scroll(taskTable),BorderLayout.CENTER);
        JPanel buttons=Theme.transparent(new FlowLayout(FlowLayout.LEFT,8,0));
        JButton update=Theme.button("Modifier",false), done=Theme.button("Marquer terminée",true),
                remove=Theme.button("Supprimer",false), focus=Theme.button("Étudier",false);
        update.addActionListener(e -> { Task t=selectedTask();if(t!=null)editTask(t); });
        done.addActionListener(e -> { Task t=selectedTask();if(t!=null) runAction(() -> service.markDone(t.id()),"Tâche terminée."); });
        remove.addActionListener(e -> { Task t=selectedTask();if(t!=null && JOptionPane.showConfirmDialog(this,"Supprimer « "+t.title()+" » ?","Confirmation",JOptionPane.YES_NO_OPTION)==JOptionPane.YES_OPTION) runAction(() -> service.delete(t.id()),"Tâche supprimée."); });
        focus.addActionListener(e -> {Task t=selectedTask();if(t!=null) selectFocus(t,Math.min(25,t.estimatedMinutes()));});
        buttons.add(update);buttons.add(done);buttons.add(remove);buttons.add(focus);
        panel.add(buttons,BorderLayout.SOUTH);
        search.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e){applyFilter();} public void removeUpdate(DocumentEvent e){applyFilter();} public void changedUpdate(DocumentEvent e){applyFilter();}
        });
        filter.addActionListener(e -> applyFilter());
        taskTable.addMouseListener(new MouseAdapter(){@Override public void mouseClicked(MouseEvent e){if(e.getClickCount()==2 && taskTable.rowAtPoint(e.getPoint())>=0)editTask(tasksModel.at(taskTable.convertRowIndexToModel(taskTable.rowAtPoint(e.getPoint()))));}});
        return panel;
    }
    private static void setTaskWidths(JTable table) {
        int[] widths={230,140,94,75,78,95};
        for(int i=0;i<widths.length;i++)table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
    }
    private JPanel plannerPage() {
        JPanel panel=Theme.transparent(new BorderLayout(0,14));
        JPanel config=Theme.card(new BorderLayout(0,12));
        config.add(Theme.label("Temps disponible aujourd'hui",16,Font.BOLD,Theme.INK),BorderLayout.NORTH);
        JPanel input=Theme.transparent(new FlowLayout(FlowLayout.LEFT,12,0));
        input.add(budget);input.add(Theme.muted("minutes"));
        JButton generate=Theme.button("Générer le planning",true);generate.addActionListener(e -> generatePlan());input.add(generate);
        config.add(input,BorderLayout.CENTER);config.add(Theme.muted("Score = priorité (10–40) + urgence de l'échéance (0–100)."),BorderLayout.SOUTH);
        panel.add(config,BorderLayout.NORTH);
        JPanel result=Theme.card(new BorderLayout(0,13)); JPanel header=Theme.vertical();
        Theme.addVertical(header,Theme.label("Ordre de révision recommandé",16,Font.BOLD,Theme.INK),6);
        Theme.addVertical(header,planSummary,0);result.add(header,BorderLayout.NORTH);
        Theme.styleTable(planTable);int[] w={45,210,110,70,95,48,120};
        for(int i=0;i<w.length;i++)planTable.getColumnModel().getColumn(i).setPreferredWidth(w[i]);
        result.add(Theme.scroll(planTable),BorderLayout.CENTER);
        JButton focus=Theme.button("Étudier le bloc sélectionné",true);
        focus.addActionListener(e -> {
            int row=planTable.getSelectedRow();if(row<0){info("Sélectionne un bloc du planning.");return;}
            PlanItem item=planItems.get(planTable.convertRowIndexToModel(row));
            selectFocus(item.task(),Math.min(120,item.minutes()));
        });
        JPanel foot=Theme.transparent(new FlowLayout(FlowLayout.LEFT,0,0));foot.add(focus);result.add(foot,BorderLayout.SOUTH);
        panel.add(result,BorderLayout.CENTER);return panel;
    }
    private JPanel focusPage() {
        JPanel panel=Theme.transparent(new GridLayout(1,2,14,0));
        JPanel timeCard=Theme.card(new BorderLayout(0,12));
        JPanel config=Theme.vertical();
        Theme.addVertical(config,Theme.label("Minuteur Pomodoro",16,Font.BOLD,Theme.INK),15);
        Theme.addVertical(config,Theme.muted("Tâche associée"),5);
        focusTask.setMaximumSize(new Dimension(Integer.MAX_VALUE,32));
        Theme.addVertical(config,focusTask,12);
        JPanel duration=Theme.transparent(new FlowLayout(FlowLayout.LEFT,6,0));
        duration.add(Theme.muted("Durée (min)"));duration.add(focusMinutes);
        Theme.addVertical(config,duration,0);timeCard.add(config,BorderLayout.NORTH);
        timeCard.add(dial,BorderLayout.CENTER);
        JPanel bottom=Theme.vertical();
        JPanel actions=Theme.transparent(new FlowLayout(FlowLayout.CENTER,6,0));
        actions.add(start);actions.add(pause);actions.add(reset);Theme.addVertical(bottom,actions,10);
        focusInfo.setFont(Theme.font(11,Font.PLAIN));Theme.addVertical(bottom,focusInfo,0);
        timeCard.add(bottom,BorderLayout.SOUTH);
        pause.setEnabled(false);reset.setEnabled(false);
        focusMinutes.addChangeListener(e -> {
            if(timer==null || timer.snapshot().state()==FocusTimer.State.IDLE) {
                int sec=(Integer)focusMinutes.getValue()*60;dial.setTime(sec,sec,"Prêt");
            }
        });
        start.addActionListener(e -> startFocus());pause.addActionListener(e -> {
            if(timer.snapshot().state()==FocusTimer.State.RUNNING) timer.pause();else timer.resume();
            onFocusSnapshot(timer.snapshot());
        });
        reset.addActionListener(e -> resetFocus(true));
        JPanel history=Theme.card(new BorderLayout(0,12));
        JPanel heading=Theme.vertical();
        Theme.addVertical(heading,Theme.label("Historique des sessions",16,Font.BOLD,Theme.INK),5);
        Theme.addVertical(heading,Theme.muted("Seules les sessions terminées sont comptabilisées."),0);
        history.add(heading,BorderLayout.NORTH);
        JTable table=new JTable(historyModel);Theme.styleTable(table);
        table.getColumnModel().getColumn(0).setPreferredWidth(200);
        table.getColumnModel().getColumn(1).setPreferredWidth(60);
        table.getColumnModel().getColumn(2).setPreferredWidth(130);
        history.add(Theme.scroll(table),BorderLayout.CENTER);
        panel.add(timeCard);panel.add(history);return panel;
    }
    private void refreshData() {
        try {
            List<Task> previousTasks=tasks;
            tasks=service.allTasks();sessions=service.allSessions();
            LocalDate today=LocalDate.now();
            long active=tasks.stream().filter(Task::isPending).count();
            long done=tasks.size()-active;
            long urgent=tasks.stream().filter(Task::isPending).filter(t -> !t.dueDate().isAfter(today.plusDays(1))).count();
            int studied=sessions.stream().filter(s -> !s.endedAt().toLocalDate().isBefore(today.minusDays(6)) && !s.endedAt().toLocalDate().isAfter(today)).mapToInt(StudySession::minutes).sum();
            taskCount.setText(""+active);doneCount.setText(""+done);urgentCount.setText(""+urgent);minutesCount.setText(studied+" min");
            int pct=tasks.isEmpty()?0:(int)Math.round(done*100.0/tasks.size());
            completion.setValue(pct);completionLabel.setText(done+" / "+tasks.size()+" tâches terminées");
            List<Task> upcoming=tasks.stream().filter(Task::isPending).sorted(Comparator.comparing(Task::dueDate).thenComparing(Comparator.comparingInt((Task t)->t.priority().weight()).reversed())).limit(6).toList();
            upcomingModel.setTasks(upcoming);upcomingLabel.setText(upcoming.isEmpty()?"Aucune tâche active. Ajoute ta première révision.":active+" tâche(s) non terminée(s)");
            seed.setEnabled(tasks.isEmpty());
            weeklyChart.setSessions(sessions);applyFilter();refreshFocusChoices();refreshHistory();
            goalsPanel.refresh(sessions);
            alertTasks.entrySet().removeIf(entry -> tasks.stream().noneMatch(t->t.id()==entry.getValue().id() && t.isPending() && t.dueDate().equals(entry.getValue().dueDate())));
            // Le bouton affiche toutes les échéances urgentes, y compris celles chargées au démarrage.
            for(Task t:tasks) if(t.isPending() && !t.dueDate().isAfter(today.plusDays(1))) alertTasks.put(t.id()+":"+t.dueDate(),t);
            updateReminderButton();
            if(!planItems.isEmpty() && !previousTasks.equals(tasks)) { planItems=List.of();planModel.setRowCount(0);planSummary.setText("Données actualisées. Génère de nouveau le planning."); }
        } catch (StudyException ex) { showError(ex); }
    }
    private void updateReminderButton(){reminders.setText("Rappels ("+alertTasks.size()+")");}
    private void showReminders(){
        if(alertTasks.isEmpty()){info("Aucune échéance urgente.");return;}
        StringBuilder text=new StringBuilder("Échéances d'aujourd'hui, de demain ou dépassées :\n\n");
        alertTasks.values().stream().sorted(Comparator.comparing(Task::dueDate)).forEach(t->text.append("• ").append(t.title()).append(" — ").append(t.subject()).append(" — ").append(t.dueDate()).append("\n"));
        JTextArea area=new JTextArea(text.toString(),Math.min(14,4+alertTasks.size()),45);area.setEditable(false);area.setLineWrap(true);area.setWrapStyleWord(true);area.setCaretPosition(0);
        JOptionPane.showMessageDialog(this,Theme.scroll(area),"Rappels de révision",JOptionPane.INFORMATION_MESSAGE);
    }
    private void applyFilter() {
        String query=search.getText().strip().toLowerCase(Locale.ROOT);
        String selected=String.valueOf(filter.getSelectedItem());
        List<Task> filtered=tasks.stream().filter(t -> (t.title()+" "+t.subject()).toLowerCase(Locale.ROOT).contains(query))
                .filter(t -> selected.equals("Tous les statuts") || t.status().toString().equals(selected)).toList();
        tasksModel.setTasks(filtered);taskListLabel.setText(filtered.size()+" tâche(s)");
    }
    private Task selectedTask() {
        int row=taskTable.getSelectedRow();if(row<0){info("Sélectionne d'abord une tâche.");return null;}
        return tasksModel.at(taskTable.convertRowIndexToModel(row));
    }
    private void editTask(Task existing) {
        TaskDialog dialog=new TaskDialog(this,service,existing);dialog.setVisible(true);
        if(dialog.wasSaved()){refreshData();navigate(TASKS);status.setText(existing==null?"Tâche ajoutée.":"Tâche modifiée.");}
    }
    @FunctionalInterface private interface Action { void run() throws StudyException; }
    private void runAction(Action action,String success) {
        try {action.run();refreshData();status.setText(success);}catch(StudyException ex){showError(ex);}
    }
    private void seedData() {
        if(!tasks.isEmpty())return;
        LocalDate today=LocalDate.now();
        runAction(() -> {
            service.add(new Task(0,"Réviser JDBC et les DAO","Java",today,60,Priority.HIGH,TaskStatus.TODO,"Tester le CRUD avec PreparedStatement."));
            service.add(new Task(0,"Faire les exercices d'agrégation","MongoDB",today.plusDays(1),45,Priority.HIGH,TaskStatus.IN_PROGRESS,""));
            service.add(new Task(0,"Revoir les hyperviseurs","Virtualisation",today.plusDays(4),40,Priority.MEDIUM,TaskStatus.TODO,""));
            service.add(new Task(0,"Revoir les jointures SQL","Base de données",today.minusDays(1),30,Priority.MEDIUM,TaskStatus.DONE,""));
        },"Exemple de révision chargé.");
    }
    private void generatePlan(){
        try {
            budget.commitEdit();
            int mins=(Integer)budget.getValue();
            planItems=planner.generate(service.allTasks(),mins,LocalDate.now());planModel.setRowCount(0);
            int total=0,order=1;
            for(PlanItem item:planItems){
                Task t=item.task();total+=item.minutes();
                planModel.addRow(new Object[]{order++,t.title(),t.subject(),item.minutes()+" min",t.dueDate(),item.score(),item.isPartial()?"Partielle":"Complète"});
            }
            planSummary.setText(planItems.isEmpty()?"Aucune tâche active à planifier.":total+" / "+mins+" min allouées · "+(mins-total)+" min libres · "+planItems.size()+" bloc(s)");
            status.setText("Planning généré.");
        } catch(java.text.ParseException ex){info("Saisis un nombre de minutes valide.");}
          catch(StudyException ex){showError(ex);}
    }
    private void refreshFocusChoices() {
        Object selected=focusTask.getSelectedItem();Long id=selected instanceof Task t?t.id():null;
        focusTask.removeAllItems();focusTask.addItem("Session libre");
        for(Task t:tasks) if(t.isPending()){focusTask.addItem(t);if(id!=null&&t.id()==id)focusTask.setSelectedItem(t);}
    }
    private void refreshHistory() {
        historyModel.setRowCount(0);
        for(StudySession s:sessions) historyModel.addRow(new Object[]{s.title(),s.minutes()+" min",s.endedAt().format(DateTimeFormatter.ofPattern("dd/MM HH:mm"))});
    }
    private void selectFocus(Task t,int mins){
        if(isFocusActive()){navigate(FOCUS);info("Une session est déjà en cours. Termine-la ou réinitialise-la.");return;}
        onFocusSnapshot(timer.snapshot());
        resetFocus(false);
        for(int i=0;i<focusTask.getItemCount();i++) if(focusTask.getItemAt(i) instanceof Task item && item.id()==t.id()) {focusTask.setSelectedIndex(i);break;}
        if(!t.isPending()){focusTask.setSelectedIndex(0);status.setText("Tâche terminée : session libre sélectionnée.");}
        focusMinutes.setValue(Math.max(1,mins));navigate(FOCUS);
    }
    private boolean isFocusActive(){
        FocusTimer.State state=timer.snapshot().state();return state==FocusTimer.State.RUNNING||state==FocusTimer.State.PAUSED;
    }
    private void startFocus(){
        if(isFocusActive())return;
        try {
            onFocusSnapshot(timer.snapshot());
            focusMinutes.commitEdit();int mins=(Integer)focusMinutes.getValue();
            Object selection=focusTask.getSelectedItem();activeTaskId=selection instanceof Task t?t.id():null;
            activeTitle=selection instanceof Task t?t.title():"Session libre";
            totalSeconds=mins*60;focusGeneration=timer.start(totalSeconds);
            focusInfo.setText("Session : "+(activeTitle.length()>34?activeTitle.substring(0,31)+"…":activeTitle));focusInfo.setToolTipText(activeTitle);
            onFocusSnapshot(timer.snapshot());
        } catch(java.text.ParseException ex){info("Durée invalide.");}
    }
    private void resetFocus(boolean confirm) {
        if(confirm && isFocusActive() && JOptionPane.showConfirmDialog(this,"Abandonner la session ? Elle ne sera pas enregistrée.","Réinitialiser",JOptionPane.YES_NO_OPTION)!=JOptionPane.YES_OPTION)return;
        onFocusSnapshot(timer.snapshot());
        focusGeneration=timer.reset();focusInfo.setText("Une session terminée est enregistrée dans l'historique.");focusInfo.setToolTipText(null);
        onFocusSnapshot(timer.snapshot());
    }
    private void onFocusSnapshot(FocusTimer.Snapshot snapshot) {
        if(snapshot.generation()!=focusGeneration)return;
        // Ignore un ancien état mis en file par le worker avant une interaction utilisateur.
        FocusTimer.Snapshot latest=timer.snapshot();
        if(!snapshot.equals(latest))snapshot=latest;
        if(snapshot.generation()!=focusGeneration)return;
        boolean active=snapshot.state()==FocusTimer.State.RUNNING||snapshot.state()==FocusTimer.State.PAUSED;
        start.setEnabled(!active);pause.setEnabled(active);reset.setEnabled(snapshot.state()!=FocusTimer.State.IDLE);
        focusTask.setEnabled(!active);focusMinutes.setEnabled(!active);
        pause.setText(snapshot.state()==FocusTimer.State.PAUSED?"Reprendre":"Pause");
        if(snapshot.state()==FocusTimer.State.IDLE){
            int sec=(Integer)focusMinutes.getValue()*60;dial.setTime(sec,sec,"Prêt");
        }else{
            String label=switch(snapshot.state()){case RUNNING->"Concentration";case PAUSED->"En pause";case FINISHED->"Terminé";default->"Prêt";};
            dial.setTime(snapshot.remainingSeconds(),totalSeconds,label);
        }
        if(snapshot.state()==FocusTimer.State.FINISHED && savedGeneration!=snapshot.generation()){
            savedGeneration=snapshot.generation();
            try {
                service.saveSession(activeTaskId,activeTitle,totalSeconds/60);
                focusInfo.setText("Session enregistrée. Prends une pause !");status.setText("Session de concentration terminée.");
                refreshData();Toolkit.getDefaultToolkit().beep();
            } catch(StudyException ex){focusInfo.setText("Session non enregistrée.");showError(ex);}
        }
    }
    private void closeApp() { finishSession(false); }
    private void logout() { finishSession(true); }
    private void finishSession(boolean returnToLogin) {
        if (isFocusActive() && JOptionPane.showConfirmDialog(this,
                "Une session est active. Continuer sans l'enregistrer ?",
                returnToLogin?"Déconnexion":"Quitter",JOptionPane.YES_NO_OPTION)!=JOptionPane.YES_OPTION) return;
        onFocusSnapshot(timer.snapshot());
        // L'ancien compte n'a plus de minuteur, de rappel ni de fenêtre active.
        timer.close(); reminderThread.interrupt(); dispose();
        if (returnToLogin) onLogout.run();
    }
    private void info(String message){JOptionPane.showMessageDialog(this,message,"StudyMind",JOptionPane.INFORMATION_MESSAGE);}
    private void showError(StudyException ex){status.setText(ex.getMessage());JOptionPane.showMessageDialog(this,ex.getMessage(),"Erreur",JOptionPane.ERROR_MESSAGE);}
}
