package ma.emsi.studymind.ui;

import ma.emsi.studymind.model.StudySession;
import javax.swing.*;
import java.awt.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

/** Graphique simple, calculé à partir des sessions réellement enregistrées. */
final class WeeklyChart extends JPanel {
    private final int[] minutes = new int[7];
    private LocalDate today = LocalDate.now();
    WeeklyChart() { setOpaque(false); setPreferredSize(new Dimension(450, 160)); }
    void setSessions(List<StudySession> sessions) {
        today = LocalDate.now();
        for (int i=0; i<7; i++) {
            LocalDate day = today.minusDays(6-i);
            minutes[i] = sessions.stream().filter(s -> s.endedAt().toLocalDate().equals(day)).mapToInt(StudySession::minutes).sum();
        }
        repaint();
    }
    @Override protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D g=(Graphics2D)graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        int width=getWidth(), top=26, bottom=getHeight()-25, max=30;
        for(int v:minutes) max=Math.max(max,v);
        double slot=(width-10)/7.0;
        g.setColor(Theme.LINE); g.drawLine(5,bottom,width-5,bottom);
        for (int i=0; i<7; i++) {
            int center=(int)(5+(i+.5)*slot);
            int barWidth=Math.max(8,Math.min(32,(int)slot-10));
            int h=(int)((bottom-top)*minutes[i]/(double)max);
            g.setColor(i==6?Theme.ACCENT:new Color(159, 209, 198));
            if(h>0) g.fillRoundRect(center-barWidth/2,bottom-h,barWidth,Math.max(4,h),9,9);
            g.setFont(Theme.font(11,Font.BOLD)); g.setColor(Theme.INK);
            drawCentered(g,minutes[i] + "m",center,Math.max(12,bottom-h-6));
            g.setFont(Theme.font(11,Font.PLAIN)); g.setColor(Theme.MUTED);
            String day=today.minusDays(6-i).format(DateTimeFormatter.ofPattern("EEE", Locale.FRENCH));
            drawCentered(g,day,center,bottom+17);
        }
        g.dispose();
    }
    private static void drawCentered(Graphics2D g,String s,int center,int base) { g.drawString(s,center-g.getFontMetrics().stringWidth(s)/2,base); }
}
