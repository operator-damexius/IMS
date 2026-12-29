package com.pos.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.pos.core.*;
import io.javalin.Javalin;
import io.javalin.http.Context;
import java.util.*;

public class ApiServer {
    private static Javalin app;
    private static final ObjectMapper MAPPER = new ObjectMapper();

    public static void start(int port) {
        if (app != null) return;
        app = Javalin.create(cfg -> cfg.bundledPlugins.enableCors(cors -> cors.addRule(r -> r.anyHost())))
            .get("/api/health", ctx -> ctx.json(Map.of("status","ok","version", getVersion())))
            .get("/api/products", ApiServer::getProducts)
            .post("/api/products", ApiServer::createProduct)
            .delete("/api/products/{id}", ApiServer::deleteProduct)
            .get("/api/ledger", ApiServer::getLedger)
            .get("/api/journal", ApiServer::getJournal)
            .get("/api/settings", ApiServer::getSettings)
            .post("/api/settings", ApiServer::setSettings)
            .post("/api/stock/in", ApiServer::stockIn)
            .post("/api/stock/adjust", ApiServer::adjust)
            .post("/api/sales/checkout", ApiServer::checkout)
            .post("/api/backup", ApiServer::backup)
            .get("/api/reports/z", ApiServer::zReport)
            .get("/api/auth/users", ApiServer::listUsers)
            .post("/api/auth/login", ApiServer::login)
            .get("/api/payroll/employees", ApiServer::listEmployees)
            .post("/api/payroll/employees", ApiServer::addEmployee)
            .get("/api/payroll/runs", ApiServer::listPayroll)
            .post("/api/payroll/run", ApiServer::runPayroll)
            .get("/api/docs", ApiServer::docs)
            .get("/", ctx -> ctx.result("I.M.S API - see /api/health"))
            .start(port);
        System.out.println("API started on http://localhost:" + port);
        AppLogger.info("API","Started on "+port);
    }

    public static void stop(){ if(app!=null){ app.stop(); app=null; } }

    private static String getVersion(){
        try{ var p=ApiServer.class.getResourceAsStream("/version.properties");
             if(p!=null){ var props=new Properties(); props.load(p); return props.getProperty("version","1.0.0"); }
        }catch(Exception ignored){}
        return "1.0.0";
    }

    // --- handlers ---
    private static int qLimit(Context ctx, int def){ try{ String s=ctx.queryParam("limit"); if(s!=null) return Math.min(Math.max(Integer.parseInt(s),1),500); }catch(Exception ignored){} return def; }
    private static void getProducts(Context ctx) throws Exception {
        String q = ctx.queryParam("q");
        List<Map<String,Object>> out=new ArrayList<>();
        String sql="SELECT p.id,p.sku,p.name,p.retail_price,p.avg_cost,p.category,p.reorder_level,COALESCE(SUM(sl.quantity_change),0) as stock FROM products p LEFT JOIN stock_ledger sl ON sl.product_id=p.id GROUP BY p.id";
        if(q!=null && !q.isBlank()) sql="SELECT p.id,p.sku,p.name,p.retail_price,p.avg_cost,p.category,p.reorder_level,COALESCE(SUM(sl.quantity_change),0) as stock FROM products p LEFT JOIN stock_ledger sl ON sl.product_id=p.id WHERE LOWER(p.name) LIKE ? OR LOWER(p.sku) LIKE ? GROUP BY p.id";
        try(var conn=DatabaseManager.connect(); var ps=q!=null&&!q.isBlank()?conn.prepareStatement(sql):conn.prepareStatement(sql)){
            if(q!=null&&!q.isBlank()){ String like="%"+q.toLowerCase()+"%"; ps.setString(1,like); ps.setString(2,like); }
            try(var rs=ps.executeQuery()){
                while(rs.next()){
                    Map<String,Object> m=new LinkedHashMap<>();
                    m.put("id",rs.getString("id")); m.put("sku",rs.getString("sku")); m.put("name",rs.getString("name"));
                    m.put("retail_price",rs.getDouble("retail_price")); m.put("avg_cost",rs.getDouble("avg_cost"));
                    m.put("category",rs.getString("category")); m.put("reorder_level",rs.getInt("reorder_level")); m.put("stock",rs.getDouble("stock"));
                    out.add(m);
                }
            }
        }
        ctx.json(out);
    }
    private static void createProduct(Context ctx) throws Exception {
        Map body=MAPPER.readValue(ctx.body(), Map.class);
        String id=UUID.randomUUID().toString();
        try(var conn=DatabaseManager.connect(); var ps=conn.prepareStatement("INSERT INTO products(id,sku,name,barcode,retail_price,avg_cost,category,reorder_level) VALUES(?,?,?,?,?,?,?,?)")){
            ps.setString(1,id); ps.setString(2,(String)body.get("sku")); ps.setString(3,(String)body.get("name"));
            ps.setString(4,(String)body.getOrDefault("barcode",(String)body.get("sku")));
            ps.setDouble(5,((Number)body.get("retail_price")).doubleValue());
            ps.setDouble(6,body.get("avg_cost")!=null?((Number)body.get("avg_cost")).doubleValue():0);
            ps.setString(7,(String)body.getOrDefault("category","General"));
            ps.setInt(8,body.get("reorder_level")!=null?((Number)body.get("reorder_level")).intValue():5);
            ps.executeUpdate();
        }
        ctx.status(201).json(Map.of("id",id));
    }
    private static void deleteProduct(Context ctx) throws Exception {
        String id=ctx.pathParam("id");
        try(var conn=DatabaseManager.connect(); var ps=conn.prepareStatement("DELETE FROM products WHERE id=?")){ ps.setString(1,id); ps.executeUpdate(); }
        ctx.json(Map.of("deleted",id));
    }
    private static void getLedger(Context ctx) throws Exception {
        List<Map<String,Object>> out=new ArrayList<>();
        try(var conn=DatabaseManager.connect(); var st=conn.createStatement(); var rs=st.executeQuery("SELECT sl.created_at,p.sku,p.name,sl.quantity_change,sl.unit_cost,sl.movement_type,sl.reference_id,sl.notes FROM stock_ledger sl JOIN products p ON p.id=sl.product_id ORDER BY sl.created_at DESC LIMIT 200")){
            while(rs.next()){ Map<String,Object> m=new LinkedHashMap<>(); m.put("created_at",rs.getString(1)); m.put("sku",rs.getString(2)); m.put("product",rs.getString(3)); m.put("change",rs.getDouble(4)); m.put("unit_cost",rs.getDouble(5)); m.put("type",rs.getString(6)); m.put("ref",rs.getString(7)); m.put("notes",rs.getString(8)); out.add(m); }
        }
        ctx.json(out);
    }
    private static void getJournal(Context ctx) throws Exception {
        List<Map<String,Object>> out=new ArrayList<>();
        try(var conn=DatabaseManager.connect(); var st=conn.createStatement(); var rs=st.executeQuery("SELECT je.posted_at,je.reference_no,je.narration,a.account_code||' '||a.account_name, jl.debit,jl.credit FROM journal_entries je JOIN journal_lines jl ON jl.journal_entry_id=je.id JOIN accounts a ON a.id=jl.account_id ORDER BY je.posted_at DESC LIMIT 300")){
            while(rs.next()){ Map<String,Object> m=new LinkedHashMap<>(); m.put("posted_at",rs.getString(1)); m.put("ref",rs.getString(2)); m.put("narration",rs.getString(3)); m.put("account",rs.getString(4)); m.put("debit",rs.getDouble(5)); m.put("credit",rs.getDouble(6)); out.add(m); }
        }
        ctx.json(out);
    }
    private static void getSettings(Context ctx){ Map<String,String> m=new LinkedHashMap<>(); m.put("store_name",DatabaseManager.getSetting("store_name","I.M.S")); m.put("store_header",DatabaseManager.getSetting("store_header","")); m.put("receipt_footer",DatabaseManager.getSetting("receipt_footer","")); m.put("currency_symbol",DatabaseManager.getSetting("currency_symbol","$")); m.put("currency_position",DatabaseManager.getSetting("currency_position","before")); m.put("ui_font_size",DatabaseManager.getSetting("ui_font_size","13")); ctx.json(m); }
    private static void setSettings(Context ctx) throws Exception { Map body=MAPPER.readValue(ctx.body(), Map.class); body.forEach((k,v)-> DatabaseManager.setSetting(k.toString(), v.toString())); ctx.json(Map.of("saved",true)); }
    private static void stockIn(Context ctx) throws Exception { Map b=MAPPER.readValue(ctx.body(), Map.class); StockService.stockIn((String)b.get("product_id"), ((Number)b.get("qty")).doubleValue(), ((Number)b.get("unit_cost")).doubleValue(), (String)b.getOrDefault("ref","API")); ctx.json(Map.of("ok",true)); }
    private static void adjust(Context ctx) throws Exception { Map b=MAPPER.readValue(ctx.body(), Map.class); StockService.adjustmentLoss((String)b.get("product_id"), ((Number)b.get("qty")).doubleValue(), (String)b.getOrDefault("notes","API adjust")); ctx.json(Map.of("ok",true)); }
    private static void checkout(Context ctx) throws Exception {
        Map body=MAPPER.readValue(ctx.body(), Map.class);
        List<Map> items=(List<Map>)body.get("items");
        List<SalesService.CartItem> cart=new ArrayList<>();
        for(Map it: items) cart.add(new SalesService.CartItem((String)it.get("product_id"), ((Number)it.get("qty")).doubleValue(), ((Number)it.get("unit_price")).doubleValue(), ((Number)it.getOrDefault("cost",0)).doubleValue(),0));
        double discount=body.get("discount")!=null?((Number)body.get("discount")).doubleValue():0;
        double tax=body.get("tax")!=null?((Number)body.get("tax")).doubleValue():0;
        String payment=(String)body.getOrDefault("payment","CASH");
        String notes=(String)body.getOrDefault("notes","");
        String userId=(String)body.getOrDefault("user_id","api");
        String receiptNo=SalesService.checkout(cart, payment, userId, discount, tax);
        double total=cart.stream().mapToDouble(ci->ci.quantity*ci.unitPrice).sum() + tax - discount;
        ctx.json(Map.of("receipt_no", receiptNo, "total", total));
    }
    private static void backup(Context ctx) throws Exception { var f=BackupService.backupDb(); ctx.json(Map.of("file",f.getAbsolutePath())); }
    private static void zReport(Context ctx) throws Exception { var f=ZReportService.generateZReport(); ctx.json(Map.of("file",f.getAbsolutePath())); }
    private static void listUsers(Context ctx) throws Exception { var users=AuthService.listUsers(); List<Map> out=new ArrayList<>(); for(var u:users) out.add(Map.of("id",u.id,"username",u.username,"role",u.role)); ctx.json(out); }
    private static void login(Context ctx) throws Exception { Map b=MAPPER.readValue(ctx.body(), Map.class); var u=AuthService.login((String)b.get("username"), (String)b.get("password")); if(u==null){ ctx.status(401).json(Map.of("error","invalid credentials")); return; } ctx.json(Map.of("id",u.id,"username",u.username,"role",u.role)); }
    private static void listEmployees(Context ctx) throws Exception { List<Map<String,Object>> out=new ArrayList<>(); try(var c=DatabaseManager.connect(); var st=c.createStatement(); var rs=st.executeQuery("SELECT id,name,role,base_salary FROM employees ORDER BY name")){ while(rs.next()){ Map<String,Object> m=new LinkedHashMap<>(); m.put("id",rs.getString(1)); m.put("name",rs.getString(2)); m.put("role",rs.getString(3)); m.put("base_salary",rs.getDouble(4)); out.add(m); } } ctx.json(out); }
    private static void addEmployee(Context ctx) throws Exception { Map b=MAPPER.readValue(ctx.body(), Map.class); String id=UUID.randomUUID().toString(); try(var c=DatabaseManager.connect(); var ps=c.prepareStatement("INSERT INTO employees(id,name,role,base_salary) VALUES(?,?,?,?)")){ ps.setString(1,id); ps.setString(2,(String)b.get("name")); ps.setString(3,(String)b.getOrDefault("role","STAFF")); ps.setDouble(4,((Number)b.getOrDefault("base_salary",0)).doubleValue()); ps.executeUpdate(); } ctx.status(201).json(Map.of("id",id)); }
    private static void listPayroll(Context ctx) throws Exception { int limit=200; try{ limit=Integer.parseInt(ctx.queryParam("limit")!=null?ctx.queryParam("limit"):"200"); }catch(Exception ignored){} List<Map<String,Object>> out=new ArrayList<>(); try(var c=DatabaseManager.connect(); var st=c.createStatement(); var rs=st.executeQuery("SELECT pr.id,e.name,pr.period,pr.gross,pr.deductions,pr.net,pr.notes FROM payroll_runs pr JOIN employees e ON e.id=pr.employee_id ORDER BY pr.created_at DESC LIMIT "+Math.min(limit,500))){ while(rs.next()){ Map<String,Object> m=new LinkedHashMap<>(); m.put("id",rs.getString(1)); m.put("employee",rs.getString(2)); m.put("period",rs.getString(3)); m.put("gross",rs.getDouble(4)); m.put("deductions",rs.getDouble(5)); m.put("net",rs.getDouble(6)); m.put("notes",rs.getString(7)); out.add(m); } } ctx.json(out); }
    private static void runPayroll(Context ctx) throws Exception { Map b=MAPPER.readValue(ctx.body(), Map.class); String id=PayrollService.runPayroll((String)b.get("employee_id"), (String)b.get("period"), ((Number)b.get("gross")).doubleValue(), b.get("deductions")!=null?((Number)b.get("deductions")).doubleValue():0, (String)b.getOrDefault("notes","API payroll")); ctx.status(201).json(Map.of("id",id)); }
    private static void docs(Context ctx){ ctx.json(Map.of("endpoints", List.of("GET /api/health","GET /api/products?q=&limit=","POST /api/products","DELETE /api/products/{id}","GET /api/ledger?limit=","GET /api/journal?limit=","GET/POST /api/settings","POST /api/stock/in","POST /api/stock/adjust","POST /api/sales/checkout","POST /api/backup","GET /api/reports/z","GET /api/auth/users","POST /api/auth/login","GET/POST /api/payroll/employees","GET /api/payroll/runs?limit=","POST /api/payroll/run","GET /api/docs"))); }
}
