package com.pos.ui;

import javax.swing.*;
import javax.swing.border.*;
import javax.swing.table.*;
import java.awt.*;

import static com.pos.ui.UiTheme.*;

/** Reusable builders - was private methods in PosDashboard:558-563. Now shared. */
public final class UiFactory {
    private UiFactory(){}
    public static JPanel createCard(){ JPanel p=new JPanel(); p.setBackground(Color.WHITE); p.setBorder(new CompoundBorder(new LineBorder(BORDER_BLUE,1,true), new EmptyBorder(2,2,2,2))); p.putClientProperty("FlatLaf.style","arc: 12; borderWidth:1; borderColor:#B8D4F0; background:#FFFFFF"); return p; }
    public static JPanel createCardHeader(String t,String s){ JPanel h=new JPanel(new BorderLayout()); h.setBackground(new Color(240,247,255)); h.setBorder(new CompoundBorder(new MatteBorder(0,0,1,0,BORDER_BLUE), new EmptyBorder(10,14,10,14))); JLabel tl=new JLabel(t); tl.setFont(fontSegoe(Font.BOLD,11)); tl.setForeground(NAVY_DARK); JLabel sl=new JLabel(s); sl.setFont(fontSegoe(Font.PLAIN,9)); sl.setForeground(NAVY_LIGHT); h.add(tl,BorderLayout.WEST); h.add(sl,BorderLayout.EAST); h.putClientProperty("FlatLaf.style","arc: 12"); return h; }
    public static void styleTable(JTable t){ JTableHeader hdr=t.getTableHeader(); hdr.setBackground(NAVY_DARK); hdr.setForeground(Color.WHITE); hdr.setFont(fontSegoe(Font.BOLD,10)); hdr.setBorder(new LineBorder(NAVY_DARK,1,false)); hdr.setPreferredSize(new Dimension(hdr.getWidth(),28)); ((DefaultTableCellRenderer)hdr.getDefaultRenderer()).setHorizontalAlignment(SwingConstants.CENTER); t.setFont(fontSegoe(Font.PLAIN,11)); t.setRowHeight(28); t.setShowGrid(false); t.setIntercellSpacing(new Dimension(0,0)); t.setSelectionBackground(new Color(219,234,254)); t.setSelectionForeground(TEXT_DARK); t.setGridColor(new Color(226,232,240)); t.setBackground(Color.WHITE); t.setFillsViewportHeight(true); t.putClientProperty("FlatLaf.style","rowHeight:28; showHorizontalLines:false; showVerticalLines:false"); }
    public static JButton createPrimaryButton(String txt,Color bg){ JButton b=new JButton(txt); b.setFont(fontSegoe(Font.BOLD,11)); b.setBackground(bg); b.setForeground(Color.WHITE); b.setFocusPainted(false); b.setBorder(new EmptyBorder(6,12,6,12)); b.putClientProperty("JButton.buttonType","roundRect"); b.putClientProperty("FlatLaf.style","arc: 10; borderWidth:0; font: bold"); b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)); return b; }
    public static JButton createSecondaryButton(String txt){ JButton b=new JButton(txt); b.setFont(fontSegoe(Font.BOLD,10)); b.setBackground(Color.WHITE); b.setForeground(NAVY_DARK); b.setFocusPainted(false); b.setBorder(new LineBorder(BORDER_BLUE,1,true)); b.putClientProperty("JButton.buttonType","roundRect"); b.putClientProperty("FlatLaf.style","arc: 10; borderColor:#B8D4F0"); b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)); return b; }
    public static JButton createGhostButton(String txt){ JButton b=new JButton(txt); b.setFont(fontSegoe(Font.PLAIN,10)); b.setBackground(new Color(248,250,252)); b.setForeground(NAVY_LIGHT); b.setFocusPainted(false); b.setBorder(new EmptyBorder(6,12,6,12)); b.putClientProperty("JButton.buttonType","roundRect"); b.putClientProperty("FlatLaf.style","arc: 10; background:#F8FAFC; borderColor:#E2E8F0"); b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)); return b; }
    public static JButton createHeaderButton(String txt){ JButton b=new JButton(txt); b.setFont(fontSegoe(Font.BOLD,10)); b.setBackground(new Color(30, 65, 110)); b.setForeground(Color.WHITE); b.setFocusPainted(false); b.setBorder(new EmptyBorder(6,10,6,10)); b.putClientProperty("JButton.buttonType","roundRect"); b.putClientProperty("FlatLaf.style","arc: 8; background:#1E3A5F; hoverBackground:#2A4A7A; borderWidth:0"); b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR)); return b; }
    public static JTextField createStyledField(String txt,int cols){ JTextField f=new JTextField(txt,cols); f.setFont(fontMain(Font.PLAIN,11)); f.setBorder(new CompoundBorder(new LineBorder(BORDER_BLUE,1,false), new EmptyBorder(4,7,4,7))); f.setBackground(Color.WHITE); return f; }
    public static JLabel styledLabel(String txt,Color c){ JLabel l=new JLabel(txt); l.setFont(fontMain(Font.BOLD,9)); l.setForeground(c); return l; }
}
