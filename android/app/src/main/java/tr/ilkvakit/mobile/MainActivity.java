package tr.ilkvakit.mobile;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.content.Intent;
import android.text.InputType;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

public final class MainActivity extends Activity {
    private static final String WORKER = "https://ilkvakit.tr";
    private static final int RELEASE_LIMIT = 32 * 1024 * 1024;
    private static final int DATA_LIMIT = 64 * 1024 * 1024;

    private ConnectivityManager connectivity;
    private EditText piAddress;
    private EditText password;
    private TextView status;
    private Button loginButton;
    private Button checkButton;
    private Button timeButton;
    private Button settingsButton;
    private Button installButton;
    private Button appUpdateCheckButton;
    private Button appUpdateDownloadButton;
    private Button appUpdateInstallButton;
    private TextView appUpdateStatus;
    private Network wifiNetwork;
    private String sessionCookie;
    private String csrfToken;
    private String piBaseAddress = "http://10.10.10.1";
    private UpdatePlan plan;
    private GitHubAppUpdater.Update availableAppUpdate;
    private File stagedAppUpdate;
    private static final int INSTALL_SOURCE_REQUEST = 47;

    @Override public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        connectivity = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
        buildLoginScreen();
    }

    private void buildLoginScreen() {
        loginButton = null;
        checkButton = null;
        timeButton = null;
        settingsButton = null;
        installButton = null;
        appUpdateCheckButton = null;
        appUpdateDownloadButton = null;
        appUpdateInstallButton = null;
        appUpdateStatus = null;
        status = null;
        plan = null;
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(24), dp(36), dp(24), dp(24));
        page.setBackgroundColor(0xfff1f5f3);

        TextView brand = text("İlkVakit Pi", 30, 0xff123a2a);
        brand.setTypeface(null, android.graphics.Typeface.BOLD);
        brand.setPadding(0, dp(28), 0, dp(4));
        page.addView(brand, matchWrap());

        TextView intro = text("Raspberry Pi ayar ve güncelleme uygulaması", 16, 0xff64746b);
        intro.setPadding(0, 0, 0, dp(24));
        page.addView(intro, matchWrap());

        LinearLayout card = card(page);
        TextView title = text("Pi’ye bağlan", 21, 0xff183b2d);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        card.addView(title, matchWrap());
        TextView networkHint = text("Telefonu ilkVakit Wi‑Fi ağına bağlayın.", 14, 0xff64746b);
        networkHint.setPadding(0, 0, 0, dp(12));
        card.addView(networkHint, matchWrap());

        TextView addressLabel = text("Pi adresi", 14, 0xff3e5147);
        card.addView(addressLabel, matchWrap());
        piAddress = field("http://10.10.10.1", piBaseAddress, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        card.addView(piAddress, matchWrap());

        TextView passwordLabel = text("Pi şifresi", 14, 0xff3e5147);
        card.addView(passwordLabel, matchWrap());
        password = field("Şifrenizi girin", "", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        card.addView(password, matchWrap());

        loginButton = new Button(this);
        loginButton.setText("Giriş yap");
        styleButton(loginButton, 0xff176b45, 0xffffffff, 0xff176b45);
        card.addView(loginButton, matchWrap());
        loginButton.setOnClickListener(v -> connectPi());

        status = text("Saat eşitleme Pi Wi‑Fi’siyle; sürüm ve paket indirme mobil veriyle çalışır.", 13, 0xff64746b);
        status.setPadding(0, dp(12), 0, 0);
        card.addView(status, matchWrap());

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.addView(page);
        setContentView(scroll);
    }

    private void buildHomeScreen() {
        loginButton = null;
        password = null;
        piAddress = null;
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(18), dp(24), dp(18), dp(28));
        page.setBackgroundColor(0xfff1f5f3);

        TextView brand = text("İlkVakit Pi", 27, 0xff123a2a);
        brand.setTypeface(null, android.graphics.Typeface.BOLD);
        page.addView(brand, matchWrap());
        TextView subtitle = text("Pi bağlantısı hazır", 14, 0xff64746b);
        subtitle.setPadding(0, 0, 0, dp(12));
        page.addView(subtitle, matchWrap());

        LinearLayout connection = card(page);
        TextView connectionTitle = text("BAĞLANTI", 12, 0xff66766d);
        connectionTitle.setTypeface(null, android.graphics.Typeface.BOLD);
        connection.addView(connectionTitle, matchWrap());
        connection.addView(text(piBaseAddress, 16, 0xff26352d), matchWrap());
        settingsButton = new Button(this);
        settingsButton.setText("Pi ayarlarını aç");
        styleButton(settingsButton, 0xffffffff, 0xff176b45, 0xffd5e0d9);
        connection.addView(settingsButton, matchWrap());
        settingsButton.setOnClickListener(v -> openSettings());

        LinearLayout appUpdates = card(page);
        TextView appUpdateTitle = text("İlkVakit Pi uygulaması", 18, 0xff183b2d);
        appUpdateTitle.setTypeface(null, android.graphics.Typeface.BOLD);
        appUpdates.addView(appUpdateTitle, matchWrap());
        appUpdates.addView(text("Mağaza öncesi APK sürümleri GitHub’dan alınır. Android kurulumu sizden onay ister.", 14, 0xff64746b), matchWrap());
        appUpdateCheckButton = new Button(this);
        appUpdateCheckButton.setText("Uygulama sürümünü kontrol et");
        styleButton(appUpdateCheckButton, 0xff176b45, 0xffffffff, 0xff176b45);
        appUpdates.addView(appUpdateCheckButton, matchWrap());
        appUpdateCheckButton.setOnClickListener(v -> checkManagerAppUpdate());
        appUpdateDownloadButton = new Button(this);
        appUpdateDownloadButton.setText("Yeni APK’yı indir");
        styleButton(appUpdateDownloadButton, 0xffe7eeea, 0xff244536, 0xffd5e0d9);
        appUpdateDownloadButton.setEnabled(false);
        appUpdates.addView(appUpdateDownloadButton, matchWrap());
        appUpdateDownloadButton.setOnClickListener(v -> downloadManagerAppUpdate());
        appUpdateInstallButton = new Button(this);
        appUpdateInstallButton.setText("İndirilen APK’yı yükle");
        styleButton(appUpdateInstallButton, 0xffffffff, 0xff176b45, 0xffd5e0d9);
        appUpdateInstallButton.setEnabled(false);
        appUpdates.addView(appUpdateInstallButton, matchWrap());
        appUpdateInstallButton.setOnClickListener(v -> installManagerAppUpdate());
        appUpdateStatus = text("GitHub sürümü henüz kontrol edilmedi.", 14, 0xff34453b);
        appUpdates.addView(appUpdateStatus, matchWrap());

        LinearLayout updates = card(page);
        TextView updateTitle = text("Güncellemeler", 20, 0xff183b2d);
        updateTitle.setTypeface(null, android.graphics.Typeface.BOLD);
        updates.addView(updateTitle, matchWrap());
        TextView updateHint = text("Sürümleri kontrol edin; bulunan program ve veri paketlerini gözden geçirip Pi’ye yükleyin.", 14, 0xff64746b);
        updateHint.setPadding(0, 0, 0, dp(10));
        updates.addView(updateHint, matchWrap());
        checkButton = new Button(this);
        checkButton.setText("Sürümleri kontrol et");
        styleButton(checkButton, 0xff176b45, 0xffffffff, 0xff176b45);
        updates.addView(checkButton, matchWrap());
        checkButton.setOnClickListener(v -> checkUpdates());
        installButton = new Button(this);
        installButton.setText("Seçili güncellemeleri Pi’ye yükle");
        styleButton(installButton, 0xffe7eeea, 0xff244536, 0xffd5e0d9);
        installButton.setEnabled(false);
        updates.addView(installButton, matchWrap());
        installButton.setOnClickListener(v -> confirmAndInstall());
        status = text("Henüz sürüm kontrolü yapılmadı.", 14, 0xff34453b);
        status.setPadding(0, dp(8), 0, 0);
        updates.addView(status, matchWrap());

        LinearLayout time = card(page);
        TextView timeTitle = text("Saat eşitleme", 18, 0xff183b2d);
        timeTitle.setTypeface(null, android.graphics.Typeface.BOLD);
        time.addView(timeTitle, matchWrap());
        time.addView(text("Telefon saati Pi’ye yalnız yerel Wi‑Fi üzerinden gönderilir.", 14, 0xff64746b), matchWrap());
        timeButton = new Button(this);
        timeButton.setText("Telefon saatini Pi ile eşitle");
        styleButton(timeButton, 0xffffffff, 0xff176b45, 0xffd5e0d9);
        time.addView(timeButton, matchWrap());
        timeButton.setOnClickListener(v -> syncTimeOnly());

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.addView(page);
        setContentView(scroll);
    }

    private TextView text(String value, int size, int color) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        return view;
    }

    private LinearLayout card(LinearLayout parent) {
        LinearLayout view = new LinearLayout(this);
        view.setOrientation(LinearLayout.VERTICAL);
        view.setPadding(dp(18), dp(16), dp(18), dp(10));
        view.setBackground(rounded(0xffffffff, 0xffe2e9e5, 18));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.bottomMargin = dp(14);
        parent.addView(view, params);
        return view;
    }

    private GradientDrawable rounded(int fill, int stroke, int radius) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(fill);
        drawable.setCornerRadius(dp(radius));
        drawable.setStroke(dp(1), stroke);
        return drawable;
    }

    private void styleButton(Button button, int fill, int foreground, int stroke) {
        button.setAllCaps(false);
        button.setTextColor(foreground);
        button.setTextSize(15);
        button.setMinHeight(dp(48));
        button.setPadding(dp(14), dp(8), dp(14), dp(8));
        button.setBackground(rounded(fill, stroke, 12));
    }

    private EditText field(String hint, String value, int inputType) {
        EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setHint(hint);
        input.setText(value);
        input.setInputType(inputType);
        input.setPadding(dp(13), dp(10), dp(13), dp(10));
        input.setTextColor(0xff26352d);
        input.setHintTextColor(0xff829087);
        input.setBackground(rounded(0xfff9fbfa, 0xffd5e0d9, 10));
        return input;
    }

    private LinearLayout.LayoutParams matchWrap() {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.bottomMargin = dp(7);
        return p;
    }

    private int dp(int value) { return (int) (value * getResources().getDisplayMetrics().density + 0.5f); }

    private void setStatus(String message) { runOnUiThread(() -> { if (status != null) status.setText(message); }); }
    private void setBusy(boolean busy) {
        runOnUiThread(() -> {
            if (loginButton != null) loginButton.setEnabled(!busy);
            if (checkButton != null) checkButton.setEnabled(!busy);
            if (timeButton != null) timeButton.setEnabled(!busy);
            if (settingsButton != null) settingsButton.setEnabled(!busy);
            if (installButton != null) installButton.setEnabled(!busy && plan != null && !plan.items.isEmpty());
            if (appUpdateCheckButton != null) appUpdateCheckButton.setEnabled(!busy);
            if (appUpdateDownloadButton != null) appUpdateDownloadButton.setEnabled(!busy && availableAppUpdate != null);
            if (appUpdateInstallButton != null) appUpdateInstallButton.setEnabled(!busy && stagedAppUpdate != null && stagedAppUpdate.isFile());
        });
    }

    private String installedAppVersion() throws Exception {
        return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
    }

    private void checkManagerAppUpdate() {
        availableAppUpdate = null;
        stagedAppUpdate = null;
        appUpdateDownloadButton.setEnabled(false);
        appUpdateInstallButton.setEnabled(false);
        appUpdateStatus.setText("GitHub sürümü kontrol ediliyor…");
        setBusy(true);
        new Thread(() -> {
            try {
                Network cellular = requestCellularNetwork();
                try {
                    GitHubAppUpdater.Update update = GitHubAppUpdater.check(cellular, installedAppVersion());
                    runOnUiThread(() -> {
                        availableAppUpdate = update;
                        if (update == null) {
                            appUpdateStatus.setText("Uygulama güncel (" + safeInstalledAppVersion() + ").");
                            appUpdateDownloadButton.setEnabled(false);
                        } else {
                            String notes = update.notes == null ? "" : update.notes.trim();
                            if (notes.length() > 500) notes = notes.substring(0, 500) + "…";
                            appUpdateStatus.setText("Yeni GitHub sürümü: " + update.tag + (notes.isEmpty() ? "" : "\n" + notes));
                            appUpdateDownloadButton.setEnabled(true);
                        }
                    });
                } finally { releaseNetwork(cellular); }
            } catch (Exception error) {
                runOnUiThread(() -> appUpdateStatus.setText("Uygulama sürümü kontrol edilemedi: " + readable(error)));
            } finally { setBusy(false); }
        }, "ilkvakit-manager-app-check").start();
    }

    private String safeInstalledAppVersion() {
        try { return installedAppVersion(); }
        catch (Exception ignored) { return "bilinmiyor"; }
    }

    private void downloadManagerAppUpdate() {
        GitHubAppUpdater.Update update = availableAppUpdate;
        if (update == null) return;
        appUpdateStatus.setText(update.tag + " indiriliyor ve SHA-256 ile doğrulanıyor…");
        setBusy(true);
        new Thread(() -> {
            try {
                Network cellular = requestCellularNetwork();
                File apk;
                try { apk = GitHubAppUpdater.download(this, cellular, update); }
                finally { releaseNetwork(cellular); }
                runOnUiThread(() -> {
                    stagedAppUpdate = apk;
                    appUpdateStatus.setText(update.tag + " APK'sı indirildi ve doğrulandı. Yüklemek için Android onayı gerekecek.");
                    appUpdateInstallButton.setEnabled(true);
                });
            } catch (Exception error) {
                runOnUiThread(() -> appUpdateStatus.setText("APK indirilemedi/doğrulanamadı: " + readable(error)));
            } finally { setBusy(false); }
        }, "ilkvakit-manager-app-download").start();
    }

    private void installManagerAppUpdate() {
        if (stagedAppUpdate == null || !stagedAppUpdate.isFile()) {
            appUpdateStatus.setText("Önce GitHub APK'sını indirip doğrulayın.");
            appUpdateInstallButton.setEnabled(false);
            return;
        }
        if (!getPackageManager().canRequestPackageInstalls()) {
            new AlertDialog.Builder(this)
                    .setTitle("APK yükleme izni")
                    .setMessage("GitHub'dan alınan İlkVakit Pi güncellemesini kurabilmek için bu uygulamaya Android ayarlarından bir defalık APK yükleme izni verin. Kurulum yine Android'in onay ekranında yapılır.")
                    .setNegativeButton("Şimdi değil", null)
                    .setPositiveButton("Android ayarlarını aç", (dialog, which) -> {
                        Intent settings = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + getPackageName()));
                        startActivityForResult(settings, INSTALL_SOURCE_REQUEST);
                    }).show();
            return;
        }
        launchPackageInstaller();
    }

    private void launchPackageInstaller() {
        if (stagedAppUpdate == null || !stagedAppUpdate.isFile()) return;
        Uri apkUri = Uri.parse("content://" + getPackageName() + ".updateapk/manager.apk");
        Intent installer = new Intent(Intent.ACTION_INSTALL_PACKAGE);
        installer.setDataAndType(apkUri, "application/vnd.android.package-archive");
        installer.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        installer.putExtra(Intent.EXTRA_NOT_UNKNOWN_SOURCE, true);
        try { startActivity(installer); }
        catch (Exception error) { appUpdateStatus.setText("Android APK yükleyicisi açılamadı: " + readable(error)); }
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == INSTALL_SOURCE_REQUEST) {
            if (getPackageManager().canRequestPackageInstalls()) launchPackageInstaller();
            else appUpdateStatus.setText("APK yükleme izni verilmedi. İsterseniz daha sonra tekrar deneyin.");
        }
    }

    private void connectPi() {
        if (password == null || password.getText().toString().isEmpty()) {
            if (password != null) password.setError("Pi şifresini girin.");
            return;
        }
        String enteredPassword = password.getText().toString();
        piBaseAddress = normalizePiAddress(piAddress.getText().toString());
        setStatus("Pi’ye bağlanılıyor…");
        setBusy(true);
        new Thread(() -> {
            try {
                wifiNetwork = findWifiNetwork();
                if (wifiNetwork == null) throw new IllegalStateException("Telefonu ilkVakit Wi‑Fi ağına bağlayın.");
                boolean mustChange = login(piBaseAddress, enteredPassword);
                runOnUiThread(() -> {
                    if (password != null) password.setText("");
                    if (mustChange) promptPasswordChange();
                    else {
                        buildHomeScreen();
                        setStatus("Pi’ye bağlanıldı. Güncellemeleri kontrol edebilirsiniz.");
                    }
                });
            } catch (Exception error) {
                setStatus("Pi’ye giriş yapılamadı: " + readable(error));
            } finally {
                setBusy(false);
            }
        }, "ilkvakit-mobile-login").start();
    }

    private void promptPasswordChange() {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(22), dp(8), dp(22), 0);
        TextView hint = text("İlk veya günlük şifreyle giriş yaptınız. Devam etmek için yeni bir Pi şifresi belirleyin.", 14, 0xff64746b);
        form.addView(hint, matchWrap());
        EditText newPassword = field("Yeni şifre (en az 6 karakter)", "", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        form.addView(newPassword, matchWrap());
        EditText confirmPassword = field("Yeni şifreyi tekrar girin", "", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        form.addView(confirmPassword, matchWrap());

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Pi şifresini yenile")
                .setView(form)
                .setNegativeButton("Giriş ekranına dön", (d, which) -> {
                    sessionCookie = null;
                    csrfToken = null;
                    buildLoginScreen();
                })
                .setPositiveButton("Şifreyi kaydet", null)
                .create();
        dialog.setCancelable(false);
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String value = newPassword.getText().toString();
            if (value.length() < 6) {
                newPassword.setError("En az 6 karakter girin.");
                return;
            }
            if (!value.equals(confirmPassword.getText().toString())) {
                confirmPassword.setError("Şifreler eşleşmiyor.");
                return;
            }
            Button save = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            save.setEnabled(false);
            new Thread(() -> {
                try {
                    JSONObject changed = postJson(wifiNetwork, piBaseAddress + "/api/mobile/password", sessionCookie, csrfToken,
                            new JSONObject().put("password", value), 15000);
                    if (!changed.optBoolean("ok")) throw new IllegalStateException("Pi yeni şifreyi kaydetmedi.");
                    runOnUiThread(() -> {
                        dialog.dismiss();
                        buildHomeScreen();
                        setStatus("Pi şifresi yenilendi ve giriş tamamlandı.");
                    });
                } catch (Exception error) {
                    runOnUiThread(() -> {
                        save.setEnabled(true);
                        newPassword.setError("Şifre kaydedilemedi: " + readable(error));
                    });
                }
            }, "ilkvakit-mobile-password-change").start();
        }));
        dialog.show();
    }

    private void checkUpdates() {
        if (sessionCookie == null) {
            buildLoginScreen();
            return;
        }
        plan = null;
        installButton.setEnabled(false);
        setBusy(true);
        String address = piBaseAddress;
        new Thread(() -> {
            try {
                wifiNetwork = findWifiNetwork();
                if (wifiNetwork == null) throw new IllegalStateException("ilkVakit Wi‑Fi bağlantısı bulunamadı. Telefonda bu ağa bağlanın.");
                String timeStatus = syncPhoneTime(address);
                JSONObject installed = getJson(wifiNetwork, address + "/api/mobile/update/status", sessionCookie, 12000);
                JSONObject workerAuth = getJson(wifiNetwork, address + "/api/mobile/update/worker-auth", sessionCookie, 12000);
                Network cellular = requestCellularNetwork();
                try {
                    plan = createPlan(cellular, installed, workerAuth);
                } finally {
                    releaseNetwork(cellular);
                }
                String summary = plan.summary;
                setStatus(timeStatus + "\n\n" + summary);
                runOnUiThread(() -> installButton.setEnabled(!plan.items.isEmpty()));
            } catch (Exception error) {
                setStatus("Kontrol yapılamadı: " + readable(error));
            } finally {
                setBusy(false);
            }
        }, "ilkvakit-mobile-check").start();
    }

    private void openSettings() {
        if (sessionCookie == null) return;
        android.content.Intent intent = new android.content.Intent(this, SettingsActivity.class);
        intent.putExtra("pi_base", piBaseAddress);
        intent.putExtra("session_cookie", sessionCookie);
        startActivity(intent);
    }

    private void syncTimeOnly() {
        if (sessionCookie == null) {
            buildLoginScreen();
            return;
        }
        setBusy(true);
        String address = piBaseAddress;
        new Thread(() -> {
            try {
                wifiNetwork = findWifiNetwork();
                if (wifiNetwork == null) throw new IllegalStateException("ilkVakit Wi‑Fi bağlantısı bulunamadı. Telefonda bu ağa bağlanın.");
                setStatus(syncPhoneTime(address));
            } catch (Exception error) {
                setStatus("Saat eşitlenemedi: " + readable(error));
            } finally {
                setBusy(false);
            }
        }, "ilkvakit-mobile-time-sync").start();
    }

    private String syncPhoneTime(String base) {
        try {
            JSONObject result = postJson(wifiNetwork, base + "/api/mobile/time/sync", sessionCookie, csrfToken,
                    new JSONObject().put("epoch_ms", System.currentTimeMillis()), 12000);
            if (!result.optBoolean("accepted")) {
                JSONObject clock = result.optJSONObject("clock");
                String source = clock == null ? "" : clock.optString("source", "");
                if (!source.isEmpty()) return "Telefon saati aktarılmadı; Pi daha öncelikli " + source + " saatini kullanıyor.";
                return "Telefon saati Pi tarafından kabul edilmedi.";
            }
            return "Telefon saati Pi ile eşitlendi.";
        } catch (Exception error) {
            return "Telefon saati Pi'ye aktarılamadı: " + readable(error);
        }
    }

    private boolean login(String base, String pw) throws Exception {
        URL url = new URL(base + "/api/mobile/login");
        HttpURLConnection connection = (HttpURLConnection) wifiNetwork.openConnection(url);
        connection.setRequestMethod("POST");
        connection.setConnectTimeout(10000);
        connection.setReadTimeout(15000);
        connection.setDoOutput(true);
        connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
        byte[] body = new JSONObject().put("password", pw).toString().getBytes(StandardCharsets.UTF_8);
        connection.setFixedLengthStreamingMode(body.length);
        try (OutputStream out = connection.getOutputStream()) { out.write(body); }
        int code = connection.getResponseCode();
        String response = readText(connection, code);
        if (code != 200) throw new IllegalStateException(jsonError(response, "Pi girişi başarısız."));
        String cookie = connection.getHeaderField("Set-Cookie");
        if (cookie == null || !cookie.startsWith("vakit_session=")) throw new IllegalStateException("Pi oturum bilgisi alınamadı.");
        sessionCookie = cookie.split(";", 2)[0];
        JSONObject result = new JSONObject(response);
        csrfToken = result.getString("csrf");
        return result.optBoolean("must_change_password");
    }

    private UpdatePlan createPlan(Network cellular, JSONObject installed, JSONObject workerAuth) throws Exception {
        String localProgram = installed.optString("program_version", "bilinmiyor");
        String language = installed.optString("language", "tr");
        String piDate = installed.optString("local_date", "");
        JSONObject local = installed.optJSONObject("data_revisions");
        if (local == null) local = new JSONObject();
        String dateQuery = piDate.isEmpty() ? "" : "&date=" + enc(piDate);
        // The device API returns 503 when any required data group is not ready.
        // Public revisions report available groups individually, so program
        // version checking can still continue while some data is unpublished.
        JSONObject remote = getJson(cellular, WORKER + "/api/vakit/revisions?lang=" + enc(language) + dateQuery, null, 20000);
        JSONObject release = getJson(cellular, WORKER + "/api/s0n1v9d6/program/raspi/pi3/latest", null, 20000, workerAuth);
        UpdatePlan result = new UpdatePlan();
        result.installed = installed;
        result.remoteRevisions = remote;
        result.release = release;
        result.workerAuth = workerAuth;
        String remoteProgram = release.getString("version");
        PackageUpdate programUpdate = compareVersion(remoteProgram, localProgram) > 0
                ? new PackageUpdate("program", "Program " + localProgram + " → " + remoteProgram, "") : null;

        addGroup(result, local, remote, "locations", language, installed.optInt("local_year", 0));
        addGroup(result, local, remote, "language", language, installed.optInt("local_year", 0));
        String year = Integer.toString(installed.optInt("local_year", 0));
        String localCalendar = installed.optString("calendar_year_revision", "0");
        String remoteCalendar = remote.optString("calendar", "0");
        if (!"0".equals(remoteCalendar) && !remoteCalendar.equals(localCalendar)) {
            result.items.add(new PackageUpdate("calendar", "Takvim " + year + " " + localCalendar + " → " + remoteCalendar, remoteCalendar));
        }
        String localCurrent = local.optString("times_current", "0");
        String localNext = local.optString("times_next", "0");
        String remoteCurrent = remote.optString("times_current", "0");
        String remoteNext = remote.optString("times_next", "0");
        if (!"0".equals(remoteCurrent) && (compareRevision(remoteCurrent, localCurrent) > 0 || compareRevision(remoteNext, localNext) > 0)) {
            if (installed.optString("location_code", "").length() == 8) {
                result.items.add(new PackageUpdate("times", "Vakit verisi " + localCurrent + " → " + remoteCurrent, ""));
            }
        }
        // Install a Pi program release first and stop; the service restarts.
        // Data packages can be checked and installed after the new server is up.
        if (programUpdate != null) result.items.add(0, programUpdate);

        JSONObject availability = remote.optJSONObject("availability");
        boolean dataReady = availability == null || (availability.optBoolean("locations")
                && availability.optBoolean("languages") && availability.optBoolean("calendar")
                && availability.optBoolean("current_times"));
        StringBuilder message = new StringBuilder("Yüklü program: ").append(localProgram)
                .append("\nSon program: ").append(remoteProgram)
                .append(dataReady
                        ? "\n\nPi’deki veri revizyonları internetten karşılaştırıldı."
                        : "\n\nBazı veri paketleri Worker’da henüz hazır değil; program sürümü kontrol edildi.");
        if (result.items.isEmpty()) message.append("\n\nGüncelleme gerekmiyor; Pi güncel.");
        else {
            message.append("\n\nİndirilecek paketler:");
            for (PackageUpdate item : result.items) message.append("\n• ").append(item.label);
        }
        result.summary = message.toString();
        return result;
    }

    private void addGroup(UpdatePlan plan, JSONObject local, JSONObject remote, String group, String language, int year) {
        String have = local.optString(group, "0");
        String want = remote.optString(group, "0");
        if (!"0".equals(want) && compareRevision(want, have) > 0) {
            plan.items.add(new PackageUpdate(group, groupLabel(group) + " " + have + " → " + want, want));
        }
    }

    private String groupLabel(String group) {
        if ("locations".equals(group)) return "Konum kataloğu";
        if ("language".equals(group)) return "Dil ve içerik";
        return group;
    }

    private void confirmAndInstall() {
        if (plan == null || plan.items.isEmpty()) return;
        new AlertDialog.Builder(this)
                .setTitle("Güncellemeleri yükle?")
                .setMessage(plan.summary + "\n\nPaketler önce telefona, sonra Pi’nin geçici belleğine aktarılacak.")
                .setNegativeButton("Şimdi değil", null)
                .setPositiveButton("İndir ve yükle", (d, which) -> installPlan())
                .show();
    }

    private void installPlan() {
        setBusy(true);
        String base = piBaseAddress;
        new Thread(() -> {
            File staged = null;
            try {
                Network cellular = requestCellularNetwork();
                try {
                    PackageUpdate programUpdate = null;
                    for (PackageUpdate item : plan.items) {
                        if ("program".equals(item.kind)) { programUpdate = item; break; }
                    }
                    List<PackageUpdate> installItems = new ArrayList<>();
                    if (programUpdate != null) installItems.add(programUpdate);
                    else installItems.addAll(plan.items);
                    for (PackageUpdate item : installItems) {
                        setStatus("İndiriliyor: " + item.label);
                        if ("program".equals(item.kind)) {
                            JSONObject release = getJson(cellular, WORKER + "/api/s0n1v9d6/program/raspi/pi3/latest", null, 20000, plan.workerAuth);
                            if (!release.getString("version").equals(plan.release.getString("version")))
                                throw new IllegalStateException("Yeni bir Pi sürümü yayınlanmış; önce sürümleri yeniden kontrol edin.");
                            plan.release = release;
                            staged = download(cellular, release.getString("download_url"), RELEASE_LIMIT,
                                    release.optLong("size", 0), release.optString("digest", ""));
                            String sha = sha256(staged);
                            upload(wifiNetwork, base + "/api/mobile/update/install", staged, sessionCookie, csrfToken,
                                    new String[][]{{"X-IlkVakit-Version", release.getString("version")}, {"X-IlkVakit-SHA256", sha}});
                        } else if ("times".equals(item.kind)) {
                            JSONObject r = plan.remoteRevisions;
                            String code = plan.installed.getString("location_code");
                            String piDate = plan.installed.optString("local_date", "");
                            String dateQuery = piDate.isEmpty() ? "" : "&date=" + enc(piDate);
                            String url = WORKER + "/api/s0n1v9d6/data?locations=" + enc(code) + dateQuery;
                            staged = download(cellular, url, 8 * 1024 * 1024, 0, "");
                            upload(wifiNetwork, base + "/api/mobile/data/times", staged, sessionCookie, csrfToken,
                                    new String[][]{
                                            {"X-IlkVakit-Location", code},
                                            {"X-IlkVakit-Times-Current", r.optString("times_current", "0")},
                                            {"X-IlkVakit-Times-Next", r.optString("times_next", "0")},
                                            {"X-IlkVakit-Valid-Through", downloadHeaderValidThrough}
                                    });
                        } else {
                            JSONObject remote = plan.remoteRevisions;
                            int year = plan.installed.optInt("local_year", 0);
                            String language = plan.installed.optString("language", "tr");
                            String query = "?group=" + enc(item.kind) + "&revision=" + enc(item.revision);
                            if ("language".equals(item.kind)) query += "&lang=" + enc(language);
                            if ("calendar".equals(item.kind)) query += "&date=" + enc(String.format(Locale.ROOT, "%04d-01-01", year));
                            staged = download(cellular, WORKER + "/api/s0n1v9d6/group" + query, DATA_LIMIT, 0, "");
                            String downloadedRevision = stagedRevision;
                            if (!item.revision.equals(downloadedRevision)) throw new IllegalStateException("İndirilen veri revizyonu istenenle uyuşmuyor.");
                            upload(wifiNetwork, base + "/api/mobile/data/group", staged, sessionCookie, csrfToken,
                                    new String[][]{
                                            {"X-IlkVakit-Group", item.kind},
                                            {"X-IlkVakit-Revision", item.revision},
                                            {"X-IlkVakit-Language", language},
                                            {"X-IlkVakit-Year", Integer.toString(year)}
                                    });
                        }
                        if (staged != null) { staged.delete(); staged = null; }
                    }
                    if (programUpdate != null) {
                        setStatus("Pi program güncellemesi aktarıldı. Pi yeniden başlıyor; Pi geri geldikten sonra sürüm kontrolünü yeniden yapıp veri paketlerini yükleyin.");
                    } else {
                        setStatus("Veri güncellemeleri Pi’ye aktarıldı.");
                    }
                    plan = null;
                } finally {
                    releaseNetwork(cellular);
                }
            } catch (Exception error) {
                setStatus("Güncelleme tamamlanamadı: " + readable(error));
            } finally {
                if (staged != null) staged.delete();
                setBusy(false);
            }
        }, "ilkvakit-mobile-install").start();
    }

    private String stagedRevision = "";
    private String downloadHeaderValidThrough = "";

    private File download(Network network, String source, int limit, long expectedSize, String expectedDigest) throws Exception {
        URL url = new URL(source);
        String host = url.getHost().toLowerCase(Locale.ROOT);
        if (!(host.equals("ilkvakit.tr") || host.endsWith(".ilkvakit.tr") || host.equals("release-assets.githubusercontent.com") || host.equals("objects.githubusercontent.com")))
            throw new IllegalStateException("Güncelleme bağlantısının alan adı güvenilir değil.");
        HttpURLConnection connection = (HttpURLConnection) network.openConnection(url);
        connection.setConnectTimeout(20000);
        connection.setReadTimeout(45000);
        connection.setRequestProperty("User-Agent", "IlkVakit-Android-Updater/1");
        connection.setRequestProperty("Accept", "application/json, application/zip, application/octet-stream");
        int code = connection.getResponseCode();
        if (code < 200 || code >= 300) throw new IllegalStateException("İndirme HTTP " + code + ": " + readText(connection, code));
        long declared = connection.getContentLengthLong();
        if (declared > limit || (expectedSize > 0 && declared > 0 && declared != expectedSize)) throw new IllegalStateException("Paket boyutu beklenen sınırda değil.");
        stagedRevision = connection.getHeaderField("X-IlkVakit-Revision");
        downloadHeaderValidThrough = connection.getHeaderField("X-IlkVakit-Times-Valid-Through");
        File output = File.createTempFile("ilkvakit-stage-", ".bin", getCacheDir());
        long total = 0;
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        try (InputStream in = new BufferedInputStream(connection.getInputStream()); OutputStream out = new BufferedOutputStream(new FileOutputStream(output))) {
            byte[] buffer = new byte[64 * 1024];
            int count;
            while ((count = in.read(buffer)) >= 0) {
                total += count;
                if (total > limit) throw new IllegalStateException("İndirilen paket izin verilen boyutu aşıyor.");
                digest.update(buffer, 0, count);
                out.write(buffer, 0, count);
            }
        } catch (Exception error) { output.delete(); throw error; }
        if (expectedSize > 0 && total != expectedSize) { output.delete(); throw new IllegalStateException("İndirilen paket boyutu Worker bilgisiyle uyuşmuyor."); }
        if (expectedDigest != null && expectedDigest.startsWith("sha256:")) {
            String expected = expectedDigest.substring("sha256:".length()).toLowerCase(Locale.ROOT);
            if (!expected.equals(hex(digest.digest()))) { output.delete(); throw new IllegalStateException("GitHub SHA-256 doğrulaması başarısız."); }
        }
        return output;
    }

    private void upload(Network network, String endpoint, File file, String cookie, String csrf, String[][] headers) throws Exception {
        URL url = new URL(endpoint);
        HttpURLConnection connection = (HttpURLConnection) network.openConnection(url);
        connection.setRequestMethod("POST");
        connection.setConnectTimeout(15000);
        connection.setReadTimeout(90000);
        connection.setDoOutput(true);
        connection.setFixedLengthStreamingMode(file.length());
        connection.setRequestProperty("Content-Type", endpoint.contains("/data/group") ? "application/zip" : "application/octet-stream");
        connection.setRequestProperty("Cookie", cookie);
        connection.setRequestProperty("X-CSRF-Token", csrf);
        for (String[] header : headers) if (header[1] != null) connection.setRequestProperty(header[0], header[1]);
        try (InputStream in = new BufferedInputStream(new java.io.FileInputStream(file)); OutputStream out = new BufferedOutputStream(connection.getOutputStream())) {
            byte[] buffer = new byte[64 * 1024];
            int count;
            while ((count = in.read(buffer)) >= 0) out.write(buffer, 0, count);
        }
        int code = connection.getResponseCode();
        String response = readText(connection, code);
        if (code < 200 || code >= 300) throw new IllegalStateException(jsonError(response, "Pi paketi reddetti (HTTP " + code + ")."));
    }

    private JSONObject getJson(Network network, String source, String cookie, int timeout) throws Exception {
        return getJson(network, source, cookie, timeout, null);
    }

    private JSONObject getJson(Network network, String source, String cookie, int timeout, JSONObject workerAuth) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) network.openConnection(new URL(source));
        connection.setConnectTimeout(timeout);
        connection.setReadTimeout(timeout);
        connection.setRequestProperty("Accept", "application/json");
        if (cookie != null) connection.setRequestProperty("Cookie", cookie);
        if (workerAuth != null) {
            String deviceId = workerAuth.optString("device_id", "");
            String authorization = workerAuth.optString("authorization", "");
            if (!deviceId.isEmpty() && !authorization.isEmpty()) {
                connection.setRequestProperty("X-IlkVakit-Device-Id", deviceId);
                connection.setRequestProperty("Authorization", authorization);
            }
        }
        int code = connection.getResponseCode();
        String text = readText(connection, code);
        if (code < 200 || code >= 300) throw new IllegalStateException(jsonError(text, "Sürüm sorgusu HTTP " + code));
        return new JSONObject(text);
    }

    private JSONObject postJson(Network network, String endpoint, String cookie, String csrf, JSONObject value, int timeout) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) network.openConnection(new URL(endpoint));
        connection.setRequestMethod("POST");
        connection.setConnectTimeout(timeout);
        connection.setReadTimeout(timeout);
        connection.setDoOutput(true);
        connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
        connection.setRequestProperty("Cookie", cookie);
        connection.setRequestProperty("X-CSRF-Token", csrf);
        byte[] bytes = value.toString().getBytes(StandardCharsets.UTF_8);
        connection.setFixedLengthStreamingMode(bytes.length);
        try (OutputStream out = connection.getOutputStream()) { out.write(bytes); }
        int code = connection.getResponseCode();
        String response = readText(connection, code);
        if (code < 200 || code >= 300) throw new IllegalStateException(jsonError(response, "Pi isteği başarısız (HTTP " + code + ")."));
        return new JSONObject(response);
    }

    private Network findWifiNetwork() {
        for (Network network : connectivity.getAllNetworks()) {
            NetworkCapabilities caps = connectivity.getNetworkCapabilities(network);
            if (caps != null && caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) return network;
        }
        return null;
    }

    private Network requestCellularNetwork() throws Exception {
        CountDownLatch latch = new CountDownLatch(1);
        Network[] found = new Network[1];
        ConnectivityManager.NetworkCallback callback = new ConnectivityManager.NetworkCallback() {
            @Override public void onAvailable(Network network) { found[0] = network; latch.countDown(); }
            @Override public void onUnavailable() { latch.countDown(); }
        };
        NetworkRequest request = new NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_CELLULAR).build();
        connectivity.requestNetwork(request, callback, 20000);
        if (!latch.await(21, TimeUnit.SECONDS) || found[0] == null) {
            try { connectivity.unregisterNetworkCallback(callback); } catch (Exception ignored) { }
            throw new IllegalStateException("Mobil veri ağı bulunamadı. Mobil veriyi açıp yeniden deneyin.");
        }
        activeCellCallback = callback;
        return found[0];
    }

    private ConnectivityManager.NetworkCallback activeCellCallback;
    private void releaseNetwork(Network network) {
        if (activeCellCallback != null) {
            try { connectivity.unregisterNetworkCallback(activeCellCallback); } catch (Exception ignored) { }
            activeCellCallback = null;
        }
    }

    private String normalizePiAddress(String value) {
        String base = value.trim();
        while (base.endsWith("/")) base = base.substring(0, base.length() - 1);
        if (!base.startsWith("http://") && !base.startsWith("https://")) base = "http://" + base;
        return base;
    }

    private int compareVersion(String a, String b) {
        try {
            String[] x = a.replaceFirst("^v", "").split("\\."), y = b.replaceFirst("^v", "").split("\\.");
            if (x.length != 3 || y.length != 3) return 1;
            for (int i = 0; i < 3; i++) { int c = Integer.compare(Integer.parseInt(x[i]), Integer.parseInt(y[i])); if (c != 0) return c; }
            return 0;
        } catch (Exception ignored) { return 1; }
    }

    private int compareRevision(String a, String b) {
        try {
            if (a.equals(b)) return 0;
            if ("0".equals(b)) return 1;
            if ("0".equals(a)) return -1;
            return Long.compare(Long.parseLong(a.substring(1)), Long.parseLong(b.substring(1)));
        } catch (Exception ignored) { return a.equals(b) ? 0 : 1; }
    }

    private String enc(String value) throws Exception { return URLEncoder.encode(value, "UTF-8"); }
    private String readText(HttpURLConnection connection, int code) throws Exception {
        InputStream stream = code >= 400 ? connection.getErrorStream() : connection.getInputStream();
        if (stream == null) return "";
        try (InputStream in = stream; ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192]; int count;
            while ((count = in.read(buffer)) >= 0 && out.size() < 128 * 1024) out.write(buffer, 0, count);
            return out.toString("UTF-8");
        }
    }
    private String jsonError(String body, String fallback) {
        try { return new JSONObject(body).optString("error", fallback); }
        catch (Exception ignored) {
            if (body == null || body.trim().isEmpty()) return fallback;
            if (body.trim().startsWith("<")) return fallback + " Pi JSON yerine bir HTML hata sayfası döndürdü; Pi sürümünü ve bağlantıyı kontrol edin.";
            return body;
        }
    }
    private String readable(Exception error) { return error.getMessage() == null ? error.getClass().getSimpleName() : error.getMessage(); }
    private String sha256(File file) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        try (InputStream in = new BufferedInputStream(new java.io.FileInputStream(file))) {
            byte[] buffer = new byte[64 * 1024]; int count;
            while ((count = in.read(buffer)) >= 0) digest.update(buffer, 0, count);
        }
        return hex(digest.digest());
    }
    private String hex(byte[] bytes) {
        StringBuilder out = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) out.append(String.format(Locale.ROOT, "%02x", b & 0xff));
        return out.toString();
    }

    private static final class PackageUpdate {
        final String kind, label, revision;
        PackageUpdate(String kind, String label, String revision) { this.kind = kind; this.label = label; this.revision = revision; }
    }
    private static final class UpdatePlan {
        final ArrayList<PackageUpdate> items = new ArrayList<>();
        JSONObject installed, remoteRevisions, release, workerAuth;
        String summary = "";
    }
}
