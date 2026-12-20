package by.bsuir.warehouse.server;

import by.bsuir.warehouse.common.Wire;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class ServerMain {
    private ServerMain() {}

    public static void main(String[] args) throws Exception {
        int port = Integer.parseInt(System.getenv().getOrDefault("WAREHOUSE_PORT", "7654"));
        String bindHost = System.getenv().getOrDefault("WAREHOUSE_BIND_HOST", "127.0.0.1");
        Database database = new Database();
        try (var test = database.open()) {
            System.out.println("MySQL доступна: " + test.getCatalog());
        }
        WarehouseService service = new WarehouseService(database);
        service.ensureAdmin();
        ExecutorService workers = Executors.newFixedThreadPool(16);
        try (ServerSocket listener = new ServerSocket(port, 50, InetAddress.getByName(bindHost))) {
            System.out.println("Сервер склада слушает " + bindHost + ":" + port);
            while (true) {
                Socket socket = listener.accept();
                workers.execute(() -> handle(socket, service));
            }
        } finally { workers.shutdown(); }
    }

    private static void handle(Socket socket, WarehouseService service) {
        try (socket;
             BufferedReader input = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
             BufferedWriter output = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8))) {
            socket.setSoTimeout(15_000);
            String line = input.readLine();
            Map<String, String> answer;
            try {
                if (line == null || line.length() > 65536) throw new IllegalArgumentException("Запрос слишком длинный");
                answer = service.dispatch(Wire.decode(line));
                answer.put("status", "OK");
            } catch (Exception e) {
                answer = Wire.map("status", "ERROR", "message", e.getMessage() == null ? "Ошибка" : e.getMessage());
            }
            output.write(Wire.encode(answer));
            output.newLine();
            output.flush();
        } catch (Exception e) { System.err.println("Ошибка соединения: " + e.getMessage()); }
    }
}
