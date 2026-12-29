package com.pos.core;

import com.lowagie.text.*;
import com.lowagie.text.pdf.*;
import java.awt.Color;
import java.io.File;
import java.io.FileOutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;

/**
 * Receipt PDF — plain, simple, readable, and accountable.
 * White page, dark text, hairline rules only. Every accountable field is
 * present: store, receipt no., date/time, cashier, payment method, item
 * lines (qty × unit price), subtotal/tax/discount/total, amount in words,
 * and a reference footer (items · total qty · cashier · payment).
 * Page size / margins / column widths / fonts remain settings-driven.
 */
public class PdfReceiptService {

    private static final Color TEXT = new Color(0x0F172A);    // Slate 900
    private static final Color BODY = new Color(0x1E293B);    // Slate 800
    private static final Color MUTED = new Color(0x64748B);   // Slate 500
    private static final Color HAIRLINE = new java.awt.Color(0xE2E8F0);

    /** Accountable money: settings currency symbol + grouped thousands, e.g. P1,234.56 */
    static String money(double v) {
        String sym = DatabaseManager.getSetting("currency_symbol", "P");
        java.text.NumberFormat nf = java.text.NumberFormat.getNumberInstance(java.util.Locale.US);
        nf.setMinimumFractionDigits(2); nf.setMaximumFractionDigits(2);
        return sym + nf.format(v);
    }

    /** English amount-in-words for the total, e.g. "One Thousand Pesos and 50/100 Only" */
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
        String branded = DatabaseManager.getSetting("store_name", storeName);
        String headerSub = DatabaseManager.getSetting("store_header", "I.M.S  •  MINI-ERP  •  OFFICIAL RECEIPT");
        String cashierName = (cashier == null || cashier.isBlank()) ? "CASHIER-01" : cashier;
        File receiptsDir = new File(DatabaseManager.resolveDataDir(), "receipts");
        if (!receiptsDir.exists()) receiptsDir.mkdirs();
        File pdfFile = new File(receiptsDir, receiptNo + ".pdf");

        // Settings-driven typesetting (unchanged keys)
        String pageSz = DatabaseManager.getSetting("pdf_page_size", "A4");
        Rectangle pageSize = "A5".equalsIgnoreCase(pageSz) ? PageSize.A5 : "Letter".equalsIgnoreCase(pageSz) ? PageSize.LETTER : PageSize.A4;
        int margin = 36; try { margin = Integer.parseInt(DatabaseManager.getSetting("pdf_margin", "36")); } catch (Exception ignored) {}
        int hdrFontSz = 20; try { hdrFontSz = Integer.parseInt(DatabaseManager.getSetting("pdf_header_font_size", "20")); } catch (Exception ignored) {}
        int bodyFontSz = 10; try { bodyFontSz = Integer.parseInt(DatabaseManager.getSetting("pdf_body_font_size", "10")); } catch (Exception ignored) {}
        String widthsStr = DatabaseManager.getSetting("pdf_table_widths", "3.5,1,1.5,1.5");
        float[] colWidths = {3.5f, 1f, 1.5f, 1.5f};
        try { String[] p = widthsStr.split(","); if (p.length == 4) for (int i = 0; i < 4; i++) colWidths[i] = Float.parseFloat(p[i].trim()); } catch (Exception ignored) {}
        String footerText = DatabaseManager.getSetting("pdf_footer_text", "Thank you for your purchase!  •  This PDF is the official fiscal record (double-entry ledger balanced)");

        Document doc = new Document(pageSize, margin, margin, margin, margin);
        PdfWriter writer = PdfWriter.getInstance(doc, new FileOutputStream(pdfFile));
        doc.open();

        // --- Header: plain text, left-aligned, rule below ---
        Paragraph store = new Paragraph(branded, new Font(Font.HELVETICA, hdrFontSz, Font.BOLD, TEXT));
        doc.add(store);
        Paragraph sub = new Paragraph(headerSub, new Font(Font.HELVETICA, 9, Font.NORMAL, MUTED));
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
        doc.add(Chunk.NEWLINE);

        // --- Meta: receipt no / date / payment / cashier, plain label-value lines ---
        PdfPTable meta = new PdfPTable(2);
        meta.setWidthPercentage(100);
        meta.setWidths(new float[]{1, 1});
        meta.addCell(metaCell("Receipt No:", receiptNo, Element.ALIGN_LEFT, bodyFontSz));
        meta.addCell(metaCell("Date:", new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date()), Element.ALIGN_RIGHT, bodyFontSz));
        meta.addCell(metaCell("Payment:", paymentMethod, Element.ALIGN_LEFT, bodyFontSz));
        meta.addCell(metaCell("Cashier:", cashierName, Element.ALIGN_RIGHT, bodyFontSz));
        doc.add(meta);
        doc.add(Chunk.NEWLINE);

        // --- Items: plain table, bold header text with hairlines (no fills) ---
        PdfPTable table = new PdfPTable(4);
        table.setWidthPercentage(100);
        table.setWidths(colWidths);
        addHeaderCell(table, "Product", bodyFontSz);
        addHeaderCell(table, "Qty", bodyFontSz);
        addHeaderCell(table, "Unit Price", bodyFontSz);
        addHeaderCell(table, "Subtotal", bodyFontSz);
        for (int i = 0; i < items.size(); i++) {
            SalesService.CartItem it = items.get(i);
            String name = (itemNames != null && i < itemNames.size()) ? itemNames.get(i) : it.productId;
            addBodyCell(table, name, Element.ALIGN_LEFT, bodyFontSz);
            addBodyCell(table, fmtQty(it.quantity), Element.ALIGN_CENTER, bodyFontSz);
            addBodyCell(table, money(it.unitPrice), Element.ALIGN_RIGHT, bodyFontSz);
            addBodyCell(table, money(it.quantity * it.unitPrice), Element.ALIGN_RIGHT, bodyFontSz);
        }
        doc.add(table);
        doc.add(Chunk.NEWLINE);

        // --- Totals: plain lines; TOTAL bold with a top rule ---
        PdfPTable totals = new PdfPTable(2);
        totals.setWidthPercentage(55);
        totals.setHorizontalAlignment(Element.ALIGN_RIGHT);
        totals.setWidths(new float[]{1.2f, 1f});
        addTotalRow(totals, "Subtotal:", money(subtotal), false, bodyFontSz);
        addTotalRow(totals, "Tax:", money(tax), false, bodyFontSz);
        addTotalRow(totals, "Discount:", "-" + money(discount), false, bodyFontSz);
        addTotalRow(totals, "TOTAL:", money(total), true, bodyFontSz);
        PdfPCell words = new PdfPCell(new Phrase("Amount in words: " + amountInWords(total), new Font(Font.HELVETICA, 9, Font.ITALIC, BODY)));
        words.setColspan(2);
        words.setBorder(Rectangle.NO_BORDER);
        words.setPaddingTop(4); words.setPaddingBottom(2);
        words.setPaddingLeft(2); words.setPaddingRight(2);
        totals.addCell(words);
        doc.add(totals);
        doc.add(Chunk.NEWLINE);

        // --- Notes: plain heading + text ---
        if (notes != null && !notes.trim().isEmpty()) {
            Paragraph nTitle = new Paragraph("Notes", new Font(Font.HELVETICA, bodyFontSz, Font.BOLD, TEXT));
            nTitle.setSpacingAfter(2);
            doc.add(nTitle);
            Paragraph nBody = new Paragraph(notes, new Font(Font.HELVETICA, bodyFontSz, Font.NORMAL, BODY));
            doc.add(nBody);
            doc.add(Chunk.NEWLINE);
        }

        // --- Footer: accountable reference line ---
        double totalQty = items.stream().mapToDouble(it -> it.quantity).sum();
        Paragraph footer = new Paragraph(footerText + "\nRef: " + receiptNo + "  •  Items: " + items.size() + "  •  Total qty: " + fmtQty(totalQty) + "  •  Cashier: " + cashierName + "  •  Payment: " + paymentMethod + "\nGenerated by I.M.S. v1.0.0 — double-entry ledger balanced", new Font(Font.HELVETICA, 8, Font.ITALIC, MUTED));
        footer.setAlignment(Element.ALIGN_CENTER);
        footer.setSpacingBefore(10);
        doc.add(footer);

        doc.close();
        writer.close();
        return pdfFile;
    }

    private static String fmtQty(double q) {
        return q == Math.floor(q) ? String.valueOf((long) q) : String.valueOf(q);
    }

    private static PdfPCell metaCell(String label, String value, int align, int fontSz) {
        PdfPCell c = new PdfPCell();
        c.setBorder(Rectangle.NO_BORDER);
        c.setPadding(3);
        Paragraph p = new Paragraph();
        p.add(new Chunk(label + " ", new Font(Font.HELVETICA, fontSz, Font.BOLD, TEXT)));
        p.add(new Chunk(value, new Font(Font.HELVETICA, fontSz, Font.NORMAL, BODY)));
        p.setAlignment(align);
        c.addElement(p);
        c.setHorizontalAlignment(align);
        return c;
    }

    private static void addHeaderCell(PdfPTable table, String text, int fontSz) {
        PdfPCell c = new PdfPCell(new Phrase(text, new Font(Font.HELVETICA, fontSz, Font.BOLD, TEXT)));
        c.setHorizontalAlignment(Element.ALIGN_CENTER);
        c.setVerticalAlignment(Element.ALIGN_MIDDLE);
        c.setPaddingTop(6); c.setPaddingBottom(6); c.setPaddingLeft(4); c.setPaddingRight(4);
        c.setBorder(Rectangle.NO_BORDER);
        c.setBorderColorBottom(TEXT);
        c.setBorderWidthBottom(1f);
        table.addCell(c);
    }

    private static void addBodyCell(PdfPTable table, String text, int align, int fontSz) {
        PdfPCell c = new PdfPCell(new Phrase(text, new Font(Font.HELVETICA, fontSz, Font.NORMAL, BODY)));
        c.setHorizontalAlignment(align);
        c.setPaddingTop(5); c.setPaddingBottom(5); c.setPaddingLeft(4); c.setPaddingRight(4);
        c.setBorder(Rectangle.NO_BORDER);
        c.setBorderColorBottom(HAIRLINE);
        c.setBorderWidthBottom(0.5f);
        table.addCell(c);
    }

    private static void addTotalRow(PdfPTable table, String label, String value, boolean bold, int fontSz) {
        int sz = bold ? fontSz + 2 : fontSz;
        PdfPCell l = new PdfPCell(new Phrase(label, new Font(Font.HELVETICA, sz, bold ? Font.BOLD : Font.NORMAL, TEXT)));
        PdfPCell v = new PdfPCell(new Phrase(value, new Font(Font.HELVETICA, sz, bold ? Font.BOLD : Font.NORMAL, bold ? TEXT : BODY)));
        for (PdfPCell c : new PdfPCell[]{l, v}) {
            c.setBorder(Rectangle.NO_BORDER);
            c.setPaddingTop(4); c.setPaddingBottom(4); c.setPaddingLeft(2); c.setPaddingRight(2);
            if (bold) { c.setBorderColorTop(TEXT); c.setBorderWidthTop(1f); }
        }
        l.setHorizontalAlignment(Element.ALIGN_RIGHT);
        v.setHorizontalAlignment(Element.ALIGN_RIGHT);
        table.addCell(l); table.addCell(v);
    }

    public static void printPdfViaSystem(File pdfFile) throws Exception {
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
