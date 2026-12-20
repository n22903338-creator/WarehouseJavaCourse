package by.bsuir.warehouse.client;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/** Serializable UI preferences; credentials are never stored. */
final class ClientSettings implements Serializable {
    private static final long serialVersionUID = 1L;
    private final String host;
    private final int port;
    ClientSettings(String host,int port){this.host=host;this.port=port;}
    String host(){return host;}
    int port(){return port;}
    private static Path path() {return Paths.get(System.getProperty("user.home"),".warehouse-course","client-settings.bin");}

    static ClientSettings load() {
        if(!Files.exists(path())) return new ClientSettings("localhost",7654);
        try(ObjectInputStream input=new ObjectInputStream(Files.newInputStream(path()))) {
            Object value=input.readObject();
            if(value instanceof ClientSettings) {
                ClientSettings settings=(ClientSettings)value;
                if(settings.host!=null && settings.host.length()<=255 && settings.port>0 && settings.port<=65535)
                    return settings;
            }
        } catch(Exception e) {return new ClientSettings("localhost",7654);}
        return new ClientSettings("localhost",7654);
    }

    void save() {
        try {
            Files.createDirectories(path().getParent());
            try(ObjectOutputStream output=new ObjectOutputStream(Files.newOutputStream(path()))) {output.writeObject(this);}
        } catch(IOException e) {System.err.println("Не удалось сохранить настройки: "+e.getMessage());}
    }
}
