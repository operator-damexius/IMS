package com.pos.ui.panels;
import com.pos.ui.UiFactory; import com.pos.ui.UiTheme;
import javax.swing.*; import javax.swing.border.*; import java.awt.*;
// Extracted header (user/db/buttons) - wired via callbacks in PosDashboard
public class HeaderPanel extends JPanel {
    public HeaderPanel(String username, String role, String dbLabel, Runnable onZ, Runnable onBackup, Runnable onExport, Runnable onSettings, Runnable onUsers, Runnable onCleanup, Runnable onLogs, Runnable onPassword, Runnable onFullscreen){
        super(new BorderLayout()); setBackground(UiTheme.NAVY_DARK); setBorder(new EmptyBorder(10,14,10,14));
        JPanel left=new JPanel(new FlowLayout(FlowLayout.LEFT,8,0)); left.setBackground(UiTheme.NAVY_DARK); left.setOpaque(true);
        JPanel right=new JPanel(new FlowLayout(FlowLayout.RIGHT,4,0)); right.setBackground(UiTheme.NAVY_DARK); right.setOpaque(true);
        JLabel user=new JLabel(username+" ["+role+"]"); user.setFont(UiTheme.fontMain(Font.BOLD,11)); user.setForeground(new Color(255,220,120));
        user.setBorder(new CompoundBorder(new LineBorder(new Color(70,110,160),1,false), new EmptyBorder(2,6,2,6))); user.setOpaque(true); user.setBackground(new Color(30,65,110)); right.add(user);
        JLabel db=new JLabel(dbLabel); db.setFont(UiTheme.fontMain(Font.PLAIN,11)); db.setForeground(new Color(160,220,180)); right.add(db); right.add(Box.createHorizontalStrut(6));
        Dimension sz=new Dimension(112,30);
        Object[][] defs={{"Z-REPORT",onZ},{"BACKUP",onBackup},{"EXPORT CSV",onExport},{"SETTINGS",onSettings}};
        for(Object[] d:defs){ JButton b=UiFactory.createHeaderButton((String)d[0]); b.setPreferredSize(sz); b.setMinimumSize(sz); b.setMaximumSize(sz); if(d[1]!=null) b.addActionListener(e->((Runnable)d[1]).run()); right.add(b); }
        right.add(Box.createHorizontalStrut(6));
        if("ADMIN".equals(role)){
            Object[][] adm={{"USERS",onUsers},{"CLEANUP",onCleanup},{"LOGS",onLogs}};
            for(Object[] d:adm){ JButton b=UiFactory.createHeaderButton((String)d[0]); b.setPreferredSize(sz); b.setMinimumSize(sz); b.setMaximumSize(sz); if(d[1]!=null) b.addActionListener(e->((Runnable)d[1]).run()); right.add(b); }
        }
        JButton pwd=UiFactory.createHeaderButton("MY PASSWORD"); Dimension psz=new Dimension(124,30); pwd.setPreferredSize(psz); pwd.setMinimumSize(psz); pwd.setMaximumSize(psz); if(onPassword!=null) pwd.addActionListener(e->onPassword.run()); right.add(pwd);
        JButton fs=UiFactory.createHeaderButton("FULLSCREEN [F11]"); Dimension fsz=new Dimension(140,30); fs.setPreferredSize(fsz); fs.setMinimumSize(fsz); fs.setMaximumSize(fsz); if(onFullscreen!=null) fs.addActionListener(e->onFullscreen.run()); right.add(fs);
        add(left, BorderLayout.WEST); add(right, BorderLayout.EAST);
    }
}
