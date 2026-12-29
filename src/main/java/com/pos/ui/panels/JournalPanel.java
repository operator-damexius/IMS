package com.pos.ui.panels;
import com.pos.core.DatabaseManager; import com.pos.ui.UiFactory; import com.pos.ui.UiTheme;
import javax.swing.*; import javax.swing.border.*; import javax.swing.table.*; import java.awt.*; import java.sql.*;
public class JournalPanel extends JPanel {
    private JTable table; private DefaultTableModel model; private JTextArea linesArea;
    public JournalPanel(){
        setLayout(new BorderLayout(0,0)); setBackground(UiTheme.CARD_BG);
        setBorder(new CompoundBorder(new LineBorder(UiTheme.BORDER_BLUE,1,true), new EmptyBorder(2,2,2,2)));
        add(UiFactory.createCardHeader("JOURNAL (DOUBLE-ENTRY)","journal_entries | journal_lines | balanced"), BorderLayout.NORTH);
        model=new DefaultTableModel(new String[]{"DATE","REF","NARRATION","ACCOUNT","DEBIT","CREDIT"},0){ public boolean isCellEditable(int r,int c){return false;}};
        table=new JTable(model); UiFactory.styleTable(table);
        add(new JScrollPane(table), BorderLayout.CENTER);
        linesArea=new JTextArea(3,40); linesArea.setEditable(false); linesArea.setBackground(UiTheme.LIGHT_BLUE);
        add(new JScrollPane(linesArea), BorderLayout.SOUTH);
    }
    public void loadJournals(){
        model.setRowCount(0); linesArea.setText("");
        try(Connection c=DatabaseManager.connect(); Statement st=c.createStatement(); ResultSet rs=st.executeQuery("SELECT je.posted_at,je.reference_no,je.narration,a.account_code||' '||a.account_name as acct,jl.debit,jl.credit FROM journal_entries je JOIN journal_lines jl ON jl.journal_entry_id=je.id JOIN accounts a ON a.id=jl.account_id ORDER BY je.posted_at DESC LIMIT 300")){
            while(rs.next()) model.addRow(new Object[]{rs.getString(1),rs.getString(2),rs.getString(3),rs.getString(4),String.format("%.2f",rs.getDouble(5)),String.format("%.2f",rs.getDouble(6))});
        }catch(Exception e){ JOptionPane.showMessageDialog(this,e.getMessage());}
    }
    public JTable getTable(){return table;} public DefaultTableModel getModel(){return model;} public JTextArea getLinesArea(){return linesArea;}
}
