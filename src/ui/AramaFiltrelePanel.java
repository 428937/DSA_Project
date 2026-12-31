package ui;

import models.Emlak;
import yonetici.EmlakYoneticisi;
import yonetici.EmlakYoneticisi.Siralama;

import javax.swing.*;
import java.awt.*;
import java.util.List;
import java.util.Objects;

@SuppressWarnings("serial")
final class AramaFiltrelePanel extends JPanel {
    private record Filtre(String ad, String konum, String tip, double minFiyat, double maxFiyat,
                          double minAlan, double maxAlan) {}

    private record TipSecenegi(String deger) {
        @Override
        public String toString() {
            return deger == null ? "Tüm tipler" : deger;
        }
    }

    private static final Filtre TUMU = new Filtre("", "", null, 0, Double.MAX_VALUE, 0, Double.MAX_VALUE);

    private final EmlakYoneticisi yonetici;
    private final JTextField ad = new JTextField();
    private final JTextField konum = new JTextField();
    private final JTextField minFiyat = new JTextField();
    private final JTextField maxFiyat = new JTextField();
    private final JTextField minAlan = new JTextField();
    private final JTextField maxAlan = new JTextField();
    private final JComboBox<TipSecenegi> tip = new JComboBox<>();
    private final JComboBox<Siralama> siralama = new JComboBox<>(Siralama.values());
    private final DefaultListModel<Emlak> model = new DefaultListModel<>();
    private final JList<Emlak> sonucListesi = new JList<>(model);
    private final JLabel sonucSayisi = new JLabel();
    private Filtre filtre = TUMU;

    AramaFiltrelePanel(EmlakYoneticisi yonetici, Runnable secimDegisti) {
        super(new BorderLayout(8, 8));
        this.yonetici = yonetici;
        setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        JPanel ust = new JPanel(new BorderLayout(0, 8));
        JPanel form = new JPanel(new GridLayout(4, 4, 8, 8));
        alanEkle(form, "İlan adı", ad);
        alanEkle(form, "Konum", konum);
        alanEkle(form, "En düşük fiyat (₺)", minFiyat);
        alanEkle(form, "En yüksek fiyat (₺)", maxFiyat);
        alanEkle(form, "En küçük alan (m²)", minAlan);
        alanEkle(form, "En büyük alan (m²)", maxAlan);
        alanEkle(form, "Emlak tipi", tip);
        alanEkle(form, "Sıralama", siralama);
        ust.add(form, BorderLayout.CENTER);

        JButton ara = new JButton("Ara");
        ara.addActionListener(e -> filtrele());
        for (JTextField alan : List.of(ad, konum, minFiyat, maxFiyat, minAlan, maxAlan)) {
            alan.addActionListener(e -> filtrele());
        }
        JButton sifirla = new JButton("Filtreleri Temizle");
        sifirla.addActionListener(e -> {
            ad.setText("");
            konum.setText("");
            minFiyat.setText("");
            maxFiyat.setText("");
            minAlan.setText("");
            maxAlan.setText("");
            tip.setSelectedIndex(0);
            filtre = TUMU;
            siralama.setSelectedItem(Siralama.VARSAYILAN);
            sonuclariGuncelle();
        });
        siralama.addActionListener(e -> sonuclariGuncelle());
        JPanel butonlar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        butonlar.add(ara);
        butonlar.add(sifirla);
        butonlar.add(new JLabel("Boş fiyat ve alan alanları sınırsızdır."));
        ust.add(butonlar, BorderLayout.SOUTH);
        add(ust, BorderLayout.NORTH);

        sonucListesi.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        sonucListesi.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                secimDegisti.run();
            }
        });
        add(new JScrollPane(sonucListesi), BorderLayout.CENTER);
        add(sonucSayisi, BorderLayout.SOUTH);
        listeyiYenile();
    }

    private static void alanEkle(JPanel panel, String metin, JComponent alan) {
        JLabel etiket = new JLabel(metin);
        etiket.setLabelFor(alan);
        panel.add(etiket);
        panel.add(alan);
    }

    private void filtrele() {
        try {
            double enDusukFiyat = sinirOku(minFiyat, 0);
            double enYuksekFiyat = sinirOku(maxFiyat, Double.MAX_VALUE);
            double enKucukAlan = sinirOku(minAlan, 0);
            double enBuyukAlan = sinirOku(maxAlan, Double.MAX_VALUE);
            if (enDusukFiyat > enYuksekFiyat || enKucukAlan > enBuyukAlan) {
                throw new NumberFormatException();
            }
            filtre = new Filtre(ad.getText(), konum.getText(), seciliTip(), enDusukFiyat, enYuksekFiyat,
                    enKucukAlan, enBuyukAlan);
            sonuclariGuncelle();
        } catch (NumberFormatException e) {
            JOptionPane.showMessageDialog(this, "Sınırlar sıfır veya pozitif olmalı ve en küçük değer en büyük değeri aşmamalı.",
                    "Geçersiz aralık", JOptionPane.WARNING_MESSAGE);
        }
    }

    private static double sinirOku(JTextField alan, double varsayilan) {
        if (alan.getText().isBlank()) {
            return varsayilan;
        }
        double deger = IlanDialog.sayiOku(alan.getText());
        if (deger < 0) {
            throw new NumberFormatException();
        }
        return deger;
    }

    private String seciliTip() {
        TipSecenegi secim = (TipSecenegi) tip.getSelectedItem();
        return secim == null ? null : secim.deger();
    }

    private void sonuclariGuncelle() {
        Emlak onceki = seciliIlan();
        List<Emlak> sonuclar = yonetici.ara(filtre.ad(), filtre.konum(), filtre.tip(), filtre.minFiyat(),
                filtre.maxFiyat(), filtre.minAlan(), filtre.maxAlan(), (Siralama) siralama.getSelectedItem());
        model.clear();
        model.addAll(sonuclar);
        if (onceki != null) {
            sonucListesi.setSelectedValue(onceki, false);
        }
        sonucSayisi.setText(sonuclar.isEmpty() ? "Eşleşen ilan bulunamadı." : sonuclar.size() + " ilan bulundu.");
    }

    void listeyiYenile() {
        String oncekiTip = seciliTip();
        tip.removeAllItems();
        tip.addItem(new TipSecenegi(null));
        var tipler = yonetici.tumTipCesitleri();
        if (filtre.tip() != null) {
            tipler.add(filtre.tip());
        }
        tipler.forEach(deger -> tip.addItem(new TipSecenegi(deger)));
        for (int i = 1; i < tip.getItemCount(); i++) {
            if (Objects.equals(oncekiTip, tip.getItemAt(i).deger())) {
                tip.setSelectedIndex(i);
                break;
            }
        }
        sonuclariGuncelle();
    }

    Emlak seciliIlan() {
        return sonucListesi.getSelectedValue();
    }
}
