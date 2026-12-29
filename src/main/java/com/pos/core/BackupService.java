package com.pos.core;

import java.io.*;
import java.nio.file.*;
import java.sql.*;
import java.text.SimpleDateFormat;
import java.util.Date;

public class BackupService {

    public static File backupDb() throws Exception {
        File dataDir = DatabaseManager.resolveDataDir();
        File dbFile = new File(dataDir, "pos_erp.db");
        File backups = new File(dataDir, "backups"); backups.mkdirs();
        String name = "pos_erp-" + new SimpleDateFormat("yyyyMMdd-HHmmss").format(new Date()) + ".db";
        File dest = new File(backups, name);
        // SQLite backup via VACUUM INTO or file copy (WAL safe: checkpoint then copy)
        try (Connection conn = DatabaseManager.connect(); Statement st = conn.createStatement()) {
            st.execute("PRAGMA wal_checkpoint(TRUNCATE);");
        }
        Files.copy(dbFile.toPath(), dest.toPath(), StandardCopyOption.REPLACE_EXISTING);
        // also copy wal/shm if exists
        for (String ext : new String[]{"-wal","-shm"}) {
            File f = new File(dataDir, "pos_erp.db"+ext);
            if (f.exists()) Files.copy(f.toPath(), new File(backups, name+ext).toPath(), StandardCopyOption.REPLACE_EXISTING);
        }
        return dest;
    }

    public static File exportProductsCsv() throws Exception {
        File dataDir = DatabaseManager.resolveDataDir();
        File out = new File(dataDir, "reports/products-" + new SimpleDateFormat("yyyyMMdd").format(new Date()) + ".csv");
        out.getParentFile().mkdirs();
        try (Connection conn = DatabaseManager.connect(); Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT p.sku, p.barcode, p.name, p.category, p.retail_price, p.avg_cost, p.reorder_level, COALESCE(SUM(sl.quantity_change),0) as stock FROM products p LEFT JOIN stock_ledger sl ON sl.product_id=p.id GROUP BY p.id");
             PrintWriter pw = new PrintWriter(new OutputStreamWriter(new FileOutputStream(out), "UTF-8"))) {
            pw.println("sku,barcode,name,category,retail_price,avg_cost,reorder_level,stock");
            while (rs.next()) {
                pw.printf("%s,%s,\"%s\",%s,%.2f,%.2f,%d,%.0f%n",
                    esc(rs.getString(1)), esc(rs.getString(2)), rs.getString(3).replace("\"","\"\""),
                    esc(rs.getString(4)), rs.getDouble(5), rs.getDouble(6), rs.getInt(7), rs.getDouble(8));
            }
        }
        return out;
    }

    public static File exportLedgerCsv() throws Exception {
        File dataDir = DatabaseManager.resolveDataDir();
        File out = new File(dataDir, "reports/ledger-" + new SimpleDateFormat("yyyyMMdd").format(new Date()) + ".csv");
        try (Connection conn = DatabaseManager.connect(); Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT sl.created_at, p.sku, p.name, sl.movement_type, sl.quantity_change, sl.unit_cost, sl.reference_id, sl.notes FROM stock_ledger sl JOIN products p ON p.id=sl.product_id ORDER BY sl.created_at DESC");
             PrintWriter pw = new PrintWriter(new OutputStreamWriter(new FileOutputStream(out), "UTF-8"))) {
            pw.println("created_at,sku,name,movement_type,quantity_change,unit_cost,reference_id,notes");
            while (rs.next()) {
                pw.printf("%s,%s,\"%s\",%s,%.2f,%.2f,%s,\"%s\"%n",
                    rs.getString(1), esc(rs.getString(2)), rs.getString(3).replace("\"","\"\""),
                    rs.getString(4), rs.getDouble(5), rs.getDouble(6), esc(rs.getString(7)), rs.getString(8)==null?"":rs.getString(8).replace("\"","\"\""));
            }
        }
        return out;
    }

    private static String esc(String s){ return s==null?"":s.replace(","," ").replace("\n"," "); }
}
