# PrimePass - çalıştırma

1. ZIP dosyasını bir klasöre çıkar. İçindeki `PrimePass` klasörünü aç.
2. Bu klasörde bir terminal açıp `python tools/build.py run` komutunu çalıştır.
3. JDK 17 veya daha yenisi gerekir. Araç Windows'ta NetBeans'in varsayılan JDK konumunu da bulabilir. Başka bir kurulum kullanıyorsan JAVA_HOME değişkenini JDK klasörüne ayarla.
4. Python yerine Apache Ant kullanabilirsin: `ant run`.
5. JDK'nın java komutu PATH'te ise hazır uygulama `java -jar dist/PrimePass.jar` ile açılır.

Kontroller: `python tools/build.py all` ve grafik ortamında `python tools/build.py gui-test`.

Veriler çalıştırma klasöründeki `data/primepass.properties` dosyasına kaydedilir. Uygulamayı aynı klasörden aç; veri klasörünü GitHub'a yükleme. Uygulama yerel bir ders projesi prototipidir; gerçek para almaz veya göndermez. Kullanıcı hesabı/yönetici paneli yoktur. Konser ve atölyeler iade edilebilir; iptal edilmiş tüm etkinlik türlerinde iadeye izin verilir. İade, etkinlik seçiminden bağımsız olarak "Ticket for Refund" alanında seçilen bilete uygulanır.

Orijinal tasarım korunmuştur; eski kayıtların da iade edilebilmesi için bilet seçimi alanı eklenmiştir. Sonradan yapılan değişiklikler CHANGES.md içinde açıklanır. Kaynak ZIP'in aslı korunmuştur. Derleme ve test betikleri GitHub hesabına bağlanmaz veya CV dosyalarını değiştirmez.
