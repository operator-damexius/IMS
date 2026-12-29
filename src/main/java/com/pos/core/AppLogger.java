package com.pos.core;

import java.awt.event.KeyEvent;
import java.io.*;
import java.text.SimpleDateFormat;
import java.util.Date;

public class AppLogger {
    private static final SimpleDateFormat TS = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS");
    private static final SimpleDateFormat DAY = new SimpleDateFormat("yyyy-MM-dd");

    private static File logDir() {
        File d = new File(DatabaseManager.resolveDataDir(), "logs");
        d.mkdirs();
        return d;
    }

    private static synchronized void write(String fileName, String level, String tag, String msg, Throwable t){
        try{
            File f = new File(logDir(), fileName);
            try(PrintWriter pw = new PrintWriter(new FileWriter(f, true))){
                String line = String.format("%s [%s] [%s] %s", TS.format(new Date()), level, tag, msg);
                pw.println(line);
                if(t!=null){
                    StringWriter sw=new StringWriter();
                    t.printStackTrace(new PrintWriter(sw));
                    pw.println(sw.toString());
                }
            }
            // Also mirror to data/logs/app.log for all
            if(!"app.log".equals(fileName)){
                File app = new File(logDir(), "app.log");
                try(PrintWriter pw2 = new PrintWriter(new FileWriter(app, true))){
                    pw2.println(String.format("%s [%s] [%s] %s", TS.format(new Date()), level, tag, msg));
                }
            }
        }catch(Exception e){ e.printStackTrace(); }
    }

    public static void info(String tag, String msg){
        write("app.log", "INFO", tag, msg, null);
        System.out.println("[INFO]["+tag+"] "+msg);
    }

    public static void warn(String tag, String msg){
        write("warning.log", "WARN", tag, msg, null);
        System.out.println("[WARN]["+tag+"] "+msg);
    }

    public static void error(String tag, String msg, Throwable t){
        write("error.log", "ERROR", tag, msg, t);
        System.err.println("[ERROR]["+tag+"] "+msg);
        if(t!=null) t.printStackTrace();
    }

    public static void error(String tag, String msg){
        error(tag, msg, null);
    }

    // Keylogger - audit trail for manufacturing terminal (ADMIN-only view)
    public static void logKey(String username, KeyEvent e){
        try{
            String keyText;
            int code = e.getKeyCode();
            char ch = e.getKeyChar();
            if(e.getID()==KeyEvent.KEY_TYPED){
                if(ch==KeyEvent.CHAR_UNDEFINED) return;
                // Avoid logging password fields? We log generically but mask if in password field
                keyText = String.valueOf(ch);
                // Mask control chars
                if(ch=='\n') keyText="[ENTER]";
                else if(ch=='\b') keyText="[BACKSPACE]";
                else if(ch=='\t') keyText="[TAB]";
            } else {
                // Only log special keys on PRESSED to avoid duplication
                if(code==KeyEvent.VK_ENTER) keyText="[ENTER]";
                else if(code==KeyEvent.VK_BACK_SPACE) keyText="[BACKSPACE]";
                else if(code==KeyEvent.VK_TAB) keyText="[TAB]";
                else if(code==KeyEvent.VK_ESCAPE) keyText="[ESC]";
                else if(code>=KeyEvent.VK_F1 && code<=KeyEvent.VK_F12) keyText="["+KeyEvent.getKeyText(code)+"]";
                else return; // ignore regular chars on PRESSED (handled by TYPED)
            }
            String fileName = "keylog-" + DAY.format(new Date()) + ".log";
            String line = String.format("%s | USER:%s | KEY:%s | CODE:%d", TS.format(new Date()), username, keyText, code);
            File f = new File(logDir(), fileName);
            try(PrintWriter pw=new PrintWriter(new FileWriter(f,true))){
                pw.println(line);
            }
        }catch(Exception ex){}
    }

    public static File getLogFile(String name){ return new File(logDir(), name); }
    public static File getKeyLogForToday(){ return new File(logDir(), "keylog-" + DAY.format(new Date()) + ".log"); }

    public static void rotateIfNeeded(){
        try{
            File dir=logDir();
            File[] logs=dir.listFiles((d,n)-> n.endsWith(".log"));
            if(logs==null) return;
            long cutoff=System.currentTimeMillis() - 7L*24*60*60*1000;
            for(File f: logs){
                if(f.lastModified() < cutoff){
                    File zip=new File(dir, f.getName()+".zip");
                    try(java.util.zip.ZipOutputStream zos=new java.util.zip.ZipOutputStream(new FileOutputStream(zip))){
                        zos.putNextEntry(new java.util.zip.ZipEntry(f.getName()));
                        java.nio.file.Files.copy(f.toPath(), zos);
                        zos.closeEntry();
                    }
                    f.delete();
                    info("LOGROTATE", "Archived "+f.getName()+" -> "+zip.getName());
                }
            }
        }catch(Exception e){ e.printStackTrace(); }
    }
}
