import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** Dört yönlü kavşak. Her ilerle() çağrısı 0,05 saniyelik simülasyondur. */
public class Kavsak {
    public static final double ADIM = 0.05;            // saniye
    private static final double SARI_SURESI = 3;
    private static final double BOSALTMA_SURESI = 2;   // kavşak boşalsın diye herkese kırmızı
    private static final double YOL_UZUNLUGU = 150;    // metre
    private static final double SAYIM_MESAFESI = 100;  // ışığa bu kadar yakın araçlar sayılır

    private final Map<Yon, List<TrafikAraci>> araclar = new EnumMap<>(Yon.class);
    private final Random rastgele;
    private IsikStratejisi strateji;
    private Yogunluk yogunluk = Yogunluk.NORMAL;

    private boolean kuzeyGuneyAcik;
    private IsikRengi evre; // sırası gelen iki yönün ışığı
    private double kalanSure;
    private int gecenArac;
    private double toplamBekleme; // durarak geçen süre, araç-saniye

    public Kavsak() {
        this(new AkilliStrateji(), new Random());
    }

    public Kavsak(IsikStratejisi strateji, Random rastgele) {
        this.strateji = strateji;
        this.rastgele = rastgele;
        for (Yon yon : Yon.values()) {
            araclar.put(yon, new ArrayList<>());
        }
        sifirla();
    }

    /** Simülasyonu bir adım ilerletir: yeni araçlar gelir, hepsi hareket eder, ışık işler. */
    public void ilerle() {
        for (Yon yon : Yon.values()) {
            if (rastgele.nextDouble() < yon.getSaniyedeArac() * yogunluk.getCarpan() * ADIM) {
                aracEkle(yon);
            }
            araclariYurut(yon);
        }
        kalanSure -= ADIM;
        if (kalanSure <= 0) {
            isikDegistir();
        }
    }

    private void aracEkle(Yon yon) {
        double sans = rastgele.nextDouble();
        AracTuru tur = sans < 0.75 ? AracTuru.OTOMOBIL : sans < 0.88 ? AracTuru.MOTOSIKLET : AracTuru.KAMYON;
        boolean sagaDonuyor = rastgele.nextDouble() < 0.25 && tur != AracTuru.KAMYON;

        List<TrafikAraci> sira = araclar.get(yon);
        double konum = -YOL_UZUNLUGU;
        double hiz = TrafikAraci.HIZ_SINIRI;
        if (!sira.isEmpty()) { // sıra uzunsa en arkadakinin gerisinden katılır
            TrafikAraci son = sira.get(sira.size() - 1);
            konum = Math.min(konum, son.getArka() - 5);
            hiz = Math.min(hiz, son.getHiz());
        }
        sira.add(new TrafikAraci(tur, sagaDonuyor, konum, hiz));
    }

    private void araclariYurut(Yon yon) {
        List<TrafikAraci> sira = araclar.get(yon);
        boolean yesil = getIsik(yon) == IsikRengi.YESIL;
        for (int i = 0; i < sira.size(); i++) {
            TrafikAraci arac = sira.get(i);
            boolean gecmemisti = !arac.cizgiyiGectiMi();
            arac.ilerle(ondekiArac(sira, i), yesil, ADIM);
            if (arac.bekliyorMu()) {
                toplamBekleme += ADIM;
            }
            if (gecmemisti && arac.cizgiyiGectiMi()) {
                gecenArac++;
            }
        }
        sira.removeIf(arac -> arac.getArka() > YOL_UZUNLUGU);
    }

    private static TrafikAraci ondekiArac(List<TrafikAraci> sira, int sirasi) {
        for (int i = sirasi - 1; i >= 0; i--) {
            if (sira.get(i).yolunuKapatiyorMu(sira.get(sirasi))) {
                return sira.get(i);
            }
        }
        return null;
    }

    /** Yeşil → sarı → herkese kırmızı → diğer iki yöne yeşil. */
    private void isikDegistir() {
        switch (evre) {
            case YESIL -> {
                evre = IsikRengi.SARI;
                kalanSure = SARI_SURESI;
            }
            case SARI -> {
                evre = IsikRengi.KIRMIZI;
                kalanSure = BOSALTMA_SURESI;
            }
            case KIRMIZI -> {
                evre = IsikRengi.YESIL;
                kuzeyGuneyAcik = !kuzeyGuneyAcik;
                kalanSure = strateji.yesilSuresi(enUzunKuyruk());
            }
        }
    }

    /** Geçiş hakkı olan iki yönden kuyruğu uzun olanı döndürür. */
    private int enUzunKuyruk() {
        return kuzeyGuneyAcik
                ? Math.max(getKuyruk(Yon.KUZEY), getKuyruk(Yon.GUNEY))
                : Math.max(getKuyruk(Yon.DOGU), getKuyruk(Yon.BATI));
    }

    public IsikRengi getIsik(Yon yon) {
        return yon.kuzeyGuneyMi() == kuzeyGuneyAcik ? evre : IsikRengi.KIRMIZI;
    }

    /** Işığa yaklaşan veya ışıkta bekleyen araç sayısı. */
    public int getKuyruk(Yon yon) {
        int adet = 0;
        for (TrafikAraci arac : araclar.get(yon)) {
            if (!arac.cizgiyiGectiMi() && arac.getKonum() > -SAYIM_MESAFESI) {
                adet++;
            }
        }
        return adet;
    }

    /** Kayıtlı sayaçları geri yükler, bekleyen araçları ışığın önüne dizer. */
    public void durumYukle(int gecenArac, long toplamBekleme, Map<Yon, Integer> kayitliKuyruk) {
        sifirla();
        this.gecenArac = gecenArac;
        this.toplamBekleme = toplamBekleme;
        kayitliKuyruk.forEach((yon, adet) -> {
            for (int i = 0; i < adet; i++) {
                araclar.get(yon).add(new TrafikAraci(AracTuru.OTOMOBIL, false, -0.5 - i * 6.5, 0));
            }
        });
    }

    public void sifirla() {
        araclar.values().forEach(List::clear);
        gecenArac = 0;
        toplamBekleme = 0;
        kuzeyGuneyAcik = true;
        evre = IsikRengi.YESIL;
        kalanSure = strateji.yesilSuresi(0);
    }

    /** Araç başına ortalama bekleme (saniye). */
    public double ortalamaBekleme() {
        return gecenArac == 0 ? 0 : toplamBekleme / gecenArac;
    }

    /** Yeni kural bir sonraki yeşil ışıkta geçerli olur. */
    public void setStrateji(IsikStratejisi strateji) {
        this.strateji = strateji;
    }

    public void setYogunluk(Yogunluk yogunluk) {
        this.yogunluk = yogunluk;
    }

    public List<TrafikAraci> getAraclar(Yon yon) {
        return Collections.unmodifiableList(araclar.get(yon));
    }

    public int getKalanSure() { return (int) Math.ceil(kalanSure); }
    public int getGecenArac() { return gecenArac; }
    public long getToplamBekleme() { return Math.round(toplamBekleme); }
}

/**
 * Kavşaktaki tek bir araç. Konum, ön tamponun durma çizgisine uzaklığıdır (metre):
 * çizgiden önce eksi, sonra artıdır.
 */
class TrafikAraci {
    static final double HIZ_SINIRI = 50 / 3.6;           // 50 km/sa, m/sn olarak
    private static final double DONUS_HIZI = 20 / 3.6;
    private static final double FREN = 3;                // m/sn²
    private static final double SERT_FREN = 4.5;
    private static final double ARALIK = 2;              // dururken öndekine mesafe

    // Kavşak geometrisi, merkeze göre metre
    static final double SERIT = 4;
    static final double DURMA_CIZGISI = 9;
    private static final double DONUS_BASI = 3;
    private static final double DONUS_YARICAPI = 4;
    private static final double DONUS_BOYU = Math.PI / 2 * DONUS_YARICAPI;

    private static int sayac;

    private final int siraNo = sayac++; // çizimde aracın boyasını belirler
    private final AracTuru tur;
    private final boolean sagaDonuyor;
    private double konum;
    private double hiz;
    private boolean frenYapiyor;

    TrafikAraci(AracTuru tur, boolean sagaDonuyor, double konum, double hiz) {
        this.tur = tur;
        this.sagaDonuyor = sagaDonuyor;
        this.konum = konum;
        this.hiz = hiz;
    }

    /** Güvenli en yüksek hızı bulur ve aracı o hızla ilerletir. */
    void ilerle(TrafikAraci ondeki, boolean yesil, double sure) {
        double hedef = Math.min(HIZ_SINIRI, hiz + getIvme() * sure);
        if (ondeki != null) {
            double bosluk = ondeki.getArka() - konum - ARALIK - hiz * 0.5;
            hedef = Math.min(hedef, yavaslayarak(ondeki.hiz, bosluk));
        }
        if (!yesil && !cizgiyiGectiMi() && durabilirMi()) {
            hedef = Math.min(hedef, yavaslayarak(0, -konum - 0.5));
        }
        if (sagaDonuyor && konum < DONUS_BASI + DONUS_BOYU) {
            hedef = Math.min(hedef, yavaslayarak(DONUS_HIZI, DONUS_BASI - konum));
        }
        double yeniHiz = Math.max(0, Math.max(hedef, hiz - SERT_FREN * sure));
        frenYapiyor = yeniHiz < hiz - 0.5 * sure || (yeniHiz < 0.1 && !cizgiyiGectiMi());
        hiz = yeniHiz;
        konum += hiz * sure;
    }

    /** Verilen mesafenin sonunda son hıza inebilmek için şu an izin verilen hız. */
    private static double yavaslayarak(double sonHiz, double mesafe) {
        return Math.sqrt(sonHiz * sonHiz + 2 * FREN * Math.max(0, mesafe));
    }

    /** Sarı yandığında çizgiye çok yakın olan araç duramaz, geçer. */
    private boolean durabilirMi() {
        return hiz * hiz / (2 * 4) <= -konum;
    }

    /** Dönen ve düz giden araçlar ayrıldıktan sonra birbirini engellemez. */
    boolean yolunuKapatiyorMu(TrafikAraci arkadaki) {
        return sagaDonuyor == arkadaki.sagaDonuyor || getArka() < DONUS_BASI + DONUS_BOYU;
    }

    /** Aracın orta noktasının ekrandaki yeri ve açısı (kavşağın merkezine göre, metre). */
    Yer getYer(Yon yon) {
        double s = konum - getBoy() / 2;
        double ileri = s - DURMA_CIZGISI;
        double sag = SERIT / 2;
        double aci = 0;
        if (sagaDonuyor && s > DONUS_BASI) {
            aci = Math.min(s - DONUS_BASI, DONUS_BOYU) / DONUS_YARICAPI;
            double donusSonrasi = Math.max(0, s - DONUS_BASI - DONUS_BOYU);
            ileri = DONUS_BASI - DURMA_CIZGISI + DONUS_YARICAPI * Math.sin(aci);
            sag = SERIT / 2 + DONUS_YARICAPI * (1 - Math.cos(aci)) + donusSonrasi;
        }
        double dx = yon.getIleriX();
        double dy = yon.getIleriY();
        return new Yer(ileri * dx - sag * dy, ileri * dy + sag * dx, Math.atan2(dy, dx) + aci);
    }

    double getBoy() {
        return switch (tur) {
            case OTOMOBIL -> 4.5;
            case MOTOSIKLET -> 2.2;
            case KAMYON -> 9;
        };
    }

    double getEn() {
        return switch (tur) {
            case OTOMOBIL -> 1.9;
            case MOTOSIKLET -> 0.9;
            case KAMYON -> 2.5;
        };
    }

    /** Hızlanma: motosiklet çabuk, kamyon yavaş kalkar. */
    private double getIvme() {
        return switch (tur) {
            case OTOMOBIL -> 2.2;
            case MOTOSIKLET -> 2.8;
            case KAMYON -> 1.3;
        };
    }

    boolean cizgiyiGectiMi() { return konum >= 0; }
    boolean bekliyorMu() { return hiz < 1 && !cizgiyiGectiMi(); }
    boolean frenYapiyorMu() { return frenYapiyor; }
    boolean sagaDonuyorMu() { return sagaDonuyor; }
    int getSiraNo() { return siraNo; }
    AracTuru getTur() { return tur; }
    double getKonum() { return konum; }
    double getArka() { return konum - getBoy(); }
    double getHiz() { return hiz; }
}

/** Ekrandaki bir nokta ve bakış açısı (radyan). */
record Yer(double x, double y, double aci) {
}

/** Kavşağa araç gelen yönler. ileriX ve ileriY aracın gidiş yönüdür. */
enum Yon {
    KUZEY("Kuzey", 0.20, 0, 1),
    GUNEY("Güney", 0.20, 0, -1),
    DOGU("Doğu", 0.09, -1, 0),
    BATI("Batı", 0.09, 1, 0);

    private final String ad;
    private final double saniyedeArac;
    private final int ileriX;
    private final int ileriY;

    Yon(String ad, double saniyedeArac, int ileriX, int ileriY) {
        this.ad = ad;
        this.saniyedeArac = saniyedeArac;
        this.ileriX = ileriX;
        this.ileriY = ileriY;
    }

    public String getAd() { return ad; }
    /** Normal yoğunlukta bu yönden saniyede gelen ortalama araç. */
    public double getSaniyedeArac() { return saniyedeArac; }
    public int getIleriX() { return ileriX; }
    public int getIleriY() { return ileriY; }
    public boolean kuzeyGuneyMi() { return this == KUZEY || this == GUNEY; }
}

/** Trafik ışığının renkleri. */
enum IsikRengi {
    KIRMIZI, SARI, YESIL
}

/** Günün saatine göre trafik yoğunluğu. */
enum Yogunluk {
    SAKIN("Sakin", 0.5),
    NORMAL("Normal", 1),
    YOGUN("Yoğun", 1.4);

    private final String ad;
    private final double carpan;

    Yogunluk(String ad, double carpan) {
        this.ad = ad;
        this.carpan = carpan;
    }

    public double getCarpan() { return carpan; }

    @Override
    public String toString() {
        return ad;
    }
}

// ===== Işık kuralları =====

/** Yeşil ışığın kaç saniye yanacağına karar veren kural. */
interface IsikStratejisi {
    int yesilSuresi(int bekleyenArac);

    String getAd();
}

/** Akıllı ışık: gelen her araç yeşil süreyi 1 saniye uzatır. */
class AkilliStrateji implements IsikStratejisi {
    private static final int EN_AZ = 6;
    private static final int EN_COK = 40;

    @Override
    public int yesilSuresi(int bekleyenArac) {
        return Math.max(EN_AZ, Math.min(EN_COK, bekleyenArac + 4));
    }

    @Override
    public String getAd() {
        return "Akıllı";
    }
}

/** Klasik ışık: yoğunluğa bakmadan hep aynı süre. */
class SabitStrateji implements IsikStratejisi {
    private static final int SURE = 20;

    @Override
    public int yesilSuresi(int bekleyenArac) {
        return SURE;
    }

    @Override
    public String getAd() {
        return "Sabit süre";
    }
}
