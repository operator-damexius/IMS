package com.pos.core;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.List;
import java.util.UUID;

public class SalesService {

    public static class CartItem {
        public String productId;
        public double quantity;
        public double unitPrice;
        public double unitCost;
        public double taxRate;
        public CartItem(String productId, double quantity, double unitPrice, double unitCost, double taxRate) {
            this.productId = productId; this.quantity = quantity; this.unitPrice = unitPrice; this.unitCost = unitCost; this.taxRate = taxRate;
        }
    }

    public static String checkout(List<CartItem> items, String paymentMethod, String cashierId,
                                  double discountAmount, double taxAmount) throws Exception {
        if (items == null || items.isEmpty()) throw new IllegalArgumentException("Cart empty");
        String orderId = UUID.randomUUID().toString();
        String receiptNo = "REC-" + System.currentTimeMillis();

        double subtotal = 0;
        double cogsTotal = 0;
        for (CartItem it : items) {
            subtotal += it.quantity * it.unitPrice;
            cogsTotal += it.quantity * it.unitCost;
        }
        double totalAmount = subtotal + taxAmount - discountAmount;

        try (Connection conn = DatabaseManager.connect()) {
            conn.setAutoCommit(false);
            try {
                // 1) sales_orders
                try (PreparedStatement ps = conn.prepareStatement(
                        "INSERT INTO sales_orders (id, receipt_no, subtotal, tax_amount, discount_amount, total_amount, payment_method, cashier_id) VALUES (?, ?, ?, ?, ?, ?, ?, ?)")) {
                    ps.setString(1, orderId);
                    ps.setString(2, receiptNo);
                    ps.setDouble(3, subtotal);
                    ps.setDouble(4, taxAmount);
                    ps.setDouble(5, discountAmount);
                    ps.setDouble(6, totalAmount);
                    ps.setString(7, paymentMethod);
                    ps.setString(8, cashierId);
                    ps.executeUpdate();
                }
                // 2) sales_order_items + stock_ledger STOCK_OUT_SALE
                for (CartItem it : items) {
                    double lineSubtotal = it.quantity * it.unitPrice;
                    try (PreparedStatement ps = conn.prepareStatement(
                            "INSERT INTO sales_order_items (id, order_id, product_id, quantity, unit_price, unit_cost, tax_rate, subtotal) VALUES (?, ?, ?, ?, ?, ?, ?, ?)")) {
                        ps.setString(1, UUID.randomUUID().toString());
                        ps.setString(2, orderId);
                        ps.setString(3, it.productId);
                        ps.setDouble(4, it.quantity);
                        ps.setDouble(5, it.unitPrice);
                        ps.setDouble(6, it.unitCost);
                        ps.setDouble(7, it.taxRate);
                        ps.setDouble(8, lineSubtotal);
                        ps.executeUpdate();
                    }
                    // Stock out
                    try (PreparedStatement ps = conn.prepareStatement(
                            "INSERT INTO stock_ledger (id, product_id, quantity_change, unit_cost, movement_type, reference_id) VALUES (?, ?, ?, ?, 'STOCK_OUT_SALE', ?)")) {
                        ps.setString(1, UUID.randomUUID().toString());
                        ps.setString(2, it.productId);
                        ps.setDouble(3, -it.quantity);
                        ps.setDouble(4, it.unitCost);
                        ps.setString(5, orderId);
                        ps.executeUpdate();
                    }
                }
                // 3) Double-entry accounting: single balanced journal
                AccountingService.postSale(conn, receiptNo, totalAmount, cogsTotal, subtotal);
                conn.commit();
            } catch (Exception e) {
                conn.rollback();
                throw e;
            } finally {
                conn.setAutoCommit(true);
            }
        }
        return receiptNo;
    }

    public static ResultSet dailyProfit(Connection conn) throws Exception {
        String sql = "SELECT " +
                "ROUND(SUM(soi.subtotal), 2) AS revenue, " +
                "ROUND(SUM(soi.quantity * soi.unit_cost), 2) AS cogs, " +
                "ROUND(SUM(soi.subtotal) - SUM(soi.quantity * soi.unit_cost), 2) AS profit, " +
                "ROUND(((SUM(soi.subtotal) - SUM(soi.quantity * soi.unit_cost)) / NULLIF(SUM(soi.subtotal), 0)) * 100, 2) AS margin_pct " +
                "FROM sales_order_items soi JOIN sales_orders so ON soi.order_id = so.id " +
                "WHERE DATE(so.created_at) = CURRENT_DATE";
        PreparedStatement ps = conn.prepareStatement(sql);
        return ps.executeQuery();
    }
}
