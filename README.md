# Vakit Yönetici

Raspberry Pi tabanlı İlkVakit cihazını Android telefondan yapılandırmak ve yönetmek için uygulama.

## İçerik

- `android/` — Android Pi yöneticisi Gradle projesi
- `.github/workflows/android-release.yml` — tag gönderilince imzalı APK üretip GitHub Release yayımlar

Uygulama Pi ayar arayüzünü WebView içinde açar, Pi saatini telefondan eşitleyebilir, Pi program/veri paketlerini kullanıcı onayıyla indirip Pi'ye yükler. Mağaza öncesi kendi APK'sı için GitHub Release kontrolü ve Android onaylı yükleme ekranı vardır.

## GitHub dağıtımı

APK içindeki sürüm denetleyicisi GitHub Releases API'sinden son kararlı sürümü okur. Bu istek kimlik doğrulamasız olduğundan, uygulama güncelleme denetiminin çalışması için bu repo genel erişime açık olmalıdır. Repo gizli kalacaksa sonraki aşamada Worker üzerinden özel release erişimi eklenmelidir.

Her APK tek bir kalıcı release keystore ile imzalanmalıdır. Güncellemeler ancak aynı applicationId, aynı imza anahtarı ve daha yüksek versionCode ile kurulur. Debug APK imzası release imzasından farklıdır; debug sürümünden ilk imzalı GitHub sürümüne geçerken debug uygulamasını kaldırıp imzalı APK'yı kurun.

GitHub repo **Settings → Secrets and variables → Actions** bölümüne şu Actions secrets değerlerini ekleyin:

- `ANDROID_KEYSTORE_BASE64` — release keystore dosyasının base64 metni
- `ANDROID_KEYSTORE_PASSWORD` — keystore parolası
- `ANDROID_KEY_ALIAS` — anahtar takma adı
- `ANDROID_KEY_PASSWORD` — anahtar parolası

Keystore oluşturmak için Android Studio JDK'sının keytool aracını kullanabilirsiniz. Aşağıdaki komut sizden parolaları etkileşimli olarak ister; parolaları komuta yazmayın:

```powershell
& "C:\Program Files\Android\Android Studio\jbr\bin\keytool.exe" -genkeypair -v -keystore ..\vakit-yonetici-release.jks -alias ilkvakit-pi -keyalg RSA -keysize 4096 -validity 10000
[Convert]::ToBase64String([IO.File]::ReadAllBytes("..\vakit-yonetici-release.jks")) | Set-Clipboard
```

Release keystore'u repo dışındaki güvenli bir yerde yedekleyin. Base64 çıktısını GitHub'daki `ANDROID_KEYSTORE_BASE64` secret alanına yapıştırın; dosyayı veya parolaları Git'e eklemeyin.

Secrets bir kez tanımlandıktan sonra, uygulama sürümünü `android/app/build.gradle` içinde artırıp aynı `vX.Y.Z` Git etiketini gönderin. Örneğin mevcut kaynak sürümü `0.1.7` için ilk etiket `v0.1.7` olur. Workflow imzalı APK ve SHA-256 dosyasını release'e yükler.

Bu APK yükleme izni ve GitHub kendi kendini güncelleme akışı mağaza öncesi sürüm içindir. Google Play dağıtımına geçerken Play'e verilecek sürümden harici APK güncelleme özelliği ve `REQUEST_INSTALL_PACKAGES` izni çıkarılmalıdır.
