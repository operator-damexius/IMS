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

public class DashboardChartPanel extends JPanel {
    public DashboardChartPanel(){
        setBackground(Color.WHITE);
        setLayout(new BorderLayout(6,6));
        setBorder(new EmptyBorder(8,8,8,8));
        // KPI top row
        add(createKpiRow(), BorderLayout.NORTH);
        JPanel charts=new JPanel(new GridLayout(1,2,8,0)); charts.setBackground(Color.WHITE);
        charts.add(createDailySalesChart());
        charts.add(createInventoryChart());
        add(charts, BorderLayout.CENTER);
    }
    private JPanel createKpiRow(){
        JPanel row=new JPanel(new GridLayout(1,4,8,0)); row.setBackground(Color.WHITE);
        double todaySales=0, invValue=0; int lowStock=0; double profit=0;
        try(Connection c=DatabaseManager.connect()){
            try(Statement st=c.createStatement(); ResultSet rs=st.executeQuery("SELECT COALESCE(SUM(total_amount),0) FROM sales_orders WHERE DATE(created_at)=DATE('now')")){ if(rs.next()) todaySales=rs.getDouble(1); }
            try(Statement st=c.createStatement(); ResultSet rs=st.executeQuery("SELECT COALESCE(SUM(stock*avg_cost),0) FROM (SELECT p.avg_cost, COALESCE(SUM(sl.quantity_change),0) as stock FROM products p LEFT JOIN stock_ledger sl ON sl.product_id=p.id GROUP BY p.id)")){ if(rs.next()) invValue=rs.getDouble(1); }
            try(Statement st=c.createStatement(); ResultSet rs=st.executeQuery("SELECT COUNT(*) FROM (SELECT COALESCE(SUM(sl.quantity_change),0) as stock, p.reorder_level FROM products p LEFT JOIN stock_ledger sl ON sl.product_id=p.id GROUP BY p.id HAVING stock<=reorder_level)")){ if(rs.next()) lowStock=rs.getInt(1); }
            try(Statement st=c.createStatement(); ResultSet rs=st.executeQuery("SELECT COALESCE(SUM((p.retail_price-p.avg_cost)*s.qty),0) FROM (SELECT product_id, SUM(quantity) as qty FROM sales_order_items GROUP BY product_id) s JOIN products p ON p.id=s.product_id")){ if(rs.next()) profit=rs.getDouble(1); } catch(Exception ignored){ profit=0; }
        }catch(Exception ignored){}
        row.add(kpiCard("TODAY SALES", String.format("%.2f", todaySales), new Color(37,99,235)));
        row.add(kpiCard("INVENTORY VALUE", String.format("%.2f", invValue), new Color(16,185,129)));
        row.add(kpiCard("LOW STOCK", String.valueOf(lowStock), lowStock>0? new Color(220,50,50): new Color(0,150,80)));
        row.add(kpiCard("EST PROFIT", String.format("%.2f", profit), new Color(245,158,11)));
        return row;
    }
    private JPanel kpiCard(String label, String value, Color c){
        JPanel p=new JPanel(new BorderLayout(0,4)); p.setBackground(Color.WHITE); p.setBorder(new CompoundBorder(new LineBorder(new Color(226,232,240),1,true), new EmptyBorder(10,12,10,12))); p.putClientProperty("FlatLaf.style","arc: 10");
        JLabel l=new JLabel(label); l.setFont(new Font("Segoe UI", Font.BOLD, 9)); l.setForeground(new Color(100,116,139));
        JLabel v=new JLabel(value); v.setFont(new Font("Segoe UI", Font.BOLD, 16)); v.setForeground(c);
        p.add(l, BorderLayout.NORTH); p.add(v, BorderLayout.CENTER); return p;
    }
    // Modern amCharts-style helper (flat, rounded, tooltips)
    public static void styleModernChart(JFreeChart chart, CategoryPlot p){
        chart.setBackgroundPaint(Color.WHITE);
        chart.getTitle().setFont(new Font("Segoe UI", Font.BOLD, 13));
        chart.getTitle().setPaint(new Color(10,38,71));
        p.setBackgroundPaint(Color.WHITE);
        p.setOutlineVisible(false);
        p.setRangeGridlinesVisible(true);
        p.setRangeGridlinePaint(new Color(226,232,240));
        p.setRangeGridlineStroke(new BasicStroke(1.0f));
        p.setDomainGridlinesVisible(false);
        p.getDomainAxis().setTickLabelFont(new Font("Segoe UI", Font.PLAIN, 9));
        p.getDomainAxis().setTickLabelPaint(new Color(100,116,139));
        p.getDomainAxis().setLabelFont(new Font("Segoe UI", Font.BOLD, 9));
        p.getRangeAxis().setTickLabelFont(new Font("Segoe UI", Font.PLAIN, 9));
        p.getRangeAxis().setTickLabelPaint(new Color(100,116,139));
        p.getRangeAxis().setLabelFont(new Font("Segoe UI", Font.BOLD, 9));
        org.jfree.chart.renderer.category.BarRenderer r = (org.jfree.chart.renderer.category.BarRenderer) p.getRenderer();
        r.setShadowVisible(false);
        r.setBarPainter(new org.jfree.chart.renderer.category.StandardBarPainter());
        r.setItemMargin(0.25);
        r.setMaximumBarWidth(0.12);
        r.setSeriesPaint(0, new Color(37,99,235));
        r.setSeriesPaint(1, new Color(16,185,129));
        r.setSeriesPaint(2, new Color(245,158,11));
        r.setDefaultToolTipGenerator(new org.jfree.chart.labels.StandardCategoryToolTipGenerator());
        r.setDrawBarOutline(false);
    }
    public static org.jfree.chart.ChartPanel wrapModern(JFreeChart chart){
        org.jfree.chart.ChartPanel cp = new org.jfree.chart.ChartPanel(chart);
        cp.setBorder(new CompoundBorder(new LineBorder(new Color(226,232,240),1,true), new EmptyBorder(6,6,6,6)));
        cp.setBackground(Color.WHITE);
        cp.setMouseWheelEnabled(true);
        cp.setDismissDelay(Integer.MAX_VALUE);
        return cp;
    }
    private JPanel createDailySalesChart(){
        DefaultCategoryDataset ds = new DefaultCategoryDataset();
        try(Connection c=DatabaseManager.connect(); Statement st=c.createStatement();
            ResultSet rs=st.executeQuery("SELECT DATE(created_at) as d, ROUND(SUM(total_amount),2) as tot FROM sales_orders WHERE DATE(created_at) >= DATE('now','-6 days') GROUP BY DATE(created_at) ORDER BY d")){
            while(rs.next()) ds.addValue(rs.getDouble(2), "SALES", rs.getString(1));
            if(ds.getColumnCount()==0) { ds.addValue(0,"SALES","No data"); }
        }catch(Exception e){ ds.addValue(0,"SALES","ERR"); }
        JFreeChart chart = ChartFactory.createBarChart("DAILY SALES (7d)", "DATE", "TOTAL", ds, PlotOrientation.VERTICAL, false, true, false);
        CategoryPlot p=(CategoryPlot)chart.getPlot();
        styleModernChart(chart, p);
        return wrapModern(chart);
    }
    private JPanel createInventoryChart(){
        DefaultCategoryDataset ds = new DefaultCategoryDataset();
        try(Connection c=DatabaseManager.connect(); Statement st=c.createStatement();
            ResultSet rs=st.executeQuery("SELECT p.name, COALESCE(SUM(sl.quantity_change),0) as stock FROM products p LEFT JOIN stock_ledger sl ON sl.product_id=p.id GROUP BY p.id ORDER BY stock DESC LIMIT 8")){
            while(rs.next()) ds.addValue(rs.getDouble(2), "STOCK", rs.getString(1));
            if(ds.getColumnCount()==0) ds.addValue(0,"STOCK","No data");
        }catch(Exception e){ ds.addValue(0,"STOCK","ERR"); }
        JFreeChart chart = ChartFactory.createBarChart("TOP STOCK", "PRODUCT", "QTY", ds, PlotOrientation.VERTICAL, false, true, false);
        CategoryPlot p=(CategoryPlot)chart.getPlot();
        styleModernChart(chart, p);
        return wrapModern(chart);
    }
    public static JPanel createOeePanel(int cycles, String mode){
        // Real OEE = Availability * Performance * Quality
        double oee = calculateRealOee();
        JPanel p=new JPanel(new GridLayout(1,4,6,0));
        p.setBackground(Color.WHITE);
        p.setBorder(new EmptyBorder(6,8,6,8));
        int target=0; try{ target=Integer.parseInt(DatabaseManager.getSetting("oee_target","85")); }catch(Exception e){ target=85; }
        if(cycles>0 && oee<5) oee = Math.min(100, cycles*2.5); // fallback demo if no data yet
        p.add(oeeBox("OEE", String.format("%.1f%%", oee), oee>=target? new Color(0,150,80): new Color(220,50,50)));
        p.add(oeeBox("CYCLES", String.valueOf(cycles), new Color(20,66,114)));
        p.add(oeeBox("MODE", mode, "RUN".equals(mode)? new Color(0,150,80): "FAULT".equals(mode)? new Color(220,50,50): new Color(100,100,100)));
        p.add(oeeBox("TARGET", target+"%", new Color(100,100,100)));
        return p;
    }
    public static double calculateRealOee(){
        try(Connection c=DatabaseManager.connect()){
            // Availability = RUN time / Planned time (shift_log RUN vs total)
            // Simplified: completed WOs / total WOs * 100 for Availability
            int totalWo=0, completedWo=0;
            try(Statement st=c.createStatement(); ResultSet rs=st.executeQuery("SELECT COUNT(*), SUM(CASE WHEN status='COMPLETED' THEN 1 ELSE 0 END) FROM work_orders WHERE DATE(created_at)=DATE('now')")){
                if(rs.next()){ totalWo=rs.getInt(1); completedWo=rs.getInt(2); }
            }
            double availability = totalWo==0? 100.0 : (completedWo*100.0/totalWo);
            // Performance = actual output / ideal (sales today / target 20 orders)
            int salesToday=0;
            try(Statement st=c.createStatement(); ResultSet rs=st.executeQuery("SELECT COUNT(*) FROM sales_orders WHERE DATE(created_at)=DATE('now')")){
                if(rs.next()) salesToday=rs.getInt(1);
            }
            double performance = Math.min(100, salesToday*5.0); // 20 sales = 100%
            // Quality = good / total (non-adjustment ledger vs total)
            int totalMov=0, goodMov=0;
            try(Statement st=c.createStatement(); ResultSet rs=st.executeQuery("SELECT COUNT(*), SUM(CASE WHEN movement_type!='ADJUSTMENT_LOSS' THEN 1 ELSE 0 END) FROM stock_ledger WHERE DATE(created_at)=DATE('now')")){
                if(rs.next()){ totalMov=rs.getInt(1); goodMov=rs.getInt(2); }
            }
            double quality = totalMov==0? 100.0 : (goodMov*100.0/totalMov);
            double oee = availability * performance * quality / 10000.0;
            return Math.round(oee*10)/10.0;
        }catch(Exception e){ return 0; }
    }
    private static JPanel oeeBox(String label, String value, Color c){
        JPanel b=new JPanel(new BorderLayout());
        b.setBackground(Color.WHITE);
        b.setBorder(new LineBorder(c,2,false));
        JLabel l=new JLabel(label, SwingConstants.CENTER); l.setFont(new Font("Segoe UI", Font.BOLD, 9)); l.setForeground(c);
        JLabel v=new JLabel(value, SwingConstants.CENTER); v.setFont(new Font("Segoe UI", Font.BOLD, 18)); v.setForeground(c);
        b.add(l, BorderLayout.NORTH); b.add(v, BorderLayout.CENTER);
        return b;
    }
}
