package com.pos.core;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.UUID;

public class StockService {

    public static void stockIn(String productId, double quantity, double unitCost, String referenceId) throws Exception { stockIn(productId, quantity, unitCost, referenceId, null); }
    public static void stockIn(String productId, double quantity, double unitCost, String referenceId, String notes) throws Exception {
        if (quantity <= 0) throw new IllegalArgumentException("quantity must be > 0");
        if (notes == null) notes = "";
        try (Connection conn = DatabaseManager.connect()) {
            conn.setAutoCommit(false);
            try {
                // 1) Append stock_ledger with mandatory notes
                try (PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO stock_ledger (id, product_id, quantity_change, unit_cost, movement_type, reference_id, notes) VALUES (?, ?, ?, ?, 'STOCK_IN_PO', ?, ?)")) {
                    ps.setString(1, UUID.randomUUID().toString());
                    ps.setString(2, productId);
                    ps.setDouble(3, quantity);
                    ps.setDouble(4, unitCost);
                    ps.setString(5, referenceId);
                    ps.setString(6, notes);
                    ps.executeUpdate();
                }
                // 2) Update weighted avg_cost
                updateAvgCost(conn, productId, quantity, unitCost);
                // 3) Double-entry: Debit Inventory / Credit AP
                AccountingService.postStockIn(conn, referenceId, quantity * unitCost);
                conn.commit();
            } catch (Exception e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        }
    }

    public static void adjustmentLoss(String productId, double quantity, String notes) throws Exception {
        if (quantity <= 0) throw new IllegalArgumentException("quantity must be > 0");
        if (notes == null) notes = "";
        try (Connection conn = DatabaseManager.connect()) {
            conn.setAutoCommit(false);
            try {
                double avgCost = getAvgCost(conn, productId);
                String ref = "ADJ-" + UUID.randomUUID().toString().substring(0, 8);
                try (PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO stock_ledger (id, product_id, quantity_change, unit_cost, movement_type, reference_id, notes) VALUES (?, ?, ?, ?, 'ADJUSTMENT_LOSS', ?, ?)")) {
                    ps.setString(1, UUID.randomUUID().toString());
                    ps.setString(2, productId);
                    ps.setDouble(3, -quantity);
                    ps.setDouble(4, avgCost);
                    ps.setString(5, ref);
                    ps.setString(6, notes);
                    ps.executeUpdate();
                }
                AccountingService.postAdjustmentLoss(conn, ref, quantity * avgCost);
                conn.commit();
            } catch (Exception e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        }
    }

    public static void stockOut(String productId, double quantity, String notes) throws Exception {
        if (quantity <= 0) throw new IllegalArgumentException("quantity must be > 0");
        if (notes == null) notes = "";
        try (Connection conn = DatabaseManager.connect()) {
            conn.setAutoCommit(false);
            try {
                double avgCost = getAvgCost(conn, productId);
                double cur = getCurrentStock(productId);
                if (quantity > cur) throw new IllegalArgumentException("Insufficient stock: "+cur);
                String ref = "OUT-" + UUID.randomUUID().toString().substring(0, 8);
                try (PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO stock_ledger (id, product_id, quantity_change, unit_cost, movement_type, reference_id, notes) VALUES (?, ?, ?, ?, 'STOCK_OUT', ?, ?)")) {
                    ps.setString(1, UUID.randomUUID().toString());
                    ps.setString(2, productId);
                    ps.setDouble(3, -quantity);
                    ps.setDouble(4, avgCost);
                    ps.setString(5, ref);
                    ps.setString(6, notes);
                    ps.executeUpdate();
                }
                AccountingService.postAdjustmentLoss(conn, ref, quantity * avgCost);
                conn.commit();
            } catch (Exception e) { conn.rollback(); throw e; } finally { conn.setAutoCommit(true); }
        }
    }

    public static double getCurrentStock(String productId) throws Exception {
        try (Connection conn = DatabaseManager.connect();
             PreparedStatement ps = conn.prepareStatement("SELECT COALESCE(SUM(quantity_change),0) FROM stock_ledger WHERE product_id = ?")) {
            ps.setString(1, productId);
            try (ResultSet rs = ps.executeQuery()) { rs.next(); return rs.getDouble(1); }
        }
    }

    private static double getAvgCost(Connection conn, String productId) throws Exception {
        try (PreparedStatement ps = conn.prepareStatement("SELECT avg_cost FROM products WHERE id = ?")) {
            ps.setString(1, productId);
            try (ResultSet rs = ps.executeQuery()) { if (rs.next()) return rs.getDouble(1); throw new RuntimeException("Product not found"); }
        }
    }

    private static void updateAvgCost(Connection conn, String productId, double incomingQty, double incomingCost) throws Exception {
        double currentStock = 0, currentAvg = 0;
        try (PreparedStatement ps = conn.prepareStatement("SELECT COALESCE(SUM(quantity_change),0) FROM stock_ledger WHERE product_id = ? AND id != (SELECT id FROM stock_ledger WHERE reference_id = ? ORDER BY created_at DESC LIMIT 1)")) {
            // simpler: compute total stock before this insertion = sum - incomingQty
            try (PreparedStatement ps2 = conn.prepareStatement("SELECT COALESCE(SUM(quantity_change),0) FROM stock_ledger WHERE product_id = ?")) {
                ps2.setString(1, productId);
                try (ResultSet rs = ps2.executeQuery()) { rs.next(); currentStock = rs.getDouble(1) - incomingQty; }
            }
        }
        // get current avg from products table
        try (PreparedStatement ps = conn.prepareStatement("SELECT avg_cost FROM products WHERE id = ?")) {
            ps.setString(1, productId);
            try (ResultSet rs = ps.executeQuery()) { rs.next(); currentAvg = rs.getDouble(1); }
        }
        double newAvg;
        if (currentStock <= 0) newAvg = incomingCost;
        else newAvg = ((currentStock * currentAvg) + (incomingQty * incomingCost)) / (currentStock + incomingQty);
        try (PreparedStatement ps = conn.prepareStatement("UPDATE products SET avg_cost = ? WHERE id = ?")) {
            ps.setDouble(1, newAvg);
            ps.setString(2, productId);
            ps.executeUpdate();
        }
    }
}
