package yonetici;

import models.Emlak;
import models.Yıgın;

import java.util.List;

final class GeriyeAlYineleSistemi {
    private static final int MAX_ISLEM = 50;

    record Degisiklik(Emlak onceki, Emlak sonraki, int indeks) {}

    record Islem(String aciklama, List<Degisiklik> degisiklikler) {
        Islem(String aciklama, Degisiklik degisiklik) {
            this(aciklama, List.of(degisiklik));
        }
    }

    private final Yıgın<Islem> gerial = new Yıgın<>();
    private final Yıgın<Islem> yinele = new Yıgın<>();

    void kayitEkle(Islem islem) {
        gerial.ekle(islem);
        if (gerial.boyut() > MAX_ISLEM) {
            gerial.enEskiyiCikar();
        }
        yinele.temizle();
    }

    Islem bekleyenGeriAl() {
        return gerial.bosMu() ? null : gerial.tepe();
    }

    Islem bekleyenYinele() {
        return yinele.bosMu() ? null : yinele.tepe();
    }

    void geriAlindi() {
        yinele.ekle(gerial.cikart());
    }

    void yinelendi() {
        gerial.ekle(yinele.cikart());
    }
}
