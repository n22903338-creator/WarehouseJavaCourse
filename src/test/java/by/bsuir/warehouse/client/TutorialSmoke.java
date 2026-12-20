package by.bsuir.warehouse.client;

import java.awt.Component;
import java.awt.Window;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

public final class TutorialSmoke {
    public static void main(String[] args) throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            WarehouseWindow window = new WarehouseWindow();
            window.setVisible(true);
            final int[] steps = {0};
            Timer timer = new Timer(100, event -> {
                for (Window candidate : Window.getWindows()) {
                    if (!(candidate instanceof JDialog) || !candidate.isVisible()) continue;
                    JDialog dialog = (JDialog) candidate;
                    if (!"Обучение".equals(dialog.getTitle())) continue;
                    if (Boolean.TRUE.equals(dialog.getRootPane().getClientProperty("checked"))) continue;
                    dialog.getRootPane().putClientProperty("checked", true);
                    steps[0]++;
                    for (Component item : dialog.getContentPane().getComponents())
                        if (item instanceof JButton) { ((JButton) item).doClick(); break; }
                }
            });
            try {
                timer.start();
                for (Component item : window.getContentPane().getComponents()) {
                    if (!(item instanceof javax.swing.JPanel)) continue;
                    for (Component child : ((javax.swing.JPanel) item).getComponents())
                        if (child instanceof JButton && "Обучение".equals(((JButton) child).getText()))
                            ((JButton) child).doClick();
                }
                if (steps[0] != 4) throw new AssertionError("Ожидалось четыре окна обучения: " + steps[0]);
                System.out.println("OK: four contextual tutorial dialogs");
            } finally { timer.stop(); window.dispose(); }
        });
    }
}
