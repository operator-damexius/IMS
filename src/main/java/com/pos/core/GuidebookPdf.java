package com.pos.core;

import com.lowagie.text.*;
import com.lowagie.text.pdf.*;
import java.awt.Color;
import java.io.*;
import java.nio.file.*;
import java.text.SimpleDateFormat;
import java.util.Date;

public class GuidebookPdf {
    private static final Color NAVY_DARK = new Color(10, 38, 71);
    private static final Color NAVY = new Color(20, 66, 114);
    private static final Color LIGHT_BLUE_BG = new Color(232, 244, 255);
    private static final Color BORDER_BLUE = new Color(184, 212, 240);

    public static void main(String[] args) throws Exception {
        File src = new File("D:/I.M.S_Portable/docs/I.M.S_GUIDEBOOK.md");
        if (!src.exists()) src = new File("D:/portable-pos/docs/I.M.S_GUIDEBOOK.md");
        if (!src.exists()) src = new File("D:/portable-pos/docs/I.M.S_GUIDEBOOK.md");
        if (!src.exists()) { System.err.println("Guidebook md not found"); return; }
        File out = new File(src.getParentFile(), "I.M.S_GUIDEBOOK.pdf");
        File out2 = new File(DatabaseManager.resolveDataDir().getParentFile(), "I.M.S_Portable/docs/I.M.S_GUIDEBOOK.pdf");
        // Also ensure E portable portable docs
        File out3 = new File("D:/I.M.S_Portable/docs/I.M.S_GUIDEBOOK.pdf");
        generate(src, out);
        try{ Files.copy(out.toPath(), out2.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING); }catch(Exception e){}
        try{ Files.copy(out.toPath(), out3.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING); }catch(Exception e){}
        System.out.println("PDF: " + out.getAbsolutePath() + " (" + out.length() + " bytes)");
        System.out.println("PDF: " + out3.getAbsolutePath());
        if (java.awt.Desktop.isDesktopSupported()) java.awt.Desktop.getDesktop().open(out);
    }

    public static void generate(File mdFile, File pdfFile) throws Exception {
        String md = new String(Files.readAllBytes(mdFile.toPath()), "UTF-8");
        Document doc = new Document(PageSize.A4, 32, 32, 32, 32);
        PdfWriter.getInstance(doc, new FileOutputStream(pdfFile));
        doc.open();

        // Cover header
        PdfPTable hdr = new PdfPTable(1); hdr.setWidthPercentage(100);
        PdfPCell hc = new PdfPCell(); hc.setBackgroundColor(NAVY_DARK); hc.setBorderColor(BORDER_BLUE); hc.setPadding(16); hc.setHorizontalAlignment(Element.ALIGN_CENTER);
        Paragraph title = new Paragraph("I.M.S | MANUFACTURING TERMINAL", new Font(Font.HELVETICA, 20, Font.BOLD, Color.WHITE));
        title.setAlignment(Element.ALIGN_CENTER); hc.addElement(title);
        Paragraph sub = new Paragraph("OPERATOR GUIDEBOOK | v1.7.0 | Industrial HMI | Consolas | Light Blue | Navy | Portable", new Font(Font.HELVETICA, 9, Font.NORMAL, new Color(180,210,255)));
        sub.setAlignment(Element.ALIGN_CENTER); hc.addElement(sub);
        Paragraph gen = new Paragraph("Generated " + new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date()) + " | E:\\I.M.S_Portable\\docs\\I.M.S_GUIDEBOOK.pdf", new Font(Font.HELVETICA, 7, Font.NORMAL, new Color(140,170,210)));
        gen.setAlignment(Element.ALIGN_CENTER); hc.addElement(gen);
        hdr.addCell(hc); doc.add(hdr); doc.add(Chunk.NEWLINE);

        String[] lines = md.split("\r?\n");
        for (String raw : lines) {
            String line = raw.trim();
            if (line.isEmpty()) { doc.add(Chunk.NEWLINE); continue; }
            if (line.startsWith("# ")) {
                String t = line.substring(2).trim();
                Paragraph p = new Paragraph(t, new Font(Font.HELVETICA, 16, Font.BOLD, NAVY_DARK));
                p.setSpacingBefore(8); p.setSpacingAfter(6);
                doc.add(p);
                // underline
                PdfPTable ul = new PdfPTable(1); ul.setWidthPercentage(100);
                PdfPCell c = new PdfPCell(); c.setFixedHeight(2); c.setBackgroundColor(BORDER_BLUE); c.setBorder(Rectangle.NO_BORDER);
                ul.addCell(c); doc.add(ul);
            } else if (line.startsWith("## ")) {
                String t = line.substring(3).trim();
                PdfPTable sec = new PdfPTable(1); sec.setWidthPercentage(100); sec.setSpacingBefore(10);
                PdfPCell c = new PdfPCell(new Phrase(t, new Font(Font.HELVETICA, 11, Font.BOLD, Color.WHITE)));
                c.setBackgroundColor(NAVY); c.setPadding(6); c.setBorderColor(BORDER_BLUE); c.setHorizontalAlignment(Element.ALIGN_LEFT);
                sec.addCell(c); doc.add(sec);
            } else if (line.startsWith("### ")) {
                String t = line.substring(4).trim();
                Paragraph p = new Paragraph(t, new Font(Font.HELVETICA, 10, Font.BOLD, NAVY));
                p.setSpacingBefore(6); doc.add(p);
            } else if (line.startsWith("---")) {
                PdfPTable l = new PdfPTable(1); l.setWidthPercentage(100); l.setSpacingBefore(4); l.setSpacingAfter(4);
                PdfPCell c = new PdfPCell(); c.setFixedHeight(1); c.setBackgroundColor(BORDER_BLUE); c.setBorder(Rectangle.NO_BORDER);
                l.addCell(c); doc.add(l);
            } else if (line.startsWith("- ") || line.startsWith("* ") || line.matches("^\\d+\\.\\s.*")) {
                String t = line.replaceFirst("^[-*]\\s+", "").replaceFirst("^\\d+\\.\\s+", "");
                // Keep ASCII only, replace any non-ascii bullet
                t = t.replaceAll("[\\u2022\\u00B7]", "-");
                Paragraph p = new Paragraph("  -  " + t, new Font(Font.HELVETICA, 8, Font.NORMAL, new Color(30,30,30)));
                p.setIndentationLeft(12); p.setSpacingAfter(2);
                doc.add(p);
            } else if (line.startsWith("|") && line.endsWith("|")) {
                // Table row - render as simple text line with light blue bg for header
                boolean isHeader = line.contains("---");
                if (isHeader) continue;
                // Split by |
                String[] cols = line.split("\\|");
                if (cols.length < 3) { doc.add(new Paragraph(line, new Font(Font.HELVETICA, 7, Font.NORMAL, Color.DARK_GRAY))); continue; }
                PdfPTable t = new PdfPTable(cols.length - 2);
                t.setWidthPercentage(100);
                for (int i=1;i<cols.length-1;i++) {
                    String col = cols[i].trim();
                    Font f = new Font(Font.HELVETICA, 7, Font.NORMAL, new Color(30,30,30));
                    PdfPCell c = new PdfPCell(new Phrase(col, f));
                    c.setPadding(4); c.setBorderColor(BORDER_BLUE);
                    c.setBackgroundColor(Color.WHITE);
                    t.addCell(c);
                }
                doc.add(t);
            } else if (line.startsWith("```")) {
                // code block - skip markers
                continue;
            } else {
                // Normal paragraph - preserve `code` inline as bold
                if (line.length() > 180) {
                    // Wrap long lines as normal paragraph
                    Paragraph p = new Paragraph(line, new Font(Font.HELVETICA, 8, Font.NORMAL, new Color(40,40,40)));
                    p.setSpacingAfter(3); p.setAlignment(Element.ALIGN_JUSTIFIED);
                    doc.add(p);
                } else {
                    Paragraph p = new Paragraph(line, new Font(Font.HELVETICA, 8, Font.NORMAL, new Color(40,40,40)));
                    p.setSpacingAfter(3);
                    doc.add(p);
                }
            }
        }

        Paragraph foot = new Paragraph("I.M.S v1.7.0 | Manufacturing Terminal | Portable E:\\I.M.S_Portable | Generated " + new SimpleDateFormat("yyyy-MM-dd").format(new Date()) + " | Keep with docs\\I.M.S_GUIDEBOOK.pdf", new Font(Font.HELVETICA, 7, Font.ITALIC, new Color(100,120,150)));
        foot.setAlignment(Element.ALIGN_CENTER); foot.setSpacingBefore(10);
        doc.add(foot);
        doc.close();
    }
}
