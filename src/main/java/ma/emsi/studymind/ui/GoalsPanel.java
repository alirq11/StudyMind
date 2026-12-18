package ma.emsi.studymind.ui;

import ma.emsi.studymind.exception.StudyException;
import ma.emsi.studymind.model.*;
import ma.emsi.studymind.service.GoalService;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.function.Consumer;

/** Objectifs hebdomadaires et progression calculés uniquement sur les sessions terminées. */
public final class GoalsPanel extends JPanel {
    private final GoalService service;
    private final Consumer<String> status;
    private final JSpinner targetHours = new JSpinner(new SpinnerNumberModel(5,0,168,1));
    private final JSpinner targetMinutes = new JSpinner(new SpinnerNumberModel(0,0,59,5));
    private final JLabel period = Theme.muted("");
    private final JLabel studied = Theme.label("0 min", 30, Font.BOLD, Theme.INK);
    private final JLabel objective = Theme.label("—", 30, Font.BOLD, Theme.INK);
    private final JLabel remaining = Theme.label("—", 30, Font.BOLD, Theme.INK);
    private final JLabel progressText = Theme.label("Définis ton objectif de la semaine.", 14, Font.BOLD, Theme.INK);
    private final JProgressBar progress = new JProgressBar(0,100);
    private final DefaultTableModel history = new DefaultTableModel(new String[]{"Semaine","Objectif","Réalisé","Progression","Statut"},0) {
        @Override public boolean isCellEditable(int row,int col) { return false; }
    };
    private List<StudySession> sessions = List.of();
    private LocalDate loadedWeek;
    private Integer loadedTarget;
    private final DateTimeFormatter fmt = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    public GoalsPanel(GoalService service, Consumer<String> status) {
        super(new BorderLayout(0,14));
        setOpaque(false); this.service=service; this.status=status;
        JPanel top = Theme.transparent(new BorderLayout(0,12));
        JPanel config = Theme.card(new BorderLayout(0,10));
        JPanel heading = Theme.vertical();
        Theme.addVertical(heading, Theme.label("Objectif de cette semaine", 16, Font.BOLD, Theme.INK), 5);
        Theme.addVertical(heading, period, 0);
        config.add(heading, BorderLayout.NORTH);
        JPanel controls = Theme.transparent(new FlowLayout(FlowLayout.LEFT,10,0));
        controls.add(targetHours); controls.add(Theme.muted("heures"));
        controls.add(targetMinutes); controls.add(Theme.muted("minutes"));
        JButton save = Theme.button("Enregistrer l'objectif",true);
        save.addActionListener(e -> save()); controls.add(save);
        config.add(controls, BorderLayout.CENTER);
        top.add(config, BorderLayout.NORTH);

        JPanel metrics = Theme.transparent(new GridLayout(1,3,12,0));
        metrics.add(metric("Temps réalisé", studied));
        metrics.add(metric("Objectif", objective));
        metrics.add(metric("Temps restant", remaining));
        top.add(metrics,BorderLayout.CENTER);
        JPanel bar = Theme.card(new BorderLayout(0,10));
        bar.add(progressText,BorderLayout.NORTH);
        progress.setStringPainted(true); progress.setForeground(Theme.ACCENT); progress.setBackground(Theme.LIGHT);
        progress.setBorderPainted(false); progress.setPreferredSize(new Dimension(0,24));
        bar.add(progress,BorderLayout.CENTER);
        bar.add(Theme.muted("La progression augmente lorsque tu termines une session Pomodoro."),BorderLayout.SOUTH);
        top.add(bar,BorderLayout.SOUTH);
        add(top,BorderLayout.NORTH);

        JPanel list = Theme.card(new BorderLayout(0,10));
        list.add(Theme.label("Historique des objectifs",16,Font.BOLD,Theme.INK),BorderLayout.NORTH);
        JTable table = new JTable(history); Theme.styleTable(table);
        table.getColumnModel().getColumn(0).setPreferredWidth(180);
        list.add(Theme.scroll(table),BorderLayout.CENTER);
        add(list,BorderLayout.CENTER);
    }

    private JPanel metric(String label,JLabel value) {
        JPanel card = Theme.card(new BorderLayout(0,7));
        card.add(Theme.muted(label),BorderLayout.NORTH); card.add(value,BorderLayout.CENTER);
        return card;
    }

    public void refresh(List<StudySession> sessions) throws StudyException {
        this.sessions = List.copyOf(sessions);
        LocalDate week = GoalService.weekStart(LocalDate.now());
        period.setText("Du " + week.format(fmt) + " au " + week.plusDays(6).format(fmt));
        List<GoalProgress> all = service.progress(sessions);
        GoalProgress current = all.stream().filter(g -> g.goal().weekStart().equals(week)).findFirst().orElse(null);
        Integer target = current == null ? null : current.goal().targetMinutes();
        if (!week.equals(loadedWeek) || !java.util.Objects.equals(target,loadedTarget)) {
            int value = target == null ? 300 : target;
            targetHours.setValue(value / 60); targetMinutes.setValue(value % 60);
            loadedWeek=week; loadedTarget=target;
        }
        studied.setText(duration(service.minutesForWeek(sessions,week)));
        if (current == null) {
            objective.setText("—"); remaining.setText("—");
            progress.setValue(0); progress.setString("Aucun objectif");
            progressText.setText("Définis ton objectif de la semaine.");
        } else {
            objective.setText(duration(current.goal().targetMinutes()));
            remaining.setText(duration(current.remainingMinutes()));
            progress.setValue(Math.min(100,current.percent())); progress.setString(current.percent()+" %");
            progressText.setText(current.reached() ? "Objectif atteint ! Bravo." : "Continue, chaque session compte.");
        }
        history.setRowCount(0);
        for (GoalProgress item:all) {
            LocalDate start = item.goal().weekStart();
            history.addRow(new Object[]{
                start.format(fmt)+" – "+start.plusDays(6).format(fmt),
                duration(item.goal().targetMinutes()), duration(item.studiedMinutes()),
                item.percent()+" %", item.reached()?"Atteint":start.equals(week)?"En cours":"Non atteint"
            });
        }
    }

    private void save() {
        try {
            targetHours.commitEdit(); targetMinutes.commitEdit();
            int value=(Integer)targetHours.getValue()*60+(Integer)targetMinutes.getValue();
            service.saveForWeek(LocalDate.now(),value);
            refresh(sessions); status.accept("Objectif hebdomadaire enregistré.");
        } catch (java.text.ParseException ex) {
            JOptionPane.showMessageDialog(this,"Durée invalide.","Objectif",JOptionPane.WARNING_MESSAGE);
        } catch (StudyException ex) {
            JOptionPane.showMessageDialog(this,ex.getMessage(),"Objectif",JOptionPane.WARNING_MESSAGE);
        }
    }
    private String duration(int minutes) {
        return minutes < 60 ? minutes+" min" : minutes/60+" h"+(minutes%60==0?"":" "+minutes%60+" min");
    }
}
