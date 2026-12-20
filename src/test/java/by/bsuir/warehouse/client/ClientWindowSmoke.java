package by.bsuir.warehouse.client;

import javax.swing.*;
import java.awt.*;

public final class ClientWindowSmoke {
    public static void main(String[] args) throws Exception {
        SwingUtilities.invokeAndWait(new Runnable() {
            public void run() {
                WarehouseWindow window=new WarehouseWindow();
                try {
                    JTabbedPane tabs=null;
                    for(Component component:window.getContentPane().getComponents())
                        if(component instanceof JTabbedPane)tabs=(JTabbedPane)component;
                    if(tabs==null || tabs.getTabCount()<8)throw new AssertionError("Разделы клиента отсутствуют");
                    System.out.println("OK: Java 8 Swing window and "+tabs.getTabCount()+" sections");
                } finally {window.dispose();}
            }
        });
    }
}
