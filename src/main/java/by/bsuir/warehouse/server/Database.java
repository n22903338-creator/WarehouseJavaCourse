package by.bsuir.warehouse.server;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public final class Database {
    private final String url;
    private final String user;
    private final String password;

    public Database() {
        url = required("WAREHOUSE_DB_URL", "jdbc:mysql://localhost:3306/warehouse_course?useUnicode=true&characterEncoding=utf8");
        user = required("WAREHOUSE_DB_USER", "warehouse_app");
        password = System.getenv().getOrDefault("WAREHOUSE_DB_PASSWORD", "");
    }

    public Connection open() throws SQLException {
        return DriverManager.getConnection(url, user, password);
    }

    private static String required(String key, String fallback) {
        return System.getenv().getOrDefault(key, fallback);
    }
}
