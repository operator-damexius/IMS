package com.pos.ui;

import com.pos.core.DatabaseManager;
import javax.swing.*;
import javax.swing.border.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.sql.*;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.UUID;

public class ExpensesPanel extends JPanel {
    private static final Color NAVY_DARK = new Color(10,38,71);
    private static final Color NAVY = new Color(20,66,114);
    private static final Color LIGHT_BLUE = new Color(232,244,255);
    private static final Color BORDER_BLUE = new Color(184,212,240);
    private DefaultTableModel model;
    private JTable table;

    public ExpensesPanel(){
        setBackground(Color.WHITE);
        setLayout(new BorderLayout(8,8));
        setBorder(new EmptyBorder(8,8,8,8));
        add(createHeader(), BorderLayout.NORTH);
        model=new DefaultTableModel(new String[]{"ID","DATE","CATEGORY","AMOUNT","ACCOUNT","PAYER","NOTES"},0){ public boolean isCellEditable(int r,int c){ return false; }};
        table=new JTable(model); table.setFont(new Font("Consolas", Font.PLAIN, 10)); table.setRowHeight(22);
        table.getTableHeader().setBackground(NAVY); table.getTableHeader().setForeground(Color.WHITE); table.getTableHeader().setFont(new Font("Consolas", Font.BOLD, 10));
        table.getColumnModel().getColumn(0).setMinWidth(0); table.getColumnModel().getColumn(0).setMaxWidth(0);
        JScrollPane sp=new JScrollPane(table); sp.setBorder(new LineBorder(BORDER_BLUE,1,false));
        add(sp, BorderLayout.CENTER);
        JPanel btns=new JPanel(new FlowLayout(FlowLayout.LEFT,6,6)); btns.setBackground(Color.WHITE); btns.setBorder(new MatteBorder(1,0,0,0,BORDER_BLUE));
        JButton add=createPrimary("ADD EXPENSE", NAVY); add.addActionListener(e-> dialogAdd()); btns.add(add);
        JButton del=createGhost("DELETE"); del.addActionListener(e-> deleteSelected()); btns.add(del);
        JButton ref=createSecondary("REFRESH"); ref.addActionListener(e-> load()); btns.add(ref);
        add(btns, BorderLayout.SOUTH);
        load();
    }

    private JPanel createHeader(){
        JPanel h=new JPanel(new BorderLayout()); h.setBackground(LIGHT_BLUE); h.setBorder(new CompoundBorder(new MatteBorder(0,0,1,0,BORDER_BLUE), new EmptyBorder(8,12,8,12)));
        JLabel t=new JLabel("EXPENSES | TRACK ALL COSTS"); t.setFont(new Font("Consolas", Font.BOLD, 12)); t.setForeground(NAVY_DARK);
        JLabel s=new JLabel("Category • Amount • Account • Payer"); s.setFont(new Font("Consolas", Font.PLAIN, 9)); s.setForeground(new Color(32,83,117));
        h.add(t, BorderLayout.WEST); h.add(s, BorderLayout.EAST); return h;
    }

    private void load(){
        model.setRowCount(0);
        try(Connection c=DatabaseManager.connect(); Statement st=c.createStatement(); ResultSet rs=st.executeQuery("SELECT id, date, category, amount, account_code, payer, notes FROM expenses ORDER BY date DESC, created_at DESC")){
            while(rs.next()) model.addRow(new Object[]{rs.getString(1), rs.getString(2), rs.getString(3), String.format("%.2f",rs.getDouble(4)), rs.getString(5), rs.getString(6), rs.getString(7)});
        }catch(Exception e){}
        // summary
        try(Connection c=DatabaseManager.connect(); Statement st=c.createStatement(); ResultSet rs=st.executeQuery("SELECT COALESCE(SUM(amount),0) FROM expenses WHERE DATE(date)=DATE('now')")){
            if(rs.next()) setBorder(new CompoundBorder(new LineBorder(BORDER_BLUE,1,false), new EmptyBorder(0,0,0,0)));
        }catch(Exception e){}
    }

    private void dialogAdd(){
        JTextField dateF=new JTextField(new SimpleDateFormat("yyyy-MM-dd").format(new Date()));
        JTextField catF=new JTextField("General");
        JTextField amtF=new JTextField("0.00");
        JTextField accF=new JTextField("5090");
        JTextField payerF=new JTextField();
        JTextField notesF=new JTextField();
        for(JTextField f: new JTextField[]{dateF,catF,amtF,accF,payerF,notesF}){ f.setFont(new Font("Consolas", Font.PLAIN, 11)); f.setBorder(new CompoundBorder(new LineBorder(BORDER_BLUE,1,false), new EmptyBorder(4,7,4,7))); }
        JPanel p=new JPanel(new GridLayout(0,2,8,8)); p.setBackground(Color.WHITE); p.setBorder(new EmptyBorder(10,10,10,10));
        p.add(styled("DATE *")); p.add(dateF);
        p.add(styled("CATEGORY *")); p.add(catF);
        p.add(styled("AMOUNT *")); p.add(amtF);
        p.add(styled("ACCOUNT CODE")); p.add(accF);
        p.add(styled("PAYER")); p.add(payerF);
        p.add(styled("NOTES")); p.add(notesF);
        if(JOptionPane.showConfirmDialog(this,p,"ADD EXPENSE",JOptionPane.OK_CANCEL_OPTION)==JOptionPane.OK_OPTION){
            try{
                double amt=Double.parseDouble(amtF.getText().trim());
                if(amt<=0) throw new RuntimeException("Amount >0");
                try(Connection c=DatabaseManager.connect(); PreparedStatement ps=c.prepareStatement("INSERT INTO expenses (id,date,category,amount,account_code,payer,notes) VALUES (?,?,?,?,?,?,?)")){
                    ps.setString(1, UUID.randomUUID().toString()); ps.setString(2, dateF.getText().trim()); ps.setString(3, catF.getText().trim());
                    ps.setDouble(4, amt); ps.setString(5, accF.getText().trim()); ps.setString(6, payerF.getText().trim()); ps.setString(7, notesF.getText().trim());
                    ps.executeUpdate();
                }
                // also post to journal as expense
                try(Connection c=DatabaseManager.connect()){
                    String jeId=UUID.randomUUID().toString();
                    try(PreparedStatement ps=c.prepareStatement("INSERT INTO journal_entries (id,reference_no,narration) VALUES (?,?,?)")){
                        ps.setString(1, jeId); ps.setString(2, "EXP-"+System.currentTimeMillis()); ps.setString(3, "Expense "+catF.getText().trim());
                        ps.executeUpdate();
                    }
                    String accId=DatabaseManager.getAccountIdByCode(c, accF.getText().trim().isEmpty()?"5090":accF.getText().trim());
                    String cashId=DatabaseManager.getAccountIdByCode(c, "1010");
                    try(PreparedStatement ps=c.prepareStatement("INSERT INTO journal_lines (id,journal_entry_id,account_id,debit,credit) VALUES (?,?,?,?,?)")){
                        ps.setString(1, UUID.randomUUID().toString()); ps.setString(2, jeId); ps.setString(3, accId); ps.setDouble(4, amt); ps.setDouble(5, 0); ps.executeUpdate();
                        ps.setString(1, UUID.randomUUID().toString()); ps.setString(3, cashId); ps.setDouble(4, 0); ps.setDouble(5, amt); ps.executeUpdate();
                    }
                }catch(Exception ex){}
                load();
            }catch(Exception ex){ JOptionPane.showMessageDialog(this, ex.getMessage()); }
        }
    }

    private void deleteSelected(){
        int r=table.getSelectedRow(); if(r<0) return;
        String id=(String)model.getValueAt(r,0);
        if(JOptionPane.showConfirmDialog(this,"Delete expense?","Confirm",JOptionPane.YES_NO_OPTION)!=JOptionPane.YES_OPTION) return;
        try(Connection c=DatabaseManager.connect(); PreparedStatement ps=c.prepareStatement("DELETE FROM expenses WHERE id=?")){ ps.setString(1,id); ps.executeUpdate(); load(); }catch(Exception e){ JOptionPane.showMessageDialog(this, e.getMessage()); }
    }

    private JLabel styled(String t){ JLabel l=new JLabel(t); l.setFont(new Font("Consolas", Font.BOLD, 9)); l.setForeground(NAVY_DARK); return l; }
    private JButton createPrimary(String t,Color bg){ JButton b=new JButton(t); b.setFont(new Font("Consolas", Font.BOLD, 10)); b.setBackground(bg); b.setForeground(Color.WHITE); b.setFocusPainted(false); b.setBorder(new CompoundBorder(new LineBorder(bg.darker(),1,false), new EmptyBorder(4,9,4,9))); return b; }
    private JButton createSecondary(String t){ JButton b=new JButton(t); b.setFont(new Font("Consolas", Font.BOLD, 10)); b.setBackground(Color.WHITE); b.setForeground(NAVY); b.setFocusPainted(false); b.setBorder(new CompoundBorder(new LineBorder(BORDER_BLUE,1,false), new EmptyBorder(4,9,4,9))); return b; }
    private JButton createGhost(String t){ JButton b=new JButton(t); b.setFont(new Font("Consolas", Font.PLAIN, 10)); b.setBackground(new Color(240,247,255)); b.setForeground(new Color(32,83,117)); b.setFocusPainted(false); b.setBorder(new CompoundBorder(new LineBorder(BORDER_BLUE,1,false), new EmptyBorder(4,8,4,8))); return b; }
    public void refresh(){ load(); }
}
