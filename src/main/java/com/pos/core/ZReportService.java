package com.pos.core;

import com.lowagie.text.*;
import com.lowagie.text.pdf.*;
import java.awt.Color;
import java.io.File;
import java.io.FileOutputStream;
import java.sql.*;
import java.text.SimpleDateFormat;
import java.util.Date;

public class ZReportService {

    private static final Color NAVY_DARK = new Color(0x0F172A);
    private static final Color NAVY = new Color(0x1D4ED8);
    private static final Color LIGHT_BLUE_BG = new Color(0xEFF6FF);
    private static final Color BORDER_BLUE = new Color(0xE2E8F0);

    public static File generateZReport() throws Exception {
        File reportsDir = new File(DatabaseManager.resolveDataDir(), "reports");
        reportsDir.mkdirs();
        String fname = "ZReport-" + new SimpleDateFormat("yyyyMMdd-HHmmss").format(new Date()) + ".pdf";
        File pdfFile = new File(reportsDir, fname);

        Document doc = new Document(PageSize.A4, 36,36,36,36);
        PdfWriter.getInstance(doc, new FileOutputStream(pdfFile));
        doc.open();

        // Header
        PdfPTable hdr = new PdfPTable(1); hdr.setWidthPercentage(100);
        PdfPCell hc = new PdfPCell(); hc.setBackgroundColor(NAVY_DARK); hc.setBorderColor(BORDER_BLUE); hc.setPadding(12);
        hc.setHorizontalAlignment(Element.ALIGN_CENTER);
        Paragraph t = new Paragraph(DatabaseManager.getSetting("store_name","PORTABLE POS STORE"), new Font(Font.HELVETICA,18,Font.BOLD,Color.WHITE));
        t.setAlignment(Element.ALIGN_CENTER); hc.addElement(t);
        Paragraph s = new Paragraph("Z-REPORT  •  DAILY CLOSE  •  " + new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date()), new Font(Font.HELVETICA,9,Font.NORMAL,new Color(0xBFDBFE)));
        s.setAlignment(Element.ALIGN_CENTER); hc.addElement(s);
        hdr.addCell(hc); doc.add(hdr); doc.add(Chunk.NEWLINE);

        try (Connection conn = DatabaseManager.connect()) {
            // Sales summary
            PdfPTable sum = new PdfPTable(2); sum.setWidthPercentage(100);
            sum.addCell(sectionCell("TODAY'S SALES (PDF Page 3 Query)")); sum.addCell(sectionCell("VALUE"));
            try (ResultSet rs = SalesService.dailyProfit(conn)) {
                if (rs.next() && rs.getString(1)!=null) {
                    addRow(sum, "Revenue", PdfReceiptService.money(rs.getDouble(1)));
                    addRow(sum, "COGS", PdfReceiptService.money(rs.getDouble(2)));
                    addRow(sum, "Profit", PdfReceiptService.money(rs.getDouble(3)));
                    addRow(sum, "Margin %", rs.getString(4)+"%");
                } else {
                    addRow(sum, "Revenue", PdfReceiptService.money(0)); addRow(sum, "COGS", PdfReceiptService.money(0)); addRow(sum,"Profit", PdfReceiptService.money(0)); addRow(sum,"Margin %","0%");
                }
            }
            // Order count
            try (Statement st=conn.createStatement(); ResultSet rs=st.executeQuery("SELECT COUNT(*), COALESCE(SUM(total_amount),0) FROM sales_orders WHERE DATE(created_at)=CURRENT_DATE")) {
                if(rs.next()){ addRow(sum,"Orders Today", String.valueOf(rs.getInt(1))); addRow(sum,"Cash Total", PdfReceiptService.money(rs.getDouble(2))); }
            }
            doc.add(sum); doc.add(Chunk.NEWLINE);

            // Payment breakdown
            PdfPTable pay = new PdfPTable(2); pay.setWidthPercentage(100);
            pay.addCell(sectionCell("PAYMENT METHOD")); pay.addCell(sectionCell("TOTAL"));
            try (Statement st=conn.createStatement(); ResultSet rs=st.executeQuery("SELECT payment_method, ROUND(SUM(total_amount),2), COUNT(*) FROM sales_orders WHERE DATE(created_at)=CURRENT_DATE GROUP BY payment_method")) {
                boolean has=false;
                while(rs.next()){ has=true; addRow(pay, rs.getString(1)+" ("+rs.getInt(3)+"×)", PdfReceiptService.money(rs.getDouble(2))); }
                if(!has) addRow(pay,"No sales", PdfReceiptService.money(0));
            }
            doc.add(pay); doc.add(Chunk.NEWLINE);

            // Inventory valuation
            PdfPTable inv = new PdfPTable(4); inv.setWidthPercentage(100);
            inv.addCell(hdrCell("SKU")); inv.addCell(hdrCell("Product")); inv.addCell(hdrCell("Stock")); inv.addCell(hdrCell("Value (×avg_cost)"));
            double totalVal=0;
            try (Statement st=conn.createStatement(); ResultSet rs=st.executeQuery("SELECT p.sku, p.name, COALESCE(SUM(sl.quantity_change),0) as stock, p.avg_cost, ROUND(COALESCE(SUM(sl.quantity_change),0)*p.avg_cost,2) as val FROM products p LEFT JOIN stock_ledger sl ON sl.product_id=p.id GROUP BY p.id ORDER BY val DESC")) {
                while(rs.next()){
                    inv.addCell(bodyCell(rs.getString(1))); inv.addCell(bodyCell(rs.getString(2)));
                    inv.addCell(bodyCell(String.format("%.0f",rs.getDouble(3)), Element.ALIGN_CENTER));
                    inv.addCell(bodyCell(PdfReceiptService.money(rs.getDouble(5)), Element.ALIGN_RIGHT));
                    totalVal+=rs.getDouble(5);
                }
            }
            doc.add(inv);
            Paragraph tv = new Paragraph("Total Inventory Valuation: " + PdfReceiptService.money(totalVal), new Font(Font.HELVETICA,10,Font.BOLD,NAVY_DARK));
            tv.setAlignment(Element.ALIGN_RIGHT); doc.add(tv); doc.add(Chunk.NEWLINE);

            // Journal summary
            PdfPTable jr = new PdfPTable(3); jr.setWidthPercentage(100);
            jr.addCell(hdrCell("Journal Ref")); jr.addCell(hdrCell("Narration")); jr.addCell(hdrCell("Balanced?"));
            try (Statement st=conn.createStatement(); ResultSet rs=st.executeQuery("SELECT je.reference_no, je.narration, SUM(jl.debit), SUM(jl.credit) FROM journal_entries je JOIN journal_lines jl ON jl.journal_entry_id=je.id WHERE DATE(je.posted_at)=CURRENT_DATE GROUP BY je.id")) {
                boolean has=false;
                while(rs.next()){ has=true; jr.addCell(bodyCell(rs.getString(1))); jr.addCell(bodyCell(rs.getString(2))); jr.addCell(bodyCell(Math.abs(rs.getDouble(3)-rs.getDouble(4))<0.005?"✓ Balanced":"✗ OUT OF BALANCE", Element.ALIGN_CENTER)); }
                if(!has) { PdfPCell c=new PdfPCell(new Phrase("No journals today", new Font(Font.HELVETICA,8,Font.ITALIC,Color.GRAY))); c.setColspan(3); c.setPadding(6); c.setHorizontalAlignment(Element.ALIGN_CENTER); jr.addCell(c); }
            }
            doc.add(jr);
        }

        Paragraph foot = new Paragraph("Fiscal Z-Report — double-entry verified  •  Generated by I.M.S. v1.0.0  •  " + new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date()), new Font(Font.HELVETICA,8,Font.ITALIC,new Color(0x64748B)));
        foot.setAlignment(Element.ALIGN_CENTER); doc.add(foot);
        doc.close();
        return pdfFile;
    }

    private static PdfPCell sectionCell(String t){ PdfPCell c=new PdfPCell(new Phrase(t,new Font(Font.HELVETICA,9,Font.BOLD,Color.WHITE))); c.setBackgroundColor(NAVY); c.setPadding(6); c.setBorderColor(BORDER_BLUE); c.setHorizontalAlignment(Element.ALIGN_CENTER); return c; }
    private static PdfPCell hdrCell(String t){ PdfPCell c=new PdfPCell(new Phrase(t,new Font(Font.HELVETICA,9,Font.BOLD,Color.WHITE))); c.setBackgroundColor(NAVY); c.setPadding(5); c.setBorderColor(BORDER_BLUE); c.setHorizontalAlignment(Element.ALIGN_CENTER); return c; }
    private static PdfPCell bodyCell(String t){ return bodyCell(t, Element.ALIGN_LEFT); }
    private static PdfPCell bodyCell(String t, int align){ PdfPCell c=new PdfPCell(new Phrase(t,new Font(Font.HELVETICA,9,Font.NORMAL,new Color(0x1E293B)))); c.setPadding(4); c.setBorderColor(BORDER_BLUE); c.setHorizontalAlignment(align); return c; }
    private static void addRow(PdfPTable tab, String k,String v){ PdfPCell a=new PdfPCell(new Phrase(k,new Font(Font.HELVETICA,9,Font.BOLD,NAVY_DARK))); a.setPadding(5); a.setBorderColor(BORDER_BLUE); a.setBackgroundColor(LIGHT_BLUE_BG); tab.addCell(a); PdfPCell b=new PdfPCell(new Phrase(v,new Font(Font.HELVETICA,9,Font.NORMAL,new Color(0x334155)))); b.setPadding(5); b.setBorderColor(BORDER_BLUE); b.setHorizontalAlignment(Element.ALIGN_RIGHT); tab.addCell(b); }
}
