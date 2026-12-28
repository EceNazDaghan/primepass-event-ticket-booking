package primepass;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import java.io.IOException;

public final class Main {
    private Main() { }
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try {
                new PrimePassFrame().setVisible(true);
            } catch (IOException | RuntimeException error) {
                JOptionPane.showMessageDialog(null,
                    "PrimePass could not open its local data.\n" + error.getMessage()
                    + "\nExisting records have not been reset. Close any other instance and check the data path.",
                    "PrimePass startup error", JOptionPane.ERROR_MESSAGE);
            }
        });
    }
}
