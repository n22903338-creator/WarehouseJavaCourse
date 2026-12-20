package by.bsuir.warehouse.client;

import javax.swing.*;

public final class ClientMain {
    private ClientMain() {}
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()); }
            catch (Exception ignored) { }
            new WarehouseWindow().setVisible(true);
        });
    }
}
