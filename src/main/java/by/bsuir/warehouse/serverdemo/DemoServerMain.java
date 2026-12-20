package by.bsuir.warehouse.serverdemo;

import by.bsuir.warehouse.common.Wire;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.*;

public final class DemoServerMain {
    private DemoServerMain() {}
    public static void main(String[] args) throws Exception {
        DemoReadService service=new DemoReadService();
        int port=Integer.parseInt(System.getenv().getOrDefault("WAREHOUSE_PORT","7654"));
        String host=System.getenv().getOrDefault("WAREHOUSE_BIND_HOST","127.0.0.1");
        ExecutorService pool=Executors.newFixedThreadPool(8);
        try(ServerSocket listener=new ServerSocket(port,50,InetAddress.getByName(host))) {
            System.out.println("DEMO-сервер только для чтения: "+host+":"+port);
            while(true) {Socket socket=listener.accept();pool.execute(()->handle(socket,service));}
        } finally {pool.shutdown();}
    }
    private static void handle(Socket socket,DemoReadService service) {
        try(socket;
            BufferedReader input=new BufferedReader(new InputStreamReader(socket.getInputStream(),StandardCharsets.UTF_8));
            BufferedWriter output=new BufferedWriter(new OutputStreamWriter(socket.getOutputStream(),StandardCharsets.UTF_8))) {
            socket.setSoTimeout(15000);String line=input.readLine();Map<String,String> reply;
            try {if(line==null || line.length()>65536)throw new IllegalArgumentException("Запрос слишком длинный");
                reply=service.dispatch(Wire.decode(line));reply.put("status","OK");}
            catch(Exception e) {reply=Wire.map("status","ERROR","message",e.getMessage()==null?"Ошибка":e.getMessage());}
            output.write(Wire.encode(reply));output.newLine();output.flush();
        } catch(Exception e) {System.err.println(e.getMessage());}
    }
}
