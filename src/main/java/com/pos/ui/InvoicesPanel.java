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

public class InvoicesPanel extends JPanel {
    private static final Color NAVY_DARK = new Color(10,38,71);
    private static final Color NAVY = new Color(20,66,114);
    private static final Color LIGHT_BLUE = new Color(232,244,255);
    private static final Color BORDER_BLUE = new Color(184,212,240);
    private DefaultTableModel model;
    private JTable table;
    private JComboBox<String> clientBox;
    private JComboBox<String> statusBox;

    public InvoicesPanel(){
        setBackground(Color.WHITE);
        setLayout(new BorderLayout(8,8));
        setBorder(new EmptyBorder(8,8,8,8));
        add(createHeader(), BorderLayout.NORTH);
        model=new DefaultTableModel(new String[]{"ID","INVOICE NO","CLIENT","AMOUNT","DUE DATE","STATUS","CREATED"},0){ public boolean isCellEditable(int r,int c){ return false; }};
        table=new JTable(model); table.setFont(new Font("Consolas", Font.PLAIN, 10)); table.setRowHeight(22);
        table.getTableHeader().setBackground(NAVY); table.getTableHeader().setForeground(Color.WHITE); table.getTableHeader().setFont(new Font("Consolas", Font.BOLD, 10));
        table.getColumnModel().getColumn(0).setMinWidth(0); table.getColumnModel().getColumn(0).setMaxWidth(0);
        table.setDefaultRenderer(Object.class, new javax.swing.table.DefaultTableCellRenderer(){
            public Component getTableCellRendererComponent(JTable t,Object v,boolean s,boolean f,int r,int c){
                Component comp=super.getTableCellRendererComponent(t,v,s,f,r,c);
                if(!s){
                    String status=(String)t.getModel().getValueAt(r,5);
                    if("OVERDUE".equals(status)) comp.setBackground(new Color(254,242,242));
                    else if("PAID".equals(status)) comp.setBackground(new Color(236,253,245));
                    else comp.setBackground(r%2==0?Color.WHITE:new Color(248,251,255));
                }
                return comp;
            }
        });
        JScrollPane sp=new JScrollPane(table); sp.setBorder(new LineBorder(BORDER_BLUE,1,false));
        add(sp, BorderLayout.CENTER);
        JPanel btns=new JPanel(new FlowLayout(FlowLayout.LEFT,6,6)); btns.setBackground(Color.WHITE); btns.setBorder(new MatteBorder(1,0,0,0,BORDER_BLUE));
        JButton add=createPrimary("CREATE INVOICE", NAVY); add.addActionListener(e-> dialogCreate()); btns.add(add);
        JButton pay=createSecondary("MARK PAID"); pay.addActionListener(e-> markStatus("PAID")); btns.add(pay);
        JButton overdue=createSecondary("MARK OVERDUE"); overdue.addActionListener(e-> markStatus("OVERDUE")); btns.add(overdue);
        JButton del=createGhost("DELETE"); del.addActionListener(e-> delete()); btns.add(del);
        JButton ref=createSecondary("REFRESH"); ref.addActionListener(e-> load()); btns.add(ref);
        add(btns, BorderLayout.SOUTH);
        load();
    }

    private JPanel createHeader(){
        JPanel h=new JPanel(new BorderLayout()); h.setBackground(LIGHT_BLUE); h.setBorder(new CompoundBorder(new MatteBorder(0,0,1,0,BORDER_BLUE), new EmptyBorder(8,12,8,12)));
        JLabel t=new JLabel("INVOICE TRACKER | CLIENT • AMOUNT • DUE • STATUS"); t.setFont(new Font("Consolas", Font.BOLD, 12)); t.setForeground(NAVY_DARK);
        JLabel s=new JLabel("PENDING → PAID | OVERDUE aging"); s.setFont(new Font("Consolas", Font.PLAIN, 9)); s.setForeground(new Color(32,83,117));
        h.add(t, BorderLayout.WEST); h.add(s, BorderLayout.EAST); return h;
    }

    private void load(){
        model.setRowCount(0);
        try(Connection c=DatabaseManager.connect(); Statement st=c.createStatement(); ResultSet rs=st.executeQuery("SELECT inv.id, inv.invoice_no, COALESCE(cl.name,'Walk-in'), inv.amount, inv.due_date, inv.status, inv.created_at FROM invoices inv LEFT JOIN clients cl ON cl.id=inv.client_id ORDER BY inv.created_at DESC")){
            while(rs.next()) model.addRow(new Object[]{rs.getString(1), rs.getString(2), rs.getString(3), String.format("%.2f",rs.getDouble(4)), rs.getString(5), rs.getString(6), rs.getString(7)});
        }catch(Exception e){}
        // auto mark overdue
        try(Connection c=DatabaseManager.connect(); PreparedStatement ps=c.prepareStatement("UPDATE invoices SET status='OVERDUE' WHERE status='PENDING' AND DATE(due_date) < DATE('now')")){
            ps.executeUpdate();
        }catch(Exception e){}
    }

    private void dialogCreate(){
        JTextField amountF=new JTextField("0.00");
        JTextField dueF=new JTextField(new SimpleDateFormat("yyyy-MM-dd").format(new Date(System.currentTimeMillis()+7*24*60*60*1000L)));
        clientBox=new JComboBox<>(); clientBox.addItem("Walk-in");
        try(Connection c=DatabaseManager.connect(); Statement st=c.createStatement(); ResultSet rs=st.executeQuery("SELECT id, name FROM clients ORDER BY name")){
            while(rs.next()) clientBox.addItem(rs.getString(2)+" | "+rs.getString(1));
        }catch(Exception e){}
        statusBox=new JComboBox<>(new String[]{"PENDING","PAID","OVERDUE"});
        for(JComponent f: new JComponent[]{amountF,dueF,clientBox,statusBox}) f.setFont(new Font("Consolas", Font.PLAIN, 11));
        // try link to latest sales order
        String latestOrder=null; try(Connection c=DatabaseManager.connect(); Statement st=c.createStatement(); ResultSet rs=st.executeQuery("SELECT id FROM sales_orders ORDER BY created_at DESC LIMIT 1")){ if(rs.next()) latestOrder=rs.getString(1); }catch(Exception e){}
        JPanel p=new JPanel(new GridLayout(0,2,8,8)); p.setBackground(Color.WHITE); p.setBorder(new EmptyBorder(10,10,10,10));
        p.add(styled("CLIENT")); p.add(clientBox);
        p.add(styled("AMOUNT *")); p.add(amountF);
        p.add(styled("DUE DATE YYYY-MM-DD")); p.add(dueF);
        p.add(styled("STATUS")); p.add(statusBox);
        p.add(styled("LINKED ORDER")); p.add(new JLabel(latestOrder!=null?latestOrder.substring(0,8):"none"));
        if(JOptionPane.showConfirmDialog(this,p,"CREATE INVOICE",JOptionPane.OK_CANCEL_OPTION)==JOptionPane.OK_OPTION){
            try{
                double amt=Double.parseDouble(amountF.getText().trim());
                String clientSel=(String)clientBox.getSelectedItem();
                String clientId=null; if(clientSel!=null && clientSel.contains("|")) clientId=clientSel.split("\\|")[1].trim();
                String invNo="INV-"+System.currentTimeMillis();
                try(Connection c=DatabaseManager.connect(); PreparedStatement ps=c.prepareStatement("INSERT INTO invoices (id,invoice_no,client_id,sales_order_id,amount,due_date,status) VALUES (?,?,?,?,?,?,?)")){
                    ps.setString(1, UUID.randomUUID().toString()); ps.setString(2, invNo); ps.setString(3, clientId); ps.setString(4, latestOrder); ps.setDouble(5, amt); ps.setString(6, dueF.getText().trim()); ps.setString(7, (String)statusBox.getSelectedItem());
                    ps.executeUpdate();
                }
                load();
            }catch(Exception ex){ JOptionPane.showMessageDialog(this, ex.getMessage()); }
        }
    }

    private void markStatus(String status){
        int r=table.getSelectedRow(); if(r<0) return;
        String id=(String)model.getValueAt(r,0);
        try(Connection c=DatabaseManager.connect(); PreparedStatement ps=c.prepareStatement("UPDATE invoices SET status=? WHERE id=?")){ ps.setString(1,status); ps.setString(2,id); ps.executeUpdate(); load(); }catch(Exception e){ JOptionPane.showMessageDialog(this, e.getMessage()); }
    }

    private void delete(){
        int r=table.getSelectedRow(); if(r<0) return;
        String id=(String)model.getValueAt(r,0);
        if(JOptionPane.showConfirmDialog(this,"Delete invoice?","Confirm",JOptionPane.YES_NO_OPTION)!=JOptionPane.YES_OPTION) return;
        try(Connection c=DatabaseManager.connect(); PreparedStatement ps=c.prepareStatement("DELETE FROM invoices WHERE id=?")){ ps.setString(1,id); ps.executeUpdate(); load(); }catch(Exception e){ JOptionPane.showMessageDialog(this, e.getMessage()); }
    }

    private JLabel styled(String t){ JLabel l=new JLabel(t); l.setFont(new Font("Consolas", Font.BOLD, 9)); l.setForeground(NAVY_DARK); return l; }
    private JButton createPrimary(String t,Color bg){ JButton b=new JButton(t); b.setFont(new Font("Consolas", Font.BOLD, 10)); b.setBackground(bg); b.setForeground(Color.WHITE); b.setFocusPainted(false); b.setBorder(new CompoundBorder(new LineBorder(bg.darker(),1,false), new EmptyBorder(4,9,4,9))); return b; }
    private JButton createSecondary(String t){ JButton b=new JButton(t); b.setFont(new Font("Consolas", Font.BOLD, 10)); b.setBackground(Color.WHITE); b.setForeground(NAVY); b.setFocusPainted(false); b.setBorder(new CompoundBorder(new LineBorder(BORDER_BLUE,1,false), new EmptyBorder(4,9,4,9))); return b; }
    private JButton createGhost(String t){ JButton b=new JButton(t); b.setFont(new Font("Consolas", Font.PLAIN, 10)); b.setBackground(new Color(240,247,255)); b.setForeground(new Color(32,83,117)); b.setFocusPainted(false); b.setBorder(new CompoundBorder(new LineBorder(BORDER_BLUE,1,false), new EmptyBorder(4,8,4,8))); return b; }
    public void refresh(){ load(); }
}
