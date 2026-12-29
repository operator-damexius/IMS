package com.pos.core;

import com.lowagie.text.*;
import com.lowagie.text.pdf.*;
import java.awt.Color;
import java.io.File;
import java.io.FileOutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;

public class PdfReceiptService {

    private static final Color NAVY_DARK = new Color(10, 38, 71);
    private static final Color NAVY = new Color(20, 66, 114);
    private static final Color BLUE_MID = new Color(44, 116, 179);
    private static final Color LIGHT_BLUE_BG = new Color(232, 244, 255);
    private static final Color BORDER_BLUE = new Color(184, 212, 240);

    public static File generateReceiptPdf(String storeName, String receiptNo, List<SalesService.CartItem> items,
                                          List<String> itemNames, double subtotal, double tax, double discount,
                                          double total, String paymentMethod, String notes) throws Exception {
        // Use branded store name from settings if generic passed
        String branded = DatabaseManager.getSetting("store_name", storeName);
        String headerSub = DatabaseManager.getSetting("store_header", "I.M.S  •  MINI-ERP  •  OFFICIAL RECEIPT");
        File receiptsDir = new File(DatabaseManager.resolveDataDir(), "receipts");
        if (!receiptsDir.exists()) receiptsDir.mkdirs();
        File pdfFile = new File(receiptsDir, receiptNo + ".pdf");

        // Typesetting from settings (customizable via PDF Layout editor)
        String pageSz = DatabaseManager.getSetting("pdf_page_size","A4");
        Rectangle pageSize = "A5".equalsIgnoreCase(pageSz) ? PageSize.A5 : "Letter".equalsIgnoreCase(pageSz) ? PageSize.LETTER : PageSize.A4;
        int margin = 36; try{ margin=Integer.parseInt(DatabaseManager.getSetting("pdf_margin","36")); }catch(Exception ignored){}
        int hdrFontSz = 18; try{ hdrFontSz=Integer.parseInt(DatabaseManager.getSetting("pdf_header_font_size","18")); }catch(Exception ignored){}
        int bodyFontSz = 9; try{ bodyFontSz=Integer.parseInt(DatabaseManager.getSetting("pdf_body_font_size","9")); }catch(Exception ignored){}
        String widthsStr = DatabaseManager.getSetting("pdf_table_widths","3.5,1,1.5,1.5");
        float[] colWidths = {3.5f,1f,1.5f,1.5f}; try{ String[] p=widthsStr.split(","); if(p.length==4) for(int i=0;i<4;i++) colWidths[i]=Float.parseFloat(p[i].trim()); }catch(Exception ignored){}
        String footerText = DatabaseManager.getSetting("pdf_footer_text","Thank you for your purchase!  •  This PDF is the official fiscal record (double-entry ledger balanced)");
        Document doc = new Document(pageSize, margin, margin, margin, margin);
        PdfWriter writer = PdfWriter.getInstance(doc, new FileOutputStream(pdfFile));
        doc.open();

        // Header bar
        PdfPTable headerTable = new PdfPTable(1);
        headerTable.setWidthPercentage(100);
        PdfPCell headerCell = new PdfPCell();
        headerCell.setBackgroundColor(NAVY_DARK);
        headerCell.setBorderColor(BORDER_BLUE);
        headerCell.setPadding(14);
        headerCell.setHorizontalAlignment(Element.ALIGN_CENTER);
        Paragraph hp = new Paragraph(branded, new Font(Font.HELVETICA, hdrFontSz, Font.BOLD, Color.WHITE));
        hp.setAlignment(Element.ALIGN_CENTER);
        headerCell.addElement(hp);
        Paragraph sub = new Paragraph(headerSub, new Font(Font.HELVETICA, 8, Font.NORMAL, new Color(180,210,255)));
        sub.setAlignment(Element.ALIGN_CENTER);
        headerCell.addElement(sub);
        headerTable.addCell(headerCell);
        doc.add(headerTable);
        doc.add(Chunk.NEWLINE);

        // Receipt meta
        PdfPTable meta = new PdfPTable(2);
        meta.setWidthPercentage(100);
        meta.setWidths(new float[]{1,1});
        meta.addCell(metaCell("Receipt No:", receiptNo, Element.ALIGN_LEFT));
        meta.addCell(metaCell("Date:", new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date()), Element.ALIGN_RIGHT));
        meta.addCell(metaCell("Payment:", paymentMethod, Element.ALIGN_LEFT));
        meta.addCell(metaCell("Cashier:", "CASHIER-01", Element.ALIGN_RIGHT));
        doc.add(meta);
        doc.add(Chunk.NEWLINE);

        // Items table (widths customizable)
        PdfPTable table = new PdfPTable(4);
        table.setWidthPercentage(100);
        table.setWidths(colWidths);
        addHeaderCell(table, "Product");
        addHeaderCell(table, "Qty");
        addHeaderCell(table, "Unit Price");
        addHeaderCell(table, "Subtotal");
        for (int i=0;i<items.size();i++) {
            SalesService.CartItem it = items.get(i);
            String name = (itemNames!=null && i<itemNames.size()) ? itemNames.get(i) : it.productId;
            addBodyCell(table, name);
            addBodyCell(table, String.valueOf(it.quantity), Element.ALIGN_CENTER);
            addBodyCell(table, String.format("%.2f", it.unitPrice), Element.ALIGN_RIGHT);
            addBodyCell(table, String.format("%.2f", it.quantity*it.unitPrice), Element.ALIGN_RIGHT);
        }
        doc.add(table);
        doc.add(Chunk.NEWLINE);

        // Totals box (light blue background)
        PdfPTable totals = new PdfPTable(2);
        totals.setWidthPercentage(55);
        totals.setHorizontalAlignment(Element.ALIGN_RIGHT);
        totals.setWidths(new float[]{1.2f, 1f});
        addTotalRow(totals, "Subtotal:", String.format("%.2f", subtotal), false);
        addTotalRow(totals, "Tax:", String.format("%.2f", tax), false);
        addTotalRow(totals, "Discount:", String.format("-%.2f", discount), false);
        // Divider
        PdfPCell div = new PdfPCell(new Phrase(" "));
        div.setColspan(2); div.setFixedHeight(1); div.setBackgroundColor(BORDER_BLUE); div.setBorder(Rectangle.NO_BORDER);
        totals.addCell(div);
        addTotalRow(totals, "TOTAL:", String.format("%.2f", total), true);
        doc.add(totals);
        doc.add(Chunk.NEWLINE);

        // Notes section (light blue card)
        if (notes != null && !notes.trim().isEmpty()) {
            PdfPTable notesTable = new PdfPTable(1);
            notesTable.setWidthPercentage(100);
            PdfPCell nTitle = new PdfPCell(new Phrase("Notes", new Font(Font.HELVETICA, 9, Font.BOLD, NAVY)));
            nTitle.setBackgroundColor(LIGHT_BLUE_BG);
            nTitle.setBorderColor(BORDER_BLUE);
            nTitle.setPadding(6);
            notesTable.addCell(nTitle);
            PdfPCell nBody = new PdfPCell(new Phrase(notes, new Font(Font.HELVETICA, 9, Font.NORMAL, new Color(30,30,30))));
            nBody.setBorderColor(BORDER_BLUE);
            nBody.setPadding(8);
            nBody.setBackgroundColor(Color.WHITE);
            notesTable.addCell(nBody);
            doc.add(notesTable);
            doc.add(Chunk.NEWLINE);
        }

        // Footer (customizable)
        Paragraph footer = new Paragraph(footerText + "\nGenerated by I.M.S & Mini-ERP • " + new File(DatabaseManager.resolveDataDir(), "pos_erp.db").getAbsolutePath(), new Font(Font.HELVETICA, 7, Font.ITALIC, new Color(100,120,150)));
        footer.setAlignment(Element.ALIGN_CENTER);
        doc.add(footer);

        doc.close();
        writer.close();
        return pdfFile;
    }

    private static PdfPCell metaCell(String label, String value, int align) {
        PdfPCell c = new PdfPCell();
        c.setBorder(Rectangle.NO_BORDER);
        c.setPadding(3);
        Paragraph p = new Paragraph();
        p.add(new Chunk(label + " ", new Font(Font.HELVETICA, 8, Font.BOLD, NAVY)));
        p.add(new Chunk(value, new Font(Font.HELVETICA, 8, Font.NORMAL, Color.DARK_GRAY)));
        p.setAlignment(align);
        c.addElement(p);
        c.setHorizontalAlignment(align);
        return c;
    }

    private static void addHeaderCell(PdfPTable table, String text) {
        int sz=9; try{ sz=Integer.parseInt(DatabaseManager.getSetting("pdf_body_font_size","9")); }catch(Exception ignored){}
        PdfPCell c = new PdfPCell(new Phrase(text, new Font(Font.HELVETICA, sz, Font.BOLD, Color.WHITE)));
        c.setBackgroundColor(NAVY);
        c.setHorizontalAlignment(Element.ALIGN_CENTER);
        c.setVerticalAlignment(Element.ALIGN_MIDDLE);
        c.setPadding(7);
        c.setBorderColor(BORDER_BLUE);
        table.addCell(c);
    }

    private static void addBodyCell(PdfPTable table, String text) { addBodyCell(table, text, Element.ALIGN_LEFT); }
    private static void addBodyCell(PdfPTable table, String text, int align) {
        PdfPCell c = new PdfPCell(new Phrase(text, new Font(Font.HELVETICA, 9, Font.NORMAL, new Color(30,30,30))));
        c.setHorizontalAlignment(align);
        c.setPadding(6);
        c.setBorderColor(BORDER_BLUE);
        c.setBackgroundColor(Color.WHITE);
        table.addCell(c);
    }

    private static void addTotalRow(PdfPTable table, String label, String value, boolean bold) {
        int style = bold ? Font.BOLD : Font.NORMAL;
        Color bg = bold ? LIGHT_BLUE_BG : Color.WHITE;
        PdfPCell l = new PdfPCell(new Phrase(label, new Font(Font.HELVETICA, bold?10:9, style, NAVY_DARK)));
        l.setHorizontalAlignment(Element.ALIGN_RIGHT); l.setBorder(Rectangle.NO_BORDER); l.setBackgroundColor(bg); l.setPadding(5);
        PdfPCell v = new PdfPCell(new Phrase(value, new Font(Font.HELVETICA, bold?10:9, style, bold?NAVY_DARK:Color.DARK_GRAY)));
        v.setHorizontalAlignment(Element.ALIGN_RIGHT); v.setBorder(Rectangle.NO_BORDER); v.setBackgroundColor(bg); v.setPadding(5);
        table.addCell(l); table.addCell(v);
    }

    public static void printPdfViaSystem(File pdfFile) throws Exception {
        // Use Desktop print if available
        if (java.awt.Desktop.isDesktopSupported() && java.awt.Desktop.getDesktop().isSupported(java.awt.Desktop.Action.PRINT)) {
            java.awt.Desktop.getDesktop().print(pdfFile);
        } else {
            openPdf(pdfFile);
        }
    }

    public static void openPdf(File pdfFile) {
        try {
            if (java.awt.Desktop.isDesktopSupported()) {
                java.awt.Desktop.getDesktop().open(pdfFile);
            }
        } catch (Exception e) { e.printStackTrace(); }
    }
}
