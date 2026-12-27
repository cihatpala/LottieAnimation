# LottieAnimation

Her şeyi ezberlemek için bir Android uygulaması: İngilizce kelimeler, tarihler, formüller, sınav soruları. Quizlerini kategorilere ayırırsın, kutu yöntemiyle çalışırsın, hazırladıklarını başkalarıyla paylaşırsın.

## Neler var

- **Kategoriler:** iç içe istediğin kadar alt kategori.
- **Sorular:** ön ve arka yüzlü kart ya da 2-5 seçenekli çoktan seçmeli. `apple - elma` gibi satırları yapıştırarak toplu ekleme.
- **Çalışma:** bilinen soru bir üst kutuya geçer ve daha seyrek sorulur, bilinmeyen ilk kutuya döner. Kartlar tersten de sorulabilir. "Bugün tekrar et" zamanı gelenleri toplar.
- **Sosyal:** quiz veya kategori ağacı paylaşma, Keşfet, arama, takip, beğeni, yorum, kendi hesabına alma, bildirme ve engelleme.
- **Hesap:** Google veya e-posta ile giriş, cihazlar arası eşitleme, hesap silme. Giriş yapmadan da çalışır.

## Yapı

```
app/src/main/java/com/cihat/egitim/lottieanimation
├── domain   Modeller, kurallar (kutu yöntemi, kategori ağacı) ve depo arayüzleri
├── data     Room veritabanı, Firebase, eşitleme; arayüzlerin gerçek hali
├── ui       Ekran başına bir paket: durum + ViewModel + Compose ekranı
└── di       AppContainer, nesnelerin kurulduğu tek yer
```

- Ekranlar her zaman telefondaki veritabanından beslenir. İnternet yalnızca eşitleme ve sosyal kısım için gerekir.
- Her cevap verildiği anda kaydedilir.
- Eşitlemede her soru ayrı karşılaştırılır, son değişen kazanır. İki telefonda farklı sorulara çalışmak ilerleme kaybettirmez.
- Veritabanı sürümünü artırırken `Migrations.kt` içine geçiş yazmak zorunludur. Yazılmazsa uygulama açılmaz, veri silinmez.

## Firebase kurulumu

Paylaşım ve eşitleme için bir kez yapılır:

1. [Firebase konsolunda](https://console.firebase.google.com/) Authentication altında **Google** ve **E-posta/Şifre** yöntemlerini aç.
2. Firestore Database oluştur (production modunda).
3. Uygulamayı imzalayan anahtarın SHA-1 değerini Proje ayarları altında Android uygulamasına ekle, yeni `google-services.json` dosyasını `app/` içine koy. SHA-1 için: `./gradlew signingReport`
4. Güvenlik kurallarını ve dizinleri yükle:

   ```
   npx firebase-tools login
   npx firebase-tools deploy --only firestore --project PROJE_KIMLIGI
   ```

Kurallar yüklenmeden uygulamayı yayınlama: veriyi koruyan şey bu kurallardır.

## Testler

```
./gradlew testDebugUnitTest          # uygulama testleri
cd firestore-tests && npm ci && npm test   # güvenlik kuralları (Java gerekir)
```
