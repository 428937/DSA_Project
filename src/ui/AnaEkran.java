package ui;

import models.Emlak;
import yonetici.EmlakYoneticisi;
import yonetici.EmlakYoneticisi.Istatistikler;

import javax.swing.*;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.io.UncheckedIOException;
import java.text.NumberFormat;
import java.util.Locale;
import java.util.function.BooleanSupplier;

@SuppressWarnings("serial")
public final class AnaEkran extends JFrame {
    private final EmlakYoneticisi yonetici;
    private final NumberFormat sayi = NumberFormat.getNumberInstance(Locale.forLanguageTag("tr-TR"));
    private final JTabbedPane sekmeler = new JTabbedPane();
    private final JLabel durum = new JLabel(" ");
    private final JLabel ozet = new JLabel(" ");
    private final DefaultListModel<String> etkinlikModeli = new DefaultListModel<>();
    private final DefaultTableModel tabloModeli = new DefaultTableModel(
            new String[]{"ID", "İlan adı", "Konum", "Fiyat (₺)", "Alan (m²)", "Tip", "Fiyat / m²", "Favori"}, 0) {
        @Override
        public boolean isCellEditable(int satir, int sutun) {
            return false;
        }

        @Override
        public Class<?> getColumnClass(int sutun) {
            return switch (sutun) {
                case 0 -> Integer.class;
                case 3, 4, 6 -> Double.class;
                default -> String.class;
            };
        }
    };

    private final JTable tablo = new JTable(tabloModeli);
    private final JButton detay = buton("Detay", this::detayGoster);
    private final JButton guncelle = buton("Güncelle", () -> ilanFormu(seciliIlan()));
    private final JButton sil = buton("Sil", this::sil);
    private final JButton favori = buton("Favoriye Ekle", this::favoriDegistir);
    private final JButton geriAl = buton("Geri Al", this::geriAl);
    private final JButton yinele = buton("Yinele", this::yinele);
    private final AramaFiltrelePanel aramaPaneli;
    private final FavoriListesiPanel favoriPaneli;

    public AnaEkran(EmlakYoneticisi yonetici) {
        super("Emlak İlanları");
        this.yonetici = yonetici;
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        sayi.setMaximumFractionDigits(2);

        JPanel icerik = new JPanel(new BorderLayout(0, 10));
        icerik.setBorder(BorderFactory.createEmptyBorder(14, 14, 14, 14));
        JPanel ust = new JPanel(new BorderLayout(0, 8));
        JLabel baslik = new JLabel("Emlak İlanları");
        baslik.setFont(baslik.getFont().deriveFont(Font.BOLD, 23f));
        ust.add(baslik, BorderLayout.NORTH);
        JPanel araclar = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        araclar.add(buton("Yeni İlan Ekle", () -> ilanFormu(null)));
        araclar.add(detay);
        araclar.add(guncelle);
        araclar.add(sil);
        araclar.add(favori);
        araclar.add(geriAl);
        araclar.add(yinele);
        geriAl.setToolTipText("Ctrl+Z");
        yinele.setToolTipText("Ctrl+Y");
        ust.add(araclar, BorderLayout.CENTER);
        icerik.add(ust, BorderLayout.NORTH);

        tablo.setAutoCreateRowSorter(true);
        tablo.setFillsViewportHeight(true);
        tablo.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        tablo.setRowHeight(Math.max(30, tablo.getRowHeight()));
        tablo.setShowVerticalLines(false);
        int[] sutunGenislikleri = {48, 252, 168, 119, 90, 91, 126, 71};
        for (int i = 0; i < sutunGenislikleri.length; i++) {
            tablo.getColumnModel().getColumn(i).setPreferredWidth(sutunGenislikleri[i]);
        }
        tablo.getColumnModel().getColumn(0).setMaxWidth(65);
        tablo.getColumnModel().getColumn(7).setMaxWidth(85);
        DefaultTableCellRenderer hucre = new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable tablo, Object deger, boolean secili,
                                                           boolean odak, int satir, int sutun) {
                Object metin = deger instanceof Double sayisal ? formatla(sayisal) : deger;
                super.getTableCellRendererComponent(tablo, metin, secili, odak, satir, sutun);
                setHorizontalAlignment(deger instanceof Number ? SwingConstants.RIGHT : SwingConstants.LEFT);
                setBorder(BorderFactory.createCompoundBorder(getBorder(),
                        BorderFactory.createEmptyBorder(0, 7, 0, 7)));
                return this;
            }
        };
        tablo.setDefaultRenderer(String.class, hucre);
        tablo.setDefaultRenderer(Number.class, hucre);
        tablo.setDefaultRenderer(Double.class, hucre);
        tablo.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                secimiGuncelle();
            }
        });
        sekmeler.addTab("İlanlar", new JScrollPane(tablo));
        aramaPaneli = new AramaFiltrelePanel(yonetici, this::secimiGuncelle);
        sekmeler.addTab("Arama ve Filtreleme", aramaPaneli);
        favoriPaneli = new FavoriListesiPanel(yonetici, this::secimiGuncelle, this::islemYap);
        sekmeler.addTab("Favoriler", favoriPaneli);
        sekmeler.addTab("İstatistikler", istatistikPaneli());
        sekmeler.addChangeListener(e -> secimiGuncelle());
        icerik.add(sekmeler, BorderLayout.CENTER);
        icerik.add(durum, BorderLayout.SOUTH);
        setContentPane(icerik);

        kisayolEkle(KeyStroke.getKeyStroke(KeyEvent.VK_Z, InputEvent.CTRL_DOWN_MASK), "geriAl", geriAl);
        kisayolEkle(KeyStroke.getKeyStroke(KeyEvent.VK_Y, InputEvent.CTRL_DOWN_MASK), "yinele", yinele);
        // Delete yalnızca ilan tablosu odaktayken ilanı siler.
        tablo.registerKeyboardAction(e -> sil.doClick(), KeyStroke.getKeyStroke(KeyEvent.VK_DELETE, 0),
                JComponent.WHEN_FOCUSED);

        ekranYenile();
        setMinimumSize(new Dimension(840, 510));
        setSize(1040, 640);
        setLocationRelativeTo(null);
    }

    private static JButton buton(String etiket, Runnable islem) {
        JButton buton = new JButton(etiket);
        buton.addActionListener(e -> islem.run());
        return buton;
    }

    private void kisayolEkle(KeyStroke tus, String ad, JButton buton) {
        getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(tus, ad);
        getRootPane().getActionMap().put(ad, new AbstractAction() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                if (!(KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner()
                        instanceof javax.swing.text.JTextComponent)) {
                    buton.doClick();
                }
            }
        });
    }

    private JPanel istatistikPaneli() {
        JPanel panel = new JPanel(new BorderLayout(8, 8));
        panel.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        panel.add(ozet, BorderLayout.NORTH);
        JScrollPane kaydirma = new JScrollPane(new JList<>(etkinlikModeli));
        kaydirma.setBorder(BorderFactory.createTitledBorder("Son İşlemler"));
        panel.add(kaydirma, BorderLayout.CENTER);
        return panel;
    }

    private void ilanFormu(Emlak mevcut) {
        Emlak veri = new IlanDialog(this, mevcut).sonucuGetir();
        if (veri == null) {
            return;
        }
        if (mevcut == null) {
            islemYap(() -> yonetici.emlakEkle(veri.getAd(), veri.getKonum(), veri.getFiyat(),
                    veri.getAlan(), veri.getTip(), veri.getAciklama()));
        } else {
            islemYap(() -> yonetici.emlakGuncelle(veri.getId(), veri.getAd(), veri.getKonum(),
                    veri.getFiyat(), veri.getAlan(), veri.getTip(), veri.getAciklama()));
        }
    }

    private void sil() {
        Emlak ilan = seciliIlan();
        if (ilan != null && JOptionPane.showConfirmDialog(this,
                "Seçili ilan silinsin mi?", "İlanı Sil", JOptionPane.YES_NO_OPTION) == JOptionPane.YES_OPTION) {
            islemYap(() -> yonetici.emlakSil(ilan.getId()));
        }
    }

    private void favoriDegistir() {
        Emlak ilan = seciliIlan();
        if (ilan != null) {
            islemYap(() -> yonetici.favoriDurumunuDegistir(ilan.getId()));
        }
    }

    private void detayGoster() {
        Emlak ilan = seciliIlan();
        if (ilan == null) {
            return;
        }
        JTextArea metin = new JTextArea(10, 36);
        metin.setEditable(false);
        metin.setLineWrap(true);
        metin.setWrapStyleWord(true);
        metin.setText(ilan.getAd() + "\n" + ilan.getKonum() + " · " + ilan.getTip()
                + "\n" + formatla(ilan.getFiyat()) + " ₺ · " + formatla(ilan.getAlan()) + " m²"
                + "\n" + formatla(ilan.getFiyatAlanOrani()) + " ₺/m²\n\n"
                + (ilan.getAciklama().isBlank() ? "Açıklama eklenmemiş." : ilan.getAciklama()));
        metin.setCaretPosition(0);
        JOptionPane.showMessageDialog(this, new JScrollPane(metin), "İlan Detayı", JOptionPane.PLAIN_MESSAGE);
    }

    private void islemYap(BooleanSupplier islem) {
        try {
            if (islem.getAsBoolean()) {
                ekranYenile();
            } else {
                JOptionPane.showMessageDialog(this, "İşlem uygulanamadı.", "İlan İşlemleri",
                        JOptionPane.WARNING_MESSAGE);
            }
        } catch (UncheckedIOException | IllegalStateException e) {
            JOptionPane.showMessageDialog(this, e.getMessage(), "İşlem Kaydedilemedi", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void geriAl() {
        islemYap(yonetici::gerialYap);
    }

    private void yinele() {
        islemYap(yonetici::yineleYap);
    }

    private Emlak tablodakiSecim() {
        int satir = tablo.getSelectedRow();
        if (satir < 0) {
            return null;
        }
        return yonetici.emlakBul((Integer) tabloModeli.getValueAt(tablo.convertRowIndexToModel(satir), 0));
    }

    private Emlak seciliIlan() {
        return switch (sekmeler.getSelectedIndex()) {
            case 0 -> tablodakiSecim();
            case 1 -> aramaPaneli.seciliIlan();
            case 2 -> favoriPaneli.seciliIlan();
            default -> null;
        };
    }

    private void secimiGuncelle() {
        Emlak secili = seciliIlan();
        detay.setEnabled(secili != null);
        guncelle.setEnabled(secili != null);
        sil.setEnabled(secili != null);
        favori.setEnabled(secili != null);
        favori.setText(secili != null && secili.isFavosilerde() ? "Favoriden Çıkar" : "Favoriye Ekle");
        geriAl.setEnabled(yonetici.gerialYapilabilir());
        yinele.setEnabled(yonetici.yineleYapilabilir());
    }

    private void ekranYenile() {
        int eskiSatir = tablo.getSelectedRow();
        Integer seciliId = eskiSatir < 0 ? null
                : (Integer) tabloModeli.getValueAt(tablo.convertRowIndexToModel(eskiSatir), 0);
        tabloModeli.setRowCount(0);
        int seciliModelSatiri = -1;
        for (Emlak ilan : yonetici.tumEmlaklar()) {
            if (seciliId != null && ilan.getId() == seciliId) {
                seciliModelSatiri = tabloModeli.getRowCount();
            }
            tabloModeli.addRow(new Object[]{ilan.getId(), ilan.getAd(), ilan.getKonum(), ilan.getFiyat(),
                    ilan.getAlan(), ilan.getTip(), ilan.getFiyatAlanOrani(), ilan.isFavosilerde() ? "Evet" : ""});
        }
        if (seciliModelSatiri >= 0) {
            int satir = tablo.convertRowIndexToView(seciliModelSatiri);
            tablo.setRowSelectionInterval(satir, satir);
        }
        aramaPaneli.listeyiYenile();
        favoriPaneli.listeyiYenile();

        Istatistikler bilgi = yonetici.getIstatistikler();
        var sonIslemler = yonetici.sonIslemler();
        durum.setText(bilgi.toplam() + " ilan · " + bilgi.favoriler() + " favori");
        if (bilgi.toplam() == 0) {
            ozet.setText("İstatistikleri görmek için bir ilan ekleyin.");
        } else {
            ozet.setText("<html>" + bilgi.toplam() + " ilan · " + bilgi.favoriler() + " favori<br>"
                    + "Ortalama fiyat " + formatla(bilgi.ortalamaFiyat()) + " ₺ · Ortalama alan "
                    + formatla(bilgi.ortalamaAlan()) + " m²<br>"
                    + "Fiyat aralığı " + formatla(bilgi.enDusukFiyat()) + " – "
                    + formatla(bilgi.enYuksekFiyat()) + " ₺</html>");
        }
        etkinlikModeli.clear();
        etkinlikModeli.addAll(sonIslemler);
        secimiGuncelle();
    }

    private String formatla(double deger) {
        return sayi.format(deger);
    }
}
