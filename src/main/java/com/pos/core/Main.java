package com.pos.core;

import com.pos.ui.PosDashboard;
import javax.swing.*;
import java.io.File;

public class Main {
    public static void main(String[] args) {
        try {
            com.formdev.flatlaf.FlatLightLaf.setup();
            javax.swing.UIManager.put("TitlePane.showIconBesideTitle", true);
            javax.swing.UIManager.put("Button.arc", 8);
            javax.swing.UIManager.put("Component.arc", 8);
            javax.swing.UIManager.put("TextComponent.arc", 8);
            int fontSize = 13;
            try { String fs = com.pos.core.DatabaseManager.getSetting("ui_font_size","13"); fontSize = Integer.parseInt(fs.trim()); if(fontSize<10) fontSize=10; if(fontSize>28) fontSize=28; } catch(Exception ignored) { fontSize=13; }
            java.awt.Font f = new java.awt.Font("Inter", java.awt.Font.PLAIN, fontSize);
            if (!"Inter".equals(f.getFamily())) f = new java.awt.Font("Segoe UI", java.awt.Font.PLAIN, fontSize);
            javax.swing.UIManager.put("defaultFont", f);
        } catch(Exception e){ System.out.println("FlatLaf setup failed: "+e.getMessage()); }
        // Global error handler to show null errors instead of silent crash
        Thread.setDefaultUncaughtExceptionHandler((t, e) -> {
            e.printStackTrace();
            String msg = e.toString() + "\n\n" + getStackTrace(e);
            try { JOptionPane.showMessageDialog(null, msg, "POS Error - " + e.getClass().getSimpleName(), JOptionPane.ERROR_MESSAGE); } catch (Exception ignored) {}
        });
        AppLogger.rotateIfNeeded();
        System.out.println("Starting Portable POS & Mini-ERP System...");
        System.out.println("Resolving data dir: " + DatabaseManager.resolveDataDir().getAbsolutePath());
        try {
            DatabaseManager.initializeSchema();
            File dbFile = new File(DatabaseManager.resolveDataDir(), "pos_erp.db");
            System.out.println("Database initialized at " + dbFile.getAbsolutePath() + " exists=" + dbFile.exists() + " size=" + dbFile.length());
        } catch (Exception e) {
            e.printStackTrace();
            JOptionPane.showMessageDialog(null, "DB init failed: " + e.getMessage() + "\n" + getStackTrace(e), "Startup Error", JOptionPane.ERROR_MESSAGE);
            return;
        }
        // API --api flag (e.g. IMS.exe --api or java -jar ... --api)
        boolean headless = false;
        for(String a: args) if("--headless".equals(a)) headless = true;
        boolean apiStarted = false;
        for(String a: args) if("--api".equals(a) || "--api=8080".equals(a) || a.startsWith("--api=")) {
            try{ int port=8080; if(a.startsWith("--api=")) port=Integer.parseInt(a.substring(6)); com.pos.api.ApiServer.start(port); apiStarted=true; }catch(Exception e){ e.printStackTrace(); }
        }
        if(headless){
            // Backend-only mode for the web front-end: no Swing windows/dialogs.
            System.out.println("Headless mode: API serving" + (apiStarted ? "" : " (no --api port given!)") + "; desktop UI skipped.");
            try { Thread.currentThread().join(); } catch (InterruptedException ignored) {}
            return;
        }
        if(!LicenseService.isLicensed()){
            String hwid=LicenseService.hwid();
            Object[] opts={"Enter Key","Quit"};
            String msg="This PC is NOT licensed.\nHWID: "+hwid+"\n\nContact seller with HWID to get access key.\nInternet check: "+DatabaseManager.getSetting("license_server","https://license.ims.local/api/check");
            int c=JOptionPane.showOptionDialog(null,msg,"I.M.S License Required",JOptionPane.YES_NO_OPTION,JOptionPane.WARNING_MESSAGE,null,opts,opts[0]);
            if(c==0){
                String key=JOptionPane.showInputDialog(null,"Enter access key (IMS-XXXX-XXXX-XXXX) for HWID "+hwid+":","License Activation",JOptionPane.PLAIN_MESSAGE);
                if(key!=null&&!key.isBlank()){
                    boolean ok=LicenseService.verifyLocal(key.trim())||LicenseService.verifyOnline(key.trim());
                    if(ok){ LicenseService.storeKey(key.trim()); JOptionPane.showMessageDialog(null,"Licensed. Restart app."); }
                    else JOptionPane.showMessageDialog(null,"Invalid key for this PC.","License",JOptionPane.ERROR_MESSAGE);
                }
            }
            return;
        }
        SwingUtilities.invokeLater(() -> {
            try {
                PosDashboard dashboard = new PosDashboard();
                dashboard.setVisible(true);
                System.out.println("POS GUI Dashboard launched successfully.");
            } catch (Exception e) {
                e.printStackTrace();
                JOptionPane.showMessageDialog(null, "UI failed: " + e.getMessage() + "\n" + getStackTrace(e), "UI Error", JOptionPane.ERROR_MESSAGE);
            }
        });
    }
    private static String getStackTrace(Throwable e){
        java.io.StringWriter sw=new java.io.StringWriter();
        e.printStackTrace(new java.io.PrintWriter(sw));
        String s=sw.toString();
        return s.length()>3000? s.substring(0,3000)+"...":s;
    }
}
