import ui.AnaEkran;
import yonetici.EmlakYoneticisi;

import javax.swing.*;
import java.awt.GraphicsEnvironment;
import java.io.UncheckedIOException;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;

public class Main {
    public static void main(String[] args) {
        if (args.length == 1 && args[0].equals("--help")) {
            System.out.println("Kullanım: java -cp bin Main [--data <ilan-dosyası>]");
            return;
        }
        if (args.length != 0 && (args.length != 2 || !args[0].equals("--data"))) {
            System.err.println("Kullanım: java -cp bin Main [--data <ilan-dosyası>]");
            System.exit(2);
        }
        if (GraphicsEnvironment.isHeadless()) {
            System.err.println("Bu uygulamayı grafik arayüzlü bir masaüstü oturumunda çalıştırın.");
            System.exit(1);
        }

        EmlakYoneticisi yonetici;
        try {
            Path dosya = args.length == 0 ? Path.of("data", "ilanlar.txt") : Path.of(args[1]);
            yonetici = new EmlakYoneticisi(dosya);
        } catch (UncheckedIOException | InvalidPathException e) {
            System.err.println(e.getMessage());
            JOptionPane.showMessageDialog(null, e.getMessage(), "İlanlar Açılamadı", JOptionPane.ERROR_MESSAGE);
            System.exit(1);
            return;
        }
        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (ReflectiveOperationException | UnsupportedLookAndFeelException e) {
                System.err.println("Sistem görünümü kullanılamadı: " + e.getMessage());
            }
            new AnaEkran(yonetici).setVisible(true);
        });
    }
}
