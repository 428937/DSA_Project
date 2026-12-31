package ui;

import models.Emlak;
import yonetici.EmlakYoneticisi;

import javax.swing.*;
import java.awt.*;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

@SuppressWarnings("serial")
final class FavoriListesiPanel extends JPanel {
    private final EmlakYoneticisi yonetici;
    private final DefaultListModel<Emlak> model = new DefaultListModel<>();
    private final JList<Emlak> favoriListesi = new JList<>(model);
    private final JLabel sayi = new JLabel();
    private final JButton kaldir = new JButton("Seçileni Favorilerden Çıkar");
    private final JButton temizle = new JButton("Tümünü Temizle");

    FavoriListesiPanel(EmlakYoneticisi yonetici, Runnable secimDegisti, Consumer<BooleanSupplier> islemYap) {
        super(new BorderLayout(8, 8));
        this.yonetici = yonetici;
        setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        favoriListesi.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        favoriListesi.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                kaldir.setEnabled(seciliIlan() != null);
                secimDegisti.run();
            }
        });
        add(sayi, BorderLayout.NORTH);
        add(new JScrollPane(favoriListesi), BorderLayout.CENTER);

        kaldir.addActionListener(e -> {
            Emlak secili = seciliIlan();
            if (secili != null) {
                islemYap.accept(() -> yonetici.favoriDurumunuDegistir(secili.getId()));
            }
        });
        temizle.addActionListener(e -> {
            int secim = JOptionPane.showConfirmDialog(this, "Tüm ilanlar favorilerden çıkarılsın mı?",
                    "Favorileri Temizle", JOptionPane.YES_NO_OPTION);
            if (secim == JOptionPane.YES_OPTION) {
                islemYap.accept(yonetici::favorileriTemizle);
            }
        });
        JPanel islemler = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        islemler.add(kaldir);
        islemler.add(temizle);
        add(islemler, BorderLayout.SOUTH);
        listeyiYenile();
    }

    void listeyiYenile() {
        Emlak onceki = seciliIlan();
        model.clear();
        model.addAll(yonetici.favorileriGetir());
        if (onceki != null) {
            favoriListesi.setSelectedValue(onceki, false);
        }
        sayi.setText(model.isEmpty() ? "Henüz favori ilan yok." : model.size() + " favori ilan");
        kaldir.setEnabled(seciliIlan() != null);
        temizle.setEnabled(!model.isEmpty());
    }

    Emlak seciliIlan() {
        return favoriListesi.getSelectedValue();
    }
}
