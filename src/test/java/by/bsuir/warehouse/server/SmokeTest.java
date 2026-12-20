package by.bsuir.warehouse.server;

import by.bsuir.warehouse.common.Wire;
import java.util.Arrays;

public final class SmokeTest {
    public static void main(String[] args) {
        var input=Wire.map("action","createDocument","partner","Поставщик & склад\n№2");
        if(!Wire.decode(Wire.encode(input)).equals(input)) throw new AssertionError("Протокол потерял данные");
        byte[] salt=Passwords.salt();
        byte[] hash=Passwords.hash("сложный пароль 123".toCharArray(),salt);
        if(!Passwords.matches("сложный пароль 123".toCharArray(),salt,hash)
            || Passwords.matches("неверный".toCharArray(),salt,hash))
            throw new AssertionError("Проверка пароля неверна");
        StrategyFactory factory=new StrategyFactory.Default();
        for(String type:Arrays.asList("RECEIPT","ISSUE","TRANSFER","RESERVE","RELEASE"))
            if(factory.forType(type)==null)throw new AssertionError(type);
        System.out.println("OK: протокол, пароли, 5 стратегий");
    }
}
