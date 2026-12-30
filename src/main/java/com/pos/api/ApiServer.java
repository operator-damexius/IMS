package com.pos.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.pos.core.*;
import io.javalin.Javalin;
import io.javalin.http.Context;
import java.io.File;
import java.sql.*;
import java.util.*;

public class ApiServer {
    private static Javalin app;
    private static final ObjectMapper MAPPER = new ObjectMapper();

    // Login tokens persist in the DB (auth_tokens table): a backend restart no longer signs everyone out.
    private static String bearerToken(Context ctx){
        String h=ctx.header("Authorization");
        return (h!=null && h.startsWith("Bearer ")) ? h.substring(7).trim() : null;
    }
    private static void ensureTokenTable() throws Exception {
        try(var c=DatabaseManager.connect(); var st=c.createStatement()){
            st.execute("CREATE TABLE IF NOT EXISTS auth_tokens (token TEXT PRIMARY KEY, username TEXT NOT NULL, created_at DATETIME DEFAULT CURRENT_TIMESTAMP)");
        }
    }
    private static String tokenUser(String tok){
        if(tok==null) return null;
        try(var c=DatabaseManager.connect(); var ps=c.prepareStatement("SELECT username FROM auth_tokens WHERE token=?")){
            ps.setString(1,tok);
            try(var rs=ps.executeQuery()){ if(rs.next()) return rs.getString(1); }
        }catch(Exception ignored){}
        return null;
    }
    public static void start(int port) {
        if (app != null) return;
        app = Javalin.create(cfg -> cfg.bundledPlugins.enableCors(cors -> cors.addRule(r -> r.anyHost())))
            .before("/api/*", ctx -> {
                String p=ctx.path();
                if("OPTIONS".equals(ctx.method().name())) return; // CORS preflight must pass (handled by CORS plugin)
                if(p.equals("/api/health") || p.equals("/api/auth/login") || p.equals("/api/docs")) return;
                String tok=bearerToken(ctx);
                if(tok==null || tokenUser(tok)==null){
                    ctx.status(401).json(Map.of("error","unauthorized — sign in required"));
                    ctx.skipRemainingHandlers();
                }
            })
            .get("/api/health", ctx -> ctx.json(Map.of("status","ok","version", getVersion())))
            .get("/api/products", ApiServer::getProducts)
            .post("/api/products", ApiServer::createProduct)
            .put("/api/products/{id}", ApiServer::updateProduct)
            .delete("/api/products/{id}", ApiServer::deleteProduct)
            .get("/api/clients", ApiServer::listClients)
            .post("/api/clients", ApiServer::addClient)
            .get("/api/invoices", ApiServer::listInvoices)
            .post("/api/invoices", ApiServer::addInvoice)
            .get("/api/expenses", ApiServer::listExpenses)
            .post("/api/expenses", ApiServer::addExpense)
            .get("/api/ledger", ApiServer::getLedger)
            .get("/api/journal", ApiServer::getJournal)
            .get("/api/settings", ApiServer::getSettings)
            .post("/api/settings", ApiServer::setSettings)
            .post("/api/stock/in", ApiServer::stockIn)
            .post("/api/stock/adjust", ApiServer::adjust)
            .post("/api/sales/checkout", ApiServer::checkout)
            .post("/api/backup", ApiServer::backup)
            .get("/api/reports/z", ApiServer::zReport)
            .post("/api/dms/documents", ApiServer::dmsCreate)
            .get("/api/dms/documents", ApiServer::dmsList)
            .get("/api/dms/documents/{id}", ApiServer::dmsGet)
            .post("/api/dms/documents/{id}/versions", ApiServer::dmsAddVersion)
            .get("/api/dms/documents/{id}/download", ApiServer::dmsDownload)
            .patch("/api/dms/documents/{id}/status", ApiServer::dmsSetStatus)
            .get("/api/auth/users", ApiServer::listUsers)
            .post("/api/auth/login", ApiServer::login)
            .post("/api/auth/logout", ApiServer::logout)
            .get("/api/auth/me", ApiServer::me)
            .get("/api/payroll/employees", ApiServer::listEmployees)
            .post("/api/payroll/employees", ApiServer::addEmployee)
            .get("/api/payroll/runs", ApiServer::listPayroll)
            .post("/api/payroll/run", ApiServer::runPayroll)
            .get("/api/system/status", ApiServer::systemStatus)
            .get("/api/system/history", ApiServer::systemHistory)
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
    private static boolean bad(Context ctx, String msg){ ctx.status(400).json(Map.of("error",msg)); return true; }
    private static String strOrNull(Map b, String k){ Object v=b.get(k); return v==null?null:v.toString(); }
    private static Double numOrNull(Map b, String k){ Object v=b.get(k); return v instanceof Number?((Number)v).doubleValue():null; }
    private static boolean rowExists(String sql, String id) throws Exception { try(var c=DatabaseManager.connect(); var ps=c.prepareStatement(sql)){ ps.setString(1,id); try(var rs=ps.executeQuery()){ return rs.next(); } } }
    private static double productAvgCost(String pid) { try(var c=DatabaseManager.connect(); var ps=c.prepareStatement("SELECT avg_cost FROM products WHERE id=?")){ ps.setString(1,pid); try(var rs=ps.executeQuery()){ if(rs.next()) return rs.getDouble(1); } } catch(Exception ignored){} return 0; }
    private static String productName(String pid) { try(var c=DatabaseManager.connect(); var ps=c.prepareStatement("SELECT name FROM products WHERE id=?")){ ps.setString(1,pid); try(var rs=ps.executeQuery()){ if(rs.next()) return rs.getString(1); } } catch(Exception ignored){} return pid; }
    private static String resolveUsername(String id) { try(var c=DatabaseManager.connect(); var ps=c.prepareStatement("SELECT username FROM users WHERE id=?")){ ps.setString(1,id); try(var rs=ps.executeQuery()){ if(rs.next()) return rs.getString(1); } } catch(Exception ignored){} return id; }
    private static void getProducts(Context ctx) throws Exception {
        String q = ctx.queryParam("q");
        List<Map<String,Object>> out=new ArrayList<>();
        String sql="SELECT p.id,p.sku,p.barcode,p.name,p.retail_price,p.avg_cost,p.category,p.reorder_level,COALESCE(SUM(sl.quantity_change),0) as stock FROM products p LEFT JOIN stock_ledger sl ON sl.product_id=p.id GROUP BY p.id LIMIT "+qLimit(ctx,200);
        if(q!=null && !q.isBlank()) sql="SELECT p.id,p.sku,p.barcode,p.name,p.retail_price,p.avg_cost,p.category,p.reorder_level,COALESCE(SUM(sl.quantity_change),0) as stock FROM products p LEFT JOIN stock_ledger sl ON sl.product_id=p.id WHERE LOWER(p.name) LIKE ? OR LOWER(p.sku) LIKE ? OR LOWER(p.barcode) LIKE ? GROUP BY p.id LIMIT "+qLimit(ctx,200);
        try(var conn=DatabaseManager.connect(); var ps=q!=null&&!q.isBlank()?conn.prepareStatement(sql):conn.prepareStatement(sql)){
            if(q!=null&&!q.isBlank()){ String like="%"+q.toLowerCase()+"%"; ps.setString(1,like); ps.setString(2,like); ps.setString(3,like); }
            try(var rs=ps.executeQuery()){
                while(rs.next()){
                    Map<String,Object> m=new LinkedHashMap<>();
                    m.put("id",rs.getString("id")); m.put("sku",rs.getString("sku")); m.put("barcode",rs.getString("barcode")); m.put("name",rs.getString("name"));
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
        if(strOrNull(body,"name")==null || strOrNull(body,"name").isBlank()){ bad(ctx,"Product name is required."); return; }
        // sku/barcode are NOT NULL + UNIQUE: auto-generate when blank, clear error on duplicate
        String sku=(String)body.get("sku");
        if(sku==null||sku.isBlank()) sku="SKU-"+(System.currentTimeMillis()%1000000);
        String barcode=(String)body.getOrDefault("barcode",sku);
        if(barcode==null||barcode.isBlank()) barcode=sku;
        try(var conn=DatabaseManager.connect(); var ps=conn.prepareStatement("INSERT INTO products(id,sku,name,barcode,retail_price,avg_cost,category,reorder_level) VALUES(?,?,?,?,?,?,?,?)")){
            ps.setString(1,id); ps.setString(2,sku); ps.setString(3,(String)body.get("name"));
            ps.setString(4,barcode);
            ps.setDouble(5,body.get("retail_price")!=null?((Number)body.get("retail_price")).doubleValue():0);
            ps.setDouble(6,body.get("avg_cost")!=null?((Number)body.get("avg_cost")).doubleValue():0);
            ps.setString(7,(String)body.getOrDefault("category","General"));
            ps.setInt(8,body.get("reorder_level")!=null?((Number)body.get("reorder_level")).intValue():5);
            ps.executeUpdate();
        }catch(Exception ex){
            String m=String.valueOf(ex.getMessage());
            if(m.contains("UNIQUE")){ ctx.status(400).json(Map.of("error","A product with this SKU or barcode already exists. Use a unique SKU/barcode, or leave blank to auto-generate.")); return; }
            throw ex;
        }
        ctx.status(201).json(Map.of("id",id));
    }
    private static void updateProduct(Context ctx) throws Exception {
        String id=ctx.pathParam("id");
        Map body=MAPPER.readValue(ctx.body(), Map.class);
        // Merge over current row so partial updates keep existing values
        Map<String,Object> cur=new LinkedHashMap<>();
        try(var c=DatabaseManager.connect(); var ps=c.prepareStatement("SELECT sku,name,barcode,retail_price,avg_cost,category,reorder_level FROM products WHERE id=?")){
            ps.setString(1,id);
            try(var rs=ps.executeQuery()){ if(rs.next()){ cur.put("sku",rs.getString(1)); cur.put("name",rs.getString(2)); cur.put("barcode",rs.getString(3)); cur.put("retail_price",rs.getDouble(4)); cur.put("avg_cost",rs.getDouble(5)); cur.put("category",rs.getString(6)); cur.put("reorder_level",rs.getInt(7)); } }
        }
        if(cur.isEmpty()){ ctx.status(404).json(Map.of("error","product not found")); return; }
        body.forEach((k,v)->{ if(v!=null) cur.put(k.toString(),v); });
        if(cur.get("name")==null || cur.get("name").toString().isBlank()){ bad(ctx,"Product name must not be blank."); return; }
        try(var conn=DatabaseManager.connect(); var ps=conn.prepareStatement("UPDATE products SET sku=?,name=?,barcode=?,retail_price=?,avg_cost=?,category=?,reorder_level=? WHERE id=?")){
            ps.setString(1,(String)cur.get("sku")); ps.setString(2,(String)cur.get("name")); ps.setString(3,(String)cur.get("barcode"));
            ps.setDouble(4,((Number)cur.get("retail_price")).doubleValue()); ps.setDouble(5,((Number)cur.get("avg_cost")).doubleValue());
            ps.setString(6,(String)cur.get("category")); ps.setInt(7,((Number)cur.get("reorder_level")).intValue()); ps.setString(8,id);
            ps.executeUpdate();
        }catch(Exception ex){
            String m=String.valueOf(ex.getMessage());
            if(m.contains("UNIQUE")){ ctx.status(400).json(Map.of("error","Another product already uses this SKU or barcode. Use unique values.")); return; }
            throw ex;
        }
        ctx.json(Map.of("updated",id));
    }
    private static void listClients(Context ctx) throws Exception { List<Map<String,Object>> out=new ArrayList<>(); try(var c=DatabaseManager.connect(); var st=c.createStatement(); var rs=st.executeQuery("SELECT id,name,phone,email,address,balance,created_at FROM clients ORDER BY name")){ while(rs.next()){ Map<String,Object> m=new LinkedHashMap<>(); m.put("id",rs.getString(1)); m.put("name",rs.getString(2)); m.put("phone",rs.getString(3)); m.put("email",rs.getString(4)); m.put("address",rs.getString(5)); m.put("balance",rs.getDouble(6)); m.put("created_at",rs.getString(7)); out.add(m); } } ctx.json(out); }
    private static void addClient(Context ctx) throws Exception { Map b=MAPPER.readValue(ctx.body(), Map.class); if(strOrNull(b,"name")==null||strOrNull(b,"name").isBlank()){ bad(ctx,"Client name is required."); return; } String id=UUID.randomUUID().toString(); try(var c=DatabaseManager.connect(); var ps=c.prepareStatement("INSERT INTO clients(id,name,phone,email,address,balance) VALUES(?,?,?,?,?,?)")){ ps.setString(1,id); ps.setString(2,(String)b.get("name")); ps.setString(3,(String)b.getOrDefault("phone","")); ps.setString(4,(String)b.getOrDefault("email","")); ps.setString(5,(String)b.getOrDefault("address","")); ps.setDouble(6,b.get("balance")!=null?((Number)b.get("balance")).doubleValue():0); ps.executeUpdate(); } ctx.status(201).json(Map.of("id",id)); }
    private static void listInvoices(Context ctx) throws Exception { List<Map<String,Object>> out=new ArrayList<>(); try(var c=DatabaseManager.connect(); var st=c.createStatement(); var rs=st.executeQuery("SELECT i.id,i.invoice_no,c.name,i.client_id,i.amount,i.due_date,i.status,i.created_at FROM invoices i LEFT JOIN clients c ON c.id=i.client_id ORDER BY i.created_at DESC LIMIT 300")){ while(rs.next()){ Map<String,Object> m=new LinkedHashMap<>(); m.put("id",rs.getString(1)); m.put("invoice_no",rs.getString(2)); m.put("client",rs.getString(3)); m.put("client_id",rs.getString(4)); m.put("amount",rs.getDouble(5)); m.put("due_date",rs.getString(6)); m.put("status",rs.getString(7)); m.put("created_at",rs.getString(8)); out.add(m); } } ctx.json(out); }
    private static void addInvoice(Context ctx) throws Exception { Map b=MAPPER.readValue(ctx.body(), Map.class); String id=UUID.randomUUID().toString(); String no=(String)b.getOrDefault("invoice_no",""); if(no==null||no.isBlank()) no="INV-"+(System.currentTimeMillis()%1000000); Double amt=numOrNull(b,"amount"); if(amt==null||amt<=0){ bad(ctx,"Invoice amount must be greater than 0."); return; } if(strOrNull(b,"client_id")==null||strOrNull(b,"client_id").isBlank()){ bad(ctx,"Client is required (client_id must not be blank)."); return; } String clientId=(String)b.getOrDefault("client_id",""); String orderId=(String)b.getOrDefault("sales_order_id",""); try(var c=DatabaseManager.connect(); var ps=c.prepareStatement("INSERT INTO invoices(id,invoice_no,client_id,sales_order_id,amount,due_date,status) VALUES(?,?,?,?,?,?,?)")){ ps.setString(1,id); ps.setString(2,no); if(clientId==null||clientId.isBlank()) ps.setNull(3,java.sql.Types.VARCHAR); else ps.setString(3,clientId); if(orderId==null||orderId.isBlank()) ps.setNull(4,java.sql.Types.VARCHAR); else ps.setString(4,orderId); ps.setDouble(5,b.get("amount")!=null?((Number)b.get("amount")).doubleValue():0); ps.setString(6,(String)b.getOrDefault("due_date","")); ps.setString(7,(String)b.getOrDefault("status","UNPAID")); ps.executeUpdate(); } ctx.status(201).json(Map.of("id",id,"invoice_no",no)); }
    private static void listExpenses(Context ctx) throws Exception { List<Map<String,Object>> out=new ArrayList<>(); try(var c=DatabaseManager.connect(); var st=c.createStatement(); var rs=st.executeQuery("SELECT id,date,category,amount,account_code,payer,notes FROM expenses ORDER BY date DESC, created_at DESC LIMIT 300")){ while(rs.next()){ Map<String,Object> m=new LinkedHashMap<>(); m.put("id",rs.getString(1)); m.put("date",rs.getString(2)); m.put("category",rs.getString(3)); m.put("amount",rs.getDouble(4)); m.put("account_code",rs.getString(5)); m.put("payer",rs.getString(6)); m.put("notes",rs.getString(7)); out.add(m); } } ctx.json(out); }
    private static void addExpense(Context ctx) throws Exception { Map b=MAPPER.readValue(ctx.body(), Map.class); if(strOrNull(b,"date")==null||strOrNull(b,"date").isBlank()){ bad(ctx,"Expense date is required."); return; } if(numOrNull(b,"amount")==null||numOrNull(b,"amount")<=0){ bad(ctx,"Expense amount must be greater than 0."); return; } String id=UUID.randomUUID().toString(); try(var c=DatabaseManager.connect(); var ps=c.prepareStatement("INSERT INTO expenses(id,date,category,amount,account_code,payer,notes) VALUES(?,?,?,?,?,?,?)")){ ps.setString(1,id); ps.setString(2,(String)b.getOrDefault("date","")); ps.setString(3,(String)b.getOrDefault("category","General")); ps.setDouble(4,b.get("amount")!=null?((Number)b.get("amount")).doubleValue():0); ps.setString(5,(String)b.getOrDefault("account_code","")); ps.setString(6,(String)b.getOrDefault("payer","")); ps.setString(7,(String)b.getOrDefault("notes","")); ps.executeUpdate(); } ctx.status(201).json(Map.of("id",id)); }
    private static void deleteProduct(Context ctx) throws Exception {
        String id=ctx.pathParam("id");
        int n;
        try(var conn=DatabaseManager.connect(); var ps=conn.prepareStatement("DELETE FROM products WHERE id=?")){ ps.setString(1,id); n=ps.executeUpdate(); }
        if(n==0){ ctx.status(404).json(Map.of("error","product not found")); return; }
        ctx.json(Map.of("deleted",id));
    }
    private static void getLedger(Context ctx) throws Exception {
        List<Map<String,Object>> out=new ArrayList<>();
        try(var conn=DatabaseManager.connect(); var st=conn.createStatement(); var rs=st.executeQuery("SELECT sl.created_at,p.sku,p.name,sl.quantity_change,sl.unit_cost,sl.movement_type,sl.reference_id,sl.notes FROM stock_ledger sl JOIN products p ON p.id=sl.product_id ORDER BY sl.created_at DESC LIMIT "+qLimit(ctx,200))){
            while(rs.next()){ Map<String,Object> m=new LinkedHashMap<>(); m.put("created_at",rs.getString(1)); m.put("sku",rs.getString(2)); m.put("product",rs.getString(3)); m.put("change",rs.getDouble(4)); m.put("unit_cost",rs.getDouble(5)); m.put("type",rs.getString(6)); m.put("ref",rs.getString(7)); m.put("notes",rs.getString(8)); out.add(m); }
        }
        ctx.json(out);
    }
    private static void getJournal(Context ctx) throws Exception {
        List<Map<String,Object>> out=new ArrayList<>();
        try(var conn=DatabaseManager.connect(); var st=conn.createStatement(); var rs=st.executeQuery("SELECT je.posted_at,je.reference_no,je.narration,a.account_code||' '||a.account_name, jl.debit,jl.credit FROM journal_entries je JOIN journal_lines jl ON jl.journal_entry_id=je.id JOIN accounts a ON a.id=jl.account_id ORDER BY je.posted_at DESC LIMIT "+qLimit(ctx,300))){
            while(rs.next()){ Map<String,Object> m=new LinkedHashMap<>(); m.put("posted_at",rs.getString(1)); m.put("ref",rs.getString(2)); m.put("narration",rs.getString(3)); m.put("account",rs.getString(4)); m.put("debit",rs.getDouble(5)); m.put("credit",rs.getDouble(6)); out.add(m); }
        }
        ctx.json(out);
    }
    private static void getSettings(Context ctx){ Map<String,String> m=new LinkedHashMap<>(); m.put("store_name",DatabaseManager.getSetting("store_name","I.M.S")); m.put("store_header",DatabaseManager.getSetting("store_header","")); m.put("receipt_footer",DatabaseManager.getSetting("receipt_footer","")); m.put("currency_symbol",DatabaseManager.getSetting("currency_symbol","$")); m.put("currency_position",DatabaseManager.getSetting("currency_position","before")); m.put("ui_font_size",DatabaseManager.getSetting("ui_font_size","13")); ctx.json(m); }
    private static void setSettings(Context ctx) throws Exception { Map body=MAPPER.readValue(ctx.body(), Map.class); body.forEach((k,v)->{ if(v!=null) DatabaseManager.setSetting(k.toString(), v.toString()); }); ctx.json(Map.of("saved",true)); }
    private static void stockIn(Context ctx) throws Exception { Map b=MAPPER.readValue(ctx.body(), Map.class); String pid=strOrNull(b,"product_id"); Double qty=numOrNull(b,"qty"), uc=numOrNull(b,"unit_cost"); if(pid==null||pid.isBlank()){ bad(ctx,"product_id is required."); return; } if(!rowExists("SELECT 1 FROM products WHERE id=?",pid)){ ctx.status(404).json(Map.of("error","product not found")); return; } if(qty==null||qty<=0){ bad(ctx,"qty must be greater than 0."); return; } if(uc==null||uc<0){ bad(ctx,"unit_cost is required and must be >= 0."); return; } StockService.stockIn(pid, qty, uc, (String)b.getOrDefault("ref","API")); ctx.json(Map.of("ok",true)); }
    private static void adjust(Context ctx) throws Exception { Map b=MAPPER.readValue(ctx.body(), Map.class); String pid=strOrNull(b,"product_id"); Double qty=numOrNull(b,"qty"); if(pid==null||pid.isBlank()){ bad(ctx,"product_id is required."); return; } if(!rowExists("SELECT 1 FROM products WHERE id=?",pid)){ ctx.status(404).json(Map.of("error","product not found")); return; } if(qty==null||qty<=0){ bad(ctx,"qty must be a positive loss quantity (amount lost/damaged)."); return; } StockService.adjustmentLoss(pid, qty, (String)b.getOrDefault("notes","API adjust")); ctx.json(Map.of("ok",true)); }
    private static void checkout(Context ctx) throws Exception {
        Map body=MAPPER.readValue(ctx.body(), Map.class);
        List<Map> items=(List<Map>)body.get("items");
        if(items==null || items.isEmpty()){ bad(ctx,"Cart is empty — items are required."); return; }
        List<SalesService.CartItem> cart=new ArrayList<>();
        for(Map it: items){
            String pid2=strOrNull(it,"product_id"); Double q2=numOrNull(it,"qty"), p2=numOrNull(it,"unit_price");
            if(pid2==null||pid2.isBlank()){ bad(ctx,"Each item needs a product_id."); return; }
            if(q2==null||q2<=0){ bad(ctx,"Each item qty must be greater than 0."); return; }
            if(p2==null||p2<0){ bad(ctx,"Each item needs unit_price >= 0."); return; }
            if(!rowExists("SELECT 1 FROM products WHERE id=?",pid2)){ ctx.status(404).json(Map.of("error","product not found: "+pid2)); return; }
            double cost=((Number)it.getOrDefault("cost",0)).doubleValue();
            if (cost <= 0) cost = productAvgCost(pid2);
            cart.add(new SalesService.CartItem(pid2, q2, p2, cost, 0));
        }
        double discount=body.get("discount")!=null?((Number)body.get("discount")).doubleValue():0;
        double tax=body.get("tax")!=null?((Number)body.get("tax")).doubleValue():0;
        String payment=(String)body.getOrDefault("payment","CASH");
        String notes=(String)body.getOrDefault("notes","");
        String userId=(String)body.getOrDefault("user_id","api");
        String receiptNo; try{ receiptNo=SalesService.checkout(cart, payment, userId, discount, tax); }catch(IllegalArgumentException ex){ bad(ctx, ex.getMessage()); return; }
        double subtotal=cart.stream().mapToDouble(ci->ci.quantity*ci.unitPrice).sum();
        double total=subtotal+tax-discount;
        if (notes==null) notes="";
        String cashierName=resolveUsername(userId);
        String tok=bearerToken(ctx);
        if (tok!=null){ String uname=tokenUser(tok); if(uname!=null) cashierName=uname; }
        List<String> names=new ArrayList<>();
        for(SalesService.CartItem ci: cart) names.add(productName(ci.productId));
        File pdfFile=null;
        try{ pdfFile=PdfReceiptService.generateReceiptPdf(DatabaseManager.getSetting("store_name","I.M.S"), receiptNo, cart, names, subtotal, tax, discount, total, payment, notes, cashierName); }catch(Exception ignored){}
        Map<String,Object> out=new LinkedHashMap<>();
        out.put("receipt_no", receiptNo);
        out.put("total", total);
        if(pdfFile!=null) out.put("pdf", pdfFile.getAbsolutePath());
        ctx.json(out);
    }
    private static String dmsActor(Context ctx){ String u=tokenUser(bearerToken(ctx)); return u!=null?u:"api"; }
    private static byte[] dmsFileBytes(Context ctx) throws Exception { var f=ctx.uploadedFile("file"); if(f==null) return null; try(var in=f.content()){ return in.readAllBytes(); } }
    private static void dmsCreate(Context ctx) throws Exception {
        var f=ctx.uploadedFile("file"); if(f==null){ bad(ctx,"file part is required."); return; }
        String docType=ctx.formParam("doc_type"); if(docType==null||docType.isBlank()) docType="OTHER";
        if(!DmsService.DOC_TYPES.contains(docType)){ bad(ctx,"Invalid doc_type."); return; }
        Map<String,Object> doc;
        try{ doc=DmsService.createDocument(dmsFileBytes(ctx), f.filename(), f.contentType(), docType, ctx.formParam("title"), ctx.formParam("entity_type"), ctx.formParam("entity_id"), dmsActor(ctx)); }
        catch(IllegalArgumentException ex){ bad(ctx,ex.getMessage()); return; }
        ctx.status(201).json(doc);
    }
    private static void dmsList(Context ctx) throws Exception { ctx.json(DmsService.listDocuments(ctx.queryParam("doc_type"), ctx.queryParam("entity_type"), ctx.queryParam("entity_id"), ctx.queryParam("status"), ctx.queryParam("q"))); }
    private static void dmsGet(Context ctx) throws Exception { var doc=DmsService.getDocument(ctx.pathParam("id")); if(doc==null){ ctx.status(404).json(Map.of("error","document not found")); return; } ctx.json(doc); }
    private static void dmsAddVersion(Context ctx) throws Exception {
        var f=ctx.uploadedFile("file"); if(f==null){ bad(ctx,"file part is required."); return; }
        var doc=DmsService.addVersion(ctx.pathParam("id"), dmsFileBytes(ctx), f.filename(), f.contentType(), dmsActor(ctx));
        if(doc==null){ ctx.status(404).json(Map.of("error","document not found")); return; }
        ctx.json(doc);
    }
    private static void dmsDownload(Context ctx) throws Exception {
        Integer v=null; String qp=ctx.queryParam("version"); if(qp!=null){ try{ v=Integer.parseInt(qp); }catch(Exception ignored){} }
        var dl=DmsService.download(ctx.pathParam("id"), v, dmsActor(ctx));
        if(dl==null){ ctx.status(404).json(Map.of("error","document/version not found")); return; }
        ctx.header("Content-Disposition","attachment; filename=\""+(dl.filename()!=null?dl.filename().replace("\"",""):"download")+"\"");
        ctx.result(java.nio.file.Files.newInputStream(dl.path()));
    }
    private static void dmsSetStatus(Context ctx) throws Exception {
        Map b=MAPPER.readValue(ctx.body(), Map.class); String st=strOrNull(b,"status");
        if(st==null||!DmsService.STATUSES.contains(st)){ bad(ctx,"Invalid status."); return; }
        var doc=DmsService.setStatus(ctx.pathParam("id"), st, dmsActor(ctx));
        if(doc==null){ ctx.status(404).json(Map.of("error","document not found")); return; }
        ctx.json(doc);
    }
    private static void backup(Context ctx) throws Exception { var f=BackupService.backupDb(); ctx.json(Map.of("file",f.getAbsolutePath())); }
    private static void zReport(Context ctx) throws Exception { var f=ZReportService.generateZReport(); ctx.json(Map.of("file",f.getAbsolutePath())); }
    private static void listUsers(Context ctx) throws Exception { var users=AuthService.listUsers(); List<Map> out=new ArrayList<>(); for(var u:users) out.add(Map.of("id",u.id,"username",u.username,"role",u.role)); ctx.json(out); }
    private static void login(Context ctx) throws Exception { Map b=MAPPER.readValue(ctx.body(), Map.class); var u=AuthService.login((String)b.get("username"), (String)b.get("password")); if(u==null){ ctx.status(401).json(Map.of("error","invalid credentials")); return; } ensureTokenTable(); String tok=UUID.randomUUID().toString(); try(var c=DatabaseManager.connect(); var ps=c.prepareStatement("INSERT INTO auth_tokens(token,username) VALUES(?,?)")){ ps.setString(1,tok); ps.setString(2,u.username); ps.executeUpdate(); } ctx.json(Map.of("token",tok,"id",u.id,"username",u.username,"role",u.role)); }
    private static void logout(Context ctx) throws Exception { String tok=bearerToken(ctx); if(tok!=null){ ensureTokenTable(); try(var c=DatabaseManager.connect(); var ps=c.prepareStatement("DELETE FROM auth_tokens WHERE token=?")){ ps.setString(1,tok); ps.executeUpdate(); } } ctx.json(Map.of("ok",true)); }
    private static void me(Context ctx) { String user=tokenUser(bearerToken(ctx)); if(user==null){ ctx.status(401).json(Map.of("error","unauthorized — sign in required")); return; } ctx.json(Map.of("username",user)); }
    private static void listEmployees(Context ctx) throws Exception { List<Map<String,Object>> out=new ArrayList<>(); try(var c=DatabaseManager.connect(); var st=c.createStatement(); var rs=st.executeQuery("SELECT id,name,role,base_salary FROM employees ORDER BY name")){ while(rs.next()){ Map<String,Object> m=new LinkedHashMap<>(); m.put("id",rs.getString(1)); m.put("name",rs.getString(2)); m.put("role",rs.getString(3)); m.put("base_salary",rs.getDouble(4)); out.add(m); } } ctx.json(out); }
    private static void addEmployee(Context ctx) throws Exception { Map b=MAPPER.readValue(ctx.body(), Map.class); if(strOrNull(b,"name")==null||strOrNull(b,"name").isBlank()){ bad(ctx,"Employee name is required."); return; } String id=UUID.randomUUID().toString(); try(var c=DatabaseManager.connect(); var ps=c.prepareStatement("INSERT INTO employees(id,name,role,base_salary) VALUES(?,?,?,?)")){ ps.setString(1,id); ps.setString(2,(String)b.get("name")); ps.setString(3,(String)b.getOrDefault("role","STAFF")); ps.setDouble(4,((Number)b.getOrDefault("base_salary",0)).doubleValue()); ps.executeUpdate(); } ctx.status(201).json(Map.of("id",id)); }
    private static void listPayroll(Context ctx) throws Exception { int limit=200; try{ limit=Integer.parseInt(ctx.queryParam("limit")!=null?ctx.queryParam("limit"):"200"); }catch(Exception ignored){} List<Map<String,Object>> out=new ArrayList<>(); try(var c=DatabaseManager.connect(); var st=c.createStatement(); var rs=st.executeQuery("SELECT pr.id,e.name,pr.period,pr.gross,pr.deductions,pr.net,pr.notes FROM payroll_runs pr JOIN employees e ON e.id=pr.employee_id ORDER BY pr.created_at DESC LIMIT "+Math.min(limit,500))){ while(rs.next()){ Map<String,Object> m=new LinkedHashMap<>(); m.put("id",rs.getString(1)); m.put("employee",rs.getString(2)); m.put("period",rs.getString(3)); m.put("gross",rs.getDouble(4)); m.put("deductions",rs.getDouble(5)); m.put("net",rs.getDouble(6)); m.put("notes",rs.getString(7)); out.add(m); } } ctx.json(out); }
    private static void runPayroll(Context ctx) throws Exception { Map b=MAPPER.readValue(ctx.body(), Map.class); String empId=strOrNull(b,"employee_id"); Double ded=numOrNull(b,"deductions"); if(empId==null||empId.isBlank()){ bad(ctx,"employee_id is required."); return; } if(!rowExists("SELECT 1 FROM employees WHERE id=?",empId)){ ctx.status(404).json(Map.of("error","employee not found")); return; } if(ded==null||ded<=0){ bad(ctx,"deductions must be greater than 0 (journal requires a deductions line)."); return; } if(numOrNull(b,"gross")==null||numOrNull(b,"gross")<0){ bad(ctx,"gross is required and must be >= 0."); return; } String id=PayrollService.runPayroll(empId, (String)b.get("period"), numOrNull(b,"gross"), ded, (String)b.getOrDefault("notes","API payroll")); ctx.status(201).json(Map.of("id",id)); }
    private static final java.time.Instant SERVER_STARTED = java.time.Instant.now();
    private static void systemStatus(Context ctx) throws Exception {
        Map<String,Object> counts=new LinkedHashMap<>();
        String[] tables={"products","clients","invoices","expenses","employees","users","sales_orders","stock_ledger","journal_entries","payroll_runs","auth_tokens","work_orders"};
        try(var c=DatabaseManager.connect()){
            for(String t: tables){
                try(var st=c.createStatement(); var rs=st.executeQuery("SELECT COUNT(*) FROM "+t)){ counts.put(t, rs.next()?rs.getInt(1):0); }
                catch(Exception e){ counts.put(t,-1); }
            }
        }
        java.io.File dbFile = new java.io.File(DatabaseManager.resolveDataDir(), "pos_erp.db");
        Map<String,Object> m=new LinkedHashMap<>();
        m.put("version", getVersion()); m.put("status","ok");
        m.put("uptimeSeconds", java.time.Duration.between(SERVER_STARTED, java.time.Instant.now()).getSeconds());
        m.put("startedAt", SERVER_STARTED.toString());
        m.put("javaVersion", System.getProperty("java.version"));
        m.put("os", System.getProperty("os.name") + " " + System.getProperty("os.arch"));
        m.put("dbPath", dbFile.getAbsolutePath()); m.put("dbExists", dbFile.exists()); m.put("dbSizeBytes", dbFile.exists()?dbFile.length():0);
        m.put("counts", counts);
        ctx.json(m);
    }
    private static void systemHistory(Context ctx) throws Exception {
        int limit=qLimit(ctx, 50);
        List<Map<String,Object>> out=new ArrayList<>();
        try(var c=DatabaseManager.connect(); var st=c.createStatement(); var rs=st.executeQuery("SELECT created_at,user_id,action,details FROM shift_log ORDER BY created_at DESC LIMIT "+Math.min(limit,500))){
            while(rs.next()){ Map<String,Object> m=new LinkedHashMap<>(); m.put("created_at",rs.getString(1)); m.put("user_id",rs.getString(2)); m.put("action",rs.getString(3)); m.put("details",rs.getString(4)); out.add(m); }
        }
        ctx.json(out);
    }
    private static void docs(Context ctx){ ctx.json(Map.of("endpoints", List.of("GET /api/health","GET /api/products?q=&limit=","POST /api/products","PUT /api/products/{id}","DELETE /api/products/{id}","GET/POST /api/clients","GET/POST /api/invoices","GET/POST /api/expenses","GET /api/ledger?limit=","GET /api/journal?limit=","GET/POST /api/settings","POST /api/stock/in","POST /api/stock/adjust","POST /api/sales/checkout","POST /api/backup","GET /api/reports/z","POST/GET /api/dms/documents","GET /api/dms/documents/{id}","POST /api/dms/documents/{id}/versions","GET /api/dms/documents/{id}/download?version=","PATCH /api/dms/documents/{id}/status","GET /api/auth/users","POST /api/auth/login","POST /api/auth/logout","GET /api/auth/me","GET/POST /api/payroll/employees","GET /api/payroll/runs?limit=","POST /api/payroll/run","GET /api/system/status","GET /api/system/history?limit=","GET /api/docs"))); }
}
