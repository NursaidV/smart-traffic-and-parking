import java.awt.geom.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** Ek kütüphane gerektirmeyen küçük test programı. */
public class Testler {
    private static int gecen;
    private static int kalan;

    interface Islem { void calistir() throws Exception; }

    static void kontrol(String ad, boolean sonuc) {
        System.out.println((sonuc ? "[GEÇTİ] " : "[KALDI] ") + ad);
        if (sonuc) gecen++; else kalan++;
    }

    static void hataBekle(String ad, Class<? extends Exception> beklenen, Islem islem) {
        try {
            islem.calistir();
            kontrol(ad, false);
        } catch (Exception e) {
            kontrol(ad, beklenen.isInstance(e));
        }
    }

    public static void main(String[] args) throws Exception {
        LocalDateTime simdi = LocalDateTime.now();

        kontrol("Otomobil 3 saat = 120 TL", new Otomobil("34ABC123").ucretHesapla(3) == 120);
        kontrol("Motosiklet 3 saat = 60 TL", new Motosiklet("34ABC123").ucretHesapla(3) == 60);
        kontrol("Kamyon 3 saat = 290 TL", new Kamyon("34ABC123").ucretHesapla(3) == 290);
        kontrol("Abone indirimi (overload) = 96 TL", new Otomobil("34ABC123").ucretHesapla(3, 20) == 96);
        kontrol("Plaka düzenleniyor", new Otomobil("34 abc 123").getPlaka().equals("34ABC123"));
        kontrol("61 dakika = 2 saat", new Otomobil("34ABC123", simdi).parkSaati(simdi.plusMinutes(61)) == 2);
        kontrol("Yeni giren araç en az 1 saat", new Otomobil("34ABC123", simdi).parkSaati(simdi) == 1);

        Otopark kucuk = new Otopark(1);
        kucuk.aracGirisi(new Otomobil("06AA111"));
        hataBekle("Aynı plaka iki kez giremez", GecersizPlakaException.class,
                () -> kucuk.aracGirisi(new Otomobil("06AA111")));
        hataBekle("Dolu otopark hata verir", OtoparkDoluException.class,
                () -> kucuk.aracGirisi(new Otomobil("06AA222")));
        hataBekle("Olmayan araç çıkamaz", AracBulunamadiException.class,
                () -> kucuk.aracCikisi("06AA999"));
        hataBekle("82 il kodu geçersiz", GecersizPlakaException.class, () -> new Otomobil("82AA111"));
        hataBekle("Q, W, X harfleri geçersiz", GecersizPlakaException.class, () -> new Otomobil("34QWX11"));

        Otomobil aboneArac = new Otomobil("34ABC123", simdi.minusMinutes(150));
        kontrol("Abone olmayan tam ücret öder", aboneArac.odenecekUcret(simdi) == 120);
        aboneArac.setAbone(true);
        kontrol("Abone araç indirimli öder", aboneArac.odenecekUcret(simdi) == 96);

        Path klasor = Files.createTempDirectory("otopark-test");
        DosyaDeposu depo = new DosyaDeposu(klasor);
        Otopark ilk = new Otopark();
        Kamyon kamyon = new Kamyon("41KM500", simdi.minusHours(2));
        kamyon.setAbone(true);
        ilk.aracGirisi(kamyon);
        Motosiklet motosiklet = new Motosiklet("35MT77");
        motosiklet.setAbone(true);
        ilk.aracGirisi(motosiklet);
        ilk.aracGirisi(new Otomobil("06AA333"));
        kontrol("Plakayla yer bulunuyor", ilk.yerGetir("35 mt 77") == 1);
        ilk.aracCikisi("41KM500");
        Kavsak k1 = new Kavsak(new AkilliStrateji(), new Random(1));
        for (int i = 0; i < 2000; i++) k1.ilerle();
        depo.otoparkKaydet(ilk);
        depo.kavsakKaydet(k1);

        Otopark ikinci = new Otopark();
        Kavsak k2 = new Kavsak();
        DosyaDeposu yeniDepo = new DosyaDeposu(klasor);
        yeniDepo.otoparkYukle(ikinci);
        yeniDepo.kavsakYukle(k2);
        kontrol("Park eden araç aynı yerde yüklendi", ikinci.getArac(0) == null
                && ikinci.getArac(1).getPlaka().equals("35MT77") && ikinci.getArac(1) instanceof Motosiklet);
        kontrol("Geçmiş ve gelir yüklendi", ikinci.getGecmis().size() == 1
                && ikinci.toplamGelir() == ilk.toplamGelir());
        kontrol("Trafik sayaçları yüklendi", k2.getGecenArac() == k1.getGecenArac()
                && k2.getKuyruk(Yon.KUZEY) == k1.getKuyruk(Yon.KUZEY));

        kontrol("Abonelik bilgisi yüklendi", ikinci.getArac(1).isAbone() && !ikinci.getArac(2).isAbone()
                && ikinci.getGecmis().get(0).isAbone());

        Files.writeString(klasor.resolve("otopark.csv"), "4;OTOMOBIL;34ABC123;2026-01-05T10:00");
        Otopark eski = new Otopark();
        yeniDepo.otoparkYukle(eski);
        kontrol("Eski biçimli dosya da okunuyor", eski.getArac(4) != null && !eski.getArac(4).isAbone());

        Files.writeString(klasor.resolve("otopark.csv"), "bozuk satır");
        hataBekle("Bozuk dosya VeriException verir", VeriException.class,
                () -> yeniDepo.otoparkYukle(new Otopark()));

        Kavsak isik = new Kavsak(new AkilliStrateji(), new Random(3));
        isik.setYogunluk(Yogunluk.YOGUN);
        boolean cakisma = false;
        boolean carpisma = false;
        for (int i = 0; i < 72000; i++) { // 1 saat
            isik.ilerle();
            cakisma |= isik.getIsik(Yon.KUZEY) != IsikRengi.KIRMIZI && isik.getIsik(Yon.DOGU) != IsikRengi.KIRMIZI;
            carpisma |= i % 5 == 0 && carpismaVar(isik);
        }
        kontrol("Kesişen yönler aynı anda geçemez", !cakisma);
        kontrol("Araçlar 1 saat boyunca çarpışmadı", !carpisma);

        karsilastir();
        System.out.println("\nSonuç: " + gecen + " geçti, " + kalan + " kaldı");
        System.exit(kalan == 0 ? 0 : 1);
    }

    /** Kavşağın çevresindeki araçların üst üste gelip gelmediğine bakar. */
    static boolean carpismaVar(Kavsak kavsak) {
        List<Area> alanlar = new ArrayList<>();
        for (Yon yon : Yon.values()) {
            for (TrafikAraci arac : kavsak.getAraclar(yon)) {
                if (Math.abs(arac.getKonum()) > 60) continue;
                Yer yer = arac.getYer(yon);
                AffineTransform t = AffineTransform.getTranslateInstance(yer.x(), yer.y());
                t.rotate(yer.aci());
                Area alan = new Area(t.createTransformedShape(new Rectangle2D.Double(
                        -arac.getBoy() / 2, -arac.getEn() / 2, arac.getBoy(), arac.getEn())));
                for (Area diger : alanlar) {
                    if (!alan.getBounds2D().intersects(diger.getBounds2D())) continue;
                    Area ortak = new Area(alan);
                    ortak.intersect(diger);
                    if (!ortak.isEmpty()) return true;
                }
                alanlar.add(alan);
            }
        }
        return false;
    }

    /** İki ışık kuralını aynı araç gelişleriyle (aynı tohum) 1'er saat çalıştırır. */
    static void karsilastir() {
        double sabit = 0, akilli = 0;
        int sabitGecen = 0, akilliGecen = 0, tekrar = 30;
        for (int tohum = 1; tohum <= tekrar; tohum++) {
            Kavsak s = new Kavsak(new SabitStrateji(), new Random(tohum));
            Kavsak a = new Kavsak(new AkilliStrateji(), new Random(tohum));
            for (int i = 0; i < 72000; i++) {
                s.ilerle();
                a.ilerle();
            }
            sabit += s.ortalamaBekleme() / tekrar;
            akilli += a.ortalamaBekleme() / tekrar;
            sabitGecen += s.getGecenArac();
            akilliGecen += a.getGecenArac();
        }
        System.out.printf("%n%d x 1 saat | Sabit: %.1f sn, %d araç | Akıllı: %.1f sn, %d araç%n",
                tekrar, sabit, sabitGecen / tekrar, akilli, akilliGecen / tekrar);
    }
}
