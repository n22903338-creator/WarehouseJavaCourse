package by.bsuir.warehouse.serverdemo;

import by.bsuir.warehouse.common.Wire;
import java.sql.*;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/** No write commands or full-server business classes are included in the demo server. */
final class DemoReadService {
    private final String url=System.getenv().getOrDefault("WAREHOUSE_DB_URL","jdbc:mysql://127.0.0.1:3306/warehouse_course");
    private final String user=System.getenv().getOrDefault("WAREHOUSE_DB_USER","warehouse_demo");
    private final String password=System.getenv().getOrDefault("WAREHOUSE_DB_PASSWORD","");
    private final String demoPassword=System.getenv().getOrDefault("WAREHOUSE_DEMO_PASSWORD","");
    private final Map<String,Instant> tokens=new ConcurrentHashMap<>();

    DemoReadService() {
        if(demoPassword.length()<12)throw new IllegalStateException("Задайте WAREHOUSE_DEMO_PASSWORD от 12 символов");
    }

    Map<String,String> dispatch(Map<String,String> q) throws Exception {
        String action=q.getOrDefault("action","");
        if(action.equals("login")) {
            if(!"demo".equals(q.get("login")) || !demoPassword.equals(q.get("password")))
                throw new IllegalArgumentException("Неверный логин или пароль");
            String token=UUID.randomUUID().toString();tokens.put(token,Instant.now().plusSeconds(8*3600));
            return Wire.map("token",token,"role","MANAGER","login","demo");
        }
        Instant expiry=tokens.get(q.get("token"));
        if(expiry==null || expiry.isBefore(Instant.now()))throw new IllegalArgumentException("Требуется вход");
        String sql=switch(action) {
            case "stock" -> "SELECT w.id warehouse_id,w.name warehouse,p.id product_id,p.sku,p.name product,p.unit,p.minimum_qty,i.qty,i.reserved_qty,(i.qty-i.reserved_qty) available FROM inventory i JOIN warehouses w ON w.id=i.warehouse_id JOIN products p ON p.id=i.product_id ORDER BY w.id,p.id";
            case "lowStock" -> "SELECT w.name warehouse,p.sku,p.name product,i.qty,p.minimum_qty,GREATEST(p.minimum_qty-i.qty,0) buy_qty FROM inventory i JOIN warehouses w ON w.id=i.warehouse_id JOIN products p ON p.id=i.product_id WHERE i.qty<p.minimum_qty ORDER BY buy_qty DESC";
            case "reorderPlan" -> "SELECT w.name warehouse,p.sku,p.name product,s.name supplier,GREATEST(p.minimum_qty-i.qty,0) buy_qty FROM inventory i JOIN warehouses w ON w.id=i.warehouse_id JOIN products p ON p.id=i.product_id LEFT JOIN suppliers s ON s.id=p.supplier_id WHERE i.qty<p.minimum_qty ORDER BY s.name,p.name";
            case "analytics" -> "SELECT w.name warehouse,COUNT(*) product_count,SUM(i.qty) total_units,SUM(i.qty<p.minimum_qty) low_count,SUM(i.reserved_qty) reserved_units FROM inventory i JOIN warehouses w ON w.id=i.warehouse_id JOIN products p ON p.id=i.product_id GROUP BY w.id,w.name";
            case "documents" -> "SELECT d.id,d.doc_type,d.status,w.name warehouse,COALESCE(t.name,'') target,d.partner,u.login creator,d.created_at FROM documents d JOIN warehouses w ON w.id=d.warehouse_id LEFT JOIN warehouses t ON t.id=d.target_warehouse_id JOIN users u ON u.id=d.created_by ORDER BY d.id DESC LIMIT 200";
            case "movements" -> "SELECT m.id,m.created_at,m.document_id,w.name warehouse,p.sku,p.name product,m.delta_qty FROM movements m JOIN warehouses w ON w.id=m.warehouse_id JOIN products p ON p.id=m.product_id ORDER BY m.id DESC LIMIT 200";
            case "suppliers" -> "SELECT id,name,COALESCE(email,'') email FROM suppliers WHERE active=1 ORDER BY name";
            case "warehouses" -> "SELECT id,name FROM warehouses WHERE active=1 ORDER BY id";
            case "products" -> "SELECT id,sku,name,unit,minimum_qty FROM products WHERE active=1 ORDER BY id";
            default -> throw new IllegalArgumentException("В демо доступен только просмотр");
        };
        try(Connection c=DriverManager.getConnection(url,user,password);
            Statement s=c.createStatement()) {
            s.setMaxRows(200);
            try(ResultSet r=s.executeQuery(sql)) {return Wire.map("table",table(r));}
        }
    }

    private static String table(ResultSet r) throws SQLException {
        StringBuilder out=new StringBuilder();ResultSetMetaData m=r.getMetaData();
        for(int i=1;i<=m.getColumnCount();i++){if(i>1)out.append('\t');out.append(m.getColumnLabel(i));}
        while(r.next()) {
            out.append('\n');
            for(int i=1;i<=m.getColumnCount();i++) {
                if(i>1)out.append('\t');
                out.append(Objects.toString(r.getString(i),"").replace('\t',' ').replace('\n',' '));
            }
        }
        return out.toString();
    }
}
