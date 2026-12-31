package models;

import java.io.Serializable;
import java.util.Iterator;
import java.util.NoSuchElementException;
import java.util.Objects;

// Yıgın (Stack) - LIFO (Last In First Out) veri yapısı
public class Yıgın<T> implements Serializable, Iterable<T> {
    private static final long serialVersionUID = 1L;
    
    // İç sınıf: Düğüm
    private class Dugum implements Serializable {
        private static final long serialVersionUID = 1L;
        @SuppressWarnings("serial")
        T veri;
        Dugum onceki;
        
        Dugum(T veri) {
            this.veri = veri;
            this.onceki = null;
        }
    }
    
    private Dugum tepe; // Yığının tepesi (en üst eleman)
    private int boyut;
    
    // Kurucu metot
    public Yıgın() {
        this.tepe = null;
        this.boyut = 0;
    }
    
    // Yığına eleman ekleme (push) - O(1)
    public void ekle(T veri) {
        Dugum yeniDugum = new Dugum(veri);
        yeniDugum.onceki = tepe;
        tepe = yeniDugum;
        boyut++;
    }
    
    // Yığından eleman çıkarma (pop) - O(1)
    public T cikart() {
        if (bosMu()) {
            throw new RuntimeException("Yıgın boş");
        }
        
        T veri = tepe.veri;
        tepe = tepe.onceki;
        boyut--;
        return veri;
    }
    
    // Yığının en üstündeki elemanı görme (peek) - O(1)
    public T tepe() {
        if (bosMu()) {
            throw new RuntimeException("Yıgın boş");
        }
        return tepe.veri;
    }
    
    // Yığın boş mu kontrolü - O(1)
    public boolean bosMu() {
        return boyut == 0;
    }

    // Yığında belirli bir eleman var mı? - O(n)
    public boolean içeriyor(T veri) {
        Dugum mevcut = tepe;
        while (mevcut != null) {
            if (Objects.equals(mevcut.veri, veri)) {
                return true;
            }
            mevcut = mevcut.onceki;
        }
        return false;
    }
    
    public int boyut() {
        return boyut;
    }

    public void temizle() {
        tepe = null;
        boyut = 0;
    }

    public void enEskiyiCikar() {
        if (boyut <= 1) {
            temizle();
            return;
        }
        Dugum mevcut = tepe;
        while (mevcut.onceki.onceki != null) {
            mevcut = mevcut.onceki;
        }
        mevcut.onceki = null;
        boyut--;
    }

    // Yıgını kopyala
    public Yıgın<T> kopyala() {
        Yıgın<T> kopya = new Yıgın<>();
        Yıgın<T> gecici = new Yıgın<>();
        
        // Ters sırada al
        while (!this.bosMu()) {
            T veri = this.cikart();
            gecici.ekle(veri);
        }
        
        // Orijinal yıgını geri doldur
        while (!gecici.bosMu()) {
            T veri = gecici.cikart();
            this.ekle(veri);
            kopya.ekle(veri);
        }
        
        return kopya;
    }
    
    // Iterator desteği - tepeden başlayarak
    @Override
    public Iterator<T> iterator() {
        return new Iterator<T>() {
            private Dugum mevcut = tepe;
            
            @Override
            public boolean hasNext() {
                return mevcut != null;
            }
            
            @Override
            public T next() {
                if (!hasNext()) {
                    throw new NoSuchElementException();
                }
                T veri = mevcut.veri;
                mevcut = mevcut.onceki;
                return veri;
            }
        };
    }
}
