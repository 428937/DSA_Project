import ui.AnaEkran;
import yonetici.EmlakYoneticisi;

import javax.swing.*;
import java.awt.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Stream;

public class SwingSmokeTest {
    public static void main(String[] args) throws Exception {
        Path dizin = Files.createTempDirectory("dsa-swing-");
        try {
            Path dosya = dizin.resolve("ilanlar.txt");
            EmlakYoneticisi yonetici = new EmlakYoneticisi(dosya);
            SwingUtilities.invokeAndWait(() -> ekranAkisi(yonetici));
            bekle(new EmlakYoneticisi(dosya).emlakBul(1).getAd().equals("İnci Dairesi"), "Arayüzden kaydedilen ilan");
            System.out.println("Swing smoke test passed.");
        } finally {
            try (Stream<Path> yollar = Files.walk(dizin)) {
                for (Path yol : yollar.sorted(Comparator.reverseOrder()).toList()) {
                    Files.delete(yol);
                }
            }
        }
    }

    private static void ekranAkisi(EmlakYoneticisi yonetici) {
        AnaEkran ekran = new AnaEkran(yonetici);
        ekran.setVisible(true);
        try {
            JButton guncelle = buton(ekran, "Güncelle");
            JButton sil = buton(ekran, "Sil");
            bekle(!guncelle.isEnabled() && !sil.isEnabled(), "Seçim yokken düzenleme ve silme kapalı");
            dialogIslemi(buton(ekran, "Yeni İlan Ekle"), dialog -> {
                alan(dialog, "İlan adı").setText("İnci Dairesi");
                alan(dialog, "Konum").setText("IĞDIR");
                alan(dialog, "Fiyat (₺)").setText("1200,25");
                alan(dialog, "Alan (m²)").setText("80,5");
                bilesenler(dialog, JTextArea.class).get(0).setText("İlk satır\nİkinci | satır");
                buton(dialog, "Kaydet").doClick();
            });
            JTable tablo = bilesenler(ekran, JTable.class).get(0);
            bekle(tablo.getRowCount() == 1 && yonetici.emlakBul(1).getFiyat() == 1200.25, "Formdan ondalıklı ilan");
            tablo.setRowSelectionInterval(0, 0);
            dialogIslemi(guncelle, dialog -> {
                alan(dialog, "İlan adı").setText("Değişen İlan");
                alan(dialog, "Fiyat (₺)").setText("4500");
                buton(dialog, "Kaydet").doClick();
            });
            bekle(tablo.getValueAt(0, 1).equals("Değişen İlan"), "Tablo güncellenmeli");
            buton(ekran, "Geri Al").doClick();
            bekle(tablo.getValueAt(0, 1).equals("İnci Dairesi"), "Form güncellemesi geri alınmalı");
            buton(ekran, "Favoriye Ekle").doClick();

            JTabbedPane sekmeler = bilesenler(ekran, JTabbedPane.class).get(0);
            sekmeler.setSelectedIndex(2);
            Component favoriler = sekmeler.getSelectedComponent();
            JList<?> favoriListesi = bilesenler(favoriler, JList.class).get(0);
            bekle(favoriListesi.getModel().getSize() == 1 && !sil.isEnabled(), "Favori sekmesi kendi seçimini kullanmalı");
            favoriListesi.setSelectedIndex(0);
            buton(favoriler, "Seçileni Favorilerden Çıkar").doClick();
            bekle(favoriListesi.getModel().getSize() == 0, "Favori görünümü hemen yenilenmeli");
            buton(ekran, "Geri Al").doClick();
            bekle(favoriListesi.getModel().getSize() == 1, "Favori kaldırma geri alınmalı");

            sekmeler.setSelectedIndex(1);
            Component arama = sekmeler.getSelectedComponent();
            alan(arama, "İlan adı").setText("inci");
            alan(arama, "Konum").setText("ığdır");
            alan(arama, "En düşük fiyat (₺)").setText("1200,25");
            buton(arama, "Ara").doClick();
            JList<?> sonuclar = bilesenler(arama, JList.class).get(0);
            bekle(sonuclar.getModel().getSize() == 1, "Türkçe arama filtreleri uygulanmalı");
            sonuclar.setSelectedIndex(0);
            dialogIslemi(sil, dialog -> bilesenler(dialog, JOptionPane.class).get(0).setValue(JOptionPane.YES_OPTION));
            bekle(sonuclar.getModel().getSize() == 0 && !sil.isEnabled(), "Silinen ilan arayüzde seçili kalmamalı");
            buton(ekran, "Geri Al").doClick();
            bekle(sonuclar.getModel().getSize() == 1, "Geri alma etkin filtreleri korumalı");

            sekmeler.setSelectedIndex(3);
            Component istatistikler = sekmeler.getSelectedComponent();
            bekle(bilesenler(istatistikler, JLabel.class).stream().anyMatch(l -> l.getText().contains("1 ilan")),
                    "İstatistik özeti");
            bekle(bilesenler(istatistikler, JList.class).get(0).getModel().getSize() > 0, "İşlem kuyruğu arayüzde");
        } finally {
            ekran.dispose();
        }
    }

    private static void dialogIslemi(JButton buton, java.util.function.Consumer<JDialog> islem) {
        AtomicReference<Throwable> hata = new AtomicReference<>();
        SwingUtilities.invokeLater(() -> {
            try {
                JDialog dialog = Stream.of(Window.getWindows())
                        .filter(window -> window instanceof JDialog && window.isShowing())
                        .map(JDialog.class::cast).findFirst().orElseThrow();
                islem.accept(dialog);
                if (dialog.isShowing()) {
                    throw new AssertionError("Diyalog kapatılmadı");
                }
            } catch (Throwable e) {
                hata.set(e);
                for (Window pencere : Window.getWindows()) {
                    if (pencere instanceof JDialog) {
                        pencere.dispose();
                    }
                }
            }
        });
        buton.doClick();
        if (hata.get() != null) {
            throw new AssertionError("Diyalog işlemi başarısız", hata.get());
        }
    }

    private static JTextField alan(Component kok, String etiket) {
        return bilesenler(kok, JLabel.class).stream()
                .filter(l -> etiket.equals(l.getText())).map(JLabel::getLabelFor)
                .map(JTextField.class::cast).findFirst().orElseThrow();
    }

    private static JButton buton(Component kok, String metin) {
        return bilesenler(kok, JButton.class).stream()
                .filter(b -> metin.equals(b.getText())).findFirst().orElseThrow();
    }

    private static <T extends Component> List<T> bilesenler(Component kok, Class<T> tur) {
        List<T> sonuc = new ArrayList<>();
        if (tur.isInstance(kok)) {
            sonuc.add(tur.cast(kok));
        }
        if (kok instanceof Container kapsayici) {
            for (Component cocuk : kapsayici.getComponents()) {
                sonuc.addAll(bilesenler(cocuk, tur));
            }
        }
        return sonuc;
    }

    private static void bekle(boolean kosul, String mesaj) {
        if (!kosul) {
            throw new AssertionError(mesaj);
        }
    }
}
