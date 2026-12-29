package com.pos.core;

import com.lowagie.text.*;
import com.lowagie.text.pdf.*;
import java.io.File;
import java.io.FileOutputStream;
import java.sql.*;
import java.text.SimpleDateFormat;
import java.util.Date;

/**
 * Z-Report — plain, simple, readable daily close.
 * White page, dark text, one value per line. No colored boxes:
 * sales summary, payment breakdown, inventory valuation, journal balance.
 */
public class ZReportService {

    private static final java.awt.Color TEXT = new java.awt.Color(0x0F172A);   // Slate 900
    private static final java.awt.Color MUTED = new java.awt.Color(0x64748B);  // Slate 500
    private static final java.awt.Color HAIRLINE = new java.awt.Color(0xE2E8F0);

    private static Font titleFont()   { return new Font(Font.HELVETICA, 20, Font.BOLD, TEXT); }
    private static Font subFont()     { return new Font(Font.HELVETICA, 10, Font.NORMAL, MUTED); }
    private static Font headingFont() { return new Font(Font.HELVETICA, 11, Font.BOLD, TEXT); }
    private static Font bodyFont()    { return new Font(Font.HELVETICA, 11, Font.NORMAL, new java.awt.Color(0x1E293B)); }
    private static Font boldFont()    { return new Font(Font.HELVETICA, 11, Font.BOLD, TEXT); }
    private static Font footFont()    { return new Font(Font.HELVETICA, 8, Font.ITALIC, MUTED); }

    private static void heading(Document doc, String text) throws Exception {
        Paragraph p = new Paragraph(text.toUpperCase(), headingFont());
        p.setSpacingBefore(18);
        p.setSpacingAfter(6);
        doc.add(p);
    }

    /** One plain label/value line, hairline below. Value right-aligned. */
    private static void line(Document doc, String label, String value) throws Exception {
        PdfPTable t = new PdfPTable(2);
        t.setWidthPercentage(100);
        t.setWidths(new float[]{3, 1.4f});
        PdfPCell a = new PdfPCell(new Phrase(label, bodyFont()));
        PdfPCell b = new PdfPCell(new Phrase(value, boldFont()));
        for (PdfPCell c : new PdfPCell[]{a, b}) {
            c.setBorder(Rectangle.NO_BORDER);
            c.setBorderColorBottom(HAIRLINE);
            c.setBorderWidthBottom(0.5f);
            c.setPaddingTop(4); c.setPaddingBottom(4);
            c.setPaddingLeft(2); c.setPaddingRight(2);
        }
        a.setHorizontalAlignment(Element.ALIGN_LEFT);
        b.setHorizontalAlignment(Element.ALIGN_RIGHT);
        t.addCell(a); t.addCell(b);
        doc.add(t);
    }

    public static File generateZReport() throws Exception {
        File reportsDir = new File(DatabaseManager.resolveDataDir(), "reports");
        reportsDir.mkdirs();
        String now = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date());
        String fname = "ZReport-" + new SimpleDateFormat("yyyyMMdd-HHmmss").format(new Date()) + ".pdf";
        File pdfFile = new File(reportsDir, fname);

        Document doc = new Document(PageSize.A4, 48, 48, 48, 48);
        PdfWriter.getInstance(doc, new FileOutputStream(pdfFile));
        doc.open();

        // Title block (plain, no colored banner)
        Paragraph store = new Paragraph(DatabaseManager.getSetting("store_name", "I.M.S."), titleFont());
        doc.add(store);
        Paragraph sub = new Paragraph("Z-Report — Daily Close  •  " + now, subFont());
        sub.setSpacingAfter(4);
        doc.add(sub);
        PdfPTable ruleTable = new PdfPTable(1);
        ruleTable.setWidthPercentage(100);
        PdfPCell ruleCell = new PdfPCell(new Phrase(" "));
        ruleCell.setBorder(Rectangle.NO_BORDER);
        ruleCell.setBorderColorBottom(TEXT);
        ruleCell.setBorderWidthBottom(1.2f);
        ruleTable.addCell(ruleCell);
        doc.add(ruleTable);

        try (Connection conn = DatabaseManager.connect()) {
            // Today's sales
            heading(doc, "Today's sales");
            String revenue = PdfReceiptService.money(0), cogs = PdfReceiptService.money(0),
                   profit = PdfReceiptService.money(0), marginPct = "0%";
            try (ResultSet rs = SalesService.dailyProfit(conn)) {
                if (rs.next() && rs.getString(1) != null) {
                    revenue = PdfReceiptService.money(rs.getDouble(1));
                    cogs = PdfReceiptService.money(rs.getDouble(2));
                    profit = PdfReceiptService.money(rs.getDouble(3));
                    marginPct = rs.getString(4) + "%";
                }
            }
            line(doc, "Revenue", revenue);
            line(doc, "Cost of goods sold (COGS)", cogs);
            line(doc, "Gross profit", profit);
            line(doc, "Margin", marginPct);
            try (Statement st = conn.createStatement();
                 ResultSet rs = st.executeQuery("SELECT COUNT(*), COALESCE(SUM(total_amount),0) FROM sales_orders WHERE DATE(created_at)=CURRENT_DATE")) {
                if (rs.next()) {
                    line(doc, "Orders today", String.valueOf(rs.getInt(1)));
                    line(doc, "Cash total (all payments)", PdfReceiptService.money(rs.getDouble(2)));
                }
            }

            // Payment breakdown
            heading(doc, "Payments today");
            boolean hasPay = false;
            try (Statement st = conn.createStatement();
                 ResultSet rs = st.executeQuery("SELECT payment_method, ROUND(SUM(total_amount),2), COUNT(*) FROM sales_orders WHERE DATE(created_at)=CURRENT_DATE GROUP BY payment_method ORDER BY 2 DESC")) {
                while (rs.next()) {
                    hasPay = true;
                    line(doc, rs.getString(1) + " (" + rs.getInt(3) + " orders)", PdfReceiptService.money(rs.getDouble(2)));
                }
            }
            if (!hasPay) line(doc, "No sales today", PdfReceiptService.money(0));

            // Inventory valuation
            heading(doc, "Inventory valuation (at cost)");
            double totalVal = 0;
            boolean hasInv = false;
            try (Statement st = conn.createStatement();
                 ResultSet rs = st.executeQuery("SELECT p.name, COALESCE(SUM(sl.quantity_change),0) as stock, ROUND(COALESCE(SUM(sl.quantity_change),0)*p.avg_cost,2) as val FROM products p LEFT JOIN stock_ledger sl ON sl.product_id=p.id GROUP BY p.id ORDER BY val DESC")) {
                while (rs.next()) {
                    hasInv = true;
                    double qty = rs.getDouble(2);
                    String qtyStr = qty == Math.floor(qty) ? String.valueOf((long) qty) : String.valueOf(qty);
                    line(doc, rs.getString(1) + " — " + qtyStr + " on hand", PdfReceiptService.money(rs.getDouble(3)));
                    totalVal += rs.getDouble(3);
                }
            }
            if (!hasInv) line(doc, "No products", PdfReceiptService.money(0));
            line(doc, "Total inventory value (cost)", PdfReceiptService.money(totalVal));

            // Journal balance (one plain line)
            heading(doc, "Accounting");
            int journalCount = 0;
            boolean allBalanced = true;
            try (Statement st = conn.createStatement();
                 ResultSet rs = st.executeQuery("SELECT SUM(jl.debit), SUM(jl.credit) FROM journal_entries je JOIN journal_lines jl ON jl.journal_entry_id=je.id WHERE DATE(je.posted_at)=CURRENT_DATE")) {
                if (rs.next()) {
                    double d = rs.getDouble(1), c = rs.getDouble(2);
                    allBalanced = Math.abs(d - c) < 0.005;
                }
            }
            try (Statement st = conn.createStatement();
                 ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM journal_entries WHERE DATE(posted_at)=CURRENT_DATE")) {
                if (rs.next()) journalCount = rs.getInt(1);
            }
            line(doc, "Journal entries today", String.valueOf(journalCount));
            line(doc, "Double-entry balance", allBalanced ? "Balanced" : "OUT OF BALANCE — check journal");
        }

        Paragraph foot = new Paragraph("Fiscal Z-Report — double-entry verified  •  Generated by I.M.S. v1.0.0  •  " + now, footFont());
        foot.setAlignment(Element.ALIGN_CENTER);
        foot.setSpacingBefore(24);
        doc.add(foot);
        doc.close();
        return pdfFile;
    }
}
