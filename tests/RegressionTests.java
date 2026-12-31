import models.AramaVeSiralamaAlg;
import models.BaglıListe;
import models.Emlak;
import models.IkiliAramaAgaci;
import models.Kuyruk;
import models.Yıgın;
import yonetici.EmlakYoneticisi;
import yonetici.EmlakYoneticisi.Siralama;

import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedList;
import java.util.List;
import java.util.Locale;
import java.util.NoSuchElementException;
import java.util.Random;
import java.util.stream.Stream;

public class RegressionTests {
    public static void main(String[] args) throws Exception {
        Path dizin = Files.createTempDirectory("dsa-regression-");
        Locale eskiDil = Locale.getDefault();
        try {
            veriYapilari();
            algoritmalar();
            ilanAkisi(dizin.resolve("akis.txt"));
            eskiDosya(dizin.resolve("eski.txt"));
            kayitHatalari(dizin);
            gecmisSiniri(dizin.resolve("gecmis.txt"));
            System.out.println("6 regression groups passed.");
        } finally {
            Locale.setDefault(eskiDil);
            try (Stream<Path> yollar = Files.walk(dizin)) {
                for (Path yol : yollar.sorted(Comparator.reverseOrder()).toList()) {
                    Files.delete(yol);
                }
            }
        }
    }

    private static void veriYapilari() {
        BaglıListe<String> liste = new BaglıListe<>();
        hataBekle(NoSuchElementException.class, () -> liste.iterator().next());
        liste.sonaEkle("b");
        liste.basaEkle("a");
        liste.indekseEkle(2, "c");
        bekle(liste.sil("c"), "Kuyruk düğümü silinmeli");
        liste.sonaEkle("d");
        bekle(liste.al(2).equals("d"), "Kuyruk düğümü güncellenmeli");
        bekle(liste.sil(2).equals("d") && liste.ilkiKaldir().equals("a"), "İndeks ve baştan silme");
        liste.ilkiKaldir();
        liste.sonaEkle(null);
        bekle(liste.içeriyor(null) && liste.sil((String) null) && liste.bosMu(), "Boş ve null öğeli liste");

        Kuyruk<Integer> kuyruk = new Kuyruk<>();
        kuyruk.ekle(1);
        kuyruk.ekle(2);
        bekle(kuyruk.cikart() == 1 && kuyruk.cikart() == 2 && kuyruk.bosMu(), "FIFO");
        hataBekle(NoSuchElementException.class, () -> kuyruk.iterator().next());

        Yıgın<Integer> yigin = new Yıgın<>();
        yigin.ekle(1);
        yigin.ekle(2);
        yigin.ekle(3);
        yigin.enEskiyiCikar();
        bekle(yigin.kopyala().cikart() == 3 && yigin.cikart() == 3 && yigin.cikart() == 2, "LIFO");
        hataBekle(NoSuchElementException.class, () -> yigin.iterator().next());

        IkiliAramaAgaci<Integer> agac = new IkiliAramaAgaci<>();
        List.of(4, 2, 6, 1, 3, 5, 7, 4).forEach(agac::ekle);
        bekle(agac.boyut() == 7 && agac.ara(4) && agac.sil(4) && !agac.ara(4), "İki çocuklu düğümü silme");
        bekle(agac.inOrder().equals(List.of(1, 2, 3, 5, 6, 7)), "Sıralı ağaç dolaşımı");
        bekle(agac.aralikAra(2, 6).equals(List.of(2, 3, 5, 6)), "Sınırları dahil aralık");
        bekle(agac.preOrder().get(0) == 5 && agac.postOrder().get(5) == 5, "Ağaç dolaşımları");
    }

    private static void algoritmalar() {
        Integer[] değerler = {8, 1, 4, 1, 0};
        Integer[] beklenen = {0, 1, 1, 4, 8};
        for (var sirala : List.<java.util.function.Consumer<Integer[]>>of(
                AramaVeSiralamaAlg::kabaçikSira, AramaVeSiralamaAlg::hizliSira, AramaVeSiralamaAlg::birlestirmeSira,
                AramaVeSiralamaAlg::secimSira, AramaVeSiralamaAlg::eklemeSira)) {
            Integer[] dizi = değerler.clone();
            sirala.accept(dizi);
            bekle(Arrays.equals(dizi, beklenen), "Sıralama algoritması");
            sirala.accept(new Integer[0]);
        }
        bekle(AramaVeSiralamaAlg.doğrusalAra(değerler, 4) == 2, "Doğrusal arama");
        bekle(AramaVeSiralamaAlg.ikiliAra(beklenen, 4) == 3
                && AramaVeSiralamaAlg.ikiliAra(beklenen, 7) == -1, "İkili arama");

        Random rastgele = new Random(1729);
        for (int i = 0; i < 100; i++) {
            Integer[] dizi = rastgele.ints(i, -20, 20).boxed().toArray(Integer[]::new);
            Integer[] referans = dizi.clone();
            Arrays.sort(referans);
            AramaVeSiralamaAlg.hizliSira(dizi);
            bekle(Arrays.equals(dizi, referans), "Quick Sort rastgele dizi");
        }
        Integer[] tekrarlar = new Integer[40_000];
        Arrays.fill(tekrarlar, 1);
        AramaVeSiralamaAlg.hizliSira(tekrarlar);
        var liste = new LinkedList<>(Arrays.asList(değerler));
        AramaVeSiralamaAlg.listeSira(liste);
        bekle(liste.equals(Arrays.asList(beklenen)), "Bağlı listede Merge Sort");
    }

    private static void ilanAkisi(Path dosya) {
        Locale.setDefault(Locale.US);
        EmlakYoneticisi y = new EmlakYoneticisi(dosya);
        bekle(y.getIstatistikler().toplam() == 0, "İlk açılış boş olmalı");
        bekle(!y.emlakEkle("İlan", "Konum", Double.NaN, 1, "Ev", ""), "NaN reddedilmeli");
        bekle(!y.emlakEkle("İlan", "Konum", 10, Double.POSITIVE_INFINITY, "Ev", ""), "Sonsuzluk reddedilmeli");
        bekle(y.emlakEkle("İNCİ | Daire", "IĞDIR", 10.125, 30.25, "Daire", "İlk satır\nİkinci | satır"), "İlk kayıt");
        bekle(y.emlakEkle("Ev", "İzmir", 10.125, 50, "Ev", ""), "Aynı fiyatlı ikinci kayıt");
        bekle(y.emlakEkle("Villa", "İzmir", 15, 60, "Villa", ""), "Üçüncü kayıt");
        bekle(y.favoriDurumunuDegistir(1), "Favori ekle");
        Emlak onceki = y.emlakBul(1);
        onceki.setFiyat(999);
        bekle(y.emlakBul(1).getFiyat() == 10.125, "Dışarı verilen ilan bağımsız olmalı");
        bekle(!y.emlakGuncelle(1, "", "IĞDIR", 20, 40, "Daire", ""), "Geçersiz güncelleme");
        bekle(y.emlakGuncelle(1, "İnci", "IĞDIR", 20, 40, "Daire", ""), "Geçerli güncelleme");
        bekle(y.emlakGuncelle(1, "İnci 2", "IĞDIR", 25, 45, "Daire", ""), "Ardışık güncelleme");
        bekle(y.gerialYap() && y.emlakBul(1).getFiyat() == 20, "Son güncelleme geri alınmalı");
        bekle(y.gerialYap() && y.emlakBul(1).getFiyat() == 10.125, "İlk güncelleme geri alınmalı");
        bekle(y.gerialYap() && !y.emlakBul(1).isFavosilerde(), "Eski favori değişikliği geri alınmalı");
        bekle(y.yineleYap() && y.yineleYap() && y.yineleYap() && y.emlakBul(1).getFiyat() == 25,
                "Favori ve iki güncelleme yinelenmeli");
        bekle(y.emlakBul(1).getEklemeTarihi() == onceki.getEklemeTarihi(), "Ekleme tarihi korunmalı");
        bekle(y.favoriDurumunuDegistir(2) && y.favorileriTemizle() && y.favorileriGetir().isEmpty(), "Toplu kaldırma");
        bekle(y.gerialYap() && y.favorileriGetir().size() == 2, "Toplu kaldırma tek işlemde geri alınmalı");
        bekle(y.emlakSil(1) && !y.yineleYapilabilir(), "Yeni işlem yineleme geçmişini sıfırlamalı");
        bekle(y.gerialYap() && kimlikler(y.tumEmlaklar()).equals(List.of(1, 2, 3)), "Silme geri alınınca sıra korunmalı");
        bekle(kimlikler(y.ara("inci", "ığdır", "Daire", 25, 25, 45, 45, Siralama.FIYAT_ARTAN)).equals(List.of(1)),
                "Türkçe arama ve dahil sınırlar");
        bekle(kimlikler(y.ara("", "izmir", null, 0, 30, 0, 100, Siralama.FIYAT_AZALAN)).equals(List.of(3, 2)),
                "Sıralama yalnızca filtreyi geçen ilanlara uygulanmalı");
        bekle(y.getIstatistikler().enDusukFiyat() == 10.125 && y.getIstatistikler().enYuksekFiyat() == 25,
                "Fiyat istatistikleri");
        bekle(y.emlakGuncelle(1, "İNCİ | Daire", "IĞDIR", 10.125, 30.25, "Daire", "İlk satır\nİkinci | satır"),
                "Ayraç ve çok satırlı metin");
        bekle(y.emlakSil(3), "En büyük ID'yi kaldır");

        Locale.setDefault(Locale.forLanguageTag("tr-TR"));
        EmlakYoneticisi yeniden = new EmlakYoneticisi(dosya);
        Emlak kayit = yeniden.emlakBul(1);
        bekle(kayit.getAd().equals("İNCİ | Daire") && kayit.getAciklama().equals("İlk satır\nİkinci | satır")
                && kayit.getFiyat() == 10.125 && kayit.isFavosilerde(), "Yeniden açılışta tüm alanlar korunmalı");
        bekle(yeniden.emlakBul(2).getAciklama().isEmpty(), "Boş açıklama korunmalı");
        bekle(yeniden.emlakEkle("Yeni", "Bursa", 1, 1, "Ev", "") && yeniden.emlakBul(4) != null,
                "Silinen ilan numarası yeniden kullanılmamalı");
    }

    private static void eskiDosya(Path dosya) throws Exception {
        Files.writeString(dosya, "7|Eski ilan|İzmir|100,12|45,50|Ev||false|123\n"
                + "8|Eski ilan 2|Ankara|350|80|Arsa|Bir | iki|true|124\n", StandardCharsets.UTF_8);
        EmlakYoneticisi y = new EmlakYoneticisi(dosya);
        bekle(y.emlakBul(7).getFiyat() == 100.12 && y.emlakBul(7).getAciklama().isEmpty(), "Eski Türkçe sayı formatı");
        bekle(y.emlakBul(8).getAciklama().equals("Bir | iki"), "Eski açıklamadaki ayraç");
        bekle(y.favoriDurumunuDegistir(7) && Files.readString(dosya).startsWith("DSA_Project|2|"),
                "Geçerli eski dosya ilk başarılı işlemde yükseltilmeli");
    }

    private static void kayitHatalari(Path dizin) throws Exception {
        Path bozuk = dizin.resolve("bozuk.txt");
        String gecersiz = "DSA_Project|2|3\nbozuk satır\n";
        Files.writeString(bozuk, gecersiz);
        hataBekle(UncheckedIOException.class, () -> new EmlakYoneticisi(bozuk));
        bekle(Files.readString(bozuk).equals(gecersiz), "Bozuk veri üzerine yazılmamalı");

        Path dosya = dizin.resolve("ayni.txt");
        EmlakYoneticisi birinci = new EmlakYoneticisi(dosya);
        EmlakYoneticisi ikinci = new EmlakYoneticisi(dosya);
        bekle(birinci.emlakEkle("Birinci", "İzmir", 1, 1, "Ev", ""), "İlk pencere yazabilmeli");
        hataBekle(UncheckedIOException.class, () -> ikinci.emlakEkle("İkinci", "İzmir", 1, 1, "Ev", ""));
        bekle(ikinci.tumEmlaklar().isEmpty() && !ikinci.gerialYapilabilir() && ikinci.sonIslemler().isEmpty(),
                "Çakışmada bellek ve geçmiş değişmemeli");
        Path kilit = dizin.resolve(".ayni.txt.lock");
        Files.delete(kilit);
        Files.createDirectory(kilit);
        hataBekle(UncheckedIOException.class, birinci::gerialYap);
        bekle(birinci.emlakBul(1) != null && birinci.gerialYapilabilir() && !birinci.yineleYapilabilir(),
                "Başarısız geri alma yığını değiştirmemeli");
        Files.delete(kilit);
        bekle(birinci.gerialYap() && new EmlakYoneticisi(dosya).tumEmlaklar().isEmpty(),
                "Kayıt sorunu giderilince aynı işlem yeniden denenebilmeli");
    }

    private static void gecmisSiniri(Path dosya) {
        EmlakYoneticisi y = new EmlakYoneticisi(dosya);
        for (int i = 0; i < 51; i++) {
            bekle(y.emlakEkle("İlan " + i, "Ankara", i + 1, 100, "Ev", ""), "İlan ekleme");
        }
        bekle(y.sonIslemler().size() == 10 && y.sonIslemler().get(0).endsWith("50"), "Son 10 işlem");
        for (int i = 0; i < 50; i++) {
            bekle(y.gerialYap(), "Son 50 işlem erişilebilir olmalı");
        }
        bekle(!y.gerialYap() && kimlikler(y.tumEmlaklar()).equals(List.of(1)), "Yalnız en eski işlem düşürülmeli");
    }

    private static List<Integer> kimlikler(List<Emlak> ilanlar) {
        return ilanlar.stream().map(Emlak::getId).toList();
    }

    private static void hataBekle(Class<? extends RuntimeException> tur, Runnable islem) {
        try {
            islem.run();
        } catch (RuntimeException e) {
            if (tur.isInstance(e)) {
                return;
            }
            throw e;
        }
        throw new AssertionError(tur.getSimpleName() + " bekleniyordu");
    }

    private static void bekle(boolean kosul, String mesaj) {
        if (!kosul) {
            throw new AssertionError(mesaj);
        }
    }
}
