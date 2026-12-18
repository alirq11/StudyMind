package ma.emsi.studymind.ui;

import javax.swing.*;
import java.awt.*;

/** Affichage du temps (le calcul du compte à rebours appartient au thread FocusTimer). */
final class TimerDial extends JPanel {
    private int seconds = 25*60, total = 25*60;
    private String state = "Prêt";
    TimerDial() { setOpaque(false); setPreferredSize(new Dimension(290, 290)); }
    void setTime(int remaining, int total, String state) {
        this.seconds=remaining; this.total=Math.max(1,total); this.state=state; repaint();
    }
    @Override protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D g=(Graphics2D)graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        int size=Math.min(getWidth(),getHeight())-24;
        if(size<10) {g.dispose();return;}
        int x=(getWidth()-size)/2,y=(getHeight()-size)/2;
        g.setStroke(new BasicStroke(13,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
        g.setColor(Theme.LIGHT); g.drawOval(x,y,size,size);
        g.setColor(Theme.ACCENT);
        if(seconds>0) g.drawArc(x,y,size,size,90,-(int)Math.round(360.0*seconds/total));
        g.setColor(Theme.INK); g.setFont(Theme.font(Math.min(52,Math.max(28,size/5)),Font.BOLD));
        String time=String.format("%02d:%02d",seconds/60,seconds%60);
        g.drawString(time,(getWidth()-g.getFontMetrics().stringWidth(time))/2,getHeight()/2+10);
        g.setColor(Theme.MUTED); g.setFont(Theme.font(14,Font.PLAIN));
        g.drawString(state,(getWidth()-g.getFontMetrics().stringWidth(state))/2,getHeight()/2+38);
        g.dispose();
    }
}
