package in.diecast.watch;
import android.app.*;
import android.content.*;
import android.graphics.Color;
import android.net.Uri;
import android.os.*;
import android.text.format.Formatter;
import android.view.*;
import android.webkit.*;
import java.util.*;
import org.json.*;

/** Shows assets/ui.html, the app's own bundled screen. No other page is ever loaded here. */
public class MainActivity extends Activity {
    static final int BLUE = 0xFF1A1B1D;
    private WebView web;
    private final BroadcastReceiver changed = new BroadcastReceiver() { @Override public void onReceive(Context c, Intent i) { if (i.hasExtra("screen")) showScreen(); else js("draw()"); } };
    static int dp(Context c, float v) { return Math.round(v * c.getResources().getDisplayMetrics().density); }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Update.load(this); Data.channels(this); Data.safetyNet(this);
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission("android.permission.POST_NOTIFICATIONS") != 0) requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 2);
        final boolean dark = (getResources().getConfiguration().uiMode & 48) == 32;
        web = new WebView(this);
        web.setBackgroundColor(dark ? 0xFF0E0F10 : 0xFFF1F1EF);
        web.setOverScrollMode(View.OVER_SCROLL_NEVER); web.setVerticalScrollBarEnabled(false);
        web.getSettings().setJavaScriptEnabled(true); web.getSettings().setTextZoom(100);
        web.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView v, String u) { return true; }
            @Override public void onPageFinished(WebView v, String u) { v.requestApplyInsets(); }
            public boolean onRenderProcessGone(WebView v, RenderProcessGoneDetail d) { recreate(); return true; }
        });
        web.addJavascriptInterface(new Bridge(), "App");
        setContentView(web);
        web.setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
            | (dark ? 0 : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | 16 /* light navigation bar */));
        web.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() { public WindowInsets onApplyWindowInsets(View v, WindowInsets i) {
            float d = getResources().getDisplayMetrics().density;
            js("insets(" + i.getSystemWindowInsetTop() / d + "," + Math.min(48, i.getSystemWindowInsetBottom() / d) + ")");
            return i;
        } });
        showScreen(); install(getIntent());
        if (Data.on(this)) Data.startWatch(this, "start");
    }
    private void showScreen() { shown = Update.level(this); web.loadDataWithBaseURL("file:///android_asset/", Update.asset(this, "ui.html"), "text/html", "utf-8", null); }
    private int shown;
    @Override protected void onNewIntent(Intent i) { super.onNewIntent(i); install(i); }
    private void install(Intent i) { if (i != null && "install".equals(i.getAction())) { i.setAction(null); new Thread(new Runnable() { public void run() { Update.install(MainActivity.this); } }).start(); } }
    private void js(String s) { if (web != null) web.evaluateJavascript("window.draw&&" + s, null); }
    @Override protected void onResume() {
        super.onResume(); web.onResume(); if (shown != Update.level(this)) showScreen();
        IntentFilter f = new IntentFilter(Data.CHANGED);
        if (Build.VERSION.SDK_INT >= 33) try { Context.class.getMethod("registerReceiver", BroadcastReceiver.class, IntentFilter.class, int.class).invoke(this, changed, f, 4); } catch (Exception e) { registerReceiver(changed, f); }
        else registerReceiver(changed, f);
        js("draw()");
    }
    @Override protected void onPause() { unregisterReceiver(changed); web.onPause(); super.onPause(); }
    @Override protected void onDestroy() { WebView w = web; web = null; ((ViewGroup) w.getParent()).removeView(w); w.destroy(); super.onDestroy(); }
    @Override public void onBackPressed() {
        web.evaluateJavascript("back()", new ValueCallback<String>() { public void onReceiveValue(String v) { if (!"true".equals(v)) moveTaskToBack(true); } });
    }

    private String maker() {
        String m = Build.MANUFACTURER.toLowerCase(Locale.ROOT);
        for (String k : new String[]{"xiaomi", "redmi", "poco", "oppo", "realme", "vivo", "iqoo", "oneplus", "huawei", "honor", "infinix", "tecno"})
            if (m.contains(k)) return Build.MANUFACTURER.substring(0, 1).toUpperCase(Locale.ROOT) + Build.MANUFACTURER.substring(1);
        return "";
    }
    private void open(Intent... tries) {
        for (Intent i : tries) try { startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return; } catch (Exception e) { }
    }
    private static Intent page(String p, String c) { return new Intent().setComponent(new ComponentName(p, c)); }

    private final class Bridge {
        private void ui(Runnable r) { runOnUiThread(r); }
        @JavascriptInterface public String state() {
            JSONObject o = new JSONObject();
            try {
                Context c = MainActivity.this; SharedPreferences p = Data.prefs(c); JSONObject all = Data.state(c);
                o.put("on", Data.on(c)).put("busy", WatchService.busy()).put("doing", WatchService.doing).put("last", p.getLong("last", 0))
                    .put("ended", p.getLong("ended", 0)).put("next", p.getLong("started", 0) + Data.minutes(c) * 60000L).put("bytes", p.getLong("bytes", 0) > 0 ? Formatter.formatShortFileSize(c, p.getLong("bytes", 0)) : "").put("minutes", Data.minutes(c)).put("area", Data.area(c)).put("fav", Data.fav(c)).put("version", Update.version(c)).put("update", Update.ready(c)).put("goodView", p.getBoolean("good_view", false)).put("vstore", p.getString("view_store", "")).put("vsort", p.getString("view_sort", "0")).put("frost", Ink.ice(c)).put("goodAlerts", p.getBoolean("good_alerts", false))
                    .put("battery", ((PowerManager) getSystemService(POWER_SERVICE)).isIgnoringBatteryOptimizations(getPackageName())).put("maker", maker());
                JSONArray brands = new JSONArray(), stores = new JSONArray();
                for (int b = 0; b < Core.BRANDS.length; b++) brands.put(p.getBoolean("brand_" + b, true));
                List<JSONObject> cars = new ArrayList<JSONObject>(); long now = System.currentTimeMillis();
                for (int s = 0; s < Core.KEYS.length; s++) {
                    JSONObject st = all.optJSONObject(Core.KEYS[s]); int n = 0;
                    JSONObject items = st == null ? null : st.optJSONObject("items");
                    if (items != null && p.getBoolean("use_" + Core.KEYS[s], true)) for (Iterator<String> k = items.keys(); k.hasNext(); ) {
                        JSONObject it = items.getJSONObject(k.next()); if (!it.optBoolean("inStock")) continue; n++;
                       
                        cars.add(new JSONObject().put("key", Core.key(it.optString("brand"), it.optString("name"))).put("good", Core.good(it.optString("brand"), it.optString("name"), Data.fav(c))).put("name", it.optString("name")).put("brand", it.optString("brand")).put("price", it.isNull("price") ? JSONObject.NULL : it.opt("price"))
                            .put("img", Core.str(it, "img")).put("store", Core.NAMES[s]).put("since", it.optLong("since")).put("fresh", now - it.optLong("since") < 86400000L)
                            .put("alerted", it.optBoolean("alerted")).put("link", Core.link(s, it)).put("s", s).put("title", Core.tidy(it.optString("brand"), it.optString("name"))));
                    }
                    stores.put(new JSONObject().put("name", Core.NAMES[s]).put("key", Core.KEYS[s]).put("use", p.getBoolean("use_" + Core.KEYS[s], true)).put("count", n)
                        .put("checked", st == null ? 0 : st.optLong("checked")).put("problem", st == null ? "" : st.optString("problem")));
                }
                Collections.sort(cars, new Comparator<JSONObject>() { public int compare(JSONObject a, JSONObject b) { return Long.compare(b.optLong("since"), a.optLong("since")); } });
                o.put("cars", new JSONArray(cars)).put("stores", stores).put("brands", brands);
            } catch (JSONException e) { android.util.Log.e("diecast", "state", e); }
            return o.toString();
        }
        @JavascriptInterface public String history() { return Data.prefs(MainActivity.this).getString("log", ""); }
        @JavascriptInterface public void tap() { ui(new Runnable() { public void run() { if (web != null) web.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY); } }); }
        @JavascriptInterface public void check() { Data.startWatch(MainActivity.this, "once"); }
        @JavascriptInterface public void store(final int s) { if (s >= 0 && s < Core.KEYS.length) startActivity(new Intent(MainActivity.this, StoreActivity.class).putExtra("store", s)); }
        @JavascriptInterface public void car(int s, String u, String name) { startActivity(new Intent(MainActivity.this, OpenActivity.class).putExtra("store", s).putExtra("url", u).putExtra("name", name)); }
        @JavascriptInterface public void open(String u) { if (u.startsWith("https://")) MainActivity.this.open(new Intent(Intent.ACTION_VIEW, Uri.parse(u))); }
        @JavascriptInterface public void minutes(int m) { Data.prefs(MainActivity.this).edit().putInt("minutes", Math.max(15, m)).apply(); if (Data.on(MainActivity.this)) Data.startWatch(MainActivity.this, "start"); }
        @JavascriptInterface public void area(String a) { Data.prefs(MainActivity.this).edit().putString("area", a).apply(); }
        @JavascriptInterface public void pref(String k, String v) { if (k.matches("view_(store|sort)")) Data.prefs(MainActivity.this).edit().putString(k, v).commit(); }
        @JavascriptInterface public void fav(String a) { Data.prefs(MainActivity.this).edit().putString("fav", a).apply(); }
        @JavascriptInterface public void set(String k, boolean v) {
            if (!k.matches("on|(use|brand|good)_\\w+")) return;
            Data.prefs(MainActivity.this).edit().putBoolean(k, v).commit();
            if (k.equals("on")) { Data.safetyNet(MainActivity.this); Data.startWatch(MainActivity.this, v ? "start" : "stop"); final Context c = getApplicationContext(); new Thread(new Runnable() { public void run() { Widget.draw(c); } }).start(); }
        }
        @JavascriptInterface public void update() {
            new Thread(new Runnable() { public void run() {
                if (Update.ready(MainActivity.this)) { Update.install(MainActivity.this); return; }
                final String r = Update.check(MainActivity.this, true);
                ui(new Runnable() { public void run() { android.widget.Toast.makeText(MainActivity.this, r, 1).show(); js("draw()"); } });
            } }).start();
        }
        @JavascriptInterface public void frost(boolean on) {
            if (on && !Ink.wall(MainActivity.this).exists()) { startActivity(new Intent(MainActivity.this, FrostActivity.class)); return; }
            Data.prefs(MainActivity.this).edit().putBoolean("w_frost", on).commit(); Widget.draw(MainActivity.this);
        }
        @JavascriptInterface public void frostPicture() { startActivity(new Intent(MainActivity.this, FrostActivity.class)); }
        @JavascriptInterface public void widget() {
            if (!Widget.pin(MainActivity.this)) ui(new Runnable() { public void run() { android.widget.Toast.makeText(MainActivity.this, "Hold an empty spot on your home screen, tap Widgets, then find Garage", 1).show(); } });
        }
        @JavascriptInterface public void battery() { MainActivity.this.open(new Intent("android.settings.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS", Uri.parse("package:" + getPackageName()))); }
        @JavascriptInterface public void autostart() {
            MainActivity.this.open(page("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"),
                page("com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity"),
                page("com.oppo.safe", "com.oppo.safe.permission.startup.StartupAppListActivity"),
                page("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"),
                page("com.oneplus.security", "com.oneplus.security.chainlaunch.view.ChainLaunchAppListActivity"),
                page("com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"),
                new Intent("android.settings.APPLICATION_DETAILS_SETTINGS", Uri.parse("package:" + getPackageName())));
        }
        @JavascriptInterface public void test() {
            ((NotificationManager) getSystemService(NOTIFICATION_SERVICE)).notify(99, Data.note(MainActivity.this, "cars").setSmallIcon(R.drawable.st).setAutoCancel(true)
                .setContentTitle("Test alert").setContentText("New cars will show up like this, with a photo.")
                .setContentIntent(PendingIntent.getActivity(MainActivity.this, 99, new Intent(MainActivity.this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE)).build());
        }
    }
}
