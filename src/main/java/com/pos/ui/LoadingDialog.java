package com.pos.ui;

import javax.swing.*;
import javax.swing.border.*;
import java.awt.*;

public class LoadingDialog extends JDialog {
    private JProgressBar bar;
    private JLabel msgLabel;
    public LoadingDialog(JFrame parent, String title, String msg){
        super(parent, title, true);
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        setSize(380, 130);
        setLocationRelativeTo(parent);
        setLayout(new BorderLayout());
        getContentPane().setBackground(Color.WHITE);
        JPanel top = new JPanel(new BorderLayout(8,0));
        top.setBackground(new Color(10,38,71));
        top.setBorder(new EmptyBorder(8,12,8,12));
        JLabel t = new JLabel(title);
        t.setFont(new Font("Consolas", Font.BOLD, 12));
        t.setForeground(Color.WHITE);
        top.add(t, BorderLayout.WEST);
        add(top, BorderLayout.NORTH);
        JPanel center = new JPanel(new BorderLayout(6,6));
        center.setBackground(Color.WHITE);
        center.setBorder(new EmptyBorder(12,14,8,14));
        msgLabel = new JLabel(msg);
        msgLabel.setFont(new Font("Consolas", Font.PLAIN, 11));
        center.add(msgLabel, BorderLayout.NORTH);
        bar = new JProgressBar();
        bar.setIndeterminate(true);
        bar.setBorder(new LineBorder(new Color(184,212,240),1,false));
        bar.setForeground(new Color(20,66,114));
        bar.setBackground(new Color(232,244,255));
        center.add(bar, BorderLayout.CENTER);
        add(center, BorderLayout.CENTER);
    }
    public void setMessage(String m){ msgLabel.setText(m); }
    public void setDeterminate(int min,int max,int val){
        bar.setIndeterminate(false);
        bar.setMinimum(min); bar.setMaximum(max); bar.setValue(val);
        bar.setStringPainted(true);
        bar.setString(val+"%");
    }
    public static void runWithProgress(JFrame parent, String title, String msg, Task task){
        LoadingDialog dlg = new LoadingDialog(parent, title, msg);
        SwingWorker<Void,Void> w = new SwingWorker<Void,Void>(){
            protected Void doInBackground() throws Exception { task.run(dlg); return null; }
            protected void done(){
                dlg.dispose();
                try{ get(); } catch(Exception e){
                    e.printStackTrace();
                    JOptionPane.showMessageDialog(parent, "Operation failed: "+e.getCause().getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
                }
            }
        };
        w.execute();
        dlg.setVisible(true);
    }
    public interface Task { void run(LoadingDialog dlg) throws Exception; }
}
