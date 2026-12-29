package com.pos.ui;

import javax.swing.*;
import javax.swing.border.*;
import java.awt.*;

public class HmiStatusPanel extends JPanel {
    private JLabel runLamp, stopLamp, faultLamp;
    private JLabel modeLabel, cycleLabel;
    private int cycles = 0;
    private String mode = "IDLE";

    public HmiStatusPanel(){
        setBackground(new Color(15, 25, 45));
        setBorder(new CompoundBorder(new LineBorder(new Color(70,110,160),1,false), new EmptyBorder(6,10,6,10)));
        setLayout(new BorderLayout(10,0));

        JPanel left = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        left.setOpaque(false);
        left.add(createLampPanel("RUN", new Color(0,200,80), runLamp = new JLabel("  RUN  ")));
        left.add(createLampPanel("STOP", new Color(220,50,50), stopLamp = new JLabel(" STOP ")));
        left.add(createLampPanel("FAULT", new Color(240,180,0), faultLamp = new JLabel(" FAULT ")));
        JPanel mid = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 2));
        mid.setOpaque(false);
        modeLabel = new JLabel("MODE: IDLE");
        modeLabel.setFont(new Font("Consolas", Font.BOLD, 11));
        modeLabel.setForeground(new Color(180,210,255));
        cycleLabel = new JLabel("CYCLES: 0");
        cycleLabel.setFont(new Font("Consolas", Font.PLAIN, 10));
        cycleLabel.setForeground(new Color(160,200,180));
        mid.add(modeLabel); mid.add(cycleLabel);
        left.add(mid);

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        right.setOpaque(false);
        right.add(createMachineButton("START", new Color(0,150,80), e -> setMode("RUN")));
        right.add(createMachineButton("STOP", new Color(180,40,40), e -> setMode("STOP")));
        right.add(createMachineButton("RESET", new Color(44,116,179), e -> { cycles=0; setMode("IDLE"); setFault(false); }));
        right.add(createMachineButton("FAULT TEST", new Color(180,140,0), e -> setFault(true)));

        add(left, BorderLayout.WEST);
        add(right, BorderLayout.EAST);
        setMode("IDLE");
    }

    private JPanel createLampPanel(String name, Color onColor, JLabel lamp){
        lamp.setFont(new Font("Consolas", Font.BOLD, 9));
        lamp.setOpaque(true);
        lamp.setBackground(new Color(40,45,55));
        lamp.setForeground(Color.DARK_GRAY);
        lamp.setBorder(new CompoundBorder(new LineBorder(new Color(60,70,85),2,false), new EmptyBorder(3,8,3,8)));
        JPanel p = new JPanel(new BorderLayout(0,2));
        p.setOpaque(false);
        JLabel n = new JLabel(name, SwingConstants.CENTER);
        n.setFont(new Font("Consolas", Font.PLAIN, 7));
        n.setForeground(new Color(140,160,180));
        p.add(n, BorderLayout.NORTH);
        p.add(lamp, BorderLayout.CENTER);
        return p;
    }

    private JButton createMachineButton(String txt, Color bg, java.awt.event.ActionListener al){
        JButton b = new JButton(txt);
        b.setFont(new Font("Consolas", Font.BOLD, 10));
        b.setBackground(bg); b.setForeground(Color.WHITE);
        b.setFocusPainted(false);
        b.setBorder(new CompoundBorder(new LineBorder(bg.darker(),1,false), new EmptyBorder(5,12,5,12)));
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        b.setOpaque(true);
        b.addActionListener(al);
        return b;
    }

    public void setMode(String m){
        mode = m;
        modeLabel.setText("MODE: " + m);
        if ("RUN".equals(m)) { setLamp(runLamp, true, new Color(0,255,90)); setLamp(stopLamp,false,null); setLamp(faultLamp,false,null); }
        else if ("STOP".equals(m)) { setLamp(runLamp,false,null); setLamp(stopLamp,true,new Color(255,60,60)); }
        else { setLamp(runLamp,false,null); setLamp(stopLamp,false,null); }
        if ("RUN".equals(m)) { cycles++; cycleLabel.setText("CYCLES: "+cycles); }
    }
    public void setFault(boolean f){
        setLamp(faultLamp, f, new Color(255,220,0));
        if(f) { modeLabel.setText("MODE: FAULT"); modeLabel.setForeground(new Color(255,220,0)); }
        else modeLabel.setForeground(new Color(180,210,255));
    }
    private void setLamp(JLabel lamp, boolean on, Color c){
        if(on){ lamp.setBackground(c); lamp.setForeground(Color.BLACK); lamp.setBorder(new CompoundBorder(new LineBorder(c.brighter(),2,false), new EmptyBorder(3,8,3,8))); }
        else { lamp.setBackground(new Color(40,45,55)); lamp.setForeground(new Color(90,95,105)); lamp.setBorder(new CompoundBorder(new LineBorder(new Color(60,70,85),2,false), new EmptyBorder(3,8,3,8))); }
    }
    public String getMode(){ return mode; }
    public int getCycles(){ return cycles; }
}
