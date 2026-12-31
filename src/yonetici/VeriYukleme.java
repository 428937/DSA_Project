package yonetici;

import models.BaglıListe;
import models.Emlak;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.InputStreamReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.channels.OverlappingFileLockException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.Arrays;
import java.util.Base64;
import java.util.HashSet;
import java.util.Set;

final class VeriYukleme {
    private static final String BASLIK = "DSA_Project|2";

    record Veri(BaglıListe<Emlak> ilanlar, int sonId, byte[] icerik) {}

    private VeriYukleme() {}

    static Veri yukle(Path dosya) throws IOException {
        BaglıListe<Emlak> ilanlar = new BaglıListe<>();
        Set<Integer> kullanilanIdler = new HashSet<>();
        byte[] icerik = icerigiOku(dosya);
        if (icerik == null) {
            return new Veri(ilanlar, 0, null);
        }
        int sonId = 0;
        try (BufferedReader okuyucu = new BufferedReader(new InputStreamReader(
                new ByteArrayInputStream(icerik), StandardCharsets.UTF_8.newDecoder()))) {
            String satir = okuyucu.readLine();
            boolean yeniFormat = satir != null && satir.startsWith(BASLIK + "|");
            int satirNo = 1;
            if (yeniFormat) {
                try {
                    sonId = Integer.parseInt(satir.substring(BASLIK.length() + 1));
                    if (sonId < 0) {
                        throw new IllegalArgumentException();
                    }
                } catch (IllegalArgumentException e) {
                    throw new IOException("Geçersiz veri dosyası başlığı: " + dosya, e);
                }
                satir = okuyucu.readLine();
                satirNo++;
            }
            while (satir != null) {
                if (!satir.isBlank()) {
                    try {
                        Emlak ilan = satirdanOku(satir, yeniFormat);
                        if (ilan.getId() <= 0 || !kullanilanIdler.add(ilan.getId())
                                || (yeniFormat && ilan.getId() > sonId)) {
                            throw new IllegalArgumentException("Geçersiz veya tekrarlanan ilan numarası");
                        }
                        ilanlar.sonaEkle(ilan);
                        sonId = Math.max(sonId, ilan.getId());
                    } catch (IllegalArgumentException e) {
                        throw new IOException("Geçersiz ilan kaydı (" + dosya + ", satır " + satirNo + ").", e);
                    }
                }
                satir = okuyucu.readLine();
                satirNo++;
            }
        }
        return new Veri(ilanlar, sonId, icerik);
    }

    static byte[] kaydet(Path dosya, Iterable<Emlak> ilanlar, int sonId, byte[] beklenenIcerik) throws IOException {
        Path dizin = dosya.getParent();
        Files.createDirectories(dizin);
        Path kilitDosyasi = dosya.resolveSibling("." + dosya.getFileName() + ".lock");
        try (FileChannel kanal = FileChannel.open(kilitDosyasi, StandardOpenOption.CREATE, StandardOpenOption.WRITE);
             FileLock kilit = kanal.tryLock()) {
            if (kilit == null) {
                throw new IOException("Dosya başka bir uygulama oturumunda kaydediliyor.");
            }
            if (!Arrays.equals(beklenenIcerik, icerigiOku(dosya))) {
                throw new IOException("İlan dosyası başka bir oturumda değişti. Uygulamayı yeniden açın.");
            }
            return dosyayiDegistir(dosya, ilanlar, sonId);
        } catch (OverlappingFileLockException e) {
            throw new IOException("Dosya başka bir uygulama oturumunda kaydediliyor.", e);
        }
    }

    private static byte[] icerigiOku(Path dosya) throws IOException {
        try {
            return Files.readAllBytes(dosya);
        } catch (NoSuchFileException e) {
            if (Files.notExists(dosya, LinkOption.NOFOLLOW_LINKS)) {
                return null;
            }
            throw e;
        }
    }

    private static byte[] dosyayiDegistir(Path dosya, Iterable<Emlak> ilanlar, int sonId) throws IOException {
        Path gecici = Files.createTempFile(dosya.getParent(), ".ilanlar-", ".tmp");
        try {
            try (BufferedWriter yazici = Files.newBufferedWriter(gecici, StandardCharsets.UTF_8)) {
                yazici.write(BASLIK + "|" + sonId);
                yazici.newLine();
                for (Emlak ilan : ilanlar) {
                    yazici.write(String.join("|", Integer.toString(ilan.getId()), kodla(ilan.getAd()),
                            kodla(ilan.getKonum()), Double.toString(ilan.getFiyat()), Double.toString(ilan.getAlan()),
                            kodla(ilan.getTip()), kodla(ilan.getAciklama()), Boolean.toString(ilan.isFavosilerde()),
                            Long.toString(ilan.getEklemeTarihi())));
                    yazici.newLine();
                }
            }
            byte[] icerik = Files.readAllBytes(gecici);
            try {
                Files.move(gecici, dosya, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(gecici, dosya, StandardCopyOption.REPLACE_EXISTING);
            }
            return icerik;
        } finally {
            Files.deleteIfExists(gecici);
        }
    }

    private static Emlak satirdanOku(String satir, boolean yeniFormat) {
        String[] alanlar = satir.split("\\|", -1);
        if (alanlar.length < 9 || (yeniFormat && alanlar.length != 9)) {
            throw new IllegalArgumentException("Geçersiz alan sayısı");
        }
        int favoriIndeksi = alanlar.length - 2;
        String aciklama = String.join("|", Arrays.copyOfRange(alanlar, 6, favoriIndeksi));
        double fiyat = sayiOku(alanlar[3], yeniFormat);
        double alan = sayiOku(alanlar[4], yeniFormat);
        String ad = metinOku(alanlar[1], yeniFormat);
        String konum = metinOku(alanlar[2], yeniFormat);
        String tip = metinOku(alanlar[5], yeniFormat);
        String favori = alanlar[favoriIndeksi];
        if (!Emlak.gecerliBilgiler(ad, konum, fiyat, alan, tip)
                || (!favori.equals("true") && !favori.equals("false"))) {
            throw new IllegalArgumentException("Geçersiz ilan bilgisi");
        }
        Emlak ilan = new Emlak(Integer.parseInt(alanlar[0]), ad, konum, fiyat, alan, tip,
                metinOku(aciklama, yeniFormat));
        ilan.setFavorilerde(Boolean.parseBoolean(favori));
        ilan.setEklemeTarihi(Long.parseLong(alanlar[favoriIndeksi + 1]));
        return ilan;
    }

    private static double sayiOku(String deger, boolean yeniFormat) {
        return Double.parseDouble(yeniFormat ? deger : deger.replace(',', '.'));
    }

    private static String kodla(String deger) {
        return Base64.getEncoder().encodeToString(deger.getBytes(StandardCharsets.UTF_8));
    }

    private static String metinOku(String deger, boolean yeniFormat) {
        if (!yeniFormat) {
            return deger;
        }
        try {
            return StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(Base64.getDecoder().decode(deger))).toString();
        } catch (java.nio.charset.CharacterCodingException e) {
            throw new IllegalArgumentException("Geçersiz UTF-8 metni", e);
        }
    }
}
