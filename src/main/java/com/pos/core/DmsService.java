package com.pos.core;

import java.io.*;
import java.nio.file.*;
import java.security.MessageDigest;
import java.sql.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * DMS (Document Management System) storage + metadata.
 * Binaries live under <dataDir>/dms/YYYY/MM/<uuid>.<ext>; the client-supplied
 * filename is kept only as metadata, never used as a path. Every mutation
 * writes a document_audit_log row.
 */
public class DmsService {

    public static final Set<String> DOC_TYPES = Set.of("DRAWING", "BOM", "PO", "RECEIPT", "Z_REPORT", "ISO", "OTHER");
    public static final Set<String> STATUSES = Set.of("DRAFT", "PENDING_APPROVAL", "VERIFIED", "APPROVED", "ARCHIVED");

    public static Map<String, Object> createDocument(byte[] bytes, String originalFilename, String mimeType,
            String docType, String title, String entityType, String entityId, String actor) throws Exception {
        requireDocType(docType);
        String id = UUID.randomUUID().toString();
        String docCode = "DOC-" + id.substring(0, 8).toUpperCase(Locale.ROOT);
        StoredFile stored = store(bytes, originalFilename, mimeType);
        try (Connection c = DatabaseManager.connect()) {
            c.setAutoCommit(false);
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO documents (id, doc_code, title, doc_type, entity_type, entity_id, created_by) VALUES (?,?,?,?,?,?,?)")) {
                ps.setString(1, id); ps.setString(2, docCode); ps.setString(3, title != null ? title : originalFilename);
                ps.setString(4, docType); ps.setString(5, entityType); ps.setString(6, entityId); ps.setString(7, actor);
                ps.executeUpdate();
            }
            insertVersion(c, id, 1, originalFilename, mimeType, stored, actor);
            audit(c, id, "UPLOAD", actor, null);
            c.commit();
        } catch (Exception e) {
            try { Files.deleteIfExists(stored.path); } catch (Exception ignored) {}
            throw e;
        }
        return getDocument(id);
    }

    public static Map<String, Object> addVersion(String docId, byte[] bytes, String originalFilename, String mimeType, String actor) throws Exception {
        Map<String, Object> doc = getDocument(docId);
        if (doc == null) return null;
        int next = ((Number) doc.get("current_version")).intValue() + 1;
        StoredFile stored = store(bytes, originalFilename, mimeType);
        try (Connection c = DatabaseManager.connect()) {
            c.setAutoCommit(false);
            insertVersion(c, docId, next, originalFilename, mimeType, stored, actor);
            try (PreparedStatement ps = c.prepareStatement("UPDATE documents SET current_version=? WHERE id=?")) {
                ps.setInt(1, next); ps.setString(2, docId); ps.executeUpdate();
            }
            audit(c, docId, "NEW_VERSION", actor, "{\"version\":" + next + "}");
            c.commit();
        } catch (Exception e) {
            try { Files.deleteIfExists(stored.path); } catch (Exception ignored) {}
            throw e;
        }
        return getDocument(docId);
    }

    public static List<Map<String, Object>> listDocuments(String docType, String entityType, String entityId, String status, String q) throws Exception {
        StringBuilder sql = new StringBuilder("SELECT id, doc_code, title, doc_type, entity_type, entity_id, current_version, status, created_by, created_at FROM documents WHERE 1=1");
        List<Object> params = new ArrayList<>();
        if (docType != null && !docType.isBlank()) { sql.append(" AND doc_type=?"); params.add(docType); }
        if (entityType != null && !entityType.isBlank()) { sql.append(" AND entity_type=?"); params.add(entityType); }
        if (entityId != null && !entityId.isBlank()) { sql.append(" AND entity_id=?"); params.add(entityId); }
        if (status != null && !status.isBlank()) { sql.append(" AND status=?"); params.add(status); }
        if (q != null && !q.isBlank()) { sql.append(" AND (LOWER(title) LIKE ? OR LOWER(doc_code) LIKE ?)"); params.add("%" + q.toLowerCase() + "%"); params.add("%" + q.toLowerCase() + "%"); }
        sql.append(" ORDER BY created_at DESC LIMIT 500");
        List<Map<String, Object>> out = new ArrayList<>();
        try (Connection c = DatabaseManager.connect(); PreparedStatement ps = c.prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) ps.setString(i + 1, params.get(i).toString());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) out.add(row(rs, true));
            }
        }
        return out;
    }

    public static Map<String, Object> getDocument(String id) throws Exception {
        try (Connection c = DatabaseManager.connect(); PreparedStatement ps = c.prepareStatement(
                "SELECT id, doc_code, title, doc_type, entity_type, entity_id, current_version, status, created_by, created_at FROM documents WHERE id=?")) {
            ps.setString(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return null;
                Map<String, Object> doc = row(rs, true);
                List<Map<String, Object>> versions = new ArrayList<>();
                try (PreparedStatement vp = c.prepareStatement(
                        "SELECT version_num, original_filename, sha256, mime_type, size_bytes, uploaded_by, uploaded_at FROM document_versions WHERE document_id=? ORDER BY version_num")) {
                    vp.setString(1, id);
                    try (ResultSet vr = vp.executeQuery()) {
                        while (vr.next()) {
                            Map<String, Object> v = new LinkedHashMap<>();
                            v.put("version_num", vr.getInt(1)); v.put("original_filename", vr.getString(2));
                            v.put("sha256", vr.getString(3)); v.put("mime_type", vr.getString(4));
                            v.put("size_bytes", vr.getLong(5)); v.put("uploaded_by", vr.getString(6)); v.put("uploaded_at", vr.getString(7));
                            versions.add(v);
                        }
                    }
                }
                doc.put("versions", versions);
                return doc;
            }
        }
    }

    /** Resolves the download target; logs a DOWNLOAD audit row. Returns null if doc/version missing. */
    public static Download download(String docId, Integer version, String actor) throws Exception {
        Map<String, Object> doc = getDocument(docId);
        if (doc == null) return null;
        int v = version != null ? version : ((Number) doc.get("current_version")).intValue();
        String rel = null, filename = null;
        try (Connection c = DatabaseManager.connect(); PreparedStatement ps = c.prepareStatement(
                "SELECT storage_path, original_filename FROM document_versions WHERE document_id=? AND version_num=?")) {
            ps.setString(1, docId); ps.setInt(2, v);
            try (ResultSet rs = ps.executeQuery()) { if (rs.next()) { rel = rs.getString(1); filename = rs.getString(2); } }
            if (rel != null) audit(c, docId, "DOWNLOAD", actor, "{\"version\":" + v + "}");
        }
        if (rel == null) return null;
        Path p = DatabaseManager.resolveDataDir().toPath().resolve(rel).normalize();
        if (!Files.exists(p)) return null;
        return new Download(p, filename, v);
    }

    public static Map<String, Object> setStatus(String docId, String status, String actor) throws Exception {
        if (status == null || !STATUSES.contains(status)) throw new IllegalArgumentException("Invalid status");
        try (Connection c = DatabaseManager.connect()) {
            c.setAutoCommit(false);
            try (PreparedStatement ps = c.prepareStatement("UPDATE documents SET status=? WHERE id=?")) {
                ps.setString(1, status); ps.setString(2, docId);
                if (ps.executeUpdate() == 0) { c.rollback(); return null; }
            }
            audit(c, docId, "STATUS_CHANGE", actor, "{\"status\":\"" + status + "\"}");
            c.commit();
        }
        return getDocument(docId);
    }

    // --- internals ---

    private record StoredFile(Path path, String relPath, String sha256, long size) {}
    public record Download(Path path, String filename, int version) {}

    private static StoredFile store(byte[] bytes, String originalFilename, String mimeType) throws Exception {
        String ext = "";
        if (originalFilename != null) {
            int dot = originalFilename.lastIndexOf('.');
            if (dot >= 0 && dot < originalFilename.length() - 1) ext = originalFilename.substring(dot + 1).toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
            if (ext.length() > 10) ext = "";
        }
        LocalDateTime now = LocalDateTime.now();
        Path dir = DatabaseManager.resolveDataDir().toPath().resolve("dms")
                .resolve(String.valueOf(now.getYear())).resolve(String.format("%02d", now.getMonthValue()));
        Files.createDirectories(dir);
        String name = UUID.randomUUID() + (ext.isEmpty() ? "" : "." + ext);
        Path target = dir.resolve(name);
        Files.write(target, bytes);
        String sha = sha256(bytes);
        String rel = "dms/" + now.getYear() + "/" + String.format("%02d", now.getMonthValue()) + "/" + name;
        return new StoredFile(target, rel, sha, bytes.length);
    }

    private static void insertVersion(Connection c, String docId, int version, String originalFilename, String mimeType, StoredFile s, String actor) throws Exception {
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT INTO document_versions (id, document_id, version_num, original_filename, storage_path, sha256, mime_type, size_bytes, uploaded_by) VALUES (?,?,?,?,?,?,?,?,?)")) {
            ps.setString(1, UUID.randomUUID().toString()); ps.setString(2, docId); ps.setInt(3, version);
            ps.setString(4, originalFilename); ps.setString(5, s.relPath); ps.setString(6, s.sha256);
            ps.setString(7, mimeType); ps.setLong(8, s.size); ps.setString(9, actor);
            ps.executeUpdate();
        }
    }

    private static void audit(Connection c, String docId, String action, String actor, String details) throws Exception {
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT INTO document_audit_log (id, document_id, action, actor, details_json) VALUES (?,?,?,?,?)")) {
            ps.setString(1, UUID.randomUUID().toString()); ps.setString(2, docId);
            ps.setString(3, action); ps.setString(4, actor); ps.setString(5, details);
            ps.executeUpdate();
        }
    }

    private static Map<String, Object> row(ResultSet rs, boolean full) throws Exception {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", rs.getString("id")); m.put("doc_code", rs.getString("doc_code")); m.put("title", rs.getString("title"));
        m.put("doc_type", rs.getString("doc_type")); m.put("entity_type", rs.getString("entity_type")); m.put("entity_id", rs.getString("entity_id"));
        m.put("current_version", rs.getInt("current_version")); m.put("status", rs.getString("status"));
        m.put("created_by", rs.getString("created_by")); m.put("created_at", rs.getString("created_at"));
        return m;
    }

    private static void requireDocType(String docType) {
        if (docType == null || !DOC_TYPES.contains(docType)) throw new IllegalArgumentException("Invalid doc_type");
    }

    private static String sha256(byte[] bytes) throws Exception {
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(bytes);
        StringBuilder sb = new StringBuilder();
        for (byte b : digest) sb.append(String.format("%02x", b));
        return sb.toString();
    }
}
