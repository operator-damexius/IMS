package com.pos.ui;

import com.pos.core.DatabaseManager;
import org.jfree.chart.ChartFactory;
import org.jfree.chart.JFreeChart;
import org.jfree.chart.plot.CategoryPlot;
import org.jfree.chart.plot.PlotOrientation;
import org.jfree.data.category.DefaultCategoryDataset;
import javax.swing.*;
import javax.swing.border.*;
import java.awt.*;
import java.sql.*;

public class AnalyticsPanel extends JPanel {
    private static final Color NAVY_DARK = new Color(10,38,71);
    private static final Color NAVY = new Color(20,66,114);
    private static final Color LIGHT_BLUE = new Color(232,244,255);
    private static final Color BORDER_BLUE = new Color(184,212,240);
    private static final Color TEXT_DARK = new Color(15,30,55);

    public AnalyticsPanel(){
        setBackground(Color.WHITE);
        setLayout(new BorderLayout(8,8));
        setBorder(new EmptyBorder(8,8,8,8));
        add(createHeader(), BorderLayout.NORTH);
        JPanel center = new JPanel(new GridLayout(0,1,8,8));
        center.setBackground(Color.WHITE);
        center.add(createKpiRow());
        center.add(createChartsRow());
        center.add(createTableRow());
        add(new JScrollPane(center){{
            setBorder(null); getViewport().setBackground(Color.WHITE); getVerticalScrollBar().setUnitIncrement(16);
        }}, BorderLayout.CENTER);
        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6,6));
        bottom.setBackground(Color.WHITE);
        JButton refresh = new JButton("REFRESH ANALYTICS");
        refresh.setFont(new Font("Segoe UI", Font.BOLD, 10)); refresh.setBackground(NAVY); refresh.setForeground(Color.WHITE);
        refresh.setFocusPainted(false); refresh.setBorder(new CompoundBorder(new LineBorder(NAVY.darker(),1,false), new EmptyBorder(4,9,4,9)));
        refresh.addActionListener(e-> refresh());
        bottom.add(refresh);
        add(bottom, BorderLayout.SOUTH);
    }

    private JPanel createHeader(){
        JPanel h = new JPanel(new BorderLayout());
        h.setBackground(LIGHT_BLUE);
        h.setBorder(new CompoundBorder(new MatteBorder(0,0,1,0,BORDER_BLUE), new EmptyBorder(8,12,8,12)));
        JLabel t = new JLabel("ANALYTICS | FULL SCALE | IMPORTANT METRICS");
        t.setFont(new Font("Segoe UI", Font.BOLD, 12)); t.setForeground(NAVY_DARK);
        JLabel s = new JLabel("Revenue • COGS • Profit • Margin • Stock Valuation • OEE • Scale KG • Orders");
        s.setFont(new Font("Segoe UI", Font.PLAIN, 9)); s.setForeground(new Color(32,83,117));
        h.add(t, BorderLayout.WEST); h.add(s, BorderLayout.EAST);
        return h;
    }

    private JPanel createKpiRow(){
        JPanel row = new JPanel(new GridLayout(1,0,8,0));
        row.setBackground(Color.WHITE);
        // fetch KPIs
        double revenue=0,cogs=0,profit=0,margin=0,inventoryVal=0;
        int ordersToday=0, lowStock=0, openWo=0;
        try(Connection c=DatabaseManager.connect()){
            try(ResultSet rs=c.createStatement().executeQuery("SELECT ROUND(SUM(soi.subtotal),2), ROUND(SUM(soi.quantity*soi.unit_cost),2) FROM sales_order_items soi JOIN sales_orders so ON soi.order_id=so.id WHERE DATE(so.created_at)=DATE('now')")){
                if(rs.next()){ revenue=rs.getDouble(1); cogs=rs.getDouble(2); profit=revenue-cogs; margin=revenue>0?profit/revenue*100:0; }
            }
            try(ResultSet rs=c.createStatement().executeQuery("SELECT ROUND(SUM(stock*avg_cost),2) FROM (SELECT p.avg_cost, COALESCE(SUM(sl.quantity_change),0) as stock FROM products p LEFT JOIN stock_ledger sl ON sl.product_id=p.id GROUP BY p.id)")){
                if(rs.next()) inventoryVal=rs.getDouble(1);
            }
            try(ResultSet rs=c.createStatement().executeQuery("SELECT COUNT(*) FROM sales_orders WHERE DATE(created_at)=DATE('now')")){
                if(rs.next()) ordersToday=rs.getInt(1);
            }
            try(ResultSet rs=c.createStatement().executeQuery("SELECT COUNT(*) FROM (SELECT p.id FROM products p LEFT JOIN (SELECT product_id, SUM(quantity_change) as s FROM stock_ledger GROUP BY product_id) sl ON sl.product_id=p.id WHERE COALESCE(s,0) <= p.reorder_level)")){
                if(rs.next()) lowStock=rs.getInt(1);
            }
            try(ResultSet rs=c.createStatement().executeQuery("SELECT COUNT(*) FROM work_orders WHERE status='OPEN'")){
                if(rs.next()) openWo=rs.getInt(1);
            }
        }catch(Exception e){}
        String cur = DatabaseManager.getSetting("currency_symbol","");
        row.add(kpiBox("REVENUE TODAY", cur+String.format("%.2f", revenue), new Color(20,66,114)));
        row.add(kpiBox("COGS TODAY", cur+String.format("%.2f", cogs), new Color(160,80,20)));
        row.add(kpiBox("PROFIT TODAY", cur+String.format("%.2f", profit), profit>=0?new Color(0,150,80):new Color(220,50,50)));
        row.add(kpiBox("MARGIN", String.format("%.1f%%", margin), margin>=20?new Color(0,150,80):new Color(220,50,50)));
        row.add(kpiBox("INVENTORY VAL", cur+String.format("%.0f", inventoryVal), new Color(100,60,140)));
        row.add(kpiBox("ORDERS TODAY", String.valueOf(ordersToday), new Color(20,66,114)));
        row.add(kpiBox("LOW STOCK", String.valueOf(lowStock), lowStock>0?new Color(220,50,50):new Color(0,150,80)));
        row.add(kpiBox("OPEN WO", String.valueOf(openWo), new Color(100,100,100)));
        return row;
    }

    private JPanel kpiBox(String label, String value, Color c){
        JPanel b=new JPanel(new BorderLayout());
        b.setBackground(Color.WHITE); b.setBorder(new CompoundBorder(new LineBorder(c,2,false), new EmptyBorder(6,4,6,4)));
        JLabel l=new JLabel(label, SwingConstants.CENTER); l.setFont(new Font("Segoe UI", Font.BOLD, 8)); l.setForeground(c);
        JLabel v=new JLabel(value, SwingConstants.CENTER); v.setFont(new Font("Segoe UI", Font.BOLD, 13)); v.setForeground(c);
        b.add(l, BorderLayout.NORTH); b.add(v, BorderLayout.CENTER);
        return b;
    }

    private JPanel createChartsRow(){
        JPanel row = new JPanel(new GridLayout(1,2,8,0));
        row.setBackground(Color.WHITE);
        row.add(createSalesTrendChart());
        row.add(createProfitChart());
        return row;
    }

    private JPanel createSalesTrendChart(){
        DefaultCategoryDataset ds=new DefaultCategoryDataset();
        try(Connection c=DatabaseManager.connect(); Statement st=c.createStatement(); ResultSet rs=st.executeQuery("SELECT DATE(created_at) as d, ROUND(SUM(total_amount),2) as tot FROM sales_orders WHERE DATE(created_at)>=DATE('now','-6 days') GROUP BY DATE(created_at) ORDER BY d")){
            while(rs.next()) ds.addValue(rs.getDouble(2), "SALES", rs.getString(1));
            if(ds.getColumnCount()==0) ds.addValue(0,"SALES","No data");
        }catch(Exception e){ ds.addValue(0,"SALES","ERR"); }
        JFreeChart chart=ChartFactory.createBarChart("SALES TREND 7D (FULL SCALE)", "DATE", "TOTAL", ds, PlotOrientation.VERTICAL, false, true, false);
        chart.setBackgroundPaint(Color.WHITE); chart.getTitle().setFont(new Font("Segoe UI", Font.BOLD, 13)); chart.getTitle().setPaint(new Color(10,38,71));
        CategoryPlot p=(CategoryPlot)chart.getPlot(); p.setBackgroundPaint(Color.WHITE); p.setOutlineVisible(false); p.setRangeGridlinePaint(new Color(226,232,240)); p.setRangeGridlinesVisible(true); p.setDomainGridlinesVisible(false);
        p.getDomainAxis().setTickLabelFont(new Font("Segoe UI", Font.PLAIN, 8)); p.getRangeAxis().setTickLabelFont(new Font("Segoe UI", Font.PLAIN, 9));
        { org.jfree.chart.renderer.category.BarRenderer br=(org.jfree.chart.renderer.category.BarRenderer)((org.jfree.chart.plot.CategoryPlot)chart.getPlot()).getRenderer(); br.setShadowVisible(false); br.setBarPainter(new org.jfree.chart.renderer.category.StandardBarPainter()); br.setItemMargin(0.25); br.setMaximumBarWidth(0.12); br.setSeriesPaint(0,new Color(37,99,235)); try{br.setSeriesPaint(1,new Color(16,185,129));}catch(Exception ignored){} br.setDrawBarOutline(false); } org.jfree.chart.ChartPanel cp=new org.jfree.chart.ChartPanel(chart); cp.setMouseWheelEnabled(true); cp.setDismissDelay(Integer.MAX_VALUE); cp.setBorder(new LineBorder(BORDER_BLUE,1,false));
        return cp;
    }

    private JPanel createProfitChart(){
        DefaultCategoryDataset ds=new DefaultCategoryDataset();
        try(Connection c=DatabaseManager.connect(); Statement st=c.createStatement(); ResultSet rs=st.executeQuery("SELECT DATE(so.created_at) as d, ROUND(SUM(soi.subtotal),2) as rev, ROUND(SUM(soi.quantity*soi.unit_cost),2) as cogs FROM sales_order_items soi JOIN sales_orders so ON soi.order_id=so.id WHERE DATE(so.created_at)>=DATE('now','-6 days') GROUP BY DATE(so.created_at) ORDER BY d")){
            while(rs.next()){ ds.addValue(rs.getDouble(2), "REVENUE", rs.getString(1)); ds.addValue(rs.getDouble(3), "COGS", rs.getString(1)); }
            if(ds.getColumnCount()==0) ds.addValue(0,"REVENUE","No data");
        }catch(Exception e){ ds.addValue(0,"REVENUE","ERR"); }
        JFreeChart chart=ChartFactory.createBarChart("PROFIT vs COGS 7D (IMPORTANT SCALE)", "DATE", "AMOUNT", ds, PlotOrientation.VERTICAL, true, true, false);
        chart.setBackgroundPaint(Color.WHITE); chart.getTitle().setFont(new Font("Segoe UI", Font.BOLD, 13)); chart.getTitle().setPaint(new Color(10,38,71));
        CategoryPlot p=(CategoryPlot)chart.getPlot(); p.setBackgroundPaint(Color.WHITE); p.setOutlineVisible(false); p.setRangeGridlinePaint(new Color(226,232,240)); p.setRangeGridlinesVisible(true); p.setDomainGridlinesVisible(false);
        p.getDomainAxis().setTickLabelFont(new Font("Segoe UI", Font.PLAIN, 8)); p.getRangeAxis().setTickLabelFont(new Font("Segoe UI", Font.PLAIN, 9));
        { org.jfree.chart.renderer.category.BarRenderer br=(org.jfree.chart.renderer.category.BarRenderer)((org.jfree.chart.plot.CategoryPlot)chart.getPlot()).getRenderer(); br.setShadowVisible(false); br.setBarPainter(new org.jfree.chart.renderer.category.StandardBarPainter()); br.setItemMargin(0.25); br.setMaximumBarWidth(0.12); br.setSeriesPaint(0,new Color(37,99,235)); try{br.setSeriesPaint(1,new Color(16,185,129));}catch(Exception ignored){} br.setDrawBarOutline(false); } org.jfree.chart.ChartPanel cp=new org.jfree.chart.ChartPanel(chart); cp.setMouseWheelEnabled(true); cp.setDismissDelay(Integer.MAX_VALUE); cp.setBorder(new LineBorder(BORDER_BLUE,1,false));
        return cp;
    }

    private JPanel createTableRow(){
        JPanel p=new JPanel(new BorderLayout(4,4));
        p.setBackground(Color.WHITE);
        p.setBorder(new LineBorder(BORDER_BLUE,1,false));
        JLabel h=new JLabel(" TOP PRODUCTS BY REVENUE (FULL SCALE DETAIL) ");
        h.setFont(new Font("Segoe UI", Font.BOLD, 10)); h.setForeground(NAVY); h.setBorder(new EmptyBorder(6,8,6,8));
        p.add(h, BorderLayout.NORTH);
        String[] cols={"RANK","SKU","PRODUCT","QTY SOLD","REVENUE","COGS","PROFIT"};
        DefaultListModel<String> model=new DefaultListModel<>();
        JTable t=new JTable(new javax.swing.table.DefaultTableModel(cols,0){
            public boolean isCellEditable(int r,int c){ return false; }
        });
        t.setFont(new Font("Segoe UI", Font.PLAIN, 10)); t.setRowHeight(22);
        // style header
        t.getTableHeader().setBackground(NAVY); t.getTableHeader().setForeground(Color.WHITE);
        t.getTableHeader().setFont(new Font("Segoe UI", Font.BOLD, 10));
        try(Connection c=DatabaseManager.connect(); Statement st=c.createStatement(); ResultSet rs=st.executeQuery("SELECT p.sku, p.name, SUM(soi.quantity) as qty, ROUND(SUM(soi.subtotal),2) as rev, ROUND(SUM(soi.quantity*soi.unit_cost),2) as cogs FROM sales_order_items soi JOIN products p ON p.id=soi.product_id JOIN sales_orders so ON so.id=soi.order_id GROUP BY p.id ORDER BY rev DESC LIMIT 10")){
            int rank=1;
            while(rs.next()){
                double rev=rs.getDouble(4), cogs=rs.getDouble(5);
                ((javax.swing.table.DefaultTableModel)t.getModel()).addRow(new Object[]{rank++, rs.getString(1), rs.getString(2), rs.getDouble(3), String.format("%.2f",rev), String.format("%.2f",cogs), String.format("%.2f",rev-cogs)});
            }
        }catch(Exception e){}
        JScrollPane sp=new JScrollPane(t); sp.setBorder(null); sp.setPreferredSize(new Dimension(0,180));
        p.add(sp, BorderLayout.CENTER);
        return p;
    }

    public void refresh(){
        removeAll();
        setLayout(new BorderLayout(8,8));
        add(createHeader(), BorderLayout.NORTH);
        JPanel center=new JPanel(new GridLayout(0,1,8,8));
        center.setBackground(Color.WHITE);
        center.add(createKpiRow()); center.add(createChartsRow()); center.add(createTableRow());
        add(new JScrollPane(center){{ setBorder(null); getViewport().setBackground(Color.WHITE); }}, BorderLayout.CENTER);
        revalidate(); repaint();
    }
}
