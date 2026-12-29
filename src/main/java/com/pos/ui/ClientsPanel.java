package com.pos.ui;

import com.pos.core.DatabaseManager;
import javax.swing.*;
import javax.swing.border.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.sql.*;
import java.util.UUID;

public class ClientsPanel extends JPanel {
    private static final Color NAVY_DARK = new Color(10,38,71);
    private static final Color NAVY = new Color(20,66,114);
    private static final Color LIGHT_BLUE = new Color(232,244,255);
    private static final Color BORDER_BLUE = new Color(184,212,240);
    private DefaultTableModel model;
    private JTable table;

    public ClientsPanel(){
        setBackground(Color.WHITE);
        setLayout(new BorderLayout(8,8));
        setBorder(new EmptyBorder(8,8,8,8));
        add(createHeader(), BorderLayout.NORTH);
        model=new DefaultTableModel(new String[]{"ID","NAME","PHONE","EMAIL","ADDRESS","BALANCE"},0){ public boolean isCellEditable(int r,int c){ return false; }};
        table=new JTable(model); table.setFont(new Font("Consolas", Font.PLAIN, 10)); table.setRowHeight(22);
        table.getTableHeader().setBackground(NAVY); table.getTableHeader().setForeground(Color.WHITE); table.getTableHeader().setFont(new Font("Consolas", Font.BOLD, 10));
        table.getColumnModel().getColumn(0).setMinWidth(0); table.getColumnModel().getColumn(0).setMaxWidth(0);
        JScrollPane sp=new JScrollPane(table); sp.setBorder(new LineBorder(BORDER_BLUE,1,false));
        add(sp, BorderLayout.CENTER);
        JPanel btns=new JPanel(new FlowLayout(FlowLayout.LEFT,6,6)); btns.setBackground(Color.WHITE); btns.setBorder(new MatteBorder(1,0,0,0,BORDER_BLUE));
        JButton add=createPrimary("ADD CLIENT", NAVY); add.addActionListener(e-> dialogAdd()); btns.add(add);
        JButton edit=createSecondary("EDIT"); edit.addActionListener(e-> dialogEdit()); btns.add(edit);
        JButton del=createGhost("DELETE"); del.addActionListener(e-> delete()); btns.add(del);
        JButton ref=createSecondary("REFRESH"); ref.addActionListener(e-> load()); btns.add(ref);
        add(btns, BorderLayout.SOUTH);
        load();
    }

    private JPanel createHeader(){
        JPanel h=new JPanel(new BorderLayout()); h.setBackground(LIGHT_BLUE); h.setBorder(new CompoundBorder(new MatteBorder(0,0,1,0,BORDER_BLUE), new EmptyBorder(8,12,8,12)));
        JLabel t=new JLabel("CLIENT DATABASE | FULL CLIENT LEDGER"); t.setFont(new Font("Consolas", Font.BOLD, 12)); t.setForeground(NAVY_DARK);
        JLabel s=new JLabel("Name • Phone • Email • Balance"); s.setFont(new Font("Consolas", Font.PLAIN, 9)); s.setForeground(new Color(32,83,117));
        h.add(t, BorderLayout.WEST); h.add(s, BorderLayout.EAST); return h;
    }

    private void load(){
        model.setRowCount(0);
        try(Connection c=DatabaseManager.connect(); Statement st=c.createStatement(); ResultSet rs=st.executeQuery("SELECT id,name,phone,email,address,balance FROM clients ORDER BY name")){
            while(rs.next()) model.addRow(new Object[]{rs.getString(1), rs.getString(2), rs.getString(3), rs.getString(4), rs.getString(5), String.format("%.2f",rs.getDouble(6))});
        }catch(Exception e){}
    }

    private void dialogAdd(){
        JTextField n=new JTextField(), p=new JTextField(), e=new JTextField(), a=new JTextField();
        for(JTextField f: new JTextField[]{n,p,e,a}){ f.setFont(new Font("Consolas", Font.PLAIN, 11)); f.setBorder(new CompoundBorder(new LineBorder(BORDER_BLUE,1,false), new EmptyBorder(4,7,4,7))); }
        JPanel pa=new JPanel(new GridLayout(0,2,8,8)); pa.setBackground(Color.WHITE); pa.setBorder(new EmptyBorder(10,10,10,10));
        pa.add(styled("NAME *")); pa.add(n); pa.add(styled("PHONE")); pa.add(p); pa.add(styled("EMAIL")); pa.add(e); pa.add(styled("ADDRESS")); pa.add(a);
        if(JOptionPane.showConfirmDialog(this,pa,"ADD CLIENT",JOptionPane.OK_CANCEL_OPTION)==JOptionPane.OK_OPTION){
            if(n.getText().trim().isEmpty()){ JOptionPane.showMessageDialog(this,"Name required"); return; }
            try(Connection c=DatabaseManager.connect(); PreparedStatement ps=c.prepareStatement("INSERT INTO clients (id,name,phone,email,address) VALUES (?,?,?,?,?)")){
                ps.setString(1, UUID.randomUUID().toString()); ps.setString(2,n.getText().trim()); ps.setString(3,p.getText().trim()); ps.setString(4,e.getText().trim()); ps.setString(5,a.getText().trim());
                ps.executeUpdate(); load();
            }catch(Exception ex){ JOptionPane.showMessageDialog(this, ex.getMessage()); }
        }
    }

    private void dialogEdit(){
        int r=table.getSelectedRow(); if(r<0) return;
        String id=(String)model.getValueAt(r,0);
        JTextField n=new JTextField((String)model.getValueAt(r,1)), p=new JTextField((String)model.getValueAt(r,2)), e=new JTextField((String)model.getValueAt(r,3)), a=new JTextField((String)model.getValueAt(r,4));
        for(JTextField f: new JTextField[]{n,p,e,a}){ f.setFont(new Font("Consolas", Font.PLAIN, 11)); f.setBorder(new CompoundBorder(new LineBorder(BORDER_BLUE,1,false), new EmptyBorder(4,7,4,7))); }
        JPanel pa=new JPanel(new GridLayout(0,2,8,8)); pa.setBackground(Color.WHITE); pa.setBorder(new EmptyBorder(10,10,10,10));
        pa.add(styled("NAME *")); pa.add(n); pa.add(styled("PHONE")); pa.add(p); pa.add(styled("EMAIL")); pa.add(e); pa.add(styled("ADDRESS")); pa.add(a);
        if(JOptionPane.showConfirmDialog(this,pa,"EDIT CLIENT",JOptionPane.OK_CANCEL_OPTION)==JOptionPane.OK_OPTION){
            try(Connection c=DatabaseManager.connect(); PreparedStatement ps=c.prepareStatement("UPDATE clients SET name=?,phone=?,email=?,address=? WHERE id=?")){
                ps.setString(1,n.getText().trim()); ps.setString(2,p.getText().trim()); ps.setString(3,e.getText().trim()); ps.setString(4,a.getText().trim()); ps.setString(5,id);
                ps.executeUpdate(); load();
            }catch(Exception ex){ JOptionPane.showMessageDialog(this, ex.getMessage()); }
        }
    }

    private void delete(){
        int r=table.getSelectedRow(); if(r<0) return;
        String id=(String)model.getValueAt(r,0);
        if(JOptionPane.showConfirmDialog(this,"Delete client?","Confirm",JOptionPane.YES_NO_OPTION)!=JOptionPane.YES_OPTION) return;
        try(Connection c=DatabaseManager.connect(); PreparedStatement ps=c.prepareStatement("DELETE FROM clients WHERE id=?")){ ps.setString(1,id); ps.executeUpdate(); load(); }catch(Exception e){ JOptionPane.showMessageDialog(this, e.getMessage()); }
    }

    private JLabel styled(String t){ JLabel l=new JLabel(t); l.setFont(new Font("Consolas", Font.BOLD, 9)); l.setForeground(NAVY_DARK); return l; }
    private JButton createPrimary(String t,Color bg){ JButton b=new JButton(t); b.setFont(new Font("Consolas", Font.BOLD, 10)); b.setBackground(bg); b.setForeground(Color.WHITE); b.setFocusPainted(false); b.setBorder(new CompoundBorder(new LineBorder(bg.darker(),1,false), new EmptyBorder(4,9,4,9))); return b; }
    private JButton createSecondary(String t){ JButton b=new JButton(t); b.setFont(new Font("Consolas", Font.BOLD, 10)); b.setBackground(Color.WHITE); b.setForeground(NAVY); b.setFocusPainted(false); b.setBorder(new CompoundBorder(new LineBorder(BORDER_BLUE,1,false), new EmptyBorder(4,9,4,9))); return b; }
    private JButton createGhost(String t){ JButton b=new JButton(t); b.setFont(new Font("Consolas", Font.PLAIN, 10)); b.setBackground(new Color(240,247,255)); b.setForeground(new Color(32,83,117)); b.setFocusPainted(false); b.setBorder(new CompoundBorder(new LineBorder(BORDER_BLUE,1,false), new EmptyBorder(4,8,4,8))); return b; }
    public void refresh(){ load(); }
}
