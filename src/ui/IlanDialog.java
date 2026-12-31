package ui;

import models.Emlak;

import javax.swing.*;
import java.awt.*;
import java.awt.event.KeyEvent;

@SuppressWarnings("serial")
final class IlanDialog extends JDialog {
    private final JTextField ad = new JTextField(24);
    private final JTextField konum = new JTextField(24);
    private final JTextField fiyat = new JTextField(24);
    private final JTextField alan = new JTextField(24);
    private final JComboBox<String> tip = new JComboBox<>(
            new String[]{"Daire", "Villa", "Ev", "Arsa", "İşyeri", "Diğer"});
    private final JTextArea aciklama = new JTextArea(5, 24);
    private Emlak sonuc;

    IlanDialog(JFrame sahip, Emlak mevcut) {
        super(sahip, mevcut == null ? "Yeni İlan Ekle" : "İlanı Güncelle", true);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);

        JPanel icerik = new JPanel(new BorderLayout(0, 12));
        icerik.setBorder(BorderFactory.createEmptyBorder(16, 16, 16, 16));
        JPanel form = new JPanel(new GridLayout(5, 2, 8, 8));
        alanEkle(form, "İlan adı", ad);
        alanEkle(form, "Konum", konum);
        alanEkle(form, "Fiyat (₺)", fiyat);
        alanEkle(form, "Alan (m²)", alan);
        alanEkle(form, "Emlak tipi", tip);
        icerik.add(form, BorderLayout.NORTH);

        aciklama.setLineWrap(true);
        aciklama.setWrapStyleWord(true);
        JPanel aciklamaPaneli = new JPanel(new BorderLayout(0, 4));
        alanEkle(aciklamaPaneli, "Açıklama", aciklama);
        icerik.add(aciklamaPaneli, BorderLayout.CENTER);

        JButton iptal = new JButton("İptal");
        JButton kaydet = new JButton("Kaydet");
        iptal.addActionListener(e -> dispose());
        kaydet.addActionListener(e -> kaydet(mevcut == null ? 0 : mevcut.getId()));
        JPanel islemler = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        islemler.add(iptal);
        islemler.add(kaydet);
        icerik.add(islemler, BorderLayout.SOUTH);
        setContentPane(icerik);
        getRootPane().setDefaultButton(kaydet);
        getRootPane().registerKeyboardAction(e -> dispose(), KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
                JComponent.WHEN_IN_FOCUSED_WINDOW);

        if (mevcut != null) {
            ad.setText(mevcut.getAd());
            konum.setText(mevcut.getKonum());
            fiyat.setText(Double.toString(mevcut.getFiyat()));
            alan.setText(Double.toString(mevcut.getAlan()));
            if (((DefaultComboBoxModel<String>) tip.getModel()).getIndexOf(mevcut.getTip()) < 0) {
                tip.addItem(mevcut.getTip());
            }
            tip.setSelectedItem(mevcut.getTip());
            aciklama.setText(mevcut.getAciklama());
            aciklama.setCaretPosition(0);
        }
        pack();
        setLocationRelativeTo(sahip);
    }

    private static void alanEkle(JPanel panel, String etiket, JComponent alan) {
        JLabel label = new JLabel(etiket);
        label.setLabelFor(alan);
        panel.add(label, BorderLayout.NORTH);
        panel.add(alan instanceof JTextArea ? new JScrollPane(alan) : alan, BorderLayout.CENTER);
    }

    private void kaydet(int id) {
        try {
            double fiyatDegeri = sayiOku(fiyat.getText());
            double alanDegeri = sayiOku(alan.getText());
            String tipDegeri = (String) tip.getSelectedItem();
            if (Emlak.gecerliBilgiler(ad.getText(), konum.getText(), fiyatDegeri, alanDegeri, tipDegeri)) {
                sonuc = new Emlak(id, ad.getText(), konum.getText(), fiyatDegeri, alanDegeri,
                        tipDegeri, aciklama.getText());
                dispose();
                return;
            }
        } catch (NumberFormatException e) {
            // Geçersiz sayılar için de aynı form mesajı gösterilir.
        }
        JOptionPane.showMessageDialog(this, "İlan adı ve konum gerekli. Fiyat ve alan sonlu, pozitif sayılar olmalı.",
                "İlan bilgilerini kontrol edin", JOptionPane.WARNING_MESSAGE);
    }

    static double sayiOku(String metin) {
        String sayi = metin.strip().replace(',', '.');
        if (!sayi.matches("[+-]?(?:[0-9]+(?:\\.[0-9]*)?|\\.[0-9]+)(?:[eE][+-]?[0-9]+)?")) {
            throw new NumberFormatException();
        }
        double deger = Double.parseDouble(sayi);
        if (!Double.isFinite(deger)) {
            throw new NumberFormatException();
        }
        return deger;
    }

    Emlak sonucuGetir() {
        setVisible(true);
        return sonuc;
    }
}
