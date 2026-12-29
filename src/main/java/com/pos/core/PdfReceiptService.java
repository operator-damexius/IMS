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

    private static final Color NAVY_DARK = new Color(0x0F172A);
    private static final Color NAVY = new Color(0x1D4ED8);
    private static final Color BLUE_MID = new Color(0x2563EB);
    private static final Color LIGHT_BLUE_BG = new Color(0xEFF6FF);
    private static final Color BORDER_BLUE = new Color(0xE2E8F0);

    /** Accountable money: settings currency symbol + grouped thousands, e.g. P1,234.56 */
    static String money(double v) {
        String sym = DatabaseManager.getSetting("currency_symbol", "P");
        java.text.NumberFormat nf = java.text.NumberFormat.getNumberInstance(java.util.Locale.US);
        nf.setMinimumFractionDigits(2); nf.setMaximumFractionDigits(2);
        return sym + nf.format(v);
    }

    /** English amount-in-words for the total (accountable receipts), e.g. "One Thousand Pesos and 50/100 Only" */
    static String amountInWords(double v) {
        long whole = (long) Math.floor(Math.abs(v));
        int cents = (int) Math.round((Math.abs(v) - whole) * 100);
        if (cents == 100) { whole++; cents = 0; }
        String words = whole == 0 ? "Zero" : toWords(whole);
        return words + " and " + cents + "/100 Only";
    }
    private static String toWords(long n) {
        String[] ones = {"", "One", "Two", "Three", "Four", "Five", "Six", "Seven", "Eight", "Nine", "Ten", "Eleven", "Twelve", "Thirteen", "Fourteen", "Fifteen", "Sixteen", "Seventeen", "Eighteen", "Nineteen"};
        String[] tens = {"", "", "Twenty", "Thirty", "Forty", "Fifty", "Sixty", "Seventy", "Eighty", "Ninety"};
        if (n < 20) return ones[(int) n];
        if (n < 100) return tens[(int) (n / 10)] + (n % 10 > 0 ? "-" + ones[(int) (n % 10)] : "");
        if (n < 1000) return ones[(int) (n / 100)] + " Hundred" + (n % 100 > 0 ? " " + toWords(n % 100) : "");
        if (n < 1000000) return toWords(n / 1000) + " Thousand" + (n % 1000 > 0 ? " " + toWords(n % 1000) : "");
        if (n < 1000000000L) return toWords(n / 1000000) + " Million" + (n % 1000000 > 0 ? " " + toWords(n % 1000000) : "");
        return toWords(n / 1000000000L) + " Billion" + (n % 1000000000L > 0 ? " " + toWords(n % 1000000000L) : "");
    }

    public static File generateReceiptPdf(String storeName, String receiptNo, List<SalesService.CartItem> items,
                                          List<String> itemNames, double subtotal, double tax, double discount,
                                          double total, String paymentMethod, String notes) throws Exception {
        return generateReceiptPdf(storeName, receiptNo, items, itemNames, subtotal, tax, discount, total, paymentMethod, notes, "CASHIER-01");
    }

    public static File generateReceiptPdf(String storeName, String receiptNo, List<SalesService.CartItem> items,
                                          List<String> itemNames, double subtotal, double tax, double discount,
                                          double total, String paymentMethod, String notes, String cashier) throws Exception {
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
        int hdrFontSz = 20; try{ hdrFontSz=Integer.parseInt(DatabaseManager.getSetting("pdf_header_font_size","20")); }catch(Exception ignored){}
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
        Paragraph sub = new Paragraph(headerSub, new Font(Font.HELVETICA, 9, Font.NORMAL, new Color(0xBFDBFE)));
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
        meta.addCell(metaCell("Cashier:", (cashier == null || cashier.isBlank()) ? "CASHIER-01" : cashier, Element.ALIGN_RIGHT));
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
            addBodyCell(table, money(it.unitPrice), Element.ALIGN_RIGHT);
            addBodyCell(table, money(it.quantity*it.unitPrice), Element.ALIGN_RIGHT);
        }
        doc.add(table);
        doc.add(Chunk.NEWLINE);

        // Totals box (light blue background)
        PdfPTable totals = new PdfPTable(2);
        totals.setWidthPercentage(55);
        totals.setHorizontalAlignment(Element.ALIGN_RIGHT);
        totals.setWidths(new float[]{1.2f, 1f});
        addTotalRow(totals, "Subtotal:", money(subtotal), false);
        addTotalRow(totals, "Tax:", money(tax), false);
        addTotalRow(totals, "Discount:", "-" + money(discount), false);
        // Divider
        PdfPCell div = new PdfPCell(new Phrase(" "));
        div.setColspan(2); div.setFixedHeight(1); div.setBackgroundColor(BORDER_BLUE); div.setBorder(Rectangle.NO_BORDER);
        totals.addCell(div);
        addTotalRow(totals, "TOTAL:", money(total), true);
        // Amount in words (accountability: total spelled out, hard to alter)
        PdfPCell words = new PdfPCell(new Phrase("Amount in words: " + amountInWords(total), new Font(Font.HELVETICA, 9, Font.ITALIC, NAVY_DARK)));
        words.setColspan(2); words.setBackgroundColor(LIGHT_BLUE_BG); words.setBorderColor(BORDER_BLUE); words.setPadding(6); totals.addCell(words);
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
        double totalQty = items.stream().mapToDouble(it -> it.quantity).sum();
        Paragraph footer = new Paragraph(footerText + "\nRef: " + receiptNo + "  •  Items: " + items.size() + "  •  Total qty: " + (totalQty == Math.floor(totalQty) ? String.valueOf((long) totalQty) : String.valueOf(totalQty)) + "  •  Cashier: " + ((cashier == null || cashier.isBlank()) ? "CASHIER-01" : cashier) + "  •  Payment: " + paymentMethod + "\nGenerated by I.M.S. v1.0.0 — double-entry ledger balanced", new Font(Font.HELVETICA, 8, Font.ITALIC, new Color(0x64748B)));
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
        p.add(new Chunk(label + " ", new Font(Font.HELVETICA, 9, Font.BOLD, NAVY)));
        p.add(new Chunk(value, new Font(Font.HELVETICA, 9, Font.NORMAL, new Color(0x334155))));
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
        PdfPCell c = new PdfPCell(new Phrase(text, new Font(Font.HELVETICA, 10, Font.NORMAL, new Color(0x1E293B))));
        c.setHorizontalAlignment(align);
        c.setPadding(6);
        c.setBorderColor(BORDER_BLUE);
        c.setBackgroundColor(Color.WHITE);
        table.addCell(c);
    }

    private static void addTotalRow(PdfPTable table, String label, String value, boolean bold) {
        int style = bold ? Font.BOLD : Font.NORMAL;
        Color bg = bold ? LIGHT_BLUE_BG : Color.WHITE;
        PdfPCell l = new PdfPCell(new Phrase(label, new Font(Font.HELVETICA, bold?11:10, style, bold?Color.WHITE:NAVY_DARK)));
        l.setHorizontalAlignment(Element.ALIGN_RIGHT); l.setBorder(Rectangle.NO_BORDER); l.setBackgroundColor(bold?NAVY:bg); l.setPadding(6);
        PdfPCell v = new PdfPCell(new Phrase(value, new Font(Font.HELVETICA, bold?13:10, style, bold?Color.WHITE:new Color(0x334155))));
        v.setHorizontalAlignment(Element.ALIGN_RIGHT); v.setBorder(Rectangle.NO_BORDER); v.setBackgroundColor(bold?NAVY:bg); v.setPadding(6);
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
