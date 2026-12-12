package tr.ilkvakit.mobile;

import android.app.Activity;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.os.Bundle;
import android.webkit.CookieManager;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.LinearLayout;
import android.widget.TextView;

public final class SettingsActivity extends Activity {
    private ConnectivityManager connectivity;
    private WebView webView;
    private Network wifiNetwork;
    private String piBase;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        connectivity = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
        String base = getIntent().getStringExtra("pi_base");
        String cookie = getIntent().getStringExtra("session_cookie");
        wifiNetwork = findWifiNetwork();
        if (base == null || cookie == null || wifiNetwork == null || !connectivity.bindProcessToNetwork(wifiNetwork)) {
            showError("Pi Wi‑Fi bağlantısı bulunamadı. İlkVakit ağına bağlanıp tekrar deneyin.");
            return;
        }
        piBase = base;

        CookieManager cookies = CookieManager.getInstance();
        cookies.setAcceptCookie(true);
        webView = new WebView(this);
        webView.getSettings().setJavaScriptEnabled(true);
        webView.setWebViewClient(new WebViewClient());
        setContentView(webView);
        cookies.setCookie(base, cookie + "; Path=/; HttpOnly; SameSite=Strict", accepted -> {
            if (accepted) webView.loadUrl(base + "/settings");
            else showError("Pi oturumu uygulamada açılamadı. Yeniden bağlanıp deneyin.");
        });
    }

    private Network findWifiNetwork() {
        for (Network network : connectivity.getAllNetworks()) {
            NetworkCapabilities caps = connectivity.getNetworkCapabilities(network);
            if (caps != null && caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) return network;
        }
        return null;
    }

    private void showError(String message) {
        TextView text = new TextView(this);
        text.setText(message);
        text.setTextSize(18);
        text.setPadding(32, 32, 32, 32);
        setContentView(text);
    }

    @Override public void onBackPressed() {
        if (webView != null && webView.canGoBack()) webView.goBack();
        else super.onBackPressed();
    }

    @Override protected void onDestroy() {
        if (webView != null) webView.destroy();
        if (piBase != null) CookieManager.getInstance().setCookie(piBase, "vakit_session=; Path=/; Max-Age=0; HttpOnly; SameSite=Strict");
        if (connectivity != null) connectivity.bindProcessToNetwork(null);
        super.onDestroy();
    }
}
