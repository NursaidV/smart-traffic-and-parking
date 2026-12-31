import java.awt.*;
import java.awt.event.*;
import java.awt.geom.*;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;

/** Ana pencere: ekranlar arasında geçişi ve kaydetmeyi yönetir. */
public class AnaPencere extends JFrame {
    static final String MENU = "menu";
    static final String TRAFIK = "trafik";
    static final String OTOPARK = "otopark";
    static final String RAPOR = "rapor";

    private final Otopark otopark;
    private final Kavsak kavsak;
    private final VeriDeposu depo;
    private final CardLayout kartlar = new CardLayout();
    private final JPanel icerik = new JPanel(kartlar);
    private final Map<String, EkranPaneli> ekranlar = new LinkedHashMap<>();

    public AnaPencere(Otopark otopark, Kavsak kavsak, VeriDeposu depo) {
        super("Akıllı Trafik ve Otopark Yönetim Simülatörü");
        this.otopark = otopark;
        this.kavsak = kavsak;
        this.depo = depo;
        Tema.uygula(); // ekranlar oluşturulmadan önce

        ekranlar.put(TRAFIK, new TrafikPaneli(this, kavsak, otopark));
        ekranlar.put(OTOPARK, new OtoparkPaneli(this, otopark));
        ekranlar.put(RAPOR, new RaporPaneli(this, otopark, kavsak));

        icerik.add(new MenuPaneli(this), MENU);
        ekranlar.forEach((ad, panel) -> icerik.add(panel, ad));
        setContentPane(icerik);

        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                cikisYap();
            }
        });
        setMinimumSize(new Dimension(1060, 700));
        setSize(1160, 760);
        setLocationRelativeTo(null);
    }

    void ekranGoster(String ad) {
        if (ekranlar.containsKey(ad)) {
            ekranlar.get(ad).yenile();
        }
        kartlar.show(icerik, ad);
    }

    /** Bütün verileri kaydeder; başarılıysa true döner. */
    boolean kaydet() {
        try {
            depo.otoparkKaydet(otopark);
            depo.kavsakKaydet(kavsak);
            return true;
        } catch (VeriException e) {
            hataGoster(e.getMessage());
            return false;
        }
    }

    void hataGoster(String mesaj) {
        JOptionPane.showMessageDialog(this, mesaj, "Hata", JOptionPane.ERROR_MESSAGE);
    }

    void cikisYap() {
        if (!kaydet()) {
            int cevap = JOptionPane.showConfirmDialog(this,
                    "Veriler kaydedilemedi. Yine de çıkılsın mı?", "Çıkış", JOptionPane.YES_NO_OPTION);
            if (cevap != JOptionPane.YES_OPTION) {
                return;
            }
        }
        System.exit(0);
    }
}

// ===== Ekranlar =====

/** Açılış ekranı: diğer ekranlara giden butonlar. */
class MenuPaneli extends JPanel {
    MenuPaneli(AnaPencere pencere) {
        super(new GridBagLayout());
        setBackground(Tema.ZEMIN);

        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0;
        c.insets = new Insets(4, 0, 4, 0);
        add(Tema.etiket("Akıllı Trafik ve Otopark", Font.BOLD, 34, Tema.KOYU), c);
        c.insets = new Insets(0, 0, 28, 0);
        add(Tema.etiket("Yönetim Simülatörü", Font.PLAIN, 20, Tema.GRI), c);

        c.insets = new Insets(7, 0, 7, 0);
        add(menuButonu("Trafik Simülasyonu", Tema.MAVI, () -> pencere.ekranGoster(AnaPencere.TRAFIK)), c);
        add(menuButonu("Otopark Yönetimi", Tema.MAVI, () -> pencere.ekranGoster(AnaPencere.OTOPARK)), c);
        add(menuButonu("Kayıtlar ve Rapor", Tema.MAVI, () -> pencere.ekranGoster(AnaPencere.RAPOR)), c);
        add(menuButonu("Kaydet ve Çık", Tema.GRI, pencere::cikisYap), c);
    }

    private static JButton menuButonu(String metin, Color renk, Runnable islem) {
        JButton buton = Tema.buton(metin, renk);
        buton.setFont(Tema.yazi(Font.BOLD, 17));
        buton.setPreferredSize(new Dimension(320, 54));
        buton.addActionListener(e -> islem.run());
        return buton;
    }
}

/** Alt ekranların ortak iskeleti: üstte başlık ve Ana Menü butonu. */
abstract class EkranPaneli extends JPanel {
    protected final AnaPencere pencere;

    protected EkranPaneli(AnaPencere pencere, String baslik) {
        super(new BorderLayout(0, 14));
        this.pencere = pencere;
        setBackground(Tema.ZEMIN);
        setBorder(BorderFactory.createEmptyBorder(18, 22, 18, 22));

        JPanel ust = new JPanel(new BorderLayout());
        ust.setOpaque(false);
        ust.add(Tema.etiket(baslik, Font.BOLD, 24, Tema.KOYU), BorderLayout.WEST);
        JButton menu = Tema.buton("Ana Menü", Tema.GRI);
        menu.addActionListener(e -> pencere.ekranGoster(AnaPencere.MENU));
        ust.add(menu, BorderLayout.EAST);
        add(ust, BorderLayout.NORTH);
    }

    /** Ekran her açıldığında verileri tazeler. */
    abstract void yenile();
}

/** Kavşak simülasyonunu başlatan, durduran ve gösteren ekran. */
class TrafikPaneli extends EkranPaneli {
    private static final int KARE_MS = 50; // 1x hızda 0,05 sn = simülasyonda 0,05 sn

    private final Kavsak kavsak;
    private final KavsakCizimi cizim;
    private final JButton baslat = Tema.buton("Başlat", Tema.YESIL);
    private final JLabel bilgi = Tema.etiket("", Font.BOLD, 15, Tema.KOYU);
    private final Timer zamanlayici;

    TrafikPaneli(AnaPencere pencere, Kavsak kavsak, Otopark otopark) {
        super(pencere, "Trafik Simülasyonu");
        this.kavsak = kavsak;
        cizim = new KavsakCizimi(kavsak, otopark);
        add(cizim, BorderLayout.CENTER);

        JComboBox<String> hiz = liste("1x", "2x", "4x");
        int[] adimlar = {1, 2, 4};
        zamanlayici = new Timer(KARE_MS, e -> {
            for (int i = 0; i < adimlar[hiz.getSelectedIndex()]; i++) {
                kavsak.ilerle();
            }
            yenile();
        });
        baslat.addActionListener(e -> baslatDurdur());

        JButton sifirla = Tema.buton("Sıfırla", Tema.KIRMIZI);
        sifirla.addActionListener(e -> {
            kavsak.sifirla();
            pencere.kaydet();
            yenile();
        });

        IsikStratejisi[] stratejiler = {new AkilliStrateji(), new SabitStrateji()};
        JComboBox<String> mod = liste(stratejiler[0].getAd(), stratejiler[1].getAd());
        mod.addActionListener(e -> kavsak.setStrateji(stratejiler[mod.getSelectedIndex()]));

        JComboBox<Yogunluk> yogunluk = liste(Yogunluk.values());
        yogunluk.setSelectedItem(Yogunluk.NORMAL);
        yogunluk.addActionListener(e -> kavsak.setYogunluk((Yogunluk) yogunluk.getSelectedItem()));

        JPanel butonlar = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        butonlar.setOpaque(false);
        butonlar.add(baslat);
        butonlar.add(sifirla);
        butonlar.add(Tema.etiket("Işık modu:", Font.PLAIN, 14, Tema.KOYU));
        butonlar.add(mod);
        butonlar.add(Tema.etiket("Yoğunluk:", Font.PLAIN, 14, Tema.KOYU));
        butonlar.add(yogunluk);
        butonlar.add(Tema.etiket("Hız:", Font.PLAIN, 14, Tema.KOYU));
        butonlar.add(hiz);

        JPanel alt = new JPanel(new BorderLayout());
        alt.setOpaque(false);
        alt.add(butonlar, BorderLayout.WEST);
        alt.add(bilgi, BorderLayout.EAST);
        add(alt, BorderLayout.SOUTH);
        yenile();
    }

    @SafeVarargs
    private static <T> JComboBox<T> liste(T... secenekler) {
        JComboBox<T> liste = new JComboBox<>(secenekler);
        liste.setFont(Tema.yazi(Font.PLAIN, 14));
        return liste;
    }

    private void baslatDurdur() {
        if (zamanlayici.isRunning()) {
            zamanlayici.stop();
            pencere.kaydet();
        } else {
            zamanlayici.start();
        }
        baslat.setText(zamanlayici.isRunning() ? "Durdur" : "Başlat");
        baslat.setBackground(zamanlayici.isRunning() ? Tema.SARI : Tema.YESIL);
    }

    @Override
    void yenile() {
        bilgi.setText(String.format("Geçen araç: %d   |   Ort. bekleme: %.1f sn",
                kavsak.getGecenArac(), kavsak.ortalamaBekleme()));
        cizim.repaint();
    }
}

/** Araç giriş ve çıkışının yapıldığı, park yerlerini ve araç bilgilerini gösteren ekran. */
class OtoparkPaneli extends EkranPaneli {
    private static final String[] ALANLAR = {"Yer", "Plaka", "Tür", "Abone", "Giriş", "Geçen süre", "Şu anki ücret"};

    private final Otopark otopark;
    private final JButton[] yerler;
    private final JTextField plaka = new JTextField();
    private final JComboBox<AracTuru> tur = new JComboBox<>(AracTuru.values());
    private final JCheckBox abone = new JCheckBox("<html>%20 indirimli " + Tema.YILDIZ + "</html>");
    private final JLabel[] degerler = new JLabel[ALANLAR.length];
    private final JLabel durum = Tema.etiket(" ", Font.BOLD, 15, Tema.KOYU);
    private final JLabel doluluk = Tema.etiket("", Font.BOLD, 15, Tema.KOYU);
    private int secili = -1; // bilgileri gösterilen yer, yoksa -1

    OtoparkPaneli(AnaPencere pencere, Otopark otopark) {
        super(pencere, "Otopark Yönetimi");
        this.otopark = otopark;

        JPanel izgara = new JPanel(new GridLayout(0, 5, 8, 8));
        izgara.setOpaque(false);
        yerler = new JButton[otopark.getKapasite()];
        for (int i = 0; i < yerler.length; i++) {
            int yer = i;
            yerler[i] = Tema.buton("", Tema.YESIL);
            yerler[i].setFont(Tema.yazi(Font.BOLD, 13));
            yerler[i].setBorder(BorderFactory.createEmptyBorder(4, 4, 4, 4));
            yerler[i].addActionListener(e -> yerSec(yer));
            izgara.add(yerler[i]);
        }
        add(izgara, BorderLayout.CENTER);

        JPanel sag = new JPanel(new BorderLayout(0, 12));
        sag.setOpaque(false);
        sag.setBorder(BorderFactory.createEmptyBorder(0, 14, 0, 0));
        sag.setPreferredSize(new Dimension(344, 0));
        sag.add(islemFormu(), BorderLayout.NORTH);
        sag.add(bilgiKutusu(), BorderLayout.CENTER);
        add(sag, BorderLayout.EAST);

        JPanel alt = new JPanel(new BorderLayout());
        alt.setOpaque(false);
        alt.add(durum, BorderLayout.WEST);
        alt.add(doluluk, BorderLayout.EAST);
        add(alt, BorderLayout.SOUTH);

        new Timer(30_000, e -> yenile()).start(); // süre ve ücret güncel kalsın
        yenile();
    }

    private JPanel islemFormu() {
        JPanel alanlar = new JPanel(new GridLayout(0, 2, 6, 6));
        alanlar.setOpaque(false);
        String[] adlar = {"Plaka", "Tür", "Abone"};
        JComponent[] kutular = {plaka, tur, abone};
        for (int i = 0; i < adlar.length; i++) {
            kutular[i].setFont(Tema.yazi(Font.PLAIN, 14));
            alanlar.add(Tema.etiket(adlar[i] + ":", Font.PLAIN, 14, Tema.KOYU));
            alanlar.add(kutular[i]);
        }

        JButton giris = Tema.buton("Araç Girişi", Tema.YESIL);
        giris.addActionListener(e -> girisYap());
        JButton cikis = Tema.buton("Araç Çıkışı", Tema.KIRMIZI);
        cikis.addActionListener(e -> cikisYap());
        JButton bul = Tema.buton("Araç Bul", Tema.MAVI);
        bul.addActionListener(e -> aracBul());
        abone.setOpaque(false);

        JPanel ustSira = new JPanel(new GridLayout(1, 2, 6, 6));
        ustSira.setOpaque(false);
        ustSira.add(giris);
        ustSira.add(cikis);
        JPanel butonlar = new JPanel(new GridLayout(2, 1, 6, 6));
        butonlar.setOpaque(false);
        butonlar.add(ustSira);
        butonlar.add(bul);

        JPanel form = new JPanel(new BorderLayout(0, 10));
        form.setOpaque(false);
        form.add(alanlar, BorderLayout.CENTER);
        form.add(butonlar, BorderLayout.SOUTH);
        return form;
    }

    private JPanel bilgiKutusu() {
        JPanel satirlar = new JPanel(new GridLayout(0, 2, 4, 2));
        satirlar.setOpaque(false);
        satirlar.setPreferredSize(new Dimension(0, ALANLAR.length * 34));
        for (int i = 0; i < ALANLAR.length; i++) {
            degerler[i] = Tema.etiket("", Font.BOLD, 13, Tema.KOYU);
            satirlar.add(Tema.etiket(ALANLAR[i], Font.PLAIN, 13, Tema.GRI));
            satirlar.add(degerler[i]);
        }
        JPanel kutu = new JPanel(new BorderLayout(0, 8));
        kutu.setBackground(Color.WHITE);
        kutu.setBorder(BorderFactory.createEmptyBorder(12, 14, 12, 8));
        kutu.add(Tema.etiket("Araç Bilgileri", Font.BOLD, 16, Tema.KOYU), BorderLayout.NORTH);
        kutu.add(satirlar, BorderLayout.CENTER);
        JPanel dis = new JPanel(new BorderLayout()); // kutu yalnızca gerektiği kadar yer kaplasın
        dis.setOpaque(false);
        dis.add(kutu, BorderLayout.NORTH);
        return dis;
    }

    private void girisYap() {
        try {
            AracTuru secilen = (AracTuru) tur.getSelectedItem();
            Arac arac = secilen.olustur(plaka.getText(), LocalDateTime.now());
            arac.setAbone(abone.isSelected());
            secili = otopark.aracGirisi(arac);
            islemBitti(arac + (arac.isAbone() ? " (abone)" : "") + " → " + (secili + 1) + " numaralı yere park etti.");
        } catch (OtoparkException e) {
            pencere.hataGoster(e.getMessage());
        }
    }

    private void cikisYap() {
        try {
            ParkKaydi kayit = otopark.aracCikisi(plaka.getText());
            secili = -1;
            islemBitti(String.format("%s çıkış yaptı. Ücret: %.2f TL%s", kayit.getPlaka(), kayit.getUcret(),
                    kayit.isAbone() ? " (abone indirimli)" : ""));
        } catch (OtoparkException e) {
            pencere.hataGoster(e.getMessage());
        }
    }

    private void aracBul() {
        try {
            yerSec(otopark.yerGetir(plaka.getText()));
        } catch (OtoparkException e) {
            pencere.hataGoster(e.getMessage());
        }
    }

    private void islemBitti(String mesaj) {
        durum.setText(mesaj);
        plaka.setText("");
        abone.setSelected(false);
        pencere.kaydet();
        yenile();
    }

    /** Dolu bir yere tıklanınca bilgileri gösterilir ve plakası forma yazılır. */
    private void yerSec(int yer) {
        Arac arac = otopark.getArac(yer);
        secili = arac == null ? -1 : yer;
        plaka.setText(arac == null ? "" : arac.getPlaka());
        yenile();
    }

    @Override
    void yenile() {
        LocalDateTime simdi = LocalDateTime.now();
        for (int i = 0; i < yerler.length; i++) {
            Arac arac = otopark.getArac(i);
            String icerik = arac == null ? "BOŞ"
                    : arac.getTur().getAd() + "<br>" + arac.getPlaka()
                    + (arac.isAbone() ? " " + Tema.YILDIZ : "")
                    + "<br>" + sureYaz(arac.parkSuresi(simdi));
            yerler[i].setText("<html><center>" + (i + 1) + "<br>" + icerik + "</center></html>");
            yerler[i].setBackground(arac == null ? Tema.YESIL
                    : i == secili ? Tema.MAVI : new Color(0xB03A2E));
        }
        bilgileriYaz(simdi);
        int dolu = otopark.getKapasite() - otopark.bosYerSayisi();
        doluluk.setText("Doluluk: " + dolu + " / " + otopark.getKapasite());
    }

    private void bilgileriYaz(LocalDateTime simdi) {
        Arac arac = secili < 0 ? null : otopark.getArac(secili);
        String[] yazilar = new String[ALANLAR.length];
        if (arac != null) {
            yazilar = new String[] {String.valueOf(secili + 1), arac.getPlaka(), arac.getTur().getAd(),
                    arac.isAbone() ? "<html>Evet " + Tema.YILDIZ + "</html>" : "Hayır", Tema.zaman(arac.getGirisZamani()),
                    sureYaz(arac.parkSuresi(simdi)), String.format("%.2f TL", arac.odenecekUcret(simdi))};
        }
        for (int i = 0; i < degerler.length; i++) {
            degerler[i].setText(yazilar[i] == null ? "-" : yazilar[i]);
        }
    }

    private static String sureYaz(Duration sure) {
        long dakika = Math.max(0, sure.toMinutes());
        return dakika < 60 ? dakika + " dk" : dakika / 60 + " sa " + dakika % 60 + " dk";
    }
}

/** Geçmiş park kayıtlarını ve toplamları gösteren ekran. */
class RaporPaneli extends EkranPaneli {
    private final Otopark otopark;
    private final Kavsak kavsak;
    private final JLabel ozet = Tema.etiket("", Font.BOLD, 15, Tema.KOYU);
    private final DefaultTableModel tablo =
            new DefaultTableModel(new String[] {"Plaka", "Tür", "Abone", "Giriş", "Çıkış", "Ücret (TL)"}, 0) {
                @Override
                public boolean isCellEditable(int satir, int sutun) {
                    return false;
                }
            };

    RaporPaneli(AnaPencere pencere, Otopark otopark, Kavsak kavsak) {
        super(pencere, "Kayıtlar ve Rapor");
        this.otopark = otopark;
        this.kavsak = kavsak;

        JTable gorunum = new JTable(tablo);
        gorunum.setFont(Tema.yazi(Font.PLAIN, 14));
        gorunum.setRowHeight(28);
        gorunum.setFillsViewportHeight(true);
        gorunum.getTableHeader().setFont(Tema.yazi(Font.BOLD, 14));
        add(new JScrollPane(gorunum), BorderLayout.CENTER);
        add(ozet, BorderLayout.SOUTH);
        yenile();
    }

    @Override
    void yenile() {
        tablo.setRowCount(0);
        List<ParkKaydi> gecmis = otopark.getGecmis();
        for (int i = gecmis.size() - 1; i >= 0; i--) { // en yeni üstte
            ParkKaydi k = gecmis.get(i);
            tablo.addRow(new Object[] {k.getPlaka(), k.getTur(), k.isAbone() ? "<html>" + Tema.YILDIZ + "</html>" : "",
                    Tema.zaman(k.getGiris()), Tema.zaman(k.getCikis()), String.format("%.2f", k.getUcret())});
        }
        ozet.setText(String.format("Toplam çıkış: %d   |   Toplam gelir: %.2f TL   |   Kavşaktan geçen araç: %d",
                gecmis.size(), otopark.toplamGelir(), kavsak.getGecenArac()));
    }
}

// ===== Çizim ve görünüm =====

/** Kavşağı, araçları, ışıkları ve otopark tabelasını çizer. Yol ve araçlar metre ile çizilir. */
class KavsakCizimi extends JPanel {
    private static final Color ASFALT = new Color(0x4A5560);
    private static final Color KALDIRIM = new Color(0xC9CED3);
    private static final Color[] BOYALAR = {new Color(0xF4F6F7), new Color(0x5DADE2), new Color(0xC0392B),
            new Color(0x2C3E50), new Color(0xAAB7B8), new Color(0xF5B041)};
    private static final double YOL = TrafikAraci.SERIT;       // merkezden yolun kenarına
    private static final double CIZGI = TrafikAraci.DURMA_CIZGISI;
    private static final double[][] AGACLAR = {{-52, -10}, {-41, -11}, {-27, -10}, {-10, -26}, {11, -25}, {35, -11},
            {47, -10}, {56, -12}, {-54, 11}, {-38, 12}, {-29, 24}, {-11, 25}, {10, 26}, {24, 23}, {36, 11}, {52, 12}};
    private static final double UZAK = 200;                    // ekranın dışına kadar

    private final Kavsak kavsak;
    private final Otopark otopark;

    KavsakCizimi(Kavsak kavsak, Otopark otopark) {
        this.kavsak = kavsak;
        this.otopark = otopark;
        setBackground(new Color(0xBFD8B8));
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        double olcek = Math.min(getWidth() / 125.0, getHeight() / 62.0); // 1 metre kaç piksel

        Graphics2D yol = (Graphics2D) g2.create();
        yol.translate(getWidth() / 2.0, getHeight() / 2.0);
        yol.scale(olcek, olcek);
        yollariCiz(yol);
        for (Yon yon : Yon.values()) {
            for (TrafikAraci arac : kavsak.getAraclar(yon)) {
                aracCiz(yol, arac, arac.getYer(yon));
            }
        }
        yol.dispose();

        for (Yon yon : Yon.values()) {
            isikCiz(g2, yon, olcek);
        }
        tabelaCiz(g2);
        g2.dispose();
    }

    private void yollariCiz(Graphics2D g) {
        double k = YOL + 2; // kaldırımla birlikte
        dikdortgen(g, KALDIRIM, -k, -UZAK, 2 * k, 2 * UZAK);
        dikdortgen(g, KALDIRIM, -UZAK, -k, 2 * UZAK, 2 * k);
        dikdortgen(g, ASFALT, -YOL, -UZAK, 2 * YOL, 2 * UZAK);
        dikdortgen(g, ASFALT, -UZAK, -YOL, 2 * UZAK, 2 * YOL);

        for (double[] agac : AGACLAR) {
            yuvarlak(g, new Color(0x5E9C62), agac[0] - 2.2, agac[1] - 2.2, 4.4, 4.4, 4.4);
            yuvarlak(g, new Color(0x7DB87F), agac[0] - 1.5, agac[1] - 1.6, 2.4, 2.4, 2.4);
        }

        for (Yon yon : Yon.values()) { // her kol, aracın geldiği yöne göre çizilir
            Graphics2D kol = (Graphics2D) g.create();
            kol.rotate(Math.atan2(yon.getIleriY(), yon.getIleriX()));
            for (double y = -YOL + 0.7; y < YOL - 0.7; y += 1.2) { // yaya geçidi
                dikdortgen(kol, Color.WHITE, -8, y, 2.6, 0.6);
            }
            dikdortgen(kol, Color.WHITE, -CIZGI - 0.5, 0.2, 0.5, YOL - 0.4); // durma çizgisi
            for (double x = -CIZGI - 4; x > -UZAK; x -= 5) { // şerit çizgisi
                dikdortgen(kol, Color.WHITE, x, -0.1, 2.5, 0.2);
            }
            kol.dispose();
        }
    }

    private void aracCiz(Graphics2D g, TrafikAraci arac, Yer yer) {
        Graphics2D a = (Graphics2D) g.create();
        a.translate(yer.x(), yer.y());
        a.rotate(yer.aci()); // bundan sonra araç sağa bakar
        double boy = arac.getBoy();
        double en = arac.getEn();
        Color boya = BOYALAR[arac.getSiraNo() % BOYALAR.length];
        Color cam = new Color(0x22303C);

        switch (arac.getTur()) {
            case OTOMOBIL -> {
                yuvarlak(a, boya, -boy / 2, -en / 2, boy, en, 1);
                yuvarlak(a, cam, -boy * 0.32, -en * 0.4, boy * 0.56, en * 0.8, 0.6);
                yuvarlak(a, boya, -boy * 0.2, -en * 0.38, boy * 0.28, en * 0.76, 0.4);
            }
            case KAMYON -> {
                yuvarlak(a, new Color(0xE5E8E8), -boy / 2, -en / 2, boy * 0.72, en, 0.4);
                yuvarlak(a, boya, boy * 0.24, -en / 2, boy * 0.26, en, 0.7);
                dikdortgen(a, cam, boy * 0.38, -en * 0.4, boy * 0.06, en * 0.8);
            }
            case MOTOSIKLET -> {
                yuvarlak(a, cam, -boy / 2, -en * 0.25, boy, en * 0.5, 0.4);
                yuvarlak(a, boya, -0.5, -en / 2, 0.9, en, 0.9);
            }
        }
        double lamba = Math.min(0.5, en / 3);
        for (double y : new double[] {-en / 2 + 0.05, en / 2 - lamba - 0.05}) {
            dikdortgen(a, new Color(0xFFF3B0), boy / 2 - 0.25, y, 0.25, lamba);
            if (arac.frenYapiyorMu()) {
                dikdortgen(a, new Color(0xFF2D1F), -boy / 2, y, 0.35, lamba);
            }
        }
        boolean yanik = System.currentTimeMillis() / 400 % 2 == 0;
        if (arac.sagaDonuyorMu() && arac.getArka() < CIZGI && yanik) { // sağ sinyal
            dikdortgen(a, new Color(0xFF9F0A), boy / 2 - 0.7, en / 2 - 0.3, 0.6, 0.4);
            dikdortgen(a, new Color(0xFF9F0A), -boy / 2, en / 2 - 0.3, 0.6, 0.4);
        }
        a.dispose();
    }

    /** Üç lambalı ışığı, geri sayımı ve gelen araç sayısını kendi yolunun sağına çizer. */
    private void isikCiz(Graphics2D g2, Yon yon, double olcek) {
        int dx = yon.getIleriX();
        int dy = yon.getIleriY();
        double sag = YOL + 4.2;
        int x = (int) (getWidth() / 2.0 + (-(CIZGI + 2) * dx - sag * dy) * olcek);
        int y = (int) (getHeight() / 2.0 + (-(CIZGI + 2) * dy + sag * dx) * olcek);
        IsikRengi isik = kavsak.getIsik(yon);

        g2.setColor(Tema.KOYU);
        g2.fillRoundRect(x - 10, y - 26, 20, 52, 9, 9);
        lamba(g2, x, y - 16, new Color(0xE74C3C), isik == IsikRengi.KIRMIZI);
        lamba(g2, x, y, new Color(0xF4D03F), isik == IsikRengi.SARI);
        lamba(g2, x, y + 16, new Color(0x2ECC71), isik == IsikRengi.YESIL);

        boolean solda = dy > 0 || dx > 0; // yazı kavşaktan uzak tarafa gelsin
        String ad = yon.getAd() + ": " + kavsak.getKuyruk(yon) + " araç";
        g2.setColor(Tema.KOYU);
        g2.setFont(Tema.yazi(Font.BOLD, 15));
        yaz(g2, ad, x, y - 4, solda);
        if (isik != IsikRengi.KIRMIZI) {
            g2.setFont(Tema.yazi(Font.BOLD, 20));
            yaz(g2, kavsak.getKalanSure() + " sn", x, y + 19, solda);
        }
    }

    private static void lamba(Graphics2D g2, int x, int y, Color renk, boolean yaniyor) {
        g2.setColor(yaniyor ? renk : new Color(0x46525E));
        g2.fillOval(x - 6, y - 6, 12, 12);
    }

    private static void yaz(Graphics2D g2, String metin, int x, int y, boolean solda) {
        g2.drawString(metin, solda ? x - 18 - g2.getFontMetrics().stringWidth(metin) : x + 18, y);
    }

    /** Sürücülere otoparktaki boş yeri gösteren yönlendirme tabelası. */
    private void tabelaCiz(Graphics2D g2) {
        int bos = otopark.bosYerSayisi();
        g2.setColor(Tema.MAVI);
        g2.fillRoundRect(18, 18, 170, 58, 12, 12);
        g2.setColor(Color.WHITE);
        g2.setFont(Tema.yazi(Font.BOLD, 34));
        g2.drawString("P", 34, 60);
        g2.setFont(Tema.yazi(Font.BOLD, 17));
        g2.drawString(bos > 0 ? bos + " boş yer" : "DOLU", 72, 53);
    }

    private static void dikdortgen(Graphics2D g, Color renk, double x, double y, double en, double boy) {
        g.setColor(renk);
        g.fill(new Rectangle2D.Double(x, y, en, boy));
    }

    private static void yuvarlak(Graphics2D g, Color renk, double x, double y, double en, double boy, double kose) {
        g.setColor(renk);
        g.fill(new RoundRectangle2D.Double(x, y, en, boy, kose, kose));
    }
}

/** Ekranların ortak renkleri, yazı tipleri ve buton görünümü. */
final class Tema {
    static final Color ZEMIN = new Color(0xF3F5F7);
    static final Color KOYU = new Color(0x1F2D3A);
    static final Color MAVI = new Color(0x1F6FB2);
    static final Color YESIL = new Color(0x2E8B57);
    static final Color KIRMIZI = new Color(0xC0392B);
    static final Color SARI = new Color(0xE0A100);
    static final Color GRI = new Color(0x6B7885);
    static final String YILDIZ = "<font color=#F5B800>★</font>"; // abone işareti, HTML yazı içinde kullanılır

    private Tema() {
    }

    /** Windows görünümünü ve Türkçe pencere butonlarını ayarlar. */
    static void uygula() {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (ReflectiveOperationException | UnsupportedLookAndFeelException e) {
            // Sistem görünümü yoksa Java'nın varsayılan görünümü kullanılır.
        }
        UIManager.put("OptionPane.okButtonText", "Tamam");
        UIManager.put("OptionPane.yesButtonText", "Evet");
        UIManager.put("OptionPane.noButtonText", "Hayır");
    }

    /** Bugünkü zamanlarda yalnızca saati, eskilerde tarihi de yazar. */
    static String zaman(LocalDateTime an) {
        boolean bugun = an.toLocalDate().equals(LocalDate.now());
        return an.format(DateTimeFormatter.ofPattern(bugun ? "'Bugün' HH:mm" : "dd.MM.yyyy HH:mm"));
    }

    static Font yazi(int stil, int boyut) {
        return new Font("Segoe UI", stil, boyut);
    }

    static JButton buton(String metin, Color renk) {
        JButton buton = new JButton(metin);
        buton.setFont(yazi(Font.BOLD, 14));
        buton.setForeground(Color.WHITE);
        buton.setBackground(renk);
        buton.setContentAreaFilled(false);
        buton.setOpaque(true);
        buton.setFocusPainted(false);
        buton.setBorder(BorderFactory.createEmptyBorder(9, 16, 9, 16));
        buton.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return buton;
    }

    static JLabel etiket(String metin, int stil, int boyut, Color renk) {
        JLabel etiket = new JLabel(metin);
        etiket.setFont(yazi(stil, boyut));
        etiket.setForeground(renk);
        etiket.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 8)); // yazı kenarda kesilmesin
        return etiket;
    }
}
