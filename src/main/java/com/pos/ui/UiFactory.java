package com.pos.ui;

import javax.swing.*;
import javax.swing.border.*;
import javax.swing.table.*;
import java.awt.*;

import static com.pos.ui.UiTheme.*;

/** Reusable builders - was private methods in PosDashboard:558-563. Now shared. */
public final class UiFactory {
    private UiFactory(){}
    public static JPanel createCard(){ JPanel p=new JPanel(); p.setBackground(Color.WHITE); p.setBorder(new CompoundBorder(new LineBorder(BORDER_BLUE,1,true), new EmptyBorder(PAD_SM,GAP,PAD_SM,GAP))); p.putClientProperty("FlatLaf.style","arc: 12; borderWidth:1; borderColor:#E2E8F0; background:#FFFFFF"); return p; }
    public static JPanel createCardHeader(String t,String s){ JPanel h=new JPanel(new BorderLayout()); h.setBackground(LIGHT_BG); h.setBorder(new CompoundBorder(new MatteBorder(0,0,1,0,BORDER_BLUE), new EmptyBorder(10,PAD,10,PAD))); JLabel tl=new JLabel(t); tl.setFont(fontSegoe(Font.BOLD,11)); tl.setForeground(NAVY_DARK); JLabel sl=new JLabel(s); sl.setFont(fontSegoe(Font.PLAIN,10)); sl.setForeground(TEXT_SECONDARY); h.add(tl,BorderLayout.WEST); h.add(sl,BorderLayout.EAST); h.putClientProperty("FlatLaf.style","arc: 12"); return h; }
    /** Shared table alignment: uniform row height; metric columns right-aligned,
     *  status/type/category centered, text left — by header-name keyword so every
     *  panel lines up the same way (BOOKLET table rules). */
    public static void styleTable(JTable t){
        JTableHeader hdr=t.getTableHeader(); hdr.setBackground(NAVY_DARK); hdr.setForeground(Color.WHITE); hdr.setFont(fontSegoe(Font.BOLD,10)); hdr.setBorder(new LineBorder(NAVY_DARK,1,false)); hdr.setPreferredSize(new Dimension(hdr.getWidth(),32)); ((DefaultTableCellRenderer)hdr.getDefaultRenderer()).setHorizontalAlignment(SwingConstants.CENTER);
        t.setFont(fontSegoe(Font.PLAIN,11)); t.setRowHeight(32); t.setShowGrid(false); t.setIntercellSpacing(new Dimension(0,0)); t.setSelectionBackground(BRAND_TINT); t.setSelectionForeground(TEXT_DARK); t.setGridColor(BORDER); t.setBackground(Color.WHITE); t.setFillsViewportHeight(true); t.putClientProperty("FlatLaf.style","rowHeight:32; showHorizontalLines:false; showVerticalLines:false");
        String[] right={"PRICE","COST","QTY","STOCK","TOTAL","AMOUNT","DEBIT","CREDIT","BALANCE","MARGIN","VALUE","NET","GROSS"};
        String[] center={"STATUS","TYPE","CATEGORY","UNIT","DATE"};
        for(int i=0;i<t.getColumnCount();i++){
            Object hv=t.getColumnModel().getColumn(i).getHeaderValue();
            String h=hv==null?"":hv.toString().toUpperCase();
            int align=SwingConstants.LEFT;
            for(String k:right) if(h.contains(k)) { align=SwingConstants.RIGHT; break; }
            if(align==SwingConstants.LEFT) for(String k:center) if(h.contains(k)) { align=SwingConstants.CENTER; break; }
            final int a=align;
            t.getColumnModel().getColumn(i).setCellRenderer(new DefaultTableCellRenderer(){
                public Component getTableCellRendererComponent(JTable tbl,Object v,boolean sel,boolean foc,int r,int c){
                    Component comp=super.getTableCellRendererComponent(tbl,v,sel,foc,r,c);
                    setHorizontalAlignment(a); return comp;
                }
            });
        }
    }
    public static JButton createPrimaryButton(String txt,Color bg){ JButton b=new JButton(txt); b.setMinimumSize(new Dimension(0,BTN_H)); b.setFont(fontSegoe(Font.BOLD,11)); b.setBackground(bg); b.setForeground(Color.WHITE); b.setFocusPainted(false); b.setBorder(new EmptyBorder(6,12,6,12)); b.putClientProperty("JButton.buttonType","roundRect"); b.putClientProperty("FlatLaf.style","arc: 10; borderWidth:0; font: bold"); b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)); return b; }
    public static JButton createSecondaryButton(String txt){ JButton b=new JButton(txt); b.setMinimumSize(new Dimension(0,BTN_H)); b.setFont(fontSegoe(Font.BOLD,10)); b.setBackground(Color.WHITE); b.setForeground(NAVY_DARK); b.setFocusPainted(false); b.setBorder(new LineBorder(BORDER_BLUE,1,true)); b.putClientProperty("JButton.buttonType","roundRect"); b.putClientProperty("FlatLaf.style","arc: 10; borderColor:#E2E8F0"); b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)); return b; }
    public static JButton createGhostButton(String txt){ JButton b=new JButton(txt); b.setMinimumSize(new Dimension(0,BTN_H)); b.setFont(fontSegoe(Font.PLAIN,10)); b.setBackground(new Color(248,250,252)); b.setForeground(NAVY_LIGHT); b.setFocusPainted(false); b.setBorder(new EmptyBorder(6,12,6,12)); b.putClientProperty("JButton.buttonType","roundRect"); b.putClientProperty("FlatLaf.style","arc: 10; background:#F8FAFC; borderColor:#E2E8F0"); b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)); return b; }
    public static JButton createHeaderButton(String txt){ JButton b=new JButton(txt); b.setMinimumSize(new Dimension(0,BTN_H)); b.setFont(fontSegoe(Font.BOLD,10)); b.setBackground(BRAND); b.setForeground(Color.WHITE); b.setFocusPainted(false); b.setBorder(new EmptyBorder(6,10,6,10)); b.putClientProperty("JButton.buttonType","roundRect"); b.putClientProperty("FlatLaf.style","arc: 8; background:#2563EB; hoverBackground:#1D4ED8; borderWidth:0"); b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)); return b; }
    public static JTextField createStyledField(String txt,int cols){ JTextField f=new JTextField(txt,cols); f.setFont(fontMain(Font.PLAIN,11)); f.setBorder(new CompoundBorder(new LineBorder(BORDER_BLUE,1,false), new EmptyBorder(4,7,4,7))); f.setBackground(Color.WHITE); return f; }
    public static JLabel styledLabel(String txt,Color c){ JLabel l=new JLabel(txt); l.setFont(fontMain(Font.BOLD,10)); l.setForeground(c); return l; }
}
