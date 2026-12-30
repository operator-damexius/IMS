package com.pos.ui.panels;
import com.pos.core.DatabaseManager;
import com.pos.ui.UiFactory; import com.pos.ui.UiTheme;
import javax.swing.*; import javax.swing.border.*; import javax.swing.event.*; import javax.swing.table.*;
import java.awt.*; import java.sql.*;
public class CatalogPanel extends JPanel {
    private JTable table; private DefaultTableModel model;
    private JTextField searchField, barcodeField, scaleField;
    private JLabel reorderAlertLabel, stockLabel; private JPanel categoryPanel, hwPanel, catBtns;
    private String selectedCategory="All";
    private Runnable onScan, onScale, onAdd, onEdit, onStockIn, onStockOut, onAdjust, onDelete, onRefresh, onAddToCart;
    public CatalogPanel(Runnable onScan, Runnable onScale, Runnable onAdd, Runnable onEdit, Runnable onStockIn, Runnable onStockOut, Runnable onAdjust, Runnable onDelete, Runnable onRefresh, Runnable onAddToCart) {
        this.onScan=onScan; this.onScale=onScale; this.onAdd=onAdd; this.onEdit=onEdit; this.onStockIn=onStockIn; this.onStockOut=onStockOut; this.onAdjust=onAdjust; this.onDelete=onDelete; this.onRefresh=onRefresh; this.onAddToCart=onAddToCart;
        init();
    }
    public CatalogPanel(Runnable onScan, Runnable onScale, Runnable onAdd, Runnable onEdit, Runnable onStockIn, Runnable onAdjust, Runnable onDelete, Runnable onRefresh, Runnable onAddToCart) {
        this(onScan,onScale,onAdd,onEdit,onStockIn,null,onAdjust,onDelete,onRefresh,onAddToCart);
    }
    public CatalogPanel() { init(); }
    private void init(){
        setLayout(new BorderLayout(0,0)); setBackground(UiTheme.CARD_BG);
        setBorder(new CompoundBorder(new LineBorder(UiTheme.BORDER_BLUE,1,true), new EmptyBorder(2,2,2,2)));
        add(UiFactory.createCardHeader("PRODUCT CATALOG","products | stock_ledger | reorder_level"), BorderLayout.NORTH);
        // SEARCH row - aligned
        JPanel searchPanel=new JPanel(new BorderLayout(6,0)); searchPanel.setBackground(UiTheme.CARD_BG); searchPanel.setBorder(new EmptyBorder(6,10,6,10));
        JLabel si=new JLabel("SEARCH:"); si.setFont(UiTheme.fontMain(Font.BOLD,11)); si.setForeground(UiTheme.NAVY_LIGHT);
        searchField=new JTextField(); searchField.setFont(UiTheme.fontMain(Font.PLAIN,11));
        searchField.setBorder(new CompoundBorder(new LineBorder(UiTheme.BORDER_BLUE,1,false), new EmptyBorder(5,10,5,10)));
        searchField.putClientProperty("JTextField.placeholderText", "SKU / BARCODE / NAME... [ENTER to add]");
        searchField.getDocument().addDocumentListener(new DocumentListener(){ public void insertUpdate(DocumentEvent e){ doFilter(); } public void removeUpdate(DocumentEvent e){ doFilter(); } public void changedUpdate(DocumentEvent e){ doFilter(); }});
        if(onAddToCart!=null) searchField.addActionListener(e->{ if(table.getRowCount()==1){ table.setRowSelectionInterval(0,0); onAddToCart.run(); }});
        reorderAlertLabel=new JLabel(""); reorderAlertLabel.setFont(UiTheme.fontMain(Font.BOLD,11)); reorderAlertLabel.setForeground(UiTheme.WARN_FG);
        reorderAlertLabel.setBorder(new CompoundBorder(new LineBorder(new Color(230,160,150),1,false), new EmptyBorder(3,8,3,8))); reorderAlertLabel.setOpaque(true); reorderAlertLabel.setBackground(UiTheme.WARN_BG); reorderAlertLabel.setVisible(false);
        reorderAlertLabel.setPreferredSize(new Dimension(90,26));
        searchPanel.add(si, BorderLayout.WEST); searchPanel.add(searchField, BorderLayout.CENTER); searchPanel.add(reorderAlertLabel, BorderLayout.EAST);
        // BARCODE/SCALE rows - two stacked rows (reflow instead of clipping at narrow panel widths)
        hwPanel=new JPanel(new BorderLayout(0,4)); hwPanel.setBackground(UiTheme.CARD_BG); hwPanel.setBorder(new MatteBorder(1,0,0,0, UiTheme.BORDER_BLUE));
        JPanel hwRow1=new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4)); hwRow1.setBackground(UiTheme.CARD_BG);
        hwRow1.add(UiFactory.styledLabel("BARCODE SCAN", UiTheme.TEXT_DARK));
        barcodeField=new JTextField(14); barcodeField.setFont(UiTheme.fontMain(Font.PLAIN,11)); barcodeField.setBorder(new CompoundBorder(new LineBorder(UiTheme.BORDER_BLUE,1,false), new EmptyBorder(4,7,4,7))); barcodeField.setBackground(new Color(255,255,220)); barcodeField.setPreferredSize(new Dimension(160,UiTheme.BTN_H));
        if(onScan!=null) barcodeField.addActionListener(e->onScan.run());
        hwRow1.add(barcodeField);
        Dimension scanBtnSize=new Dimension(130,UiTheme.BTN_H);
        JButton scanBtn=UiFactory.createSecondaryButton("SCAN -> CART"); scanBtn.setPreferredSize(scanBtnSize); scanBtn.setMinimumSize(scanBtnSize); scanBtn.setMaximumSize(scanBtnSize); if(onScan!=null) scanBtn.addActionListener(e->onScan.run()); hwRow1.add(scanBtn);
        JPanel hwRow2=new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 4)); hwRow2.setBackground(UiTheme.CARD_BG);
        hwRow2.add(UiFactory.styledLabel("SCALE KG", UiTheme.TEXT_DARK));
        scaleField=new JTextField("1.0",5); scaleField.setFont(UiTheme.fontMain(Font.PLAIN,11)); scaleField.setBorder(new CompoundBorder(new LineBorder(UiTheme.BORDER_BLUE,1,false), new EmptyBorder(4,7,4,7))); scaleField.setBackground(Color.WHITE); scaleField.setPreferredSize(new Dimension(70,UiTheme.BTN_H)); hwRow2.add(scaleField);
        JButton scaleBtn=UiFactory.createGhostButton("READ SCALE"); scaleBtn.setPreferredSize(scanBtnSize); scaleBtn.setMinimumSize(scanBtnSize); scaleBtn.setMaximumSize(scanBtnSize); if(onScale!=null) scaleBtn.addActionListener(e->onScale.run()); hwRow2.add(scaleBtn);
        JLabel weightHint=new JLabel("USE WEIGHT FOR QTY"); weightHint.setFont(UiTheme.fontMain(Font.PLAIN,9)); weightHint.setForeground(new Color(100,100,100)); hwRow2.add(weightHint);
        hwPanel.add(hwRow1, BorderLayout.NORTH); hwPanel.add(hwRow2, BorderLayout.CENTER);
        // Category chips
        categoryPanel=new JPanel(new FlowLayout(FlowLayout.LEFT,6,4)); categoryPanel.setBackground(UiTheme.CARD_BG); categoryPanel.setBorder(new EmptyBorder(4,10,4,10));
        JPanel north=new JPanel(new BorderLayout(0,0)); north.setBackground(UiTheme.CARD_BG); north.add(searchPanel, BorderLayout.NORTH); north.add(categoryPanel, BorderLayout.CENTER); north.add(hwPanel, BorderLayout.SOUTH);
        // Table with aligned columns and custom renderer
        model=new DefaultTableModel(new String[]{"ID","SKU","NAME","PRICE","AVG COST","STOCK","CATEGORY","REORDER"},0){ public boolean isCellEditable(int r,int c){return false;}};
        table=new JTable(model); table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION); table.setRowHeight(32);
        table.getColumnModel().getColumn(0).setMinWidth(0); table.getColumnModel().getColumn(0).setMaxWidth(0);
        table.getColumnModel().getColumn(7).setMinWidth(0); table.getColumnModel().getColumn(7).setMaxWidth(0);
        // Column widths sized to the panel (~500px at the default split) so nothing clips/truncates
        table.getColumnModel().getColumn(1).setPreferredWidth(84); table.getColumnModel().getColumn(2).setPreferredWidth(150);
        table.getColumnModel().getColumn(3).setPreferredWidth(62); table.getColumnModel().getColumn(4).setPreferredWidth(66);
        table.getColumnModel().getColumn(5).setPreferredWidth(58); table.getColumnModel().getColumn(6).setPreferredWidth(76);
        UiFactory.styleTable(table);
        table.getSelectionModel().addListSelectionListener(e->updateStockLabel());
        if(onAddToCart!=null) table.addMouseListener(new java.awt.event.MouseAdapter(){ public void mouseClicked(java.awt.event.MouseEvent e){ if(e.getClickCount()==2) onAddToCart.run(); }});
        table.setDefaultRenderer(Object.class, new DefaultTableCellRenderer(){
            public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean foc, int r, int c){
                Component comp=super.getTableCellRendererComponent(t,v,sel,foc,r,c);
                setHorizontalAlignment((c>=2&&c<=4)?RIGHT:(c==5?CENTER:LEFT)); setFont(UiTheme.fontMain(Font.PLAIN,11));
                if(!sel){
                    double stock=((Number)t.getModel().getValueAt(t.convertRowIndexToModel(r),5)).doubleValue();
                    int reorder=((Number)t.getModel().getValueAt(t.convertRowIndexToModel(r),7)).intValue();
                    if(stock<=reorder){ comp.setBackground(UiTheme.WARN_BG); comp.setForeground(UiTheme.WARN_FG); }
                    else if(r%2==0){ comp.setBackground(Color.WHITE); comp.setForeground(UiTheme.TEXT_DARK); }
                    else { comp.setBackground(new Color(248,251,255)); comp.setForeground(UiTheme.TEXT_DARK); }
                }
                setBorder(new EmptyBorder(0,6,0,6)); return comp;
            }
        });
        JScrollPane prodScroll=new JScrollPane(table); prodScroll.setBorder(new LineBorder(UiTheme.BORDER_BLUE,1,false)); prodScroll.getViewport().setBackground(Color.WHITE); prodScroll.getVerticalScrollBar().setUnitIncrement(16);
        JPanel center=new JPanel(new BorderLayout(0,0)); center.setBackground(UiTheme.CARD_BG); center.add(north, BorderLayout.NORTH); center.add(prodScroll, BorderLayout.CENTER);
        add(center, BorderLayout.CENTER);
        // Bottom buttons - compact 110x28 wrap so right panel keeps space
        catBtns=new JPanel(new FlowLayout(FlowLayout.LEFT,4,4)); catBtns.setBackground(UiTheme.CARD_BG); catBtns.setBorder(new MatteBorder(1,0,0,0,UiTheme.BORDER_BLUE));
        Dimension catBtnSize=new Dimension(116,UiTheme.BTN_H);
        JButton addBtn=UiFactory.createPrimaryButton("+ ADD [F2]", UiTheme.NAVY); addBtn.setPreferredSize(catBtnSize); addBtn.setMinimumSize(catBtnSize); addBtn.setMaximumSize(catBtnSize); if(onAdd!=null) addBtn.addActionListener(e->onAdd.run()); catBtns.add(addBtn);
        JButton editBtn=UiFactory.createSecondaryButton("EDIT [F3]"); editBtn.setPreferredSize(catBtnSize); editBtn.setMinimumSize(catBtnSize); editBtn.setMaximumSize(catBtnSize); if(onEdit!=null) editBtn.addActionListener(e->onEdit.run()); catBtns.add(editBtn);
        JButton stockInBtn=UiFactory.createSecondaryButton("STOCK IN [F4]"); stockInBtn.setPreferredSize(catBtnSize); stockInBtn.setMinimumSize(catBtnSize); stockInBtn.setMaximumSize(catBtnSize); if(onStockIn!=null) stockInBtn.addActionListener(e->onStockIn.run()); catBtns.add(stockInBtn);
        JButton stockOutBtn=UiFactory.createSecondaryButton("STOCK OUT"); stockOutBtn.setPreferredSize(catBtnSize); stockOutBtn.setMinimumSize(catBtnSize); stockOutBtn.setMaximumSize(catBtnSize); if(onStockOut!=null) stockOutBtn.addActionListener(e->onStockOut.run()); catBtns.add(stockOutBtn);
        JButton adjBtn=UiFactory.createSecondaryButton("ADJUSTMENT"); adjBtn.setPreferredSize(catBtnSize); adjBtn.setMinimumSize(catBtnSize); adjBtn.setMaximumSize(catBtnSize); if(onAdjust!=null) adjBtn.addActionListener(e->onAdjust.run()); catBtns.add(adjBtn);
        JButton delBtn=UiFactory.createPrimaryButton("DELETE", new Color(200,60,60)); delBtn.setForeground(Color.WHITE); delBtn.setPreferredSize(catBtnSize); delBtn.setMinimumSize(catBtnSize); delBtn.setMaximumSize(catBtnSize); if(onDelete!=null) delBtn.addActionListener(e->onDelete.run()); catBtns.add(delBtn);
        JButton refBtn=UiFactory.createGhostButton("REFRESH"); refBtn.setPreferredSize(catBtnSize); refBtn.setMinimumSize(catBtnSize); refBtn.setMaximumSize(catBtnSize); if(onRefresh!=null) refBtn.addActionListener(e->onRefresh.run()); catBtns.add(refBtn);
        stockLabel=new JLabel("STOCK: --"); stockLabel.setFont(UiTheme.fontMain(Font.BOLD,10)); stockLabel.setForeground(UiTheme.NAVY); stockLabel.setBorder(new CompoundBorder(new LineBorder(UiTheme.BORDER_BLUE,1,false), new EmptyBorder(3,9,3,9))); stockLabel.setOpaque(true); stockLabel.setBackground(UiTheme.LIGHT_BLUE); stockLabel.setPreferredSize(new Dimension(130,UiTheme.BTN_H)); stockLabel.setHorizontalAlignment(SwingConstants.CENTER); catBtns.add(stockLabel);
        add(catBtns, BorderLayout.SOUTH);
        setMinimumSize(new Dimension(420,0)); setPreferredSize(new Dimension(480,0));
    }
    private void doFilter(){ loadProducts(searchField.getText().trim().toLowerCase().isEmpty()?null:searchField.getText().trim().toLowerCase()); }
    private void updateStockLabel(){ int r=table.getSelectedRow(); if(r>=0) stockLabel.setText("STOCK: "+model.getValueAt(r,5)+" (REORDER "+model.getValueAt(r,7)+")");}
    public void loadProducts(){ loadProducts(null); }
    public void loadProducts(String filter){
        model.setRowCount(0); int low=0;
        String sql="SELECT p.id,p.sku,p.name,p.retail_price,p.avg_cost,p.category,p.reorder_level,COALESCE((SELECT SUM(quantity_change) FROM stock_ledger sl WHERE sl.product_id=p.id),0) as stock FROM products p ";
        boolean hf=filter!=null&&!filter.isEmpty(); if(hf) sql+="WHERE LOWER(p.sku) LIKE ? OR LOWER(p.barcode) LIKE ? OR LOWER(p.name) LIKE ? OR LOWER(p.category) LIKE ? "; sql+="ORDER BY p.created_at DESC";
        try(Connection c=DatabaseManager.connect(); PreparedStatement ps=c.prepareStatement(sql)){
            if(hf){String pat="%"+filter+"%"; ps.setString(1,pat); ps.setString(2,pat); ps.setString(3,pat); ps.setString(4,pat);}
            try(ResultSet rs=ps.executeQuery()){ while(rs.next()){ double stock=rs.getDouble("stock"); int reorder=rs.getInt("reorder_level"); if(stock<=reorder) low++; model.addRow(new Object[]{rs.getString("id"),rs.getString("sku"),rs.getString("name"),rs.getDouble("retail_price"),rs.getDouble("avg_cost"),stock,rs.getString("category"),reorder});}}
        }catch(Exception e){ JOptionPane.showMessageDialog(this,e.getMessage());}
        if(low>0){ reorderAlertLabel.setText("[LOW] "+low); reorderAlertLabel.setVisible(true);} else reorderAlertLabel.setVisible(false);
        updateCategoryChips();
    }
    private void updateCategoryChips(){
        categoryPanel.removeAll();
        JButton all=chip("All","All".equals(selectedCategory)); all.addActionListener(e->{selectedCategory="All"; doFilter();}); categoryPanel.add(all);
        try(Connection c=DatabaseManager.connect(); Statement st=c.createStatement(); ResultSet rs=st.executeQuery("SELECT DISTINCT category FROM products ORDER BY category")){
            while(rs.next()){ String cat=rs.getString(1); if(cat==null||cat.isEmpty()) continue; JButton b=chip(cat,cat.equals(selectedCategory)); String cf=cat; b.addActionListener(e->{selectedCategory=cf; doFilter();}); categoryPanel.add(b);}
        }catch(Exception ignored){}
        JLabel count=new JLabel(model.getRowCount()+" items"); count.setFont(UiTheme.fontSegoe(Font.PLAIN,10)); count.setForeground(new Color(100,116,139)); categoryPanel.add(count);
        categoryPanel.revalidate(); categoryPanel.repaint();
    }
    private JButton chip(String t,boolean sel){ JButton b=new JButton(t); b.setFont(UiTheme.fontSegoe(sel?Font.BOLD:Font.PLAIN,11)); b.setFocusPainted(false); b.setOpaque(true);
        if(sel){ b.setBackground(UiTheme.NAVY); b.setForeground(Color.WHITE); b.setBorder(new CompoundBorder(new LineBorder(UiTheme.NAVY_DARK,1,false), new EmptyBorder(4,12,4,12)));} else { b.setBackground(Color.WHITE); b.setForeground(UiTheme.NAVY); b.setBorder(new CompoundBorder(new LineBorder(UiTheme.BORDER_BLUE,1,false), new EmptyBorder(4,12,4,12)));} return b; }
    public JTable getTable(){return table;} public DefaultTableModel getModel(){return model;} public JTextField getSearchField(){return searchField;} public JTextField getBarcodeField(){return barcodeField;} public JTextField getScaleField(){return scaleField;} public JLabel getStockLabel(){return stockLabel;} public JLabel getReorderAlertLabel(){return reorderAlertLabel;} public JPanel getCategoryPanel(){return categoryPanel;}
}
