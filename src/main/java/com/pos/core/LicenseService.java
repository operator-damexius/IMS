package com.pos.core;
import javax.crypto.Mac; import javax.crypto.spec.SecretKeySpec;
import java.net.*; import java.nio.file.*; import java.util.*;
public class LicenseService {
    private static final String SECRET = "IMS-2026-LICENSE-SECRET";
    private static String licenseServer = "https://license.ims.local/api/check";
    static { try{ String s=DatabaseManager.getSetting("license_server", licenseServer); if(s!=null&&!s.isBlank()) licenseServer=s; }catch(Exception ignored){} }
    public static String hwid(){
        try{
            String base = System.getProperty("user.name","")+"|"+System.getProperty("os.name","")+InetAddress.getLocalHost().getHostName();
            Enumeration<NetworkInterface> nis=NetworkInterface.getNetworkInterfaces();
            while(nis.hasMoreElements()){ byte[] mac=nis.nextElement().getHardwareAddress(); if(mac!=null&&mac.length==6){ StringBuilder sb=new StringBuilder(); for(byte b:mac) sb.append(String.format("%02X",b)); return sha(sb+"|"+base).substring(0,16); } }
            return sha(base).substring(0,16);
        }catch(Exception e){ return "UNKNOWN-HWID"; }
    }
    private static String sha(String s) throws Exception { var md=java.security.MessageDigest.getInstance("SHA-256"); byte[] h=md.digest(s.getBytes()); StringBuilder sb=new StringBuilder(); for(byte b:h) sb.append(String.format("%02x",b)); return sb.toString(); }
    private static String hmac(String data) throws Exception { Mac m=Mac.getInstance("HmacSHA256"); m.init(new SecretKeySpec(SECRET.getBytes(),"HmacSHA256")); byte[] h=m.doFinal(data.getBytes()); StringBuilder sb=new StringBuilder(); for(byte b:h) sb.append(String.format("%02X",b)); return sb.toString(); }
    // Key format: IMS-XXXX-XXXX-XXXX (derived one-way from HWID, cannot reverse)
    public static String generate(String hwid) throws Exception { String h=hmac(hwid).replace("-",""); return "IMS-"+h.substring(0,4)+"-"+h.substring(4,8)+"-"+h.substring(8,12); }
    public static boolean verifyLocal(String key){
        try{ return generate(hwid()).equalsIgnoreCase(key.trim()); }catch(Exception e){ return false; }
    }
    public static boolean verifyOnline(String key){
        try{
            String url = licenseServer+"?hwid="+URLEncoder.encode(hwid(),"UTF-8")+"&key="+URLEncoder.encode(key,"UTF-8");
            HttpURLConnection c=(HttpURLConnection)new URI(url).toURL().openConnection(); c.setConnectTimeout(4000); c.setReadTimeout(4000);
            if(c.getResponseCode()!=200) return false;
            String body=new String(c.getInputStream().readAllBytes()); return body.contains("\"licensed\":true")||body.contains("licensed");
        }catch(Exception e){ return false; }
    }
    public static String storedKey(){ try{ return DatabaseManager.getSetting("license_key",""); }catch(Exception e){ return ""; } }
    public static void storeKey(String k){ DatabaseManager.setSetting("license_key", k.trim()); }
    public static boolean isLicensed(){ String k=storedKey(); if(k==null||k.isBlank()) return false; if(verifyLocal(k)) return true; return verifyOnline(k); }
}
