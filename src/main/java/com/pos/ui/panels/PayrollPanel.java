package com.pos.ui.panels;
import com.pos.core.DatabaseManager; import com.pos.core.PayrollService;
import com.pos.ui.UiFactory; import com.pos.ui.UiTheme;
import javax.swing.*; import javax.swing.border.*; import javax.swing.table.*; import java.awt.*; import java.sql.*; import java.util.UUID;
public class PayrollPanel extends JPanel {
    private JTable empTable, runTable; private DefaultTableModel empModel, runModel;
    public PayrollPanel(){
        setLayout(new BorderLayout(0,0)); setBackground(UiTheme.CARD_BG);
        setBorder(new CompoundBorder(new LineBorder(UiTheme.BORDER_BLUE,1,true), new EmptyBorder(2,2,2,2)));
        add(UiFactory.createCardHeader("PAYROLL","employees | payroll_runs | 6010/2015"), BorderLayout.NORTH);
        empModel=new DefaultTableModel(new String[]{"ID","NAME","ROLE","BASE SALARY"},0){ public boolean isCellEditable(int r,int c){return false;}};
        empTable=new JTable(empModel); UiFactory.styleTable(empTable);
        empTable.getColumnModel().getColumn(0).setMinWidth(0); empTable.getColumnModel().getColumn(0).setMaxWidth(0);
        runModel=new DefaultTableModel(new String[]{"ID","EMPLOYEE","PERIOD","GROSS","DEDUCT","NET","NOTES"},0){ public boolean isCellEditable(int r,int c){return false;}};
        runTable=new JTable(runModel); UiFactory.styleTable(runTable);
        runTable.getColumnModel().getColumn(0).setMinWidth(0); runTable.getColumnModel().getColumn(0).setMaxWidth(0);
        JSplitPane sp=new JSplitPane(JSplitPane.VERTICAL_SPLIT, new JScrollPane(empTable), new JScrollPane(runTable)); sp.setDividerLocation(200); sp.setDividerSize(5);
        add(sp, BorderLayout.CENTER);
        JPanel btns=new JPanel(new FlowLayout(FlowLayout.LEFT,6,5)); btns.setBackground(UiTheme.CARD_BG); btns.setBorder(new MatteBorder(1,0,0,0,UiTheme.BORDER_BLUE));
        Dimension sz=new Dimension(130,30);
        JButton addEmp=UiFactory.createPrimaryButton("ADD EMPLOYEE", UiTheme.NAVY); JButton runPay=UiFactory.createPrimaryButton("RUN PAYROLL", UiTheme.SUCCESS); JButton ref=UiFactory.createGhostButton("REFRESH");
        for(JButton b:new JButton[]{addEmp,runPay,ref}){ b.setPreferredSize(sz); b.setMinimumSize(sz); b.setMaximumSize(sz); btns.add(b); }
        addEmp.addActionListener(e->dialogAddEmployee()); runPay.addActionListener(e->dialogRunPayroll()); ref.addActionListener(e->loadAll());
        add(btns, BorderLayout.SOUTH);
        loadAll();
    }
    public void loadAll(){ loadEmployees(); loadRuns(); }
    private void loadEmployees(){ empModel.setRowCount(0); try(Connection c=DatabaseManager.connect(); Statement st=c.createStatement(); ResultSet rs=st.executeQuery("SELECT id,name,role,base_salary FROM employees ORDER BY name")){ while(rs.next()) empModel.addRow(new Object[]{rs.getString(1),rs.getString(2),rs.getString(3),rs.getDouble(4)}); }catch(Exception e){ JOptionPane.showMessageDialog(this,e.getMessage()); } }
    private void loadRuns(){ runModel.setRowCount(0); try(Connection c=DatabaseManager.connect(); Statement st=c.createStatement(); ResultSet rs=st.executeQuery("SELECT pr.id,e.name,pr.period,pr.gross,pr.deductions,pr.net,pr.notes FROM payroll_runs pr JOIN employees e ON e.id=pr.employee_id ORDER BY pr.created_at DESC LIMIT 200")){ while(rs.next()) runModel.addRow(new Object[]{rs.getString(1),rs.getString(2),rs.getString(3),rs.getDouble(4),rs.getDouble(5),rs.getDouble(6),rs.getString(7)}); }catch(Exception e){ JOptionPane.showMessageDialog(this,e.getMessage()); } }
    private void dialogAddEmployee(){
        JTextField n=new JTextField(), r=new JTextField("STAFF"), s=new JTextField("0");
        JPanel p=new JPanel(new GridLayout(0,2,6,6)); p.setBackground(Color.WHITE); p.setBorder(new EmptyBorder(10,10,10,10));
        p.add(new JLabel("NAME *")); p.add(n); p.add(new JLabel("ROLE")); p.add(r); p.add(new JLabel("BASE SALARY")); p.add(s);
        if(JOptionPane.showConfirmDialog(this,p,"ADD EMPLOYEE",JOptionPane.OK_CANCEL_OPTION)==JOptionPane.OK_OPTION){
            try(Connection c=DatabaseManager.connect(); PreparedStatement ps=c.prepareStatement("INSERT INTO employees(id,name,role,base_salary) VALUES(?,?,?,?)")){
                ps.setString(1,UUID.randomUUID().toString()); ps.setString(2,n.getText().trim()); ps.setString(3,r.getText().trim()); ps.setDouble(4,Double.parseDouble(s.getText().trim())); ps.executeUpdate(); loadEmployees();
            }catch(Exception ex){ JOptionPane.showMessageDialog(this,ex.getMessage()); }
        }
    }
    private void dialogRunPayroll(){
        int row=empTable.getSelectedRow(); if(row<0){ JOptionPane.showMessageDialog(this,"Select employee"); return; }
        String eid=(String)empModel.getValueAt(row,0), ename=(String)empModel.getValueAt(row,1);
        double base=((Number)empModel.getValueAt(row,3)).doubleValue();
        JTextField period=new JTextField(java.time.LocalDate.now().toString().substring(0,7)), gross=new JTextField(String.valueOf(base)), ded=new JTextField("0"), notes=new JTextField("Salary "+ename);
        JLabel netLbl=new JLabel("NET: "+PayrollService.calcNet(base,0,0));
        Runnable recalc=()->{ try{ netLbl.setText("NET: "+PayrollService.calcNet(Double.parseDouble(gross.getText().trim()),0,Double.parseDouble(ded.getText().trim()))); }catch(Exception ignored){} };
        gross.getDocument().addDocumentListener(new javax.swing.event.DocumentListener(){ public void insertUpdate(javax.swing.event.DocumentEvent e){recalc.run();} public void removeUpdate(javax.swing.event.DocumentEvent e){recalc.run();} public void changedUpdate(javax.swing.event.DocumentEvent e){recalc.run();} });
        ded.getDocument().addDocumentListener(new javax.swing.event.DocumentListener(){ public void insertUpdate(javax.swing.event.DocumentEvent e){recalc.run();} public void removeUpdate(javax.swing.event.DocumentEvent e){recalc.run();} public void changedUpdate(javax.swing.event.DocumentEvent e){recalc.run();} });
        JPanel p=new JPanel(new GridLayout(0,2,6,6)); p.setBackground(Color.WHITE); p.setBorder(new EmptyBorder(10,10,10,10));
        p.add(new JLabel("EMPLOYEE")); p.add(new JLabel(ename)); p.add(new JLabel("PERIOD YYYY-MM")); p.add(period); p.add(new JLabel("GROSS *")); p.add(gross); p.add(new JLabel("DEDUCTIONS")); p.add(ded); p.add(new JLabel("NOTES *")); p.add(notes); p.add(netLbl);
        if(JOptionPane.showConfirmDialog(this,p,"RUN PAYROLL",JOptionPane.OK_CANCEL_OPTION)==JOptionPane.OK_OPTION){
            try{ PayrollService.runPayroll(eid, period.getText().trim(), Double.parseDouble(gross.getText().trim()), Double.parseDouble(ded.getText().trim()), notes.getText().trim()); loadRuns(); JOptionPane.showMessageDialog(this,"Payroll posted: Debit 6010 / Credit 2015"); }catch(Exception ex){ JOptionPane.showMessageDialog(this,ex.getMessage()); }
        }
    }
}
