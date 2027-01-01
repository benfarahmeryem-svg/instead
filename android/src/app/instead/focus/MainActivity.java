package app.instead.focus;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import org.json.JSONArray;
import org.json.JSONObject;

/** Shows the focus page from this app's own files and connects it to the blocker's settings. */
public class MainActivity extends Activity {
    private WebView web;
    private Store store;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        store = new Store(this);
        Flavor.watchPermissions(this);
        web = new WebView(this);
        web.getSettings().setJavaScriptEnabled(true);
        web.getSettings().setDomStorageEnabled(true);
        web.setBackgroundColor(getColor(R.color.bg));
        web.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) { return true; } // never leave the page
        });
        web.addJavascriptInterface(new Bridge(), "Blocker");
        setContentView(web);
        web.loadUrl("file:///android_asset/index.html");
    }

    @Override protected void onResume() { super.onResume(); Flavor.start(this); web.onResume(); web.evaluateJavascript("window.onBlocker&&onBlocker()", null); }
    @Override protected void onPause() { web.onPause(); super.onPause(); }
    @Override protected void onDestroy() { web.destroy(); super.onDestroy(); }

    @Override public void onBackPressed() {
        web.evaluateJavascript("window.onBack?onBack():false", r -> { if (!"true".equals(r)) moveTaskToBack(true); });
    }

    boolean installed(Store.App a) {
        for (String p : a.pkgs) try { getPackageManager().getPackageInfo(p, 0); return true; } catch (PackageManager.NameNotFoundException ignored) { }
        return false;
    }

    private JSONObject row(String key, String name) throws Exception {
        Rule r = store.rule(key);
        int v = r.value(Store.day());
        return new JSONObject().put("key", key).put("name", name).put("value", v).put("next", r.pending).put("used", store.used(key) / 60000);
    }

    final class Bridge {
        @JavascriptInterface public String state() {
            try {
                JSONArray apps = new JSONArray();
                for (Store.App a : Store.APPS) if (installed(a)) apps.put(row(a.key, a.name));
                return new JSONObject().put("on", Flavor.on(MainActivity.this)).put("usage", Flavor.usage(MainActivity.this)).put("overlay", Flavor.overlay(MainActivity.this)).put("shorts", row("shorts", "")).put("pause", row("pause", "")).put("apps", apps)
                    .put("running", Flavor.running()).put("gapFrom", store.p.getLong("gapFrom", 0)).put("gapTo", store.p.getLong("gapTo", 0))
                    .put("blocked", store.blockedToday()).put("free", store.free()).toString();
            } catch (Exception e) { return "{}"; }
        }
        /** True if it applies now, false if it starts tomorrow. */
        @JavascriptInterface public boolean set(String key, int v) { return !Store.known(key) || v < 0 || v > Store.NONE || store.set(key, v); }
        @JavascriptInterface public void ideas(String json) { store.p.edit().putString("ideas", json).apply(); }
        @JavascriptInterface public void openAccess() { runOnUiThread(() -> startActivity(new Intent(Flavor.accessScreen()))); }
        @JavascriptInterface public void demo() { runOnUiThread(Flavor::demo); }
        @JavascriptInterface public boolean lite() { return Flavor.LITE; }
        @JavascriptInterface public void openOverlay() { runOnUiThread(() -> startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName())))); }
        @JavascriptInterface public void openBattery() { runOnUiThread(() -> startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))); }
        @JavascriptInterface public void openInfo() { runOnUiThread(() -> startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName())))); }
    }
}
