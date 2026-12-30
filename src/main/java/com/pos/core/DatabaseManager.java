package com.pos.core;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;

public class DatabaseManager {

    private static String customDbUrl = null;

    public static void setCustomDbUrl(String url) {
        customDbUrl = url;
    }

    public static File resolveDataDir() {
        try {
            if (customDbUrl != null) {
                return null;
            }
            File jarPath = new File(DatabaseManager.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            File baseDir = jarPath.isDirectory() ? jarPath : jarPath.getParentFile();
            if (baseDir == null) baseDir = new File(System.getProperty("user.dir"));

            // Handle IDE: target/classes -> target -> project root
            if (baseDir.getName().equalsIgnoreCase("classes") && baseDir.getParentFile() != null) {
                baseDir = baseDir.getParentFile();
            }
            if (baseDir.getName().equalsIgnoreCase("target") && baseDir.getParentFile() != null) {
                baseDir = baseDir.getParentFile();
            }
            // Handle jpackage app-image: app -> PortablePOS -> dist -> portable-pos
            if (baseDir.getName().equalsIgnoreCase("app")) {
                File cur = baseDir;
                // Walk up up to 5 levels looking for portable-pos root (contains pom.xml or data is sibling)
                for (int i = 0; i < 5 && cur != null; i++) {
                    File parent = cur.getParentFile();
                    if (parent == null) break;
                    // Check if parent's parent contains data or pom
                    if (new File(parent, "data").exists() || new File(parent, "pom.xml").exists() || parent.getName().equalsIgnoreCase("portable-pos")) {
                        // For app -> PortablePOS (contains app+runtime) -> dist -> portable-pos
                        // We need to get to portable-pos
                        File candidate = cur;
                        while (candidate != null && !candidate.getName().equalsIgnoreCase("portable-pos")) {
                            candidate = candidate.getParentFile();
                            if (candidate == null) break;
                            if (new File(candidate, "pom.xml").exists() || new File(candidate, "data").exists()) break;
                        }
                        if (candidate != null) {
                            baseDir = candidate;
                            break;
                        }
                    }
                    cur = parent;
                }
                // Fallback for jpackage: app -> PortablePOS -> dist -> portable-pos is 3 ups
                if (baseDir.getName().equalsIgnoreCase("app")) {
                    File up = baseDir.getParentFile(); // PortablePOS
                    if (up != null) up = up.getParentFile(); // dist
                    if (up != null) up = up.getParentFile(); // portable-pos
                    if (up != null && up.exists()) baseDir = up;
                }
            }
            // Final fallback: walk up from baseDir until we find pom.xml or data folder
            File walk = baseDir;
            for (int i = 0; i < 4 && walk != null; i++) {
                if (new File(walk, "pom.xml").exists() || new File(walk, "data").exists() || walk.getName().equalsIgnoreCase("portable-pos")) {
                    baseDir = walk;
                    break;
                }
                File p = walk.getParentFile();
                if (p == null) break;
                walk = p;
            }
            // If still not found, use user.dir
            if (!new File(baseDir, "pom.xml").exists() && !new File(baseDir, "data").exists() && !baseDir.getName().equalsIgnoreCase("portable-pos")) {
                File ud = new File(System.getProperty("user.dir"));
                if (new File(ud, "data").exists() || new File(ud, "pom.xml").exists()) baseDir = ud;
                else if (ud.getParentFile() != null && (new File(ud.getParentFile(), "data").exists() || new File(ud.getParentFile(), "pom.xml").exists())) baseDir = ud.getParentFile();
            }
            return new File(baseDir, "data");
        } catch (Exception e) {
            return new File("data");
        }
    }

    public static Connection connect() {
        try {
            String dbUrl;
            if (customDbUrl != null) {
                dbUrl = customDbUrl;
            } else {
                File dataDir = resolveDataDir();
                if (dataDir != null && !dataDir.exists()) {
                    dataDir.mkdirs();
                }
                File dbFile = (dataDir != null) ? new File(dataDir, "pos_erp.db") : new File("data/pos_erp.db");
                dbUrl = "jdbc:sqlite:" + dbFile.getAbsolutePath();
            }

            boolean isMemory = dbUrl.startsWith("jdbc:sqlite::memory:");
            Connection conn = DriverManager.getConnection(dbUrl);
            try (Statement stmt = conn.createStatement()) {
                if (!isMemory) {
                    stmt.execute("PRAGMA journal_mode = WAL;");
                    stmt.execute("PRAGMA synchronous = NORMAL;");
                }
                stmt.execute("PRAGMA foreign_keys = ON;");
                stmt.execute("PRAGMA busy_timeout = 5000;");
            }
            return conn;
        } catch (Exception e) {
            throw new RuntimeException("Failed to establish SQLite database connection", e);
        }
    }

    public static void initializeSchema() {
        String[] schemaDdl = {
            "CREATE TABLE IF NOT EXISTS products (" +
            " id TEXT PRIMARY KEY," +
            " barcode TEXT UNIQUE NOT NULL," +
            " sku TEXT UNIQUE NOT NULL," +
            " name TEXT NOT NULL," +
            " category TEXT NOT NULL DEFAULT 'General'," +
            " avg_cost REAL NOT NULL DEFAULT 0.0," +
            " retail_price REAL NOT NULL," +
            " reorder_level INTEGER DEFAULT 10," +
            " created_at DATETIME DEFAULT CURRENT_TIMESTAMP" +
            ");",

            "CREATE TABLE IF NOT EXISTS stock_ledger (" +
            " id TEXT PRIMARY KEY," +
            " product_id TEXT NOT NULL REFERENCES products(id)," +
            " quantity_change REAL NOT NULL," +
            " unit_cost REAL NOT NULL," +
            " movement_type TEXT NOT NULL," +
            " reference_id TEXT," +
            " notes TEXT," +
            " created_at DATETIME DEFAULT CURRENT_TIMESTAMP" +
            ");",

            "CREATE TABLE IF NOT EXISTS sales_orders (" +
            " id TEXT PRIMARY KEY," +
            " receipt_no TEXT UNIQUE NOT NULL," +
            " subtotal REAL NOT NULL," +
            " tax_amount REAL NOT NULL," +
            " discount_amount REAL DEFAULT 0.0," +
            " total_amount REAL NOT NULL," +
            " payment_method TEXT NOT NULL," +
            " cashier_id TEXT NOT NULL," +
            " created_at DATETIME DEFAULT CURRENT_TIMESTAMP" +
            ");",

            "CREATE TABLE IF NOT EXISTS sales_order_items (" +
            " id TEXT PRIMARY KEY," +
            " order_id TEXT NOT NULL REFERENCES sales_orders(id) ON DELETE CASCADE," +
            " product_id TEXT NOT NULL REFERENCES products(id)," +
            " quantity REAL NOT NULL," +
            " unit_price REAL NOT NULL," +
            " unit_cost REAL NOT NULL," +
            " tax_rate REAL NOT NULL DEFAULT 0.0," +
            " subtotal REAL NOT NULL" +
            ");",

            "CREATE TABLE IF NOT EXISTS accounts (" +
            " id TEXT PRIMARY KEY," +
            " account_code TEXT UNIQUE NOT NULL," +
            " account_name TEXT NOT NULL," +
            " account_type TEXT NOT NULL" +
            ");",

            "CREATE TABLE IF NOT EXISTS journal_entries (" +
            " id TEXT PRIMARY KEY," +
            " reference_no TEXT NOT NULL," +
            " narration TEXT," +
            " posted_at DATETIME DEFAULT CURRENT_TIMESTAMP" +
            ");",

            "CREATE TABLE IF NOT EXISTS journal_lines (" +
            " id TEXT PRIMARY KEY," +
            " journal_entry_id TEXT NOT NULL REFERENCES journal_entries(id) ON DELETE CASCADE," +
            " account_id TEXT NOT NULL REFERENCES accounts(id)," +
            " debit REAL NOT NULL DEFAULT 0.0," +
            " credit REAL NOT NULL DEFAULT 0.0," +
            " CHECK (debit >= 0 AND credit >= 0 AND (debit > 0 OR credit > 0))" +
            ");",

            "CREATE TABLE IF NOT EXISTS settings (" +
            " key TEXT PRIMARY KEY," +
            " value TEXT NOT NULL" +
            ");",
            "CREATE TABLE IF NOT EXISTS employees (" +
            " id TEXT PRIMARY KEY," +
            " name TEXT NOT NULL," +
            " role TEXT NOT NULL DEFAULT 'STAFF'," +
            " base_salary REAL NOT NULL DEFAULT 0," +
            " created_at DATETIME DEFAULT CURRENT_TIMESTAMP" +
            ");",
            "CREATE TABLE IF NOT EXISTS payroll_runs (" +
            " id TEXT PRIMARY KEY," +
            " employee_id TEXT NOT NULL REFERENCES employees(id)," +
            " period TEXT NOT NULL," +
            " gross REAL NOT NULL," +
            " deductions REAL NOT NULL DEFAULT 0," +
            " net REAL NOT NULL," +
            " notes TEXT," +
            " created_at DATETIME DEFAULT CURRENT_TIMESTAMP" +
            ");",
            "CREATE TABLE IF NOT EXISTS documents (" +
            " id TEXT PRIMARY KEY," +
            " doc_code TEXT UNIQUE NOT NULL," +
            " title TEXT NOT NULL," +
            " doc_type TEXT NOT NULL CHECK (doc_type IN ('DRAWING','BOM','PO','RECEIPT','Z_REPORT','ISO','OTHER'))," +
            " entity_type TEXT," +
            " entity_id TEXT," +
            " current_version INTEGER NOT NULL DEFAULT 1," +
            " status TEXT NOT NULL DEFAULT 'DRAFT' CHECK (status IN ('DRAFT','PENDING_APPROVAL','VERIFIED','APPROVED','ARCHIVED'))," +
            " created_by TEXT NOT NULL," +
            " created_at DATETIME DEFAULT CURRENT_TIMESTAMP" +
            ");",
            "CREATE TABLE IF NOT EXISTS document_versions (" +
            " id TEXT PRIMARY KEY," +
            " document_id TEXT NOT NULL REFERENCES documents(id) ON DELETE CASCADE," +
            " version_num INTEGER NOT NULL," +
            " original_filename TEXT NOT NULL," +
            " storage_path TEXT NOT NULL," +
            " sha256 TEXT NOT NULL," +
            " mime_type TEXT," +
            " size_bytes INTEGER NOT NULL," +
            " uploaded_by TEXT NOT NULL," +
            " uploaded_at DATETIME DEFAULT CURRENT_TIMESTAMP," +
            " UNIQUE (document_id, version_num)" +
            ");",
            "CREATE TABLE IF NOT EXISTS document_audit_log (" +
            " id TEXT PRIMARY KEY," +
            " document_id TEXT NOT NULL REFERENCES documents(id) ON DELETE CASCADE," +
            " action TEXT NOT NULL CHECK (action IN ('UPLOAD','NEW_VERSION','STATUS_CHANGE','DOWNLOAD','DELETE'))," +
            " actor TEXT NOT NULL," +
            " details_json TEXT," +
            " created_at DATETIME DEFAULT CURRENT_TIMESTAMP" +
            ");"
        };

        try (Connection conn = connect(); Statement stmt = conn.createStatement()) {
            for (String ddl : schemaDdl) {
                stmt.execute(ddl);
            }
            seedChartOfAccounts(conn);
            seedSettings(conn);
            ensurePortableDirs();
        } catch (Exception e) {
            throw new RuntimeException("Failed to initialize database schema", e);
        }
    }

    private static void seedChartOfAccounts(Connection conn) throws Exception {
        String[][] accounts = {
            {"1200", "Inventory", "Asset"},
            {"1010", "Cash", "Asset"},
            {"2010", "Accounts Payable", "Liability"},
            {"4010", "Revenue", "Revenue"},
            {"5010", "COGS", "Expense"},
            {"5090", "Shrinkage", "Expense"},
            {"6010", "Salaries Expense", "Expense"},
            {"2015", "Salaries Payable", "Liability"}
        };
        for (String[] acc : accounts) {
            try (PreparedStatement ps = conn.prepareStatement(
                    "INSERT OR IGNORE INTO accounts (id, account_code, account_name, account_type) VALUES (?, ?, ?, ?)")) {
                ps.setString(1, acc[0]);
                ps.setString(2, acc[0]);
                ps.setString(3, acc[1]);
                ps.setString(4, acc[2]);
                ps.executeUpdate();
            }
        }
    }

    private static void seedSettings(Connection conn) throws Exception {
        String[][] defaults = {
            {"store_name", "I.M.S"},
            {"store_header", "Light Blue • Navy • Portable"},
            {"receipt_footer", "Thank you — please come again!"},
            {"notes_template_1", "Thank you — please come again!"},
            {"notes_template_2", "Warranty 30 days — keep receipt"},
            {"notes_template_3", "No returns without receipt"},
            {"notes_template_4", "VAT Included — fiscal receipt"}
        };
        for (String[] kv : defaults) {
            try (PreparedStatement ps = conn.prepareStatement("INSERT OR IGNORE INTO settings (key, value) VALUES (?, ?)")) {
                ps.setString(1, kv[0]); ps.setString(2, kv[1]); ps.executeUpdate();
            }
        }
    }

    public static void ensurePortableDirs() {
        File dataDir = resolveDataDir();
        if (dataDir != null) {
            new File(dataDir, "receipts").mkdirs();
            new File(dataDir, "reports").mkdirs();
            new File(dataDir, "backups").mkdirs();
            new File(dataDir, "logs").mkdirs();
        }
    }

    public static String getSetting(String key, String def) {
        try (Connection conn = connect(); PreparedStatement ps = conn.prepareStatement("SELECT value FROM settings WHERE key=?")) {
            ps.setString(1, key);
            try (ResultSet rs = ps.executeQuery()) { if (rs.next()) return rs.getString(1); }
        } catch (Exception ignored) {}
        return def;
    }

    public static void setSetting(String key, String value) {
        try (Connection conn = connect(); PreparedStatement ps = conn.prepareStatement("INSERT OR REPLACE INTO settings (key, value) VALUES (?, ?)")) {
            ps.setString(1, key); ps.setString(2, value); ps.executeUpdate();
        } catch (Exception e) { throw new RuntimeException(e); }
    }

    public static String getAccountIdByCode(Connection conn, String code) throws Exception {
        try (PreparedStatement ps = conn.prepareStatement("SELECT id FROM accounts WHERE account_code = ?")) {
            ps.setString(1, code);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return rs.getString(1);
            }
        }
        throw new RuntimeException("Account not found: " + code);
    }
}
