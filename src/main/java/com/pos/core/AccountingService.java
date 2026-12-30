package com.pos.core;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.util.UUID;

/**
 * Handles double-entry journal creation per PDF spec section 4.
 * Workflows:
 * - Stock In (PO):        Debit 1200 Inventory / Credit 2010 Accounts Payable (or Cash)
 * - POS Checkout:         Debit 1010 Cash + 5010 COGS / Credit 4010 Revenue + 1200 Inventory
 * - Spoilage/ADJUSTMENT:  Debit 5090 Shrinkage / Credit 1200 Inventory
 */
public class AccountingService {

    public static String createJournal(Connection conn, String referenceNo, String narration,
                                       String[][] lines) throws Exception {
        // lines: { {accountCode, debit, credit}, ... }
        String journalId = UUID.randomUUID().toString();
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO journal_entries (id, reference_no, narration) VALUES (?, ?, ?)")) {
            ps.setString(1, journalId);
            ps.setString(2, referenceNo);
            ps.setString(3, narration);
            ps.executeUpdate();
        }
        for (String[] line : lines) {
            String accountCode = line[0];
            double debit = Double.parseDouble(line[1]);
            double credit = Double.parseDouble(line[2]);
            if (debit == 0 && credit == 0) continue; // DB CHECK forbids all-zero lines
            String accountId = DatabaseManager.getAccountIdByCode(conn, accountCode);
            try (PreparedStatement ps = conn.prepareStatement(
                    "INSERT INTO journal_lines (id, journal_entry_id, account_id, debit, credit) VALUES (?, ?, ?, ?, ?)")) {
                ps.setString(1, UUID.randomUUID().toString());
                ps.setString(2, journalId);
                ps.setString(3, accountId);
                ps.setDouble(4, debit);
                ps.setDouble(5, credit);
                ps.executeUpdate();
            }
        }
        // Validate balancing: sum(debit) == sum(credit)
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT SUM(debit), SUM(credit) FROM journal_lines WHERE journal_entry_id = ?")) {
            ps.setString(1, journalId);
            java.sql.ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                double d = rs.getDouble(1);
                double c = rs.getDouble(2);
                if (Math.abs(d - c) > 0.005) {
                    throw new RuntimeException("Unbalanced journal: debit " + d + " != credit " + c);
                }
            }
        }
        return journalId;
    }

    public static void postStockIn(Connection conn, String referenceNo, double totalCost) throws Exception {
        // Debit 1200 Inventory, Credit 2010 AP
        createJournal(conn, referenceNo, "Stock In PO",
                new String[][]{{"1200", String.valueOf(totalCost), "0"}, {"2010", "0", String.valueOf(totalCost)}});
    }

    public static void postSale(Connection conn, String referenceNo, double cashTotal, double cogsTotal, double revenueTotal) throws Exception {
        // One combined balanced entry: Debit Cash + COGS, Credit Revenue + Inventory
        // Must be balanced: cash + cogs == revenue + inventory(=cogs)
        // So cash == revenue. In POS cashTotal == revenueTotal (subtotal+tax-discount). Validate.
        createJournal(conn, referenceNo, "POS Checkout",
                new String[][]{
                    {"1010", String.valueOf(cashTotal), "0"},
                    {"5010", String.valueOf(cogsTotal), "0"},
                    {"4010", "0", String.valueOf(revenueTotal)},
                    {"1200", "0", String.valueOf(cogsTotal)}
                });
    }

    public static void postAdjustmentLoss(Connection conn, String referenceNo, double lossCost) throws Exception {
        createJournal(conn, referenceNo, "Spoilage/Adjustment Loss",
                new String[][]{{"5090", String.valueOf(lossCost), "0"}, {"1200", "0", String.valueOf(lossCost)}});
    }
    public static void postPayroll(Connection conn, String referenceNo, double gross, double deductions, double net, String notes) throws Exception {
        // Debit Salaries Expense 6010 gross, Credit Deductions as separate, Credit Salaries Payable 2015 net - simplified: Debit 6010 gross, Credit 2015 net, Credit 1010 deductions? Keep balanced: 6010 debit gross = 2015 credit net + 1010 credit deductions
        double cred1=net, cred2=deductions;
        createJournal(conn, referenceNo, "Payroll "+notes,
                new String[][]{{"6010", String.valueOf(gross), "0"}, {"2015", "0", String.valueOf(cred1)}, {"1010", "0", String.valueOf(cred2)}});
    }
}
