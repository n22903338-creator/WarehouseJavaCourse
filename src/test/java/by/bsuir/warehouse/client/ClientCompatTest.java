package by.bsuir.warehouse.client;

import by.bsuir.warehouse.common.Wire;

public final class ClientCompatTest {
    public static void main(String[] args) {
        String encoded=Wire.encode(Wire.map("text","склад & товар"));
        if(!"склад & товар".equals(Wire.decode(encoded).get("text")))throw new AssertionError();
        ClientSettings settings=new ClientSettings("localhost",7654);
        if(settings.port()!=7654)throw new AssertionError();
        System.out.println("OK: Java 8 client bytecode and protocol");
    }
}
