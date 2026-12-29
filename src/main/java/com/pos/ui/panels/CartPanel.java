package com.pos.ui.panels;
import com.pos.core.DatabaseManager;
import com.pos.ui.UiFactory; import com.pos.ui.UiTheme;
import javax.swing.*; import javax.swing.border.*; import javax.swing.table.*; import java.awt.*;
public class CartPanel extends JPanel {
    private JTable table; private DefaultTableModel model;
    private JLabel totalLabel, profitLabel; private JTextField discountField, taxField;
    private JTextArea notesArea; private JComboBox<String> paymentCombo, portCombo, notesTemplateCombo;
    private Runnable onAddSelected, onQty, onRemove, onClear, onCheckout, onPreview, onRescan;
    private Runnable onTotalsChanged;
    public CartPanel(Runnable onAddSelected, Runnable onQty, Runnable onRemove, Runnable onClear, Runnable onCheckout, Runnable onPreview, Runnable onRescan, Runnable onTotalsChanged) {
        this.onAddSelected=onAddSelected; this.onQty=onQty; this.onRemove=onRemove; this.onClear=onClear;
        this.onCheckout=onCheckout; this.onPreview=onPreview; this.onRescan=onRescan; this.onTotalsChanged=onTotalsChanged;
        init();
    }
    public CartPanel() { init(); }
    private void init(){
        setLayout(new BorderLayout(0,0)); setBackground(UiTheme.CARD_BG);
        setBorder(new CompoundBorder(new LineBorder(UiTheme.BORDER_BLUE,1,true), new EmptyBorder(2,2,2,2)));
        add(UiFactory.createCardHeader("CART & CHECKOUT [F12]","sales_orders | journal | PDF + ESC/POS"), BorderLayout.NORTH);
        model=new DefaultTableModel(new String[]{"PRODUCT","QTY","UNIT PRICE","SUBTOTAL"},0){ public boolean isCellEditable(int r,int c){ return c==1; }};
        table=new JTable(model); table.setRowHeight(22); table.setFont(UiTheme.fontMain(Font.PLAIN,11)); table.setFillsViewportHeight(true); UiFactory.styleTable(table);
        table.getColumnModel().getColumn(1).setCellEditor(new DefaultCellEditor(new JTextField()){
            public Component getTableCellEditorComponent(JTable t,Object v,boolean s,int r,int c){ JTextField tf=(JTextField)super.getTableCellEditorComponent(t,v,s,r,c); tf.setFont(UiTheme.fontMain(Font.PLAIN,11)); tf.setText(String.valueOf(v)); return tf; }
        });
        JScrollPane cartScroll=new JScrollPane(table); cartScroll.setBorder(new LineBorder(UiTheme.BORDER_BLUE,1,false)); cartScroll.getViewport().setBackground(UiTheme.CARD_BG);
        add(cartScroll, BorderLayout.CENTER);
        JPanel bottom=new JPanel(); bottom.setLayout(new BoxLayout(bottom,BoxLayout.Y_AXIS)); bottom.setBackground(UiTheme.CARD_BG); bottom.setBorder(new MatteBorder(1,0,0,0, UiTheme.BORDER_BLUE));
        JPanel r1=new JPanel(new FlowLayout(FlowLayout.LEFT,6,6)); r1.setBackground(UiTheme.CARD_BG);
        Dimension cartBtnSize=new Dimension(150,32);
        JButton toCart=UiFactory.createPrimaryButton("ADD SELECTED -> CART", UiTheme.BLUE_MID); toCart.setPreferredSize(new Dimension(190,32)); toCart.setMinimumSize(new Dimension(190,32)); toCart.setMaximumSize(new Dimension(190,32)); if(onAddSelected!=null) toCart.addActionListener(e->onAddSelected.run()); r1.add(toCart);
        JButton qtyBtn=UiFactory.createSecondaryButton("QTY..."); qtyBtn.setPreferredSize(cartBtnSize); qtyBtn.setMinimumSize(cartBtnSize); qtyBtn.setMaximumSize(cartBtnSize); if(onQty!=null) qtyBtn.addActionListener(e->onQty.run()); r1.add(qtyBtn);
        JButton remBtn=UiFactory.createPrimaryButton("REMOVE", new Color(200,60,60)); remBtn.setForeground(Color.WHITE); remBtn.setPreferredSize(cartBtnSize); remBtn.setMinimumSize(cartBtnSize); remBtn.setMaximumSize(cartBtnSize); if(onRemove!=null) remBtn.addActionListener(e->onRemove.run()); r1.add(remBtn);
        JButton clrBtn=UiFactory.createGhostButton("CLEAR [ESC]"); clrBtn.setPreferredSize(cartBtnSize); clrBtn.setMinimumSize(cartBtnSize); clrBtn.setMaximumSize(cartBtnSize); if(onClear!=null) clrBtn.addActionListener(e->onClear.run()); r1.add(clrBtn);
        bottom.add(r1);
        JPanel r2=new JPanel(new BorderLayout(6,0)); r2.setBackground(Color.WHITE); r2.setBorder(new CompoundBorder(new LineBorder(new Color(226,232,240),1,false), new EmptyBorder(8,10,8,10)));
        JPanel r2Left=new JPanel(new FlowLayout(FlowLayout.LEFT,6,4)); r2Left.setBackground(Color.WHITE);
        r2Left.add(UiFactory.styledLabel("DISCOUNT", UiTheme.TEXT_DARK)); discountField=UiFactory.createStyledField("0.0",6); r2Left.add(discountField);
        r2Left.add(UiFactory.styledLabel("TAX", UiTheme.TEXT_DARK)); taxField=UiFactory.createStyledField("0.0",6); r2Left.add(taxField);
        if(onTotalsChanged!=null){ discountField.addActionListener(e->onTotalsChanged.run()); taxField.addActionListener(e->onTotalsChanged.run()); }
        r2.add(r2Left, BorderLayout.WEST);
        totalLabel=new JLabel("TOTAL  0.00"); totalLabel.setFont(UiTheme.fontSegoe(Font.BOLD,16)); totalLabel.setForeground(UiTheme.NAVY_DARK);
        totalLabel.setBorder(new CompoundBorder(new LineBorder(UiTheme.NAVY,1,false), new EmptyBorder(6,14,6,14))); totalLabel.setOpaque(true); totalLabel.setBackground(new Color(240,247,255));
        r2.add(totalLabel, BorderLayout.EAST); bottom.add(r2);
        JPanel rNotes=new JPanel(new BorderLayout(4,4)); rNotes.setBackground(UiTheme.CARD_BG); rNotes.setBorder(new EmptyBorder(5,8,5,8));
        JPanel notesTop=new JPanel(new FlowLayout(FlowLayout.LEFT,6,0)); notesTop.setBackground(UiTheme.CARD_BG);
        notesTop.add(UiFactory.styledLabel("NOTES -> PDF:", UiTheme.NAVY_LIGHT));
        notesTemplateCombo=new JComboBox<>(new String[]{"Custom","Thank you - please come again!","Warranty 30 days - keep receipt","No returns without receipt","VAT Included - fiscal receipt"});
        notesTemplateCombo.setFont(UiTheme.fontMain(Font.PLAIN,10)); notesTemplateCombo.setBackground(Color.WHITE); notesTemplateCombo.setBorder(new LineBorder(UiTheme.BORDER_BLUE,1,false));
        notesTop.add(notesTemplateCombo);
        JCheckBox includeNoteC=new JCheckBox("Include note (optional)", "true".equals(DatabaseManager.getSetting("pdf_include_note","true"))); includeNoteC.setBackground(UiTheme.CARD_BG); includeNoteC.setFont(UiTheme.fontMain(Font.PLAIN,9)); includeNoteC.setForeground(UiTheme.NAVY_DARK);
        notesTop.add(includeNoteC); rNotes.add(notesTop, BorderLayout.NORTH);
        notesArea=new JTextArea(2,30); notesArea.setFont(UiTheme.fontMain(Font.PLAIN,11));
        notesArea.setBorder(new CompoundBorder(new LineBorder(UiTheme.BORDER_BLUE,1,false), new EmptyBorder(4,6,4,6))); notesArea.setBackground(Color.WHITE);
        notesArea.setLineWrap(true); notesArea.setWrapStyleWord(true); notesArea.setText(DatabaseManager.getSetting("receipt_footer","Thank you - please come again!"));
        notesTemplateCombo.addActionListener(e->{ String sel=(String)notesTemplateCombo.getSelectedItem(); if(sel!=null&&!sel.equals("Custom")) notesArea.setText(sel); });
        includeNoteC.addActionListener(e->{ notesArea.setEnabled(includeNoteC.isSelected()); notesArea.setBackground(includeNoteC.isSelected()?Color.WHITE:new Color(240,240,240)); DatabaseManager.setSetting("pdf_include_note", String.valueOf(includeNoteC.isSelected())); });
        notesArea.setEnabled(includeNoteC.isSelected()); notesArea.setBackground(includeNoteC.isSelected()?Color.WHITE:new Color(240,240,240));
        rNotes.add(new JScrollPane(notesArea), BorderLayout.CENTER); bottom.add(rNotes);
        JPanel r2b=new JPanel(new FlowLayout(FlowLayout.LEFT,6,3)); r2b.setBackground(UiTheme.CARD_BG);
        profitLabel=new JLabel("COGS 0.00 | Profit 0.00 | 0.0% margin"); profitLabel.setFont(UiTheme.fontMain(Font.PLAIN,10)); profitLabel.setForeground(UiTheme.NAVY_LIGHT); r2b.add(profitLabel); bottom.add(r2b);
        JPanel r3=new JPanel(new FlowLayout(FlowLayout.LEFT,6,6)); r3.setBackground(UiTheme.CARD_BG); r3.setBorder(new MatteBorder(1,0,0,0, UiTheme.BORDER_BLUE));
        r3.add(UiFactory.styledLabel("PAYMENT", UiTheme.TEXT_DARK));
        paymentCombo=new JComboBox<>(new String[]{"CASH","CARD","TRANSFER"}); paymentCombo.setFont(UiTheme.fontMain(Font.PLAIN,11)); paymentCombo.setBackground(Color.WHITE); paymentCombo.setBorder(new LineBorder(UiTheme.BORDER_BLUE,1,false)); r3.add(paymentCombo);
        r3.add(UiFactory.styledLabel("PRINTER", UiTheme.TEXT_DARK));
        portCombo=new JComboBox<>(); portCombo.setFont(UiTheme.fontMain(Font.PLAIN,11)); portCombo.setBackground(Color.WHITE); portCombo.setBorder(new LineBorder(UiTheme.BORDER_BLUE,1,false)); r3.add(portCombo);
        Dimension checkoutSize=new Dimension(150,32);
        JButton rescan=UiFactory.createGhostButton("RESCAN"); rescan.setPreferredSize(new Dimension(100,32)); rescan.setMinimumSize(new Dimension(100,32)); rescan.setMaximumSize(new Dimension(100,32)); if(onRescan!=null) rescan.addActionListener(e->onRescan.run()); r3.add(rescan);
        JButton checkout=UiFactory.createPrimaryButton("CHECKOUT [F12]", UiTheme.SUCCESS); checkout.setFont(UiTheme.fontMain(Font.BOLD,11)); checkout.setPreferredSize(checkoutSize); checkout.setMinimumSize(checkoutSize); checkout.setMaximumSize(checkoutSize); if(onCheckout!=null) checkout.addActionListener(e->onCheckout.run()); r3.add(checkout);
        JButton pdfBtn=UiFactory.createPrimaryButton("PDF PREVIEW", new Color(200,60,60)); pdfBtn.setFont(UiTheme.fontMain(Font.BOLD,11)); pdfBtn.setForeground(Color.WHITE);
        pdfBtn.setPreferredSize(checkoutSize); pdfBtn.setMinimumSize(checkoutSize); pdfBtn.setMaximumSize(checkoutSize); if(onPreview!=null) pdfBtn.addActionListener(e->onPreview.run()); r3.add(pdfBtn);
        bottom.add(r3);
        add(bottom, BorderLayout.SOUTH);
    }
    public JTable getTable(){return table;} public DefaultTableModel getModel(){return model;} public JLabel getTotalLabel(){return totalLabel;} public JLabel getProfitLabel(){return profitLabel;}
    public JTextField getDiscountField(){return discountField;} public JTextField getTaxField(){return taxField;} public JTextArea getNotesArea(){return notesArea;}
    public JComboBox<String> getPaymentCombo(){return paymentCombo;} public JComboBox<String> getPortCombo(){return portCombo;} public JComboBox<String> getNotesTemplateCombo(){return notesTemplateCombo;}
}
