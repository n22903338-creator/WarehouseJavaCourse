package by.bsuir.warehouse.integration;

import by.bsuir.warehouse.client.Api;

/** Fills a local demonstration database with readable business scenarios. */
public final class DemoSeed {
    public static void main(String[] args) throws Exception {
        String host = System.getenv().getOrDefault("WAREHOUSE_HOST", "127.0.0.1");
        int port = Integer.parseInt(System.getenv().getOrDefault("WAREHOUSE_PORT", "7654"));
        String password = System.getenv().getOrDefault("WAREHOUSE_ADMIN_PASSWORD", "AdminPassword_123!");
        Api api = new Api(host, port);
        api.call("login", "login", "admin", "password", password);
        String suffix = Long.toString(System.currentTimeMillis());
        seed(api, "RECEIPT", "2", "1", "4", "Поступление бумаги от поставщика");
        seed(api, "ISSUE", "1", "2", "1", "Выдача картриджа в бухгалтерию");
        seed(api, "TRANSFER", "1", "3", "2", "Перемещение папок в резервный склад");
        seed(api, "RESERVE", "1", "4", "2", "Резерв маркеров для отдела продаж");
        seed(api, "RELEASE", "1", "4", "2", "Снятие резерва маркеров");
        api.call("createUser", "login", "demo_clerk_" + suffix, "role", "CLERK", "password", "ClerkPassword_123!");
        api.call("createUser", "login", "demo_manager_" + suffix, "role", "MANAGER", "password", "ManagerPassword_123!");
        System.out.println("OK: demonstration documents, movements, analytics and audit data created");
    }
    private static void seed(Api api, String type, String warehouse, String product, String qty, String partner) throws Exception {
        String id = api.call("createDocument", "type", type, "warehouse", warehouse,
                "target", "2", "product", product, "qty", qty, "partner", partner).get("id");
        api.call("approveDocument", "id", id);
    }
}
