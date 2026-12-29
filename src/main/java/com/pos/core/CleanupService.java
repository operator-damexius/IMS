package com.pos.core;

import java.io.File;
import java.sql.*;

public class CleanupService {

    public static class Result {
        public int ledger, journalEntries, journalLines, orders, orderItems, workOrders, shiftLogs;
    }

    public static File backupBeforeCleanup() throws Exception {
        return BackupService.backupDb();
    }

    public static Result clearLedger() throws Exception {
        Result r = new Result();
        try (Connection c = DatabaseManager.connect()) {
            c.setAutoCommit(false);
            try (Statement st = c.createStatement()) {
                r.ledger = st.executeUpdate("DELETE FROM stock_ledger");
                c.commit();
            } catch (Exception e) { c.rollback(); throw e; } finally { c.setAutoCommit(true); }
        }
        return r;
    }

    public static Result clearJournal() throws Exception {
        Result r = new Result();
        try (Connection c = DatabaseManager.connect()) {
            c.setAutoCommit(false);
            try (Statement st = c.createStatement()) {
                r.journalLines = st.executeUpdate("DELETE FROM journal_lines");
                r.journalEntries = st.executeUpdate("DELETE FROM journal_entries");
                c.commit();
            } catch (Exception e) { c.rollback(); throw e; } finally { c.setAutoCommit(true); }
        }
        return r;
    }

    public static Result clearSales() throws Exception {
        Result r = new Result();
        try (Connection c = DatabaseManager.connect()) {
            c.setAutoCommit(false);
            try (Statement st = c.createStatement()) {
                r.orderItems = st.executeUpdate("DELETE FROM sales_order_items");
                r.orders = st.executeUpdate("DELETE FROM sales_orders");
                c.commit();
            } catch (Exception e) { c.rollback(); throw e; } finally { c.setAutoCommit(true); }
        }
        return r;
    }

    public static Result clearProductionAndLogs() throws Exception {
        Result r = new Result();
        try (Connection c = DatabaseManager.connect()) {
            c.setAutoCommit(false);
            try (Statement st = c.createStatement()) {
                r.workOrders = st.executeUpdate("DELETE FROM work_orders");
                // Keep BOM as master data, but offer option to clear
                r.shiftLogs = st.executeUpdate("DELETE FROM shift_log WHERE action != 'LOGIN'");
                c.commit();
            } catch (Exception e) { c.rollback(); throw e; } finally { c.setAutoCommit(true); }
        }
        return r;
    }

    public static Result fullCleanup(boolean keepProducts) throws Exception {
        // Order matters due to FK
        Result total = new Result();
        try (Connection c = DatabaseManager.connect()) {
            c.setAutoCommit(false);
            try (Statement st = c.createStatement()) {
                st.execute("PRAGMA foreign_keys = OFF");
                total.orderItems = st.executeUpdate("DELETE FROM sales_order_items");
                total.orders = st.executeUpdate("DELETE FROM sales_orders");
                total.journalLines = st.executeUpdate("DELETE FROM journal_lines");
                total.journalEntries = st.executeUpdate("DELETE FROM journal_entries");
                total.ledger = st.executeUpdate("DELETE FROM stock_ledger");
                total.workOrders = st.executeUpdate("DELETE FROM work_orders");
                total.shiftLogs = st.executeUpdate("DELETE FROM shift_log WHERE action != 'LOGIN'");
                if (!keepProducts) {
                    st.executeUpdate("DELETE FROM bom");
                    st.executeUpdate("DELETE FROM products");
                }
                st.execute("PRAGMA foreign_keys = ON");
                // Reset product avg_cost if keeping products
                if (keepProducts) st.executeUpdate("UPDATE products SET avg_cost = 0");
                c.commit();
            } catch (Exception e) { c.rollback(); try(Connection cc=DatabaseManager.connect(); Statement s=cc.createStatement()){ s.execute("PRAGMA foreign_keys = ON"); }catch(Exception ex){} throw e; } finally { c.setAutoCommit(true); }
        }
        // Vacuum to reclaim space
        try (Connection c = DatabaseManager.connect(); Statement st=c.createStatement()){ st.execute("VACUUM"); } catch(Exception e){}
        return total;
    }

    public static String formatResult(Result r){
        return String.format("Ledger: %d | Journal: %d entries / %d lines | Sales: %d orders / %d items | WO: %d | Logs: %d", r.ledger, r.journalEntries, r.journalLines, r.orders, r.orderItems, r.workOrders, r.shiftLogs);
    }
}
