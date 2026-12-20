package by.bsuir.warehouse.server;

import by.bsuir.warehouse.common.Wire;
import java.security.SecureRandom;
import java.sql.*;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/** All business rules and database writes live on the server. */
public final class WarehouseService {
    private final Database db;
    private final StrategyFactory strategyFactory = new StrategyFactory.Default();
    private final Map<String, Session> sessions = new ConcurrentHashMap<>();
    private record Session(long userId, String role, Instant expires) {}

    public WarehouseService(Database db) { this.db = db; }

    public void ensureAdmin() throws Exception {
        try (Connection c = db.open(); Statement s = c.createStatement();
             ResultSet r = s.executeQuery("SELECT COUNT(*) FROM users")) {
            r.next();
            if (r.getLong(1) != 0) return;
        }
        String password = System.getenv("WAREHOUSE_ADMIN_PASSWORD");
        if (password == null || password.length() < 12)
            throw new IllegalStateException("Для первого запуска задайте WAREHOUSE_ADMIN_PASSWORD (не менее 12 символов)");
        byte[] salt = Passwords.salt();
        try (Connection c = db.open(); PreparedStatement p = c.prepareStatement(
                "INSERT INTO users(login,salt,password_hash,role_id) VALUES('admin',?,?,1)")) {
            p.setBytes(1, salt);
            p.setBytes(2, Passwords.hash(password.toCharArray(), salt));
            p.executeUpdate();
        }
        System.out.println("Создан пользователь admin");
    }

    public Map<String, String> dispatch(Map<String, String> request) throws Exception {
        String action = request.getOrDefault("action", "");
        if (action.equals("login")) return login(request);
        Session session = sessions.get(request.get("token"));
        if (session == null || session.expires().isBefore(Instant.now()))
            throw new IllegalArgumentException("Требуется вход в систему");
        return switch (action) {
            case "stock" -> data("SELECT w.id warehouse_id,w.name warehouse,p.id product_id,p.sku,p.name product,p.unit,p.minimum_qty,i.qty,i.reserved_qty,(i.qty-i.reserved_qty) available FROM inventory i JOIN warehouses w ON w.id=i.warehouse_id JOIN products p ON p.id=i.product_id ORDER BY w.id,p.id");
            case "lowStock" -> data("SELECT w.name warehouse,p.sku,p.name product,i.qty,p.minimum_qty,GREATEST(p.minimum_qty-i.qty,0) buy_qty FROM inventory i JOIN warehouses w ON w.id=i.warehouse_id JOIN products p ON p.id=i.product_id WHERE i.qty<p.minimum_qty ORDER BY buy_qty DESC");
            case "reorderPlan" -> data("SELECT w.name warehouse,p.sku,p.name product,s.name supplier,GREATEST(p.minimum_qty-i.qty,0) buy_qty FROM inventory i JOIN warehouses w ON w.id=i.warehouse_id JOIN products p ON p.id=i.product_id LEFT JOIN suppliers s ON s.id=p.supplier_id WHERE i.qty<p.minimum_qty ORDER BY s.name,p.name");
            case "analytics" -> data("SELECT w.name warehouse,COUNT(*) product_count,SUM(i.qty) total_units,SUM(i.qty<p.minimum_qty) low_count,SUM(i.reserved_qty) reserved_units FROM inventory i JOIN warehouses w ON w.id=i.warehouse_id JOIN products p ON p.id=i.product_id GROUP BY w.id,w.name");
            case "documents" -> data("SELECT d.id,d.doc_type,d.status,w.name warehouse,COALESCE(t.name,'') target,d.partner,u.login creator,d.created_at,COALESCE(a.login,'') approver,d.approved_at FROM documents d JOIN warehouses w ON w.id=d.warehouse_id LEFT JOIN warehouses t ON t.id=d.target_warehouse_id JOIN users u ON u.id=d.created_by LEFT JOIN users a ON a.id=d.approved_by ORDER BY d.id DESC LIMIT 200");
            case "documentLines" -> documentLines(request);
            case "movements" -> data("SELECT m.id,m.created_at,m.document_id,w.name warehouse,p.sku,p.name product,m.delta_qty FROM movements m JOIN warehouses w ON w.id=m.warehouse_id JOIN products p ON p.id=m.product_id ORDER BY m.id DESC LIMIT 200");
            case "suppliers" -> data("SELECT id,name,COALESCE(email,'') email FROM suppliers WHERE active=1 ORDER BY name");
            case "warehouses" -> data("SELECT id,name FROM warehouses WHERE active=1 ORDER BY id");
            case "products" -> data(session.role().equals("ADMIN") ? "SELECT id,sku,name,unit,minimum_qty,active FROM products ORDER BY id" : "SELECT id,sku,name,unit,minimum_qty,active FROM products WHERE active=1 ORDER BY id");
            case "audit" -> { require(session,"ADMIN"); yield data("SELECT a.id,a.created_at,u.login,a.action_code,COALESCE(a.entity_id,0) entity_id FROM audit_events a JOIN users u ON u.id=a.user_id ORDER BY a.id DESC LIMIT 200"); }
            case "createDocument" -> { require(session,"ADMIN","CLERK"); yield createDocument(request, session); }
            case "approveDocument" -> { require(session,"ADMIN","MANAGER"); yield approveDocument(request, session); }
            case "cancelDocument" -> { require(session,"ADMIN","MANAGER"); yield cancelDocument(request, session); }
            case "createUser" -> { require(session,"ADMIN"); yield createUser(request, session); }
            case "createProduct" -> { require(session,"ADMIN"); yield createProduct(request, session); }
            case "deactivateProduct" -> { require(session,"ADMIN"); yield deactivateProduct(request, session); }
            case "restoreProduct" -> { require(session,"ADMIN"); yield restoreProduct(request, session); }
            default -> throw new IllegalArgumentException("Неизвестная операция: " + action);
        };
    }

    private Map<String, String> login(Map<String, String> request) throws Exception {
        String name = required(request,"login");
        String password = required(request,"password");
        try (Connection c = db.open(); PreparedStatement p = c.prepareStatement(
                "SELECT u.id,u.salt,u.password_hash,r.code FROM users u JOIN roles r ON r.id=u.role_id WHERE LOWER(u.login)=LOWER(?) AND u.active=1")) {
            p.setString(1,name);
            try (ResultSet r = p.executeQuery()) {
                if (!r.next() || !Passwords.matches(password.toCharArray(),r.getBytes(2),r.getBytes(3)))
                    throw new IllegalArgumentException("Неверный логин или пароль");
                String token = UUID.randomUUID().toString();
                sessions.put(token,new Session(r.getLong(1),r.getString(4),Instant.now().plusSeconds(8*3600)));
                return Wire.map("token",token,"role",r.getString(4),"login",name);
            }
        }
    }

    private Map<String, String> data(String sql) throws Exception {
        return data(sql,500);
    }

    private Map<String, String> data(String sql,int maxRows) throws Exception {
        try (Connection c=db.open(); Statement s=c.createStatement()) {
            s.setMaxRows(maxRows);
            try(ResultSet r=s.executeQuery(sql)) {return Wire.map("table",table(r));}
        }
    }

    private Map<String,String> documentLines(Map<String,String> request) throws Exception {
        long id = id(request,"id");
        try (Connection c=db.open(); PreparedStatement p=c.prepareStatement(
                "SELECT l.line_no,p.sku,p.name,l.qty,p.unit FROM document_lines l JOIN products p ON p.id=l.product_id WHERE l.document_id=? ORDER BY l.line_no")) {
            p.setLong(1,id);
            try (ResultSet r=p.executeQuery()) { return Wire.map("table",table(r)); }
        }
    }

    private Map<String,String> createDocument(Map<String,String> q,Session actor) throws Exception {
        String type = required(q,"type");
        if (!Set.of("RECEIPT","ISSUE","TRANSFER","RESERVE","RELEASE").contains(type))
            throw new IllegalArgumentException("Неверный тип документа");
        long warehouse=id(q,"warehouse"), product=id(q,"product");
        long target=type.equals("TRANSFER") ? id(q,"target") : 0;
        if (target==warehouse && target!=0) throw new IllegalArgumentException("Склады должны различаться");
        int qty=positive(q,"qty");
        String partner=required(q,"partner").trim();
        if (partner.length()>160) throw new IllegalArgumentException("Длинное название контрагента");
        try (Connection c=db.open()) {
            c.setAutoCommit(false);
            try (PreparedStatement p=c.prepareStatement(
                    "INSERT INTO documents(doc_type,warehouse_id,target_warehouse_id,partner,created_by) VALUES(?,?,?,?,?)",
                    Statement.RETURN_GENERATED_KEYS)) {
                p.setString(1,type);p.setLong(2,warehouse);
                if (target==0) p.setNull(3,Types.BIGINT); else p.setLong(3,target);
                p.setString(4,partner);p.setLong(5,actor.userId());p.executeUpdate();
                try (ResultSet keys=p.getGeneratedKeys()) {
                    keys.next(); long docId=keys.getLong(1);
                    try (PreparedStatement line=c.prepareStatement(
                            "INSERT INTO document_lines(document_id,line_no,product_id,qty) VALUES(?,1,?,?)")) {
                        line.setLong(1,docId);line.setLong(2,product);line.setInt(3,qty);line.executeUpdate();
                    }
                    audit(c,actor.userId(),"CREATE_DOCUMENT",docId);
                    c.commit();return Wire.map("id",Long.toString(docId),"message","Черновик создан");
                }
            } catch(Exception e) {c.rollback();throw e;}
        }
    }

    private Map<String,String> approveDocument(Map<String,String> q,Session actor) throws Exception {
        long docId=id(q,"id");
        try (Connection c=db.open()) {
            c.setAutoCommit(false);
            try {
                String type;long warehouse,target,product;int qty;
                try (PreparedStatement p=c.prepareStatement("SELECT doc_type,status,warehouse_id,COALESCE(target_warehouse_id,0) FROM documents WHERE id=? FOR UPDATE")) {
                    p.setLong(1,docId);
                    try(ResultSet r=p.executeQuery()) {
                        if(!r.next()) throw new IllegalArgumentException("Документ не найден");
                        type=r.getString(1);if(!"DRAFT".equals(r.getString(2))) throw new IllegalArgumentException("Уже обработан");
                        warehouse=r.getLong(3);target=r.getLong(4);
                    }
                }
                try(PreparedStatement p=c.prepareStatement("SELECT product_id,qty FROM document_lines WHERE document_id=?")) {
                    p.setLong(1,docId);try(ResultSet r=p.executeQuery()) {
                        if(!r.next()) throw new IllegalStateException("Нет строки документа");
                        product=r.getLong(1);qty=r.getInt(2);
                    }
                }
                ensureInventory(c,warehouse,product);
                if(target!=0) ensureInventory(c,target,product);
                strategyFactory.forType(type).post(c,docId,warehouse,target,product,qty);
                try(PreparedStatement p=c.prepareStatement("UPDATE documents SET status='APPROVED',approved_by=?,approved_at=CURRENT_TIMESTAMP WHERE id=?")) {
                    p.setLong(1,actor.userId());p.setLong(2,docId);p.executeUpdate();
                }
                audit(c,actor.userId(),"APPROVE_DOCUMENT",docId);
                c.commit();return Wire.map("message","Документ проведён");
            } catch(Exception e) {c.rollback();throw e;}
        }
    }

    private Map<String,String> cancelDocument(Map<String,String> q,Session actor) throws Exception {
        long docId=id(q,"id");
        try(Connection c=db.open()) {
            c.setAutoCommit(false);
            try(PreparedStatement p=c.prepareStatement("UPDATE documents SET status='CANCELLED' WHERE id=? AND status='DRAFT'")) {
                p.setLong(1,docId);
                if(p.executeUpdate()!=1) throw new IllegalArgumentException("Отменить можно только черновик");
                audit(c,actor.userId(),"CANCEL_DOCUMENT",docId);c.commit();
                return Wire.map("message","Черновик отменён");
            } catch(Exception e) {c.rollback();throw e;}
        }
    }

    private Map<String,String> createUser(Map<String,String> q,Session actor) throws Exception {
        String login=required(q,"login"), password=required(q,"password"), role=required(q,"role");
        if(!login.matches("[a-zA-Z0-9_.-]{3,80}") || password.length()<12 || !Set.of("ADMIN","CLERK","MANAGER").contains(role))
            throw new IllegalArgumentException("Логин, роль или пароль неверны (пароль от 12 символов)");
        byte[] salt=Passwords.salt();
        try(Connection c=db.open();PreparedStatement p=c.prepareStatement(
                "INSERT INTO users(login,salt,password_hash,role_id) SELECT ?,?,?,id FROM roles WHERE code=?")) {
            p.setString(1,login);p.setBytes(2,salt);p.setBytes(3,Passwords.hash(password.toCharArray(),salt));p.setString(4,role);
            if(p.executeUpdate()!=1) throw new IllegalArgumentException("Роль не найдена");
            audit(c,actor.userId(),"CREATE_USER",null);
            return Wire.map("message","Пользователь создан");
        }
    }

    private Map<String,String> createProduct(Map<String,String> q,Session actor) throws Exception {
        String sku=required(q,"sku"), name=required(q,"name"), unit=required(q,"unit");
        int minimum=nonNegative(q,"minimum"); long supplier=id(q,"supplier");
        try(Connection c=db.open(); PreparedStatement p=c.prepareStatement(
                "INSERT INTO products(sku,name,unit,minimum_qty,supplier_id,active) VALUES(?,?,?,?,?,1)")) {
            p.setString(1,sku);p.setString(2,name);p.setString(3,unit);p.setInt(4,minimum);p.setLong(5,supplier);p.executeUpdate();
            audit(c,actor.userId(),"CREATE_PRODUCT",null); return Wire.map("message","Товар добавлен");
        }
    }

    private Map<String,String> deactivateProduct(Map<String,String> q,Session actor) throws Exception {
        long product=id(q,"id");
        try(Connection c=db.open(); PreparedStatement p=c.prepareStatement("UPDATE products SET active=0 WHERE id=? AND active=1")) {
            p.setLong(1,product); if(p.executeUpdate()!=1) throw new IllegalArgumentException("Товар не найден или уже скрыт");
            audit(c,actor.userId(),"DEACTIVATE_PRODUCT",product); return Wire.map("message","Товар скрыт из каталога");
        }
    }
    private Map<String,String> restoreProduct(Map<String,String> q,Session actor) throws Exception {
        long product=id(q,"id"); try(Connection c=db.open();PreparedStatement p=c.prepareStatement("UPDATE products SET active=1 WHERE id=? AND active=0")){p.setLong(1,product);if(p.executeUpdate()!=1)throw new IllegalArgumentException("Товар не найден или уже активен");audit(c,actor.userId(),"RESTORE_PRODUCT",product);return Wire.map("message","Товар восстановлен");}
    }

    private static void ensureInventory(Connection c,long warehouse,long product) throws SQLException {
        try(PreparedStatement p=c.prepareStatement("INSERT IGNORE INTO inventory(warehouse_id,product_id,qty,reserved_qty) VALUES(?,?,0,0)")) {
            p.setLong(1,warehouse);p.setLong(2,product);p.executeUpdate();
        }
    }
    static void change(Connection c,long warehouse,long product,int delta,int reserveDelta) throws SQLException {
        try(PreparedStatement p=c.prepareStatement(
                "UPDATE inventory SET qty=qty+?,reserved_qty=reserved_qty+? WHERE warehouse_id=? AND product_id=? AND qty+?>=0 AND reserved_qty+?>=0 AND qty+?>=reserved_qty+?")) {
            p.setInt(1,delta);p.setInt(2,reserveDelta);p.setLong(3,warehouse);p.setLong(4,product);
            p.setInt(5,delta);p.setInt(6,reserveDelta);p.setInt(7,delta);p.setInt(8,reserveDelta);
            if(p.executeUpdate()!=1) throw new IllegalArgumentException("Недостаточный доступный или резервный остаток");
        }
    }
    static void movement(Connection c,long doc,long warehouse,long product,int delta) throws SQLException {
        try(PreparedStatement p=c.prepareStatement("INSERT INTO movements(document_id,warehouse_id,product_id,delta_qty) VALUES(?,?,?,?)")) {
            p.setLong(1,doc);p.setLong(2,warehouse);p.setLong(3,product);p.setInt(4,delta);p.executeUpdate();
        }
    }
    private static void audit(Connection c,long user,String action,Long entity) throws SQLException {
        try(PreparedStatement p=c.prepareStatement("INSERT INTO audit_events(user_id,action_code,entity_id) VALUES(?,?,?)")) {
            p.setLong(1,user);p.setString(2,action);if(entity==null)p.setNull(3,Types.BIGINT);else p.setLong(3,entity);p.executeUpdate();
        }
    }
    private static String table(ResultSet r) throws SQLException {
        StringBuilder out=new StringBuilder();ResultSetMetaData m=r.getMetaData();
        for(int i=1;i<=m.getColumnCount();i++) {if(i>1)out.append('\t');out.append(m.getColumnLabel(i));}
        while(r.next()) {
            out.append('\n');
            for(int i=1;i<=m.getColumnCount();i++) {
                if(i>1)out.append('\t');
                String cell=Objects.toString(r.getString(i),"");
                out.append(cell.replace('\t',' ').replace('\r',' ').replace('\n',' '));
            }
        }
        return out.toString();
    }
    private static void require(Session s,String... roles) {
        if(!Set.of(roles).contains(s.role())) throw new IllegalArgumentException("Недостаточно прав для операции");
    }
    private static String required(Map<String,String> q,String key) {
        String value=q.getOrDefault(key,"").trim();if(value.isEmpty()) throw new IllegalArgumentException("Не заполнено поле "+key);return value;
    }
    private static long id(Map<String,String> q,String key) {
        long value=Long.parseLong(required(q,key));if(value<=0)throw new IllegalArgumentException("Неверный ID");return value;
    }
    private static int positive(Map<String,String> q,String key) {
        int value=Integer.parseInt(required(q,key));if(value<=0 || value>1_000_000)throw new IllegalArgumentException("Количество 1..1000000");return value;
    }
    private static int nonNegative(Map<String,String> q,String key) {
        int value=Integer.parseInt(required(q,key)); if(value<0) throw new IllegalArgumentException("Значение не может быть отрицательным"); return value;
    }
}
