package tr.ilkvakit.mobile;

import android.content.Context;
import android.net.Network;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.Locale;

/** GitHub Release checker/downloader for the pre-Play distribution channel. */
final class GitHubAppUpdater {
    private static final String REPOSITORY = "akinbalkis/vakit-yonetici";
    private static final String RELEASE_API = "https://api.github.com/repos/" + REPOSITORY + "/releases/latest";
    private static final String RELEASE_ASSET_PREFIX = "https://github.com/" + REPOSITORY + "/releases/download/";
    private static final int APK_LIMIT = 64 * 1024 * 1024;

    static final class Update {
        final String tag;
        final String version;
        final String downloadUrl;
        final String digest;
        final long size;
        final String notes;

        Update(String tag, String version, String downloadUrl, String digest, long size, String notes) {
            this.tag = tag;
            this.version = version;
            this.downloadUrl = downloadUrl;
            this.digest = digest;
            this.size = size;
            this.notes = notes;
        }
    }

    static Update check(Network network, String installedVersion) throws Exception {
        JSONObject release = requestJson(network, RELEASE_API);
        if (release.optBoolean("draft") || release.optBoolean("prerelease")) {
            throw new IllegalStateException("GitHub en son sürüm olarak kararlı bir release sunmadı.");
        }
        String tag = release.optString("tag_name", "");
        String version = tag.startsWith("v") ? tag.substring(1) : tag;
        if (!isVersion(version)) throw new IllegalStateException("GitHub sürüm etiketi X.Y.Z biçiminde değil.");
        if (compareVersion(version, installedVersion) <= 0) return null;

        String apkName = "IlkVakit-Pi-" + tag + ".apk";
        JSONArray assets = release.optJSONArray("assets");
        JSONObject apk = null;
        if (assets != null) {
            for (int i = 0; i < assets.length(); i++) {
                JSONObject asset = assets.optJSONObject(i);
                if (asset != null && apkName.equals(asset.optString("name"))) { apk = asset; break; }
            }
        }
        if (apk == null) throw new IllegalStateException("Release var, ancak APK eki henüz yüklenmedi.");

        String url = apk.optString("browser_download_url", "");
        if (!url.startsWith(RELEASE_ASSET_PREFIX)) throw new IllegalStateException("Release APK bağlantısı beklenen GitHub deposuna ait değil.");
        String digest = apk.optString("digest", "").toLowerCase(Locale.ROOT);
        if (!digest.matches("sha256:[0-9a-f]{64}")) throw new IllegalStateException("GitHub APK için SHA-256 özeti yayımlanmamış.");
        long size = apk.optLong("size", -1);
        if (size <= 0 || size > APK_LIMIT) throw new IllegalStateException("GitHub APK boyutu geçersiz veya sınırı aşıyor.");
        return new Update(tag, version, url, digest, size, release.optString("body", ""));
    }

    static File download(Context context, Network network, Update update) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) network.openConnection(new URL(update.downloadUrl));
        connection.setConnectTimeout(20000);
        connection.setReadTimeout(90000);
        connection.setInstanceFollowRedirects(true);
        connection.setRequestProperty("User-Agent", "IlkVakit-Pi/" + update.version);
        connection.setRequestProperty("Accept", "application/octet-stream");
        int code = connection.getResponseCode();
        if (code < 200 || code >= 300) throw new IllegalStateException("GitHub APK indirmesi HTTP " + code + ".");
        long declared = connection.getContentLengthLong();
        if ((declared > 0 && declared != update.size) || declared > APK_LIMIT) throw new IllegalStateException("İndirilen APK boyutu GitHub bilgisiyle uyuşmuyor.");

        File dir = new File(context.getCacheDir(), "updates");
        if (!dir.exists() && !dir.mkdirs()) throw new IllegalStateException("Güncelleme geçici klasörü oluşturulamadı.");
        File part = new File(dir, "manager-update.apk.part");
        File apk = new File(dir, "manager-update.apk");
        MessageDigest sha = MessageDigest.getInstance("SHA-256");
        long total = 0;
        try (InputStream in = new BufferedInputStream(connection.getInputStream());
             OutputStream out = new BufferedOutputStream(new FileOutputStream(part, false))) {
            byte[] buffer = new byte[64 * 1024];
            int count;
            while ((count = in.read(buffer)) != -1) {
                total += count;
                if (total > APK_LIMIT) throw new IllegalStateException("APK indirmesi izin verilen boyutu aştı.");
                sha.update(buffer, 0, count);
                out.write(buffer, 0, count);
            }
        } catch (Exception error) {
            part.delete();
            throw error;
        }
        String actualDigest = "sha256:" + hex(sha.digest());
        if (total != update.size || !actualDigest.equals(update.digest)) {
            part.delete();
            throw new IllegalStateException("APK boyut veya SHA-256 doğrulaması başarısız.");
        }
        if (apk.exists() && !apk.delete()) { part.delete(); throw new IllegalStateException("Önceki APK geçici dosyası silinemedi."); }
        if (!part.renameTo(apk)) { part.delete(); throw new IllegalStateException("Doğrulanan APK geçici konuma taşınamadı."); }
        return apk;
    }

    private static JSONObject requestJson(Network network, String address) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) network.openConnection(new URL(address));
        connection.setConnectTimeout(15000);
        connection.setReadTimeout(20000);
        connection.setRequestProperty("User-Agent", "IlkVakit-Pi-Android");
        connection.setRequestProperty("Accept", "application/vnd.github+json");
        int code = connection.getResponseCode();
        if (code < 200 || code >= 300) {
            String detail = "";
            InputStream error = connection.getErrorStream();
            if (error != null) try (InputStream in = error; java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream()) {
                byte[] buffer = new byte[4096]; int count;
                while ((count = in.read(buffer)) != -1 && out.size() < 32768) out.write(buffer, 0, count);
                detail = out.toString("UTF-8");
            }
            if (code == 404) throw new IllegalStateException("GitHub release bulunamadı. Depo genel erişime açık ve en az bir kararlı release yayımlanmış olmalı.");
            throw new IllegalStateException("GitHub sürüm sorgusu HTTP " + code + (detail.isEmpty() ? "." : ": " + detail));
        }
        try (InputStream in = connection.getInputStream(); java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192]; int count;
            while ((count = in.read(buffer)) != -1 && out.size() < 1024 * 1024) out.write(buffer, 0, count);
            return new JSONObject(out.toString("UTF-8"));
        }
    }

    private static boolean isVersion(String value) { return value.matches("[0-9]+\\.[0-9]+\\.[0-9]+"); }
    private static int compareVersion(String first, String second) {
        if (!isVersion(second)) return 1;
        String[] a = first.split("\\."), b = second.split("\\.");
        for (int i = 0; i < 3; i++) {
            int comparison = Long.compare(Long.parseLong(a[i]), Long.parseLong(b[i]));
            if (comparison != 0) return comparison;
        }
        return 0;
    }
    private static String hex(byte[] bytes) {
        StringBuilder value = new StringBuilder(bytes.length * 2);
        for (byte item : bytes) value.append(String.format(Locale.ROOT, "%02x", item & 0xff));
        return value.toString();
    }
}
