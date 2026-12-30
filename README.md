# 📷 FotoBul – Türkçe İstem Kullanarak Galeride Fotoğraf Arama

FotoBul, Android cihazlarda bulunan fotoğrafların içeriklerini analiz ederek Türkçe anahtar kelimelerle aranmasını sağlayan bir mobil uygulamadır.

Uygulama, fotoğrafları önceden analiz ederek Türkçe bir etiket indeksi oluşturur. Arama sırasında görüntü etiketleme veya çeviri modellerini yeniden çalıştırmadan, kayıtlı indeks üzerinden sonuçları getirir.

## 🎯 Projenin Amacı

Telefon galerilerinde bulunan fotoğrafların dosya adlarından bağımsız olarak içeriklerine göre bulunabilmesini sağlamak ve arama sırasında tekrarlanan makine öğrenmesi işlemlerini ortadan kaldırmaktır.

## ✨ Özellikler

- Türkçe anahtar kelimelerle fotoğraf arama
- Otomatik görüntü analizi ve etiketleme
- İngilizce etiketlerin Türkçeye çevrilmesi
- Türkçe karakter normalizasyonu
- Çok kelimeli arama desteği
- Artımlı indeksleme (Incremental Indexing)
- Ters indeks (Inverted Index) ile kelime eşleştirme
- Kişisel etiket ekleme ve düzenleme
- Otomatik etiketlere geri dönme
- SQLite ile kalıcı veri saklama
- Hazır indeks üzerinden çevrimdışı arama
- Arama sırasında sıfır ML Kit model çağrısı

## 🛠️ Kullanılan Teknolojiler

| Teknoloji | Kullanım Amacı |
|---|---|
| Kotlin | Uygulama geliştirme |
| Android Studio | Geliştirme ortamı |
| Jetpack Compose | Kullanıcı arayüzü |
| Material Design 3 | Arayüz bileşenleri |
| MediaStore | Galeri fotoğraflarına erişim |
| Google ML Kit Image Labeling | Görüntü analizi ve etiketleme |
| Google ML Kit Translation | İngilizce-Türkçe çeviri |
| SQLite | Kalıcı veri saklama |
| Kotlin Coroutines | Asenkron işlemler |

## ⚙️ Çalışma Mantığı

Uygulama iki temel aşamadan oluşmaktadır.

### 1. İndeksleme Aşaması

1. Kullanıcıdan galeri erişim izni alınır.
2. MediaStore üzerinden fotoğraflar okunur.
3. Fotoğrafların URI ve son değiştirilme zamanı bilgileri kontrol edilir.
4. Yeni veya değiştirilmiş fotoğraflar ML Kit ile analiz edilir.
5. En az 0,50 güven skoruna sahip etiketler değerlendirilir.
6. Güven skoruna göre en fazla 8 etiket seçilir.
7. İngilizce etiketler yerel sözlük ve gerektiğinde ML Kit Translation ile Türkçeye çevrilir.
8. Elde edilen bilgiler SQLite veritabanına kaydedilir.

### 2. Arama Aşaması

1. Kullanıcı Türkçe bir arama sorgusu girer.
2. Sorgu normalizasyon işleminden geçirilir.
3. Hazır ters indeks üzerinden ilgili kelimeler aranır.
4. Birden fazla kelime girildiğinde fotoğraf listelerinin kesişimi alınır.
5. Eşleşen fotoğraflar kullanıcıya gösterilir.

**Arama sırasında görüntü analizi ve çeviri modeli çalıştırılmaz.**

## 🔍 Türkçe Karakter Normalizasyonu

Farklı yazım biçimlerinin aynı sonuçları verebilmesi için sorgular ve kayıtlı etiketler normalleştirilir.

| Kullanıcı Sorgusu | Normalleştirilmiş Hâli |
|---|---|
| Köpek | kopek |
| KÖPEK | kopek |
| Çiçek | cicek |
| İçli Köfte | icli kofte |
| Zürafa | zurafa |
| Ağaç | agac |

Bu yöntem Türkçe karakter kullanılmadan yapılan aramaları da destekler. Ancak kar ve kâr gibi farklı anlamlara sahip kelimelerin aynı biçime dönüşmesi yanlış eşleşmelere neden olabilir.

## 🚀 Projenin Özgün Katkıları

### Artımlı İndeksleme

Her indeksleme işleminde fotoğrafların URI ve DATE_MODIFIED bilgileri karşılaştırılır. Daha önce analiz edilmiş ve değişmemiş fotoğraflar atlanır. Yalnızca yeni veya değiştirilmiş görseller yeniden analiz edilir.

### Ters İndeks ile Arama

Her kelimenin hangi fotoğraflarda bulunduğu bellekte tutulur. Çok kelimeli sorgularda ilgili listelerin kesişimi alınarak sonuçlar elde edilir.

Örneğin `orman safari` sorgusunda her iki etiketi de içeren fotoğraflar listelenir.

### Kişisel Etiketleme

Kullanıcı, otomatik oluşturulan etiketleri düzenleyebilir ve fotoğraflara kişisel açıklamalar ekleyebilir.

Kişisel etiketler ayrı bir veritabanı tablosunda saklanır ve arama sırasında öncelikli olarak kullanılır. Otomatik etiketler korunur.

### Çevrimdışı Çalışma

Görüntü analizi cihaz üzerinde gerçekleştirilir. Hazır indeks üzerinden internet bağlantısı olmadan arama yapılabilir.

İlk kullanımda çeviri modelinin indirilmesi için internet bağlantısı gerekebilir.

## 📚 Literatür ve Yöntem Seçimi

Proje kapsamında CLIP, PicQuery, Google ML Kit ve COCO çalışmaları incelenmiştir.

CLIP yaklaşımında görüntüler ve metinler ortak bir vektör uzayında temsil edilmektedir. PicQuery uygulaması MobileCLIP2 kullanarak cihaz üzerinde anlamsal fotoğraf araması gerçekleştirmektedir.

FotoBul'da görüntülerin önceden analiz edilmesi yaklaşımından yararlanılmıştır. Sorgu sırasında makine öğrenmesi modeli çalıştırılmasına ihtiyaç duyulmaması amacıyla Türkçe etiket tabanlı indeksleme yöntemi tercih edilmiştir.

## 📂 Proje Yapısı

    app/src/main/java/com/merve/fotobul/
    ├── MainActivity.kt
    ├── PhotoIndexer.kt
    ├── PhotoDatabase.kt
    └── SearchIndex.kt

| Dosya | Görevi |
|---|---|
| MainActivity.kt | Kullanıcı arayüzü, galeri erişimi ve kullanıcı işlemleri |
| PhotoIndexer.kt | Görüntü analizi, çeviri ve artımlı indeksleme |
| PhotoDatabase.kt | SQLite veritabanı ve kişisel etiket işlemleri |
| SearchIndex.kt | Türkçe normalizasyon, ters indeks ve arama |

## 🗄️ Veritabanı Yapısı

### photos

| Alan | Açıklama |
|---|---|
| uri | Fotoğrafın benzersiz erişim adresi |
| modified | Son değiştirilme zamanı |
| tags | Otomatik oluşturulan etiketler |

### custom_tags

| Alan | Açıklama |
|---|---|
| uri | Fotoğrafın erişim adresi |
| tags | Kullanıcının belirlediği kişisel etiketler |

Fotoğrafların kendileri yerine erişim adresleri ve etiket bilgileri saklanmaktadır.

## 📊 Deneyler ve Performans Sonuçları

### Kullanılan Veri Setleri

| Veri Seti | Görsel Sayısı | Kullanım Amacı |
|---|---:|---|
| Yerel test koleksiyonu | 17 | İşlevsel doğrulama ve kişisel etiketleme |
| COCO128 | 128 | Performans ve arama başarısı değerlendirmesi |
| Toplam | 145 | Kontrollü deneyler |

### Performans Ölçümleri

Deneyler Android API 37 emülatöründe beş kez tekrarlanmış ve medyan süreler hesaplanmıştır.

| Deney | İşlem | Medyan Süre |
|---|---|---:|
| E1 | İlk 17 fotoğrafın indekslenmesi | 1586,01 ms |
| E2 | Türkçe arama sorgusu | 0,315 ms |
| E3 | 128 yeni fotoğrafın indekslenmesi | 6890,22 ms |
| E4 | Değişmeyen galerinin tekrar taranması | 5,56 ms |
| E5 | Veritabanının yeniden açılması ve kontrolü | 44,92 ms |

Ölçümlere galeri okuma ve ekran çizim süreleri dahil değildir. Model dosyaları cihazda hazır durumdadır.

Beş arama ölçümünün tamamında görüntü etiketleme ve çeviri modeli çağrı sayılarının sıfır olduğu doğrulanmıştır.

### COCO128 Arama Başarısı

Referans etiketi bulunan 126 görsel üzerinde beş Türkçe sorgu değerlendirilmiştir.

| Sorgu | Precision | Recall | F1 |
|---|---:|---:|---:|
| Kedi | %44,4 | %100 | %61,5 |
| Köpek | %40,0 | %66,7 | %50,0 |
| Kuş | %16,7 | %100 | %28,6 |
| Araba | %33,3 | %25,0 | %28,6 |
| Bisiklet | %14,3 | %33,3 | %20,0 |
| Makro Ortalama | %29,7 | %65,0 | %37,7 |

### Kişisel Etiketlerin Etkisi

17 görsellik yerel test koleksiyonunda elde edilen sonuçlar:

| Sorgu | Otomatik Etiket Kesinliği | Kişisel Etiket Sonrası Kesinlik |
|---|---:|---:|
| Kedi | %50 | %100 |
| Köpek | %66,7 | %100 |

Kişisel etiket düzeltmeleri sayesinde her iki sorguda da birer yanlış eşleşme giderilmiştir. Bu sonuçlar yalnızca değerlendirilen yerel örnekleri kapsamaktadır.

## ⚠️ Sınırlılıklar

- Otomatik görüntü etiketleme modeli hatalı veya eksik etiketler üretebilir.
- Arama başarısı oluşturulan etiketlerin kapsamına bağlıdır.
- Nesneler arasındaki konumsal ilişkiler değerlendirilemez.
- Türkçe karakter normalizasyonu bazı kelimelerde anlam çakışmalarına neden olabilir.
- Tekrarlı deneylerin son turunda otomatik etiketleme sonuçlarında değişkenlik gözlemlenmiştir. Kesin nedeni belirlenememiştir.

## 💻 Kurulum ve Çalıştırma

### Gereksinimler

- Android Studio
- Android SDK 37
- Android 8.0 (API 26) veya üzeri bir cihaz ya da emülatör

### Kurulum

1. Projeyi bilgisayarınıza indirin.

   git clone https://github.com/nesface/FotoBul.git

2. Android Studio üzerinden proje klasörünü açın.
3. Gradle senkronizasyonunun tamamlanmasını bekleyin.
4. Emülatör veya fiziksel Android cihazınızı seçin.
5. Run butonuna basarak uygulamayı çalıştırın.
6. Galeri erişim iznini verin.
7. Fotoğrafları İndeksle butonuna basın.
8. Türkçe anahtar kelimelerle arama yapın.

## 📖 Kaynaklar

1. [Google ML Kit – Image Labeling](https://developers.google.com/ml-kit/vision/image-labeling/android)
2. [Radford et al. – Learning Transferable Visual Models From Natural Language Supervision](https://proceedings.mlr.press/v139/radford21a.html)
3. [PicQuery – GitHub](https://github.com/greyovo/PicQuery)
4. [Google ML Kit – Translation](https://developers.google.com/ml-kit/language/translation/android)
5. [Microsoft COCO – Common Objects in Context](https://arxiv.org/abs/1405.0312)
6. [Open Images V7](https://storage.googleapis.com/openimages/web/index.html)
7. [Jetpack Compose](https://developer.android.com/compose)
8. [Android MediaStore](https://developer.android.com/training/data-storage/shared/media)
9. [SQLiteOpenHelper](https://developer.android.com/reference/android/database/sqlite/SQLiteOpenHelper)
10. Pinterest üzerinden oluşturulan 17 görsellik yerel test koleksiyonu.
11. [Ultralytics COCO128](https://docs.ultralytics.com/datasets/detect/coco128/)

## 👩‍💻 Geliştirici

**Merve Yörük**

Karadeniz Teknik Üniversitesi  
Mühendislik Fakültesi  
Bilgisayar Mühendisliği Bölümü  
Mobil Programlama Dersi Dönem Projesi

Aralık 2026, Trabzon
