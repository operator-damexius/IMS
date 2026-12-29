package com.pos.ui.panels;
import com.pos.core.DatabaseManager; import com.pos.ui.UiFactory; import com.pos.ui.UiTheme;
import javax.swing.*; import javax.swing.border.*; import javax.swing.table.*; import java.awt.*; import java.sql.*;
public class LedgerPanel extends JPanel {
    private JTable table; private DefaultTableModel model;
    public LedgerPanel(){
        setLayout(new BorderLayout(0,0)); setBackground(UiTheme.CARD_BG);
        setBorder(new CompoundBorder(new LineBorder(UiTheme.BORDER_BLUE,1,true), new EmptyBorder(2,2,2,2)));
        add(UiFactory.createCardHeader("STOCK LEDGER (APPEND-ONLY)","stock_ledger | movement_type | audit trail"), BorderLayout.NORTH);
        model=new DefaultTableModel(new String[]{"DATE","SKU","PRODUCT","CHANGE","UNIT COST","TYPE","REF","NOTES"},0){ public boolean isCellEditable(int r,int c){return false;}};
        table=new JTable(model); UiFactory.styleTable(table);
        add(new JScrollPane(table), BorderLayout.CENTER);
    }
    public void loadLedger(){
        model.setRowCount(0);
        try(Connection c=DatabaseManager.connect(); Statement st=c.createStatement(); ResultSet rs=st.executeQuery("SELECT sl.created_at,p.sku,p.name,sl.quantity_change,sl.unit_cost,sl.movement_type,sl.reference_id,sl.notes FROM stock_ledger sl JOIN products p ON p.id=sl.product_id ORDER BY sl.created_at DESC LIMIT 200")){
            while(rs.next()) model.addRow(new Object[]{rs.getString(1),rs.getString(2),rs.getString(3),rs.getDouble(4),rs.getDouble(5),rs.getString(6),rs.getString(7),rs.getString(8)==null?"":rs.getString(8)});
        }catch(Exception e){ JOptionPane.showMessageDialog(this,e.getMessage());}
    }
    public JTable getTable(){return table;} public DefaultTableModel getModel(){return model;}
}
