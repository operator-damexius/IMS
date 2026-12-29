package com.pos.ui.panels;
import com.pos.ui.UiTheme;
import javax.swing.*; import javax.swing.border.*; import java.awt.*;
public class FooterPanel extends JPanel {
    public FooterPanel(String username){
        super(new FlowLayout(FlowLayout.LEFT,10,0)); setBackground(UiTheme.NAVY_DARK); setBorder(new EmptyBorder(5,14,5,14));
        JLabel foot=new JLabel("I.M.S | MANUFACTURING TERMINAL | data/pos_erp.db | USER: "+username);
        foot.setFont(UiTheme.fontMain(Font.PLAIN,12)); foot.setForeground(new Color(170,200,235)); add(foot);
        JLabel hint=new JLabel("LOGS: data/logs/ | KEYS: data/logs/keylog-*.log");
        hint.setFont(UiTheme.fontMain(Font.PLAIN,11)); hint.setForeground(new Color(120,150,180)); add(hint);
    }
}
