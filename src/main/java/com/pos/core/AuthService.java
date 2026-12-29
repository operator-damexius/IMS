package com.pos.core;

import java.sql.*;
import java.util.*;
import org.mindrot.jbcrypt.BCrypt;

public class AuthService {
    public static class User {
        public String id, username, role;
        public User(String id, String u, String r){ this.id=id; username=u; role=r; }
    }
    private static String hash(String pwd){ return BCrypt.hashpw(pwd, BCrypt.gensalt(10)); }
    private static boolean check(String plain, String hashed){
        try{
            if(hashed != null && hashed.startsWith("$2a$")) return BCrypt.checkpw(plain, hashed);
            return plain.equals(hashed); // legacy plain migration
        }catch(Exception e){ return false; }
    }
    private static void migrateIfPlain(String userId, String plain, String stored) throws Exception {
        if(stored != null && !stored.startsWith("$2a$") && plain.equals(stored)){
            try(Connection c=DatabaseManager.connect(); PreparedStatement ps=c.prepareStatement("UPDATE users SET password=? WHERE id=?")){
                ps.setString(1, hash(plain)); ps.setString(2, userId); ps.executeUpdate();
            }
        }
    }
    public static User login(String username, String password) throws Exception {
        try (Connection c=DatabaseManager.connect(); PreparedStatement ps=c.prepareStatement("SELECT id, username, password, role FROM users WHERE username=?")) {
            ps.setString(1, username);
            try(ResultSet rs=ps.executeQuery()){
                if(rs.next()){
                    String id=rs.getString(1); String stored=rs.getString(3); String role=rs.getString(4);
                    if(check(password, stored)){
                        migrateIfPlain(id, password, stored);
                        return new User(id, rs.getString(2), role);
                    }
                }
            }
        }
        return null;
    }
    public static void log(String userId, String action, String details) throws Exception {
        try(Connection c=DatabaseManager.connect(); PreparedStatement ps=c.prepareStatement("INSERT INTO shift_log (id, user_id, action, details) VALUES (?,?,?,?)")){
            ps.setString(1, UUID.randomUUID().toString()); ps.setString(2, userId); ps.setString(3, action); ps.setString(4, details); ps.executeUpdate();
        }
    }
    public static List<User> listUsers() throws Exception {
        List<User> list=new ArrayList<>();
        try(Connection c=DatabaseManager.connect(); Statement st=c.createStatement(); ResultSet rs=st.executeQuery("SELECT id, username, role FROM users ORDER BY username")){
            while(rs.next()) list.add(new User(rs.getString(1), rs.getString(2), rs.getString(3)));
        }
        return list;
    }
    public static void createUser(String username, String password, String role) throws Exception {
        if(username==null||username.trim().isEmpty()||password==null||password.isEmpty()) throw new RuntimeException("Username/password required");
        if(password.length()<4) throw new RuntimeException("Password >=4 chars");
        if(!"ADMIN".equals(role) && !"OPERATOR".equals(role)) role="OPERATOR";
        try(Connection c=DatabaseManager.connect(); PreparedStatement ps=c.prepareStatement("INSERT INTO users (id, username, password, role) VALUES (?,?,?,?)")){
            ps.setString(1, UUID.randomUUID().toString()); ps.setString(2, username.trim()); ps.setString(3, hash(password)); ps.setString(4, role); ps.executeUpdate();
        }
    }
    public static void updatePassword(String userId, String newPassword) throws Exception {
        if(newPassword==null||newPassword.isEmpty()) throw new RuntimeException("Password cannot be empty");
        if(newPassword.length()<4) throw new RuntimeException("Password must be >=4 chars");
        try(Connection c=DatabaseManager.connect(); PreparedStatement ps=c.prepareStatement("UPDATE users SET password=? WHERE id=?")){
            ps.setString(1, hash(newPassword)); ps.setString(2, userId); if(ps.executeUpdate()==0) throw new RuntimeException("User not found");
        }
    }
    public static void updateUser(String userId, String newUsername, String newRole) throws Exception {
        if(newUsername==null||newUsername.trim().isEmpty()) throw new RuntimeException("Username required");
        if(!"ADMIN".equals(newRole) && !"OPERATOR".equals(newRole)) throw new RuntimeException("Role must be ADMIN or OPERATOR");
        try(Connection c=DatabaseManager.connect(); PreparedStatement ps=c.prepareStatement("UPDATE users SET username=?, role=? WHERE id=?")){
            ps.setString(1, newUsername.trim()); ps.setString(2, newRole); ps.setString(3, userId); ps.executeUpdate();
        }
    }
    public static void deleteUser(String userId, String currentUserId) throws Exception {
        if(userId.equals(currentUserId)) throw new RuntimeException("Cannot delete yourself");
        try(Connection c=DatabaseManager.connect(); PreparedStatement ps=c.prepareStatement("DELETE FROM users WHERE id=?")){
            ps.setString(1, userId); ps.executeUpdate();
        }
    }
    public static boolean verifyPassword(String userId, String password) throws Exception {
        try(Connection c=DatabaseManager.connect(); PreparedStatement ps=c.prepareStatement("SELECT password FROM users WHERE id=?")){
            ps.setString(1, userId); try(ResultSet rs=ps.executeQuery()){ if(rs.next()) return check(password, rs.getString(1)); }
        }
        return false;
    }
}
