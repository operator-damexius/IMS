package com.pos.ui;

import com.pos.core.DatabaseManager;
import org.jfree.chart.ChartFactory;
import org.jfree.chart.JFreeChart;
import org.jfree.chart.plot.CategoryPlot;
import org.jfree.chart.plot.PlotOrientation;
import org.jfree.data.category.DefaultCategoryDataset;
import javax.swing.*;
import javax.swing.border.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.sql.*;

public class ProfitLossPanel extends JPanel {
    private static final Color NAVY_DARK = new Color(10,38,71);
    private static final Color NAVY = new Color(20,66,114);
    private static final Color LIGHT_BLUE = new Color(232,244,255);
    private static final Color BORDER_BLUE = new Color(184,212,240);
    private String period = "30d";
    private JComboBox<String> periodBox;

    public ProfitLossPanel(){
        setBackground(Color.WHITE);
        setLayout(new BorderLayout(8,8));
        setBorder(new EmptyBorder(8,8,8,8));
        add(createHeader(), BorderLayout.NORTH);
        JPanel center = new JPanel(new BorderLayout(8,8));
        center.setBackground(Color.WHITE);
        center.add(createKpi(), BorderLayout.NORTH);
        center.add(createChart(), BorderLayout.CENTER);
        center.add(createTable(), BorderLayout.SOUTH);
        add(new JScrollPane(center){{setBorder(null); getViewport().setBackground(Color.WHITE);}}, BorderLayout.CENTER);
        JPanel bot = new JPanel(new FlowLayout(FlowLayout.RIGHT,6,6)); bot.setBackground(Color.WHITE);
        JButton ref = new JButton("REFRESH P&L"); ref.setFont(new Font("Segoe UI", Font.BOLD, 10)); ref.setBackground(NAVY); ref.setForeground(Color.WHITE); ref.setFocusPainted(false); ref.setBorder(new CompoundBorder(new LineBorder(NAVY.darker(),1,false), new EmptyBorder(4,9,4,9)));
        ref.addActionListener(e-> refresh()); bot.add(ref); add(bot, BorderLayout.SOUTH);
    }

    private JPanel createHeader(){
        JPanel h=new JPanel(new BorderLayout()); h.setBackground(LIGHT_BLUE); h.setBorder(new CompoundBorder(new MatteBorder(0,0,1,0,BORDER_BLUE), new EmptyBorder(8,12,8,12)));
        JLabel t=new JLabel("PROFIT & LOSS | FULL P&L STATEMENT"); t.setFont(new Font("Segoe UI", Font.BOLD, 12)); t.setForeground(NAVY_DARK);
        periodBox=new JComboBox<>(new String[]{"Today","7 days","30 days","This Month","All"}); periodBox.setSelectedIndex(2); periodBox.setFont(new Font("Segoe UI", Font.PLAIN, 10));
        periodBox.addActionListener(e->{ String s=(String)periodBox.getSelectedItem(); if(s.equals("Today")) period="1d"; else if(s.equals("7 days")) period="7d"; else if(s.equals("30 days")) period="30d"; else if(s.equals("This Month")) period="month"; else period="all"; refresh(); });
        JPanel right=new JPanel(new FlowLayout(FlowLayout.RIGHT,6,0)); right.setOpaque(false); right.add(new JLabel("Period:")); right.add(periodBox);
        h.add(t, BorderLayout.WEST); h.add(right, BorderLayout.EAST); return h;
    }

    private String whereClause(){
        if(period.equals("1d")) return "DATE(so.created_at)=DATE('now')";
        if(period.equals("7d")) return "DATE(so.created_at)>=DATE('now','-6 days')";
        if(period.equals("30d")) return "DATE(so.created_at)>=DATE('now','-29 days')";
        if(period.equals("month")) return "strftime('%Y-%m',so.created_at)=strftime('%Y-%m','now')";
        return "1=1";
    }

    private JPanel createKpi(){
        JPanel row=new JPanel(new GridLayout(1,0,8,0)); row.setBackground(Color.WHITE);
        double revenue=0,cogs=0,expenses=0;
        try(Connection c=DatabaseManager.connect()){
            try(ResultSet rs=c.createStatement().executeQuery("SELECT COALESCE(ROUND(SUM(soi.subtotal),2),0), COALESCE(ROUND(SUM(soi.quantity*soi.unit_cost),2),0) FROM sales_order_items soi JOIN sales_orders so ON soi.order_id=so.id WHERE "+whereClause())){
                if(rs.next()){ revenue=rs.getDouble(1); cogs=rs.getDouble(2); }
            }
            try(ResultSet rs=c.createStatement().executeQuery("SELECT COALESCE(ROUND(SUM(amount),2),0) FROM expenses WHERE "+whereClause().replace("so.created_at","date"))){
                if(rs.next()) expenses=rs.getDouble(1);
            }
            // also journal expenses
            try(ResultSet rs=c.createStatement().executeQuery("SELECT COALESCE(SUM(credit),0) FROM journal_lines jl JOIN journal_entries je ON jl.journal_entry_id=je.id JOIN accounts a ON jl.account_id=a.id WHERE a.account_type='Expense' AND "+whereClause().replace("so.created_at","je.posted_at"))){
                if(rs.next()) expenses+=rs.getDouble(1);
            }
        }catch(Exception e){}
        double gross=revenue-cogs, net=gross-expenses, margin=revenue>0?net/revenue*100:0;
        String cur=DatabaseManager.getSetting("currency_symbol","");
        row.add(kpiBox("REVENUE", cur+String.format("%.2f",revenue), new Color(20,66,114)));
        row.add(kpiBox("COGS", cur+String.format("%.2f",cogs), new Color(160,80,20)));
        row.add(kpiBox("GROSS", cur+String.format("%.2f",gross), gross>=0?new Color(0,150,80):new Color(220,50,50)));
        row.add(kpiBox("EXPENSES", cur+String.format("%.2f",expenses), new Color(140,40,40)));
        row.add(kpiBox("NET PROFIT", cur+String.format("%.2f",net), net>=0?new Color(0,150,80):new Color(220,50,50)));
        row.add(kpiBox("MARGIN", String.format("%.1f%%",margin), margin>=15?new Color(0,150,80):new Color(220,50,50)));
        return row;
    }

    private JPanel kpiBox(String l,String v,Color c){
        JPanel b=new JPanel(new BorderLayout()); b.setBackground(Color.WHITE); b.setBorder(new CompoundBorder(new LineBorder(c,2,false), new EmptyBorder(6,4,6,4)));
        JLabel la=new JLabel(l, SwingConstants.CENTER); la.setFont(new Font("Segoe UI", Font.BOLD, 8)); la.setForeground(c);
        JLabel va=new JLabel(v, SwingConstants.CENTER); va.setFont(new Font("Segoe UI", Font.BOLD, 12)); va.setForeground(c);
        b.add(la, BorderLayout.NORTH); b.add(va, BorderLayout.CENTER); return b;
    }

    private JPanel createChart(){
        DefaultCategoryDataset ds=new DefaultCategoryDataset();
        try(Connection c=DatabaseManager.connect(); Statement st=c.createStatement(); ResultSet rs=st.executeQuery(
            "SELECT DATE(so.created_at) as d, ROUND(SUM(soi.subtotal),2) as rev, ROUND(SUM(soi.quantity*soi.unit_cost),2) as cogs FROM sales_order_items soi JOIN sales_orders so ON soi.order_id=so.id WHERE "+whereClause()+" GROUP BY DATE(so.created_at) ORDER BY d")){
            while(rs.next()){ ds.addValue(rs.getDouble(2), "REVENUE", rs.getString(1)); ds.addValue(rs.getDouble(3), "COGS", rs.getString(1)); }
            if(ds.getColumnCount()==0) ds.addValue(0,"REVENUE","No data");
        }catch(Exception e){ ds.addValue(0,"REVENUE","ERR"); }
        JFreeChart chart=ChartFactory.createBarChart("P&L TREND (REVENUE vs COGS)", "DATE", "AMOUNT", ds, PlotOrientation.VERTICAL, true, true, false);
        chart.setBackgroundPaint(Color.WHITE); chart.getTitle().setFont(new Font("Segoe UI", Font.BOLD, 13)); chart.getTitle().setPaint(new Color(10,38,71));
        CategoryPlot p=(CategoryPlot)chart.getPlot(); p.setBackgroundPaint(Color.WHITE); p.setOutlineVisible(false); p.setRangeGridlinePaint(new Color(226,232,240)); p.setRangeGridlinesVisible(true); p.setDomainGridlinesVisible(false);
        { org.jfree.chart.renderer.category.BarRenderer br=(org.jfree.chart.renderer.category.BarRenderer)((org.jfree.chart.plot.CategoryPlot)chart.getPlot()).getRenderer(); br.setShadowVisible(false); br.setBarPainter(new org.jfree.chart.renderer.category.StandardBarPainter()); br.setItemMargin(0.25); br.setMaximumBarWidth(0.12); br.setSeriesPaint(0,new Color(37,99,235)); try{br.setSeriesPaint(1,new Color(16,185,129));}catch(Exception ignored){} br.setDrawBarOutline(false); } org.jfree.chart.ChartPanel cp=new org.jfree.chart.ChartPanel(chart); cp.setMouseWheelEnabled(true); cp.setDismissDelay(Integer.MAX_VALUE); cp.setBorder(new LineBorder(BORDER_BLUE,1,false)); return cp;
    }

    private JPanel createTable(){
        JPanel p=new JPanel(new BorderLayout(4,4)); p.setBackground(Color.WHITE); p.setBorder(new LineBorder(BORDER_BLUE,1,false));
        JLabel h=new JLabel(" P&L DETAIL BY DAY "); h.setFont(new Font("Segoe UI", Font.BOLD, 10)); h.setForeground(NAVY); h.setBorder(new EmptyBorder(6,8,6,8)); p.add(h, BorderLayout.NORTH);
        String[] cols={"DATE","REVENUE","COGS","GROSS","EXPENSES","NET","MARGIN"};
        DefaultTableModel m=new DefaultTableModel(cols,0){ public boolean isCellEditable(int r,int c){ return false; }};
        JTable t=new JTable(m); t.setFont(new Font("Segoe UI", Font.PLAIN, 10)); t.setRowHeight(22);
        t.getTableHeader().setBackground(NAVY); t.getTableHeader().setForeground(Color.WHITE); t.getTableHeader().setFont(new Font("Segoe UI", Font.BOLD, 10));
        try(Connection c=DatabaseManager.connect(); Statement st=c.createStatement(); ResultSet rs=st.executeQuery(
            "SELECT DATE(so.created_at) as d, ROUND(SUM(soi.subtotal),2) as rev, ROUND(SUM(soi.quantity*soi.unit_cost),2) as cogs FROM sales_order_items soi JOIN sales_orders so ON soi.order_id=so.id WHERE "+whereClause()+" GROUP BY DATE(so.created_at) ORDER BY d DESC LIMIT 30")){
            while(rs.next()){
                double rev=rs.getDouble(2), cogs=rs.getDouble(3), gross=rev-cogs;
                double exp=0; try(Connection c2=DatabaseManager.connect(); Statement s2=c2.createStatement(); ResultSet r2=s2.executeQuery("SELECT COALESCE(SUM(amount),0) FROM expenses WHERE DATE(date)='"+rs.getString(1)+"'")){ if(r2.next()) exp=r2.getDouble(1); }catch(Exception e){}
                double net=gross-exp; double margin=rev>0?net/rev*100:0;
                m.addRow(new Object[]{rs.getString(1), String.format("%.2f",rev), String.format("%.2f",cogs), String.format("%.2f",gross), String.format("%.2f",exp), String.format("%.2f",net), String.format("%.1f%%",margin)});
            }
        }catch(Exception e){}
        JScrollPane sp=new JScrollPane(t); sp.setBorder(null); sp.setPreferredSize(new Dimension(0,220)); p.add(sp, BorderLayout.CENTER); return p;
    }

    public void refresh(){
        removeAll(); setLayout(new BorderLayout(8,8)); setBorder(new EmptyBorder(8,8,8,8));
        add(createHeader(), BorderLayout.NORTH);
        JPanel center=new JPanel(new BorderLayout(8,8)); center.setBackground(Color.WHITE);
        center.add(createKpi(), BorderLayout.NORTH); center.add(createChart(), BorderLayout.CENTER); center.add(createTable(), BorderLayout.SOUTH);
        add(new JScrollPane(center){{setBorder(null); getViewport().setBackground(Color.WHITE);}}, BorderLayout.CENTER);
        JPanel bot=new JPanel(new FlowLayout(FlowLayout.RIGHT)); bot.setBackground(Color.WHITE);
        JButton r=new JButton("REFRESH"); r.setBackground(NAVY); r.setForeground(Color.WHITE); r.setFont(new Font("Segoe UI", Font.BOLD, 10)); r.addActionListener(e->refresh()); bot.add(r); add(bot, BorderLayout.SOUTH);
        revalidate(); repaint();
    }
}
