package by.bsuir.warehouse.client;

import javax.swing.*;
import java.util.prefs.Preferences;

/** Read-only customer preview. Server business rules are not shipped with it. */
public final class DemoMain {
    private DemoMain() {}
    public static void main(String[] args) {
        Preferences prefs=Preferences.userNodeForPackage(DemoMain.class).node("demo");
        long now=System.currentTimeMillis();
        long first=prefs.getLong("first",now),last=prefs.getLong("last",now);
        int launches=prefs.getInt("launches",0);
        if(now<last-300_000L || now>=first+7L*24*60*60*1000 || launches>=20) {
            JOptionPane.showMessageDialog(null,"Срок или число запусков демо исчерпаны.");
            return;
        }
        prefs.putLong("first",first);prefs.putLong("last",now);prefs.putInt("launches",launches+1);
        System.setProperty("warehouse.demo","true");
        ClientMain.main(args);
    }
}
