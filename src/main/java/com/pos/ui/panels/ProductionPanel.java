package com.pos.ui.panels;
import com.pos.ui.UiFactory; import com.pos.ui.UiTheme;
import javax.swing.*; import javax.swing.border.*; import javax.swing.table.*; import java.awt.*; import java.sql.*; import com.pos.core.DatabaseManager;
public class ProductionPanel extends JPanel {
    private JTable woTable, bomTable; private DefaultTableModel woModel, bomModel;
    public ProductionPanel(){
        setLayout(new BorderLayout(0,0)); setBackground(UiTheme.CARD_BG);
        setBorder(new CompoundBorder(new LineBorder(UiTheme.BORDER_BLUE,1,true), new EmptyBorder(2,2,2,2)));
        add(UiFactory.createCardHeader("PRODUCTION BATCH","bom | work_orders | MANUFACTURING"), BorderLayout.NORTH);
        woModel=new DefaultTableModel(new String[]{"WO NO","PRODUCT","QTY","STATUS","DATE","PROGRESS","DOCS"},0){ public boolean isCellEditable(int r,int c){return false;}};
        woTable=new JTable(woModel); UiFactory.styleTable(woTable);
        bomModel=new DefaultTableModel(new String[]{"BOM ID","PRODUCT","COMPONENT","QTY"},0){ public boolean isCellEditable(int r,int c){return false;}};
        bomTable=new JTable(bomModel); UiFactory.styleTable(bomTable);
        JSplitPane sp=new JSplitPane(JSplitPane.VERTICAL_SPLIT, new JScrollPane(woTable), new JScrollPane(bomTable)); sp.setDividerLocation(260);
        add(sp, BorderLayout.CENTER);
    }
    public void loadProduction(){
        woModel.setRowCount(0); bomModel.setRowCount(0);
        try(Connection c=DatabaseManager.connect(); Statement st=c.createStatement(); ResultSet rs=st.executeQuery("SELECT wo.wo_no,p.name,wo.qty,wo.status,wo.created_at FROM work_orders wo JOIN products p ON p.id=wo.product_id ORDER BY wo.created_at DESC LIMIT 100")){
            while(rs.next()) woModel.addRow(new Object[]{rs.getString(1),rs.getString(2),rs.getDouble(3),rs.getString(4),rs.getString(5)});
        }catch(Exception ignored){}
        try(Connection c=DatabaseManager.connect(); Statement st=c.createStatement(); ResultSet rs=st.executeQuery("SELECT b.id,p1.name,p2.name,b.qty FROM bom b JOIN products p1 ON p1.id=b.product_id JOIN products p2 ON p2.id=b.component_id ORDER BY p1.name LIMIT 100")){
            while(rs.next()) bomModel.addRow(new Object[]{rs.getString(1),rs.getString(2),rs.getString(3),rs.getDouble(4)});
        }catch(Exception ignored){}
    }
    public JTable getWoTable(){return woTable;} public JTable getBomTable(){return bomTable;} public DefaultTableModel getWoModel(){return woModel;} public DefaultTableModel getBomModel(){return bomModel;}
}
