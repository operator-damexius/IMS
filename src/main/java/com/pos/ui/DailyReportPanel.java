package com.pos.ui;

import com.pos.core.*;
import javax.swing.*;
import javax.swing.border.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.io.File;
import java.sql.*;
import java.text.SimpleDateFormat;
import java.util.Date;

public class DailyReportPanel extends JPanel {
    private static final Color NAVY_DARK = new Color(10,38,71);
    private static final Color NAVY = new Color(20,66,114);
    private static final Color LIGHT_BLUE = new Color(232,244,255);
    private static final Color BORDER_BLUE = new Color(184,212,240);
    private JTextField dateField;
    private JLabel summaryLabel;
    private DefaultTableModel model;
    private JTable table;

    public DailyReportPanel(){
        setBackground(Color.WHITE);
        setLayout(new BorderLayout(8,8));
        setBorder(new EmptyBorder(8,8,8,8));
        add(createHeader(), BorderLayout.NORTH);
        model=new DefaultTableModel(new String[]{"TIME","RECEIPT","CLIENT","TOTAL","PAYMENT"},0){ public boolean isCellEditable(int r,int c){ return false; }};
        table=new JTable(model); table.setFont(new Font("Consolas", Font.PLAIN, 10)); table.setRowHeight(22);
        table.getTableHeader().setBackground(NAVY); table.getTableHeader().setForeground(Color.WHITE); table.getTableHeader().setFont(new Font("Consolas", Font.BOLD, 10));
        JScrollPane sp=new JScrollPane(table); sp.setBorder(new LineBorder(BORDER_BLUE,1,false));
        add(sp, BorderLayout.CENTER);
        JPanel bot=new JPanel(new BorderLayout(6,6)); bot.setBackground(Color.WHITE);
        summaryLabel=new JLabel("Select date and load"); summaryLabel.setFont(new Font("Consolas", Font.BOLD, 11)); summaryLabel.setForeground(NAVY_DARK); summaryLabel.setBorder(new CompoundBorder(new LineBorder(BORDER_BLUE,1,false), new EmptyBorder(6,10,6,10))); summaryLabel.setOpaque(true); summaryLabel.setBackground(LIGHT_BLUE);
        bot.add(summaryLabel, BorderLayout.CENTER);
        JPanel btns=new JPanel(new FlowLayout(FlowLayout.RIGHT,6,6)); btns.setBackground(Color.WHITE);
        JButton load=createPrimary("LOAD DAY", NAVY); load.addActionListener(e-> loadDay()); btns.add(load);
        JButton pdf=createSecondary("Z-REPORT PDF"); pdf.addActionListener(e-> generateZ()); btns.add(pdf);
        JButton exp=createGhost("EXPORT CSV"); exp.addActionListener(e-> doExport()); btns.add(exp);
        bot.add(btns, BorderLayout.SOUTH);
        add(bot, BorderLayout.SOUTH);
        dateField.setText(new SimpleDateFormat("yyyy-MM-dd").format(new Date()));
        loadDay();
    }

    private JPanel createHeader(){
        JPanel h=new JPanel(new BorderLayout()); h.setBackground(LIGHT_BLUE); h.setBorder(new CompoundBorder(new MatteBorder(0,0,1,0,BORDER_BLUE), new EmptyBorder(8,12,8,12)));
        JLabel t=new JLabel("DAILY REPORT | SALES • CASH • EXPENSES"); t.setFont(new Font("Consolas", Font.BOLD, 12)); t.setForeground(NAVY_DARK);
        JPanel right=new JPanel(new FlowLayout(FlowLayout.RIGHT,6,0)); right.setOpaque(false);
        right.add(new JLabel("DATE (YYYY-MM-DD):")); dateField=new JTextField(10); dateField.setFont(new Font("Consolas", Font.PLAIN, 11)); dateField.setBorder(new CompoundBorder(new LineBorder(BORDER_BLUE,1,false), new EmptyBorder(4,7,4,7)));
        right.add(dateField);
        h.add(t, BorderLayout.WEST); h.add(right, BorderLayout.EAST); return h;
    }

    private void loadDay(){
        String date=dateField.getText().trim();
        model.setRowCount(0);
        double total=0,cash=0,card=0;
        int count=0;
        try(Connection c=DatabaseManager.connect(); PreparedStatement ps=c.prepareStatement("SELECT receipt_no, total_amount, payment_method, created_at, cashier_id FROM sales_orders WHERE DATE(created_at)=DATE(?) ORDER BY created_at")){
            ps.setString(1, date);
            try(ResultSet rs=ps.executeQuery()){
                while(rs.next()){
                    String receipt=rs.getString(1); double tot=rs.getDouble(2); String pay=rs.getString(3); String time=rs.getString(4);
                    // try client via invoices
                    String client="Walk-in";
                    try(Connection c2=DatabaseManager.connect(); PreparedStatement ps2=c2.prepareStatement("SELECT cl.name FROM invoices inv JOIN clients cl ON cl.id=inv.client_id WHERE inv.sales_order_id=(SELECT id FROM sales_orders WHERE receipt_no=?)")){
                        ps2.setString(1, receipt);
                        try(ResultSet r2=ps2.executeQuery()){ if(r2.next()) client=r2.getString(1); }
                    }catch(Exception e){}
                    model.addRow(new Object[]{time!=null?time.substring(11,16):"", receipt, client, String.format("%.2f",tot), pay});
                    total+=tot; count++; if("CASH".equalsIgnoreCase(pay)) cash+=tot; else if("CARD".equalsIgnoreCase(pay)) card+=tot;
                }
            }
        }catch(Exception e){}
        double expenses=0; try(Connection c=DatabaseManager.connect(); PreparedStatement ps=c.prepareStatement("SELECT COALESCE(SUM(amount),0) FROM expenses WHERE DATE(date)=DATE(?)")){ ps.setString(1,date); try(ResultSet rs=ps.executeQuery()){ if(rs.next()) expenses=rs.getDouble(1); }}catch(Exception e){}
        double net=total-expenses;
        summaryLabel.setText(String.format("DATE %s | ORDERS %d | TOTAL %.2f (CASH %.2f CARD %.2f) | EXP %.2f | NET %.2f", date, count, total, cash, card, expenses, net));
    }

    private void generateZ(){
        String date=dateField.getText().trim();
        try{
            File pdf=ZReportService.generateZReport();
            // if date specific, just open existing ZReport (which is for today) – for demo we generate today
            JOptionPane.showMessageDialog(this,"Z-Report for "+date+" (today):\n"+pdf.getAbsolutePath());
            if(Desktop.isDesktopSupported()) Desktop.getDesktop().open(pdf);
        }catch(Exception e){ JOptionPane.showMessageDialog(this, e.getMessage()); }
    }

    private void doExport(){
        try{
            File f=BackupService.exportProductsCsv();
            JOptionPane.showMessageDialog(this,"Exported:\n"+f.getAbsolutePath());
        }catch(Exception e){ JOptionPane.showMessageDialog(this, e.getMessage()); }
    }

    private JButton createPrimary(String t,Color bg){ JButton b=new JButton(t); b.setFont(new Font("Consolas", Font.BOLD, 10)); b.setBackground(bg); b.setForeground(Color.WHITE); b.setFocusPainted(false); b.setBorder(new CompoundBorder(new LineBorder(bg.darker(),1,false), new EmptyBorder(4,9,4,9))); return b; }
    private JButton createSecondary(String t){ JButton b=new JButton(t); b.setFont(new Font("Consolas", Font.BOLD, 10)); b.setBackground(Color.WHITE); b.setForeground(NAVY); b.setFocusPainted(false); b.setBorder(new CompoundBorder(new LineBorder(BORDER_BLUE,1,false), new EmptyBorder(4,9,4,9))); return b; }
    private JButton createGhost(String t){ JButton b=new JButton(t); b.setFont(new Font("Consolas", Font.PLAIN, 10)); b.setBackground(new Color(240,247,255)); b.setForeground(new Color(32,83,117)); b.setFocusPainted(false); b.setBorder(new CompoundBorder(new LineBorder(BORDER_BLUE,1,false), new EmptyBorder(4,8,4,8))); return b; }
    public void refresh(){ loadDay(); }
}
