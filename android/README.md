# Android Pi yöneticisi

İlkVakit Pi yönetici Android uygulamasının Gradle projesi bu klasördedir.

- Android Studio'da bu `android/` klasörünü açın.
- Pi bağlantısı, telefon saati eşitleme ve Pi paket güncellemeleri uygulama içindedir.
- GitHub APK kontrolü ana ekrandan başlatılır; uygulama mobil veri üzerinden release metadata'sını ve APK'yı alır.
- İndirilen APK'nın boyutu ve GitHub SHA-256 özeti doğrulanır. Android yükleyicisi kullanıcı onayı ister.
- Yeni release için `versionCode`/ `versionName` değerlerini artırın, Actions secrets'ı tanımlayın ve `vX.Y.Z` tag'ini gönderin.
- Keystore ve parolalar kaynak koduna eklenmemelidir.

Mevcut paket kimliği: `tr.ilkvakit.mobile`; sürüm: `0.1.7` (versionCode 8).
