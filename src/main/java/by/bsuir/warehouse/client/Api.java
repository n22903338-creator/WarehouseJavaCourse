package by.bsuir.warehouse.client;

import by.bsuir.warehouse.common.Wire;
import java.io.*;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Map;

public final class Api {
    private final String host;
    private final int port;
    private String token = "";

    public Api(String host, int port) { this.host=host; this.port=port; }

    public Map<String,String> call(String action, String... fields) throws IOException {
        Map<String,String> request=Wire.map(fields);
        request.put("action",action);request.put("token",token);
        try(Socket socket=new Socket(host,port)) {
            socket.setSoTimeout(15000);
            try(BufferedWriter writer=new BufferedWriter(new OutputStreamWriter(socket.getOutputStream(),StandardCharsets.UTF_8));
                BufferedReader reader=new BufferedReader(new InputStreamReader(socket.getInputStream(),StandardCharsets.UTF_8))) {
                writer.write(Wire.encode(request));writer.newLine();writer.flush();
                Map<String,String> response=Wire.decode(reader.readLine());
                if(!"OK".equals(response.get("status"))) throw new IOException(response.getOrDefault("message","Ошибка сервера"));
                if(response.containsKey("token"))token=response.get("token");
                return response;
            }
        }
    }
}
