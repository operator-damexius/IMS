package com.pos.core;

import com.lowagie.text.*;
import com.lowagie.text.pdf.*;
import java.awt.Color;
import java.io.File;
import java.io.FileOutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;

public class CredentialsPdf {
    private static final Color NAVY_DARK = new Color(10, 38, 71);
    private static final Color NAVY = new Color(20, 66, 114);
    private static final Color LIGHT_BLUE_BG = new Color(232, 244, 255);
    private static final Color BORDER_BLUE = new Color(184, 212, 240);

    public static void main(String[] args) throws Exception {
        DatabaseManager.initializeSchema();
        File outDir = new File("E:/portable-pos");
        outDir.mkdirs();
        File pdfFile = new File(outDir, "I.M.S_ACCESS_AND_CREDENTIALS.pdf");
        File pdfFile2 = new File(DatabaseManager.resolveDataDir(), "I.M.S_ACCESS_AND_CREDENTIALS.pdf");
        generate(pdfFile);
        java.nio.file.Files.copy(pdfFile.toPath(), pdfFile2.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        System.out.println("PDF generated: " + pdfFile.getAbsolutePath());
        if (java.awt.Desktop.isDesktopSupported()) java.awt.Desktop.getDesktop().open(pdfFile);
    }

    public static void generate(File pdfFile) throws Exception {
        Document doc = new Document(PageSize.A4, 36, 36, 36, 36);
        PdfWriter.getInstance(doc, new FileOutputStream(pdfFile));
        doc.open();
        PdfPTable hdr = new PdfPTable(1); hdr.setWidthPercentage(100);
        PdfPCell hc = new PdfPCell(); hc.setBackgroundColor(NAVY_DARK); hc.setBorderColor(BORDER_BLUE); hc.setPadding(14); hc.setHorizontalAlignment(Element.ALIGN_CENTER);
        Paragraph title = new Paragraph("I.M.S | MANUFACTURING TERMINAL", new Font(Font.HELVETICA, 18, Font.BOLD, Color.WHITE));
        title.setAlignment(Element.ALIGN_CENTER); hc.addElement(title);
        Paragraph sub = new Paragraph("ACCESS AND CREDENTIALS | CONFIDENTIAL | GENERATED " + new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date()), new Font(Font.HELVETICA, 8, Font.NORMAL, new Color(180,210,255)));
        sub.setAlignment(Element.ALIGN_CENTER); hc.addElement(sub);
        hdr.addCell(hc); doc.add(hdr); doc.add(Chunk.NEWLINE);
        PdfPTable warn = new PdfPTable(1); warn.setWidthPercentage(100);
        PdfPCell wc = new PdfPCell(new Phrase("CONFIDENTIAL - Store this PDF securely. Do not share credentials outside authorized operators.", new Font(Font.HELVETICA, 8, Font.BOLD, new Color(160,40,20))));
        wc.setBackgroundColor(new Color(255,235,230)); wc.setBorderColor(new Color(230,160,150)); wc.setPadding(8); wc.setHorizontalAlignment(Element.ALIGN_CENTER);
        warn.addCell(wc); doc.add(warn); doc.add(Chunk.NEWLINE);
        doc.add(section("1. APPLICATION LOGIN - IMS.EXE"));
        PdfPTable t1 = new PdfPTable(4); t1.setWidthPercentage(100); t1.setWidths(new float[]{2,2,1.5f,3});
        addHeader(t1, "USERNAME"); addHeader(t1, "PASSWORD"); addHeader(t1, "ROLE"); addHeader(t1, "ACCESS");
        addCell(t1, "admin", true); addCell(t1, "admin123", true); addCell(t1, "ADMIN"); addCell(t1, "Full access: settings, backup, journal, production");
        addCell(t1, "operator", false); addCell(t1, "op123", false); addCell(t1, "OPERATOR"); addCell(t1, "POS operations: sales, stock, production");
        doc.add(t1); doc.add(Chunk.NEWLINE);
        doc.add(note("Login screen: E:\\portable-pos\\dist\\IMS\\IMS.exe | Use credentials above"));
        doc.add(section("2. SYSTEM ACCESS - PORTABLE INSTALLATION"));
        PdfPTable t2 = new PdfPTable(2); t2.setWidthPercentage(100); t2.setWidths(new float[]{1.8f, 3.5f});
        File dataDir = DatabaseManager.resolveDataDir();
        addRow(t2, "Executable (no Java needed)", "E:\\portable-pos\\dist\\IMS\\IMS.exe");
        addRow(t2, "Launcher (BAT)", "E:\\portable-pos\\IMS.bat");
        addRow(t2, "Runnable JAR", "E:\\portable-pos\\target\\portable-pos-erp-1.0.0.jar  ->  java -jar target\\portable-pos-erp-1.0.0.jar");
        addRow(t2, "Project Root", "E:\\portable-pos\\");
        addRow(t2, "Source Code", "E:\\portable-pos\\src\\main\\java\\com\\pos\\");
        doc.add(t2); doc.add(Chunk.NEWLINE);
        doc.add(section("3. DATABASE - SQLITE (WAL MODE)"));
        PdfPTable t3 = new PdfPTable(2); t3.setWidthPercentage(100); t3.setWidths(new float[]{1.8f, 3.5f});
        addRow(t3, "DB File", new File(dataDir, "pos_erp.db").getAbsolutePath());
        addRow(t3, "Engine", "SQLite 3.45.1.0 (Xerial JDBC) | PRAGMA journal_mode=WAL | synchronous=NORMAL | foreign_keys=ON");
        addRow(t3, "No Password", "SQLite file has no password - physical file protection only");
        addRow(t3, "Backup Folder", new File(dataDir, "backups").getAbsolutePath());
        addRow(t3, "Tables", "products, stock_ledger, sales_orders, sales_order_items, accounts, journal_entries, journal_lines, settings, users, shift_log, bom, work_orders");
        doc.add(t3); doc.add(Chunk.NEWLINE);
        doc.add(section("4. FILE STRUCTURE - E:\\portable-pos\\data\\"));
        PdfPTable t4 = new PdfPTable(2); t4.setWidthPercentage(100); t4.setWidths(new float[]{2, 3.3f});
        addRow(t4, "data/pos_erp.db", "Main DB (copy entire data folder to USB for portability)");
        addRow(t4, "data/receipts/*.pdf", "Per-receipt PDFs (I.M.S branded, light-blue/navy)");
        addRow(t4, "data/reports/*.pdf, *.csv", "Z-Reports + daily reports + product/ledger CSV exports");
        addRow(t4, "data/backups/*.db", "Timestamped DB backups via Backup button");
        addRow(t4, "data/logs/", "Application logs (slf4j-simple)");
        doc.add(t4); doc.add(Chunk.NEWLINE);
        doc.add(section("5. PERIPHERALS - ESC/POS + SCALE + SCANNER"));
        PdfPTable t5 = new PdfPTable(2); t5.setWidthPercentage(100); t5.setWidths(new float[]{1.8f, 3.5f});
        addRow(t5, "Receipt Printer", "Virtual COM via jSerialComm 2.10.4 | 9600 baud | ESC/POS bytes ESC 0x40 etc. | Select VIRTUAL_PRINTER_PORT for testing");
        addRow(t5, "Cash Drawer", "Kicked only on PAYMENT=CASH via ESC p 0 0x19 0xFA");
        addRow(t5, "Barcode Scanner", "Keyboard-wedge: scan into BARCODE SCAN field -> ENTER -> auto-add to cart (yellow field)");
        addRow(t5, "Scale", "SCALE KG field + READ SCALE button | Tries serial 9600 baud parse WT: else simulated 0.5-5.0 KG");
        doc.add(t5); doc.add(Chunk.NEWLINE);
        doc.add(section("6. HOW TO RUN"));
        PdfPTable t6 = new PdfPTable(1); t6.setWidthPercentage(100);
        PdfPCell c6 = new PdfPCell(); c6.setBorderColor(BORDER_BLUE); c6.setPadding(8); c6.setBackgroundColor(Color.WHITE);
        c6.addElement(new Paragraph("1) Double-click E:\\portable-pos\\dist\\IMS\\IMS.exe  (bundled JRE 17 - no Java install needed)\n2) Login with credentials from Section 1 above\n3) F2 ADD product -> F4 STOCK IN -> SCAN barcode or SEARCH -> ADD SELECTED -> CART -> F12 CHECKOUT\n4) PDF receipt auto-saved to data/receipts/{receiptNo}.pdf | Z-Report via header button", new Font(Font.HELVETICA, 8, Font.NORMAL, new Color(30,30,30))));
        t6.addCell(c6); doc.add(t6); doc.add(Chunk.NEWLINE);
        doc.add(section("7. CHANGE CREDENTIALS"));
        PdfPTable t7 = new PdfPTable(1); t7.setWidthPercentage(100);
        PdfPCell c7 = new PdfPCell(); c7.setBorderColor(BORDER_BLUE); c7.setPadding(8); c7.setBackgroundColor(LIGHT_BLUE_BG);
        c7.addElement(new Paragraph("SQLITE: UPDATE users SET password='newpass' WHERE username='operator';\nOr add user: INSERT INTO users (id, username, password, role) VALUES ('U-03','name','pass','OPERATOR');\nDB file: E:\\portable-pos\\data\\pos_erp.db (use DB Browser for SQLite)\nAfter change, regenerate this PDF via: java -cp target\\portable-pos-erp-1.0.0.jar com.pos.core.CredentialsPdf", new Font(Font.HELVETICA, 7, Font.NORMAL, NAVY_DARK)));
        t7.addCell(c7); doc.add(t7); doc.add(Chunk.NEWLINE);
        Paragraph foot = new Paragraph("Generated by I.M.S | " + new File(dataDir, "pos_erp.db").getAbsolutePath() + " | Keep secure - manufacturing terminal access", new Font(Font.HELVETICA, 7, Font.ITALIC, new Color(100,120,150)));
        foot.setAlignment(Element.ALIGN_CENTER); doc.add(foot);
        doc.close();
    }

    private static void addHeader(PdfPTable t, String txt){
        PdfPCell c=new PdfPCell(new Phrase(txt, new Font(Font.HELVETICA, 8, Font.BOLD, Color.WHITE)));
        c.setBackgroundColor(NAVY); c.setHorizontalAlignment(Element.ALIGN_CENTER); c.setPadding(6); c.setBorderColor(BORDER_BLUE); t.addCell(c);
    }
    private static void addCell(PdfPTable t, String txt, boolean bold){
        PdfPCell c=new PdfPCell(new Phrase(txt, new Font(Font.HELVETICA, 8, bold?Font.BOLD:Font.NORMAL, new Color(30,30,30))));
        c.setHorizontalAlignment(Element.ALIGN_CENTER); c.setPadding(5); c.setBorderColor(BORDER_BLUE); c.setBackgroundColor(bold? LIGHT_BLUE_BG: Color.WHITE); t.addCell(c);
    }
    private static void addCell(PdfPTable t, String txt){ addCell(t, txt, false); }
    private static void addRow(PdfPTable t, String k, String v){
        PdfPCell a=new PdfPCell(new Phrase(k, new Font(Font.HELVETICA, 8, Font.BOLD, NAVY_DARK))); a.setPadding(5); a.setBorderColor(BORDER_BLUE); a.setBackgroundColor(LIGHT_BLUE_BG);
        PdfPCell b=new PdfPCell(new Phrase(v, new Font(Font.HELVETICA, 8, Font.NORMAL, new Color(30,30,30)))); b.setPadding(5); b.setBorderColor(BORDER_BLUE);
        t.addCell(a); t.addCell(b);
    }
    private static Paragraph section(String txt){
        Paragraph p=new Paragraph(txt, new Font(Font.HELVETICA, 9, Font.BOLD, NAVY_DARK));
        p.setSpacingBefore(4); p.setSpacingAfter(4);
        return p;
    }
    private static Paragraph note(String txt){
        Paragraph p=new Paragraph(txt, new Font(Font.HELVETICA, 7, Font.ITALIC, new Color(100,100,100)));
        p.setSpacingBefore(2);
        return p;
    }
}
