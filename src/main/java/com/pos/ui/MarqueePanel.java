package com.pos.ui;

import javax.swing.*;
import javax.swing.border.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;

public class MarqueePanel extends JPanel {
    private JLabel label;
    private String fullText;
    private int xPos = 0;
    private int step = 2;
    private Timer timer;
    private int textWidth = 1000;

    public MarqueePanel(String text){
        setBackground(new Color(5, 20, 40));
        setBorder(new CompoundBorder(new MatteBorder(1,0,1,0, new Color(70,110,160)), new EmptyBorder(3,0,3,0)));
        setLayout(null);
        fullText = "   ***   " + text + "   ***   " + text + "   ***   ";
        label = new JLabel(fullText + "        " + fullText);
        label.setFont(new Font("Segoe UI", Font.BOLD, 10));
        label.setForeground(new Color(180, 255, 180));
        label.setBackground(new Color(5,20,40));
        label.setOpaque(true);
        add(label);
        // FIX: pixel-based edge-to-edge scroll - fills horizontal window size
        setPreferredSize(new Dimension(0, 22));
        setMinimumSize(new Dimension(0, 22));
        setMaximumSize(new Dimension(Integer.MAX_VALUE, 22));
        timer = new Timer(30, new ActionListener(){
            public void actionPerformed(ActionEvent e){
                int w = getWidth();
                if (w <= 0) return;
                // seamless loop: doubled text, wrap by single text width so never blank
                FontMetrics fm = label.getFontMetrics(label.getFont());
                textWidth = fm.stringWidth(fullText) + 80;
                Dimension lz = label.getPreferredSize();
                label.setSize(textWidth * 2 + w, lz.height);
                label.setLocation(xPos, 0);
                xPos -= step;
                // wrap when one full text scrolled: keeps second copy visible, no gap
                if (xPos <= -textWidth) {
                    xPos += textWidth;
                }
            }
        });
        timer.start();
        addComponentListener(new java.awt.event.ComponentAdapter(){
            public void componentResized(java.awt.event.ComponentEvent evt){
                // restart from right edge on resize so it always spans window
                xPos = getWidth();
                revalidate(); repaint();
            }
            public void componentShown(java.awt.event.ComponentEvent evt){
                xPos = getWidth();
            }
        });
    }

    public void setText(String text){
        String newFull = "   ***   " + text + "   ***   " + text + "   ***   ";
        // FIX: continuous loop - update text without resetting position (no jump/disappear)
        if (!newFull.equals(fullText)) {
            fullText = newFull;
            label.setText(fullText + "        " + fullText);
            // keep xPos continuous: only clamp into valid range, never jump to edge
            if (xPos <= -textWidth || xPos > getWidth()) {
                xPos = Math.min(xPos, getWidth());
            }
        }
    }

    public void stop(){ if(timer!=null) timer.stop(); }
    public void start(){ if(timer!=null) timer.start(); }
    private int speedMs = 120;
    public void setSpeed(int ms){
        if(ms<30) ms=30; if(ms>1000) ms=1000;
        speedMs = ms;
        // map old char-speed (120ms/char) to pixel speed: faster ms = slower pixels
        int delay = Math.max(10, ms / 4);
        timer.setDelay(delay);
        timer.setInitialDelay(delay);
    }
    public int getSpeed(){ return speedMs; }

    public static String buildTickerText(){
        StringBuilder sb = new StringBuilder();
        sb.append("I.M.S | MANUFACTURING TERMINAL | ");
        try{
            try(java.sql.Connection c=com.pos.core.DatabaseManager.connect(); java.sql.Statement st=c.createStatement()){
                try(java.sql.ResultSet rs=st.executeQuery("SELECT COUNT(*) FROM products")){ if(rs.next()) sb.append("PRODUCTS: ").append(rs.getInt(1)).append(" | "); }
                try(java.sql.ResultSet rs=st.executeQuery("SELECT COUNT(*) FROM sales_orders WHERE DATE(created_at)=DATE('now')")){ if(rs.next()) sb.append("TODAY ORDERS: ").append(rs.getInt(1)).append(" | "); }
                try(java.sql.ResultSet rs=st.executeQuery("SELECT COUNT(*) FROM work_orders WHERE status='OPEN'")){ if(rs.next()) sb.append("OPEN WO: ").append(rs.getInt(1)).append(" | "); }
                try(java.sql.ResultSet rs=st.executeQuery("SELECT p.name FROM products p LEFT JOIN (SELECT product_id, SUM(quantity_change) as s FROM stock_ledger GROUP BY product_id) sl ON sl.product_id=p.id WHERE COALESCE(s,0) <= p.reorder_level LIMIT 3")){
                    boolean first=true;
                    while(rs.next()){ if(first){ sb.append("LOW STOCK: "); first=false; } sb.append(rs.getString(1)).append(" "); }
                    if(!first) sb.append("| ");
                }
            }
        }catch(Exception e){}
        String portableRoot = com.pos.core.DatabaseManager.resolveDataDir() != null && com.pos.core.DatabaseManager.resolveDataDir().getParentFile()!=null ? com.pos.core.DatabaseManager.resolveDataDir().getParentFile().getAbsolutePath() : "portable-pos";
        sb.append("SHIFT READY | WAL MODE | PORTABLE ").append(portableRoot).append(" | F2 ADD F4 STOCKIN F12 CHECKOUT");
        return sb.toString();
    }
}
