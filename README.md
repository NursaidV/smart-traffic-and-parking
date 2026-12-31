# Akıllı Trafik ve Otopark Yönetim Simülatörü

Bir kavşağın trafik ışıklarını ve 20 araçlık bir otoparkı tek pencereden yöneten Java masaüstü uygulaması.

**Hazırlayanlar:** Adil Emre Çelik, Nursaid Vural

![Trafik simülasyonu](docs/ekran-trafik.png)

## Özellikler

- **Trafik:** Dört yönlü kavşak simülasyonu. Araçlar tek tek hızlanır, fren yapar, öndekini takip eder ve sağa dönebilir. Akıllı ışık yeşil süresini yoğunluğa göre ayarlar, sabit süreli ışıkla karşılaştırılabilir. Yoğunluk ve hız ekrandan seçilir.
- **Otopark:** Plaka denetimi, araç girişi ve çıkışı, araç türüne göre ücret, abonelere %20 indirim. Abonelik girişte seçilir, abone araçlar yıldızla gösterilir. Seçilen aracın park süresi ve o anki ücreti görünür.
- **Rapor:** Geçmiş kayıtlar ve toplam gelir.
- **Kalıcı veri:** Kayıtlar `veri` klasöründe saklanır, program yeniden açıldığında geri gelir.

## Çalıştırma

Java 17 veya üzeri gerekir. Windows'ta `calistir.bat` dosyasına çift tıklayın. Diğer sistemlerde:

```
java -jar TrafikOtopark.jar
```

Kodu değiştirdikten sonra `derle.bat` ile yeniden derleyin (JDK gerekir).

## Dosyalar

| Dosya | İçerik |
| --- | --- |
| `src/Main.java` | Programı başlatır |
| `src/Otopark.java` | Otopark, araç sınıfları, ücretler ve hatalar |
| `src/Kavsak.java` | Kavşak, araçların hareketi ve ışık kuralları |
| `src/DosyaDeposu.java` | Dosyaya kaydetme ve yükleme |
| `src/AnaPencere.java` | Pencere ve bütün ekranlar |
| `src/Testler.java` | Otomatik testler |
| `docs` | Dokümantasyon ve görseller |

Testleri çalıştırmak için:

```
java -cp TrafikOtopark.jar Testler
```

![UML sınıf diyagramı](docs/uml.png)

![Otopark yönetimi](docs/ekran-otopark.png)
