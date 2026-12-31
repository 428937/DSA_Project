package yonetici;

import models.AramaVeSiralamaAlg;
import models.BaglıListe;
import models.Emlak;
import models.IkiliAramaAgaci;
import models.Kuyruk;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import yonetici.GeriyeAlYineleSistemi.Degisiklik;
import yonetici.GeriyeAlYineleSistemi.Islem;

public class EmlakYoneticisi {
    public enum Siralama {
        VARSAYILAN("İlan sırası"), FIYAT_ARTAN("Fiyat (artan)"), FIYAT_AZALAN("Fiyat (azalan)"),
        ALAN_ARTAN("Alan (artan)"), ORAN_ARTAN("Fiyat / alan");

        private final String etiket;

        Siralama(String etiket) {
            this.etiket = etiket;
        }

        @Override
        public String toString() {
            return etiket;
        }
    }

    public record Istatistikler(int toplam, int favoriler, double ortalamaFiyat, double ortalamaAlan,
                               double enDusukFiyat, double enYuksekFiyat) {}

    private static final Locale TURKCE = Locale.forLanguageTag("tr-TR");
    private static final int MAX_SON_ISLEM = 10;

    private final Path dosya;
    private final GeriyeAlYineleSistemi gecmis = new GeriyeAlYineleSistemi();
    private final Kuyruk<String> sonIslemler = new Kuyruk<>();
    private BaglıListe<Emlak> ilanlar;
    private IkiliAramaAgaci<Emlak> fiyatAgaci;
    private int sonId;
    private byte[] dosyaIcerigi;

    public EmlakYoneticisi() {
        this(Path.of("data", "ilanlar.txt"));
    }

    public EmlakYoneticisi(Path dosya) {
        this.dosya = dosya.toAbsolutePath().normalize();
        try {
            VeriYukleme.Veri veri = VeriYukleme.yukle(this.dosya);
            ilanlar = veri.ilanlar();
            sonId = veri.sonId();
            dosyaIcerigi = veri.icerik();
            fiyatAgaci = fiyatAgaciOlustur(ilanlar);
        } catch (IOException e) {
            throw new UncheckedIOException("İlan dosyası okunamadı: " + e.getMessage(), e);
        }
    }

    public boolean emlakEkle(String ad, String konum, double fiyat, double alan, String tip, String aciklama) {
        if (!Emlak.gecerliBilgiler(ad, konum, fiyat, alan, tip)) {
            return false;
        }
        if (sonId == Integer.MAX_VALUE) {
            throw new IllegalStateException("İlan numarası sınırına ulaşıldı.");
        }
        Emlak ilan = yeniIlan(sonId + 1, ad, konum, fiyat, alan, tip, aciklama);
        yeniIslem(new Islem("İlan eklendi: " + ilan.getAd(), new Degisiklik(null, ilan, ilanlar.boyut())),
                ilan.getId());
        return true;
    }

    public boolean emlakGuncelle(int id, String ad, String konum, double fiyat, double alan,
                                 String tip, String aciklama) {
        int indeks = ilanIndeksi(id);
        if (indeks < 0 || !Emlak.gecerliBilgiler(ad, konum, fiyat, alan, tip)) {
            return false;
        }
        Emlak onceki = ilanlar.al(indeks);
        Emlak sonraki = yeniIlan(id, ad, konum, fiyat, alan, tip, aciklama);
        sonraki.setFavorilerde(onceki.isFavosilerde());
        sonraki.setEklemeTarihi(onceki.getEklemeTarihi());
        yeniIslem(new Islem("İlan güncellendi: " + sonraki.getAd(), new Degisiklik(onceki, sonraki, indeks)),
                sonId);
        return true;
    }

    public boolean emlakSil(int id) {
        int indeks = ilanIndeksi(id);
        if (indeks < 0) {
            return false;
        }
        Emlak ilan = ilanlar.al(indeks);
        yeniIslem(new Islem("İlan silindi: " + ilan.getAd(), new Degisiklik(ilan, null, indeks)), sonId);
        return true;
    }

    public boolean favoriDurumunuDegistir(int id) {
        int indeks = ilanIndeksi(id);
        if (indeks < 0) {
            return false;
        }
        Emlak onceki = ilanlar.al(indeks);
        Emlak sonraki = new Emlak(onceki);
        sonraki.setFavorilerde(!onceki.isFavosilerde());
        String aciklama = sonraki.isFavosilerde() ? "Favorilere eklendi: " : "Favorilerden çıkarıldı: ";
        yeniIslem(new Islem(aciklama + sonraki.getAd(), new Degisiklik(onceki, sonraki, indeks)), sonId);
        return true;
    }

    public boolean favorileriTemizle() {
        List<Degisiklik> degisiklikler = new ArrayList<>();
        int indeks = 0;
        for (Emlak ilan : ilanlar) {
            if (ilan.isFavosilerde()) {
                Emlak sonraki = new Emlak(ilan);
                sonraki.setFavorilerde(false);
                degisiklikler.add(new Degisiklik(ilan, sonraki, indeks));
            }
            indeks++;
        }
        if (degisiklikler.isEmpty()) {
            return false;
        }
        yeniIslem(new Islem("Favoriler temizlendi", degisiklikler), sonId);
        return true;
    }

    public Emlak emlakBul(int id) {
        for (Emlak ilan : ilanlar) {
            if (ilan.getId() == id) {
                return new Emlak(ilan);
            }
        }
        return null;
    }

    public List<Emlak> tumEmlaklar() {
        return ara("", "", null, 0, Double.MAX_VALUE, 0, Double.MAX_VALUE, Siralama.VARSAYILAN);
    }

    public List<Emlak> ara(String ad, String konum, String tip, double minFiyat, double maxFiyat,
                           double minAlan, double maxAlan, Siralama siralama) {
        String arananAd = aramaMetni(ad);
        String arananKonum = aramaMetni(konum);
        List<Emlak> sonuc = new ArrayList<>();
        for (Emlak ilan : ilanlar) {
            if (aramaMetni(ilan.getAd()).contains(arananAd)
                    && aramaMetni(ilan.getKonum()).contains(arananKonum)
                    && (tip == null || tip.equals(ilan.getTip()))
                    && ilan.getFiyat() >= minFiyat && ilan.getFiyat() <= maxFiyat
                    && ilan.getAlan() >= minAlan && ilan.getAlan() <= maxAlan) {
                sonuc.add(new Emlak(ilan));
            }
        }
        switch (siralama) {
            case FIYAT_ARTAN -> AramaVeSiralamaAlg.listeSira(sonuc);
            case FIYAT_AZALAN -> {
                AramaVeSiralamaAlg.listeSira(sonuc);
                Collections.reverse(sonuc);
            }
            case ALAN_ARTAN -> sonuc.sort(Comparator.comparingDouble(Emlak::getAlan));
            case ORAN_ARTAN -> sonuc.sort(Comparator.comparingDouble(Emlak::getFiyatAlanOrani));
            case VARSAYILAN -> { }
        }
        return sonuc;
    }

    public List<Emlak> favorileriGetir() {
        List<Emlak> favoriler = new ArrayList<>();
        for (Emlak ilan : ilanlar) {
            if (ilan.isFavosilerde()) {
                favoriler.add(new Emlak(ilan));
            }
        }
        return favoriler;
    }

    public Set<String> tumTipCesitleri() {
        Set<String> tipler = new LinkedHashSet<>();
        for (Emlak ilan : ilanlar) {
            tipler.add(ilan.getTip());
        }
        return tipler;
    }

    public Istatistikler getIstatistikler() {
        double ortalamaFiyat = 0;
        double ortalamaAlan = 0;
        int favoriler = 0;
        int adet = 0;
        for (Emlak ilan : ilanlar) {
            adet++;
            ortalamaFiyat += (ilan.getFiyat() - ortalamaFiyat) / adet;
            ortalamaAlan += (ilan.getAlan() - ortalamaAlan) / adet;
            if (ilan.isFavosilerde()) {
                favoriler++;
            }
        }
        if (adet == 0) {
            return new Istatistikler(0, 0, 0, 0, 0, 0);
        }
        return new Istatistikler(adet, favoriler, ortalamaFiyat, ortalamaAlan,
                fiyatAgaci.enKucuk().getFiyat(), fiyatAgaci.enBuyuk().getFiyat());
    }

    public List<String> sonIslemler() {
        List<String> sonuc = new ArrayList<>();
        sonIslemler.forEach(sonuc::add);
        Collections.reverse(sonuc);
        return sonuc;
    }

    public boolean gerialYapilabilir() {
        return gecmis.bekleyenGeriAl() != null;
    }

    public boolean yineleYapilabilir() {
        return gecmis.bekleyenYinele() != null;
    }

    public boolean gerialYap() {
        Islem islem = gecmis.bekleyenGeriAl();
        if (islem == null) {
            return false;
        }
        uygula(islem, true, sonId);
        gecmis.geriAlindi();
        islemEkle("Geri alındı: " + islem.aciklama());
        return true;
    }

    public boolean yineleYap() {
        Islem islem = gecmis.bekleyenYinele();
        if (islem == null) {
            return false;
        }
        uygula(islem, false, sonId);
        gecmis.yinelendi();
        islemEkle("Yinelendi: " + islem.aciklama());
        return true;
    }

    private static Emlak yeniIlan(int id, String ad, String konum, double fiyat, double alan,
                                  String tip, String aciklama) {
        return new Emlak(id, ad.strip(), konum.strip(), fiyat, alan, tip.strip(), aciklama == null ? "" : aciklama);
    }

    private static String aramaMetni(String deger) {
        return Normalizer.normalize(deger.strip(), Normalizer.Form.NFC).toLowerCase(TURKCE);
    }

    private int ilanIndeksi(int id) {
        int indeks = 0;
        for (Emlak ilan : ilanlar) {
            if (ilan.getId() == id) {
                return indeks;
            }
            indeks++;
        }
        return -1;
    }

    private void yeniIslem(Islem islem, int yeniSonId) {
        uygula(islem, false, yeniSonId);
        gecmis.kayitEkle(islem);
        islemEkle(islem.aciklama());
    }

    private void uygula(Islem islem, boolean geriye, int yeniSonId) {
        List<Emlak> taslak = new ArrayList<>();
        ilanlar.forEach(taslak::add);
        for (Degisiklik degisiklik : islem.degisiklikler()) {
            Emlak kaynak = geriye ? degisiklik.sonraki() : degisiklik.onceki();
            Emlak hedef = geriye ? degisiklik.onceki() : degisiklik.sonraki();
            if (hedef == null) {
                taslak.remove(degisiklik.indeks());
            } else if (kaynak == null) {
                taslak.add(degisiklik.indeks(), hedef);
            } else {
                taslak.set(degisiklik.indeks(), hedef);
            }
        }

        BaglıListe<Emlak> yeniIlanlar = new BaglıListe<>();
        taslak.forEach(yeniIlanlar::sonaEkle);
        IkiliAramaAgaci<Emlak> yeniAgac = fiyatAgaciOlustur(yeniIlanlar);
        try {
            dosyaIcerigi = VeriYukleme.kaydet(dosya, yeniIlanlar, yeniSonId, dosyaIcerigi);
        } catch (IOException e) {
            throw new UncheckedIOException("İlan dosyası kaydedilemedi: " + e.getMessage(), e);
        }
        ilanlar = yeniIlanlar;
        fiyatAgaci = yeniAgac;
        sonId = yeniSonId;
    }

    private static IkiliAramaAgaci<Emlak> fiyatAgaciOlustur(Iterable<Emlak> ilanlar) {
        List<Emlak> sirali = new ArrayList<>();
        ilanlar.forEach(sirali::add);
        AramaVeSiralamaAlg.listeSira(sirali);
        IkiliAramaAgaci<Emlak> agac = new IkiliAramaAgaci<>();
        dengeliEkle(agac, sirali, 0, sirali.size());
        return agac;
    }

    private static void dengeliEkle(IkiliAramaAgaci<Emlak> agac, List<Emlak> sirali, int bas, int son) {
        if (bas >= son) {
            return;
        }
        int orta = bas + (son - bas) / 2;
        agac.ekle(sirali.get(orta));
        dengeliEkle(agac, sirali, bas, orta);
        dengeliEkle(agac, sirali, orta + 1, son);
    }

    private void islemEkle(String aciklama) {
        if (sonIslemler.boyut() == MAX_SON_ISLEM) {
            sonIslemler.cikart();
        }
        sonIslemler.ekle(aciklama);
    }
}
