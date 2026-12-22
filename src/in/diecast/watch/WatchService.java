package in.diecast.watch;
import android.app.*;
import android.content.*;
import android.graphics.*;
import android.hardware.display.*;
import android.media.*;
import android.net.*;
import android.os.*;
import android.view.*;
import android.webkit.*;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;

/** Keeps running with a quiet notification, and reads the stores on a timer. */
public class WatchService extends Service {
    static volatile boolean alive;
    static final Turn turn = new Turn();
    static boolean busy() { return turn.busy(SystemClock.elapsedRealtime()); }
    static volatile String doing = "";
    private static final int W = 1280, H = 1800;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private volatile int run, mute;
    private WebView web; private Presentation window; private VirtualDisplay display; private ImageReader reader;
    private String script;

    @Override public IBinder onBind(Intent i) { return null; }
    @Override public void onCreate() { super.onCreate(); Update.load(this); alive = true; Data.channels(this); }
    @Override public void onDestroy() { turn.cancel(); doing = ""; alive = false; super.onDestroy(); }
    @Override public void onTaskRemoved(Intent i) { if (Data.on(this) && !busy()) schedule(60000L); }

    @Override public int onStartCommand(Intent in, int flags, int id) {
        startForeground(1, status("Watching for new cars"));
        String a = in == null ? "start" : in.getAction();
        if ("stop".equals(a)) { turn.cancel(); doing = ""; schedule(0); stopForeground(true); stopSelf(); Data.safetyNet(this); Data.log(this, "Automatic checks off"); return START_NOT_STICKY; }
        SharedPreferences p = Data.prefs(this); boolean on = Data.on(this), once = "once".equals(a);
        int only = in == null ? -1 : in.getIntExtra("store", -1), hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        long now = System.currentTimeMillis();
        int r = 0;
        if (only >= 0 || once || Turn.due(on, hour, now, p.getLong("started", p.getLong("last", 0)), p.getLong("ended", p.getLong("last", 0)), Data.minutes(this))) r = turn.ask(only, Core.KEYS.length, SystemClock.elapsedRealtime());
        if (r > 0) {
            final int mine = r; run = r;
            if (only < 0) p.edit().putLong("started", now).commit();
            Data.log(this, only >= 0 ? "Checking " + Core.NAMES[only] : once ? "Check started by you" : "Check started");
            new Thread(new Runnable() { public void run() { check(mine); } }).start();
        } else if (!busy() && !on) { stopForeground(true); stopSelf(); }
        if (on) schedule(Turn.wait(hour, now, p.getLong("started", 0), Data.minutes(this)));
        return on ? START_STICKY : START_NOT_STICKY;
    }
    private void schedule(long wait) {
        AlarmManager m = (AlarmManager) getSystemService(ALARM_SERVICE);
        PendingIntent p = PendingIntent.getBroadcast(this, 0, new Intent(this, Wake.class).setAction("tick"),
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        m.cancel(p);
        if (wait > 0) m.setExactAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, SystemClock.elapsedRealtime() + wait, p);
    }
    private Notification status(String t) {
        return Data.note(this, "watch").setSmallIcon(R.drawable.st).setContentTitle("Garage").setContentText(t).setOngoing(true)
            .setContentIntent(PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE)).build();
    }
    private void say(String t) {
        doing = t;
        ((NotificationManager) getSystemService(NOTIFICATION_SERVICE)).notify(1, status(t));
        sendBroadcast(new Intent(Data.CHANGED).setPackage(getPackageName()));
        Widget.note(this);
    }
    private boolean live(int r) { return turn.live(r, SystemClock.elapsedRealtime()); }

    private void check(int r) {
        PowerManager.WakeLock lock = ((PowerManager) getSystemService(POWER_SERVICE)).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "diecast:check");
        lock.setReferenceCounted(false); lock.acquire(5 * 60000L);
        long bytes = TrafficStats.getUidRxBytes(android.os.Process.myUid()), from = SystemClock.elapsedRealtime();
        int good = 0, bad = 0; boolean whole = turn.whole();
        try {
            say("Checking now"); mute = 0;
            try { Update.check(this, false); } catch (Throwable e) { android.util.Log.w("diecast", "update", e); }
            script = Update.asset(this, "extract.js");
            onUi(new Callable<Object>() { public Object call() { close(); open(); return null; } }, 20);
            for (int s; (s = turn.next(r, SystemClock.elapsedRealtime())) >= 0; ) {
                if (!Data.prefs(this).getBoolean("use_" + Core.KEYS[s], true)) continue;
                lock.acquire(12 * 60000L);                     // renewed for every store, so a slow check isn't cut off when the screen is off
                say("Checking " + Core.NAMES[s]); long t = SystemClock.elapsedRealtime();
                String why = store(r, s);
                if (!live(r)) break;
                if (why.isEmpty()) good++; else bad++;
                Data.log(this, Core.NAMES[s] + ": " + (why.isEmpty() ? "read" : why) + ", " + (SystemClock.elapsedRealtime() - t) / 1000 + "s");
            }
        } catch (Throwable e) { android.util.Log.e("diecast", "check", e); Data.log(this, "Check failed: " + e);
        } finally {
            if (turn.live(r, SystemClock.elapsedRealtime())) {
                try { onUi(new Callable<Object>() { public Object call() { close(); return null; } }, 20); } catch (Exception e) { }
                long now = System.currentTimeMillis(); SharedPreferences.Editor e = Data.prefs(this).edit();
                if (whole) { e.putLong("ended", now); if (good > 0) e.putLong("last", now).putLong("bytes", TrafficStats.getUidRxBytes(android.os.Process.myUid()) - bytes); }
                e.commit();
                Data.log(this, "Finished, " + good + " of " + (good + bad) + " stores read in " + Math.max(1, (SystemClock.elapsedRealtime() - from) / 60000) + " min");
                turn.done(r); doing = "";
                if (Data.on(this)) say(good > 0 || bad == 0 ? "Watching. Last check " + android.text.format.DateFormat.getTimeFormat(this).format(new Date()) : "Couldn't read the stores, will try again"); 
                else ui.post(new Runnable() { public void run() { if (!busy() && !Data.on(WatchService.this)) { stopForeground(true); stopSelf(); } } });
                doing = "";
                sendBroadcast(new Intent(Data.CHANGED).setPackage(getPackageName()));
                try { Widget.draw(this); Widget.photos(this); } catch (Throwable t) { android.util.Log.w("diecast", "widget", t); }
            }
            if (lock.isHeld()) lock.release();
        }
    }
    /** Returns why it couldn't be read, or nothing if it went well. */
    private String store(int r, int s) throws JSONException {
        JSONObject all = Data.state(this), st = Core.child(all, Core.KEYS[s]);
        List<JSONObject> alerts = new ArrayList<JSONObject>(); String problem = "";
        try {
            Set<String> brands = new HashSet<String>();
            JSONArray read = read(r, s, null, brands);
            JSONObject base = Core.fresh(new JSONObject(st.toString())), draft = new JSONObject(base.toString());
            long now = System.currentTimeMillis();
            alerts = Core.update(draft, read, brands, now);
            if (!alerts.isEmpty()) {                       // look twice before alerting
                Set<String> need = new HashSet<String>(), confirmed = new HashSet<String>();
                for (JSONObject a : alerts) need.add(a.getString("brand"));
                JSONArray again = read(r, s, need, new HashSet<String>());
                for (int i = 0; i < again.length(); i++) if (again.getJSONObject(i).optBoolean("inStock")) confirmed.add(again.getJSONObject(i).getString("id"));
                Set<String> doubt = new HashSet<String>();
                for (JSONObject a : alerts) if (!confirmed.contains(a.getString("id"))) doubt.add(a.getString("id"));
                JSONArray sure = new JSONArray();
                for (int i = 0; i < read.length(); i++) if (!doubt.contains(read.getJSONObject(i).getString("id"))) sure.put(read.getJSONObject(i));
                draft = new JSONObject(base.toString());
                alerts = Core.update(draft, sure, brands, now);
            }
            st = draft;
            st.put("fails", 0).put("checked", now).put("problem", "");
        } catch (Exception e) {
            if (!live(r)) return "Stopped";
            problem = e instanceof Problem ? e.getMessage() : "Couldn't load";
            int f = st.optInt("fails") + 1;
            st.put("fails", f).put("problem", problem);
            if (f == 4 && st.has("checked")) post(Core.NAMES[s] + " isn't being checked", problem + ". Tap to open the app and fix it.", null, null, ("f" + s).hashCode());
        }
        if (!live(r)) return "Stopped";
        all.put(Core.KEYS[s], st);
        Data.save(this, all);
        Widget.draw(this);
        if (Data.prefs(this).getBoolean("good_alerts", false))
            for (Iterator<JSONObject> i = alerts.iterator(); i.hasNext(); ) { JSONObject a = i.next(); if (!Core.good(a.getString("brand"), a.getString("name"), Data.fav(this))) i.remove(); }
        int n = 0;
        for (JSONObject a : alerts) {
            live(r);                                          // photos can take a while
            if (n++ == 8) { post((alerts.size() - 8) + " more on " + Core.NAMES[s], "Tap to see them all in the app.", null, null, ("m" + s).hashCode()); break; }
            String key = Core.key(a.getString("brand"), a.getString("name"));
            Collection<String> also = new LinkedHashSet<String>();
            for (int o = 0; o < Core.KEYS.length; o++) {      // the same car at other stores
                JSONObject items = o == s || !Data.prefs(this).getBoolean("use_" + Core.KEYS[o], true) || all.optJSONObject(Core.KEYS[o]) == null ? null : all.getJSONObject(Core.KEYS[o]).optJSONObject("items");
                if (items != null) for (Iterator<String> k = items.keys(); k.hasNext(); ) {
                    JSONObject it = items.getJSONObject(k.next());
                    if (it.optBoolean("inStock") && key.equals(Core.key(it.optString("brand"), it.optString("name")))) also.add(Core.NAMES[o]);
                }
            }
            post(a.getString("kind") + " on " + Core.NAMES[s] + (also.isEmpty() ? "" : ", also on " + Core.join(also)), a.getString("brand") + " " + Core.tidy(a.getString("brand"), a.getString("name")) + (a.isNull("price") ? "" : ", ₹" + Math.round(a.optDouble("price"))),
                open(s, a),
                Data.photo(this, Core.str(a, "img")), key.hashCode());
        }
        return problem;
    }
    private Intent open(int s, JSONObject a) {
        return new Intent(this, OpenActivity.class).putExtra("store", s).putExtra("url", Core.link(s, a)).putExtra("name", a.optString("brand") + " " + Core.tidy(a.optString("brand"), a.optString("name")));
    }
    private void post(String title, String text, Intent go, Bitmap pic, int id) {
        Intent i = go == null ? new Intent(this, MainActivity.class) : go;
        Notification.Builder b = Data.note(this, "cars").setSmallIcon(R.drawable.st).setContentTitle(title).setContentText(text).setAutoCancel(true).setOnlyAlertOnce(true)
            .setContentIntent(PendingIntent.getActivity(this, id, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        if (pic != null) b.setLargeIcon(pic).setStyle(new Notification.BigPictureStyle().bigPicture(pic).setSummaryText(text));
        else b.setStyle(new Notification.BigTextStyle().bigText(text));
        ((NotificationManager) getSystemService(NOTIFICATION_SERVICE)).notify(id, b.build());
    }

    static final class Problem extends Exception { Problem(String m) { super(m); } }

    /** Reads every brand (or only some) at one store. ok receives the brands that were read properly. */
    private JSONArray read(int r, int s, Set<String> only, Set<String> ok) throws Exception {
        String area = Data.area(this);
        if (s == 0 || s == 2) {
            load(Core.home(s)); boolean here = false;
            for (int i = 0; i < 8 && !here; i++) { Thread.sleep(1500); here = Core.areaSet(js("document.body?document.body.innerText.slice(0,1500):''"), area); }
            if (!here) throw new Problem("Set your area");
        }
        Map<String, JSONObject> merged = new LinkedHashMap<String, JSONObject>();
        boolean works = false; String says = ""; List<String> empty = new ArrayList<String>();
        for (int b = 0; b < Core.BRANDS.length; b++) {
            if (!live(r)) throw new Problem("Stopped");
            String brand = Core.BRANDS[b];
            if (!Data.prefs(this).getBoolean("brand_" + b, true) || (only != null && !only.contains(brand))) continue;
            load(Core.search(s, b)); Thread.sleep(5000);
            js("window.__dw=null;(" + script + ")('" + Core.KEYS[s] + "').then(function(r){window.__dw=JSON.stringify(r)},function(e){window.__dw='ERR'});1");
            String out = "";
            for (long end = SystemClock.elapsedRealtime() + 110000; out.isEmpty() && live(r) && SystemClock.elapsedRealtime() < end; ) { Thread.sleep(1000); out = js("window.__dw||''"); }
            String page = js("document.body?document.body.innerText.slice(0,3000):''"), url = js("location.href");
            if (s == 4 && url.contains("hyperlocal-preview")) throw new Problem("Set your area");
            if (Core.asksLogin(page)) throw new Problem("Log in to this store");
            if ((s == 1 || s == 3) && !Core.areaSet(page, area)) throw new Problem("Set your area");
            if (!out.startsWith("{")) throw new Problem("Couldn't load");
            JSONObject got = new JSONObject(out);
            if (got.optInt("total") > 0) { works = true; ok.add(brand); } else { empty.add(brand); says = page.replaceAll("\\s+", " ").trim(); }
            JSONArray items = got.getJSONArray("items");
            for (int i = 0; i < items.length(); i++) {
                JSONObject it = items.getJSONObject(i), had = merged.get(it.getString("id"));
                if (had == null || (!had.optBoolean("inStock") && it.optBoolean("inStock"))) merged.put(it.getString("id"), it);
            }
        }
        if (!works) throw new Problem("No results loaded" + (says.isEmpty() ? "" : ". Page says: " + says.substring(0, Math.min(70, says.length()))));
        ok.addAll(empty);   // the store works, it just has nothing for these
        return new JSONArray(merged.values());
    }

    // ---- The hidden browser. It draws on a private virtual screen so pages behave as if visible. ----
    private void open() {
        reader = ImageReader.newInstance(W, H, PixelFormat.RGBA_8888, 2);
        reader.setOnImageAvailableListener(new ImageReader.OnImageAvailableListener() {
            public void onImageAvailable(ImageReader r) { try { Image i = r.acquireLatestImage(); if (i != null) i.close(); } catch (IllegalStateException e) { } }
        }, ui);
        display = ((DisplayManager) getSystemService(DISPLAY_SERVICE)).createVirtualDisplay("diecast", W, H, 160, reader.getSurface(),
            DisplayManager.VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY);
        Context c = this;
        try { window = new Presentation(this, display.getDisplay()); c = window.getContext(); }
        catch (RuntimeException e) { window = null; }
        web = new WebView(c);
        browser(web, true);
        web.getSettings().setBlockNetworkImage(true);   // photos are fetched only for cars that need one
        web.setWebViewClient(new Client());
        boolean shown = false;
        if (window != null) try { window.setContentView(web, new ViewGroup.LayoutParams(W, H)); window.show(); shown = true; }
            catch (RuntimeException e) { android.util.Log.w("diecast", "no window", e); }
        if (!shown) { web.measure(View.MeasureSpec.makeMeasureSpec(W, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(H, View.MeasureSpec.EXACTLY)); web.layout(0, 0, W, H); }
        web.onResume(); web.resumeTimers();
    }
    private void close() {
        if (window != null) { try { window.dismiss(); } catch (RuntimeException e) { } window = null; }
        if (web != null) { web.destroy(); web = null; }
        if (display != null) { display.release(); display = null; }
        if (reader != null) { reader.close(); reader = null; }
    }
    static void browser(WebView w, boolean desktop) {
        WebSettings s = w.getSettings();
        s.setJavaScriptEnabled(true); s.setDomStorageEnabled(true); s.setDatabaseEnabled(true);
        s.setUseWideViewPort(true); s.setLoadWithOverviewMode(true); s.setBuiltInZoomControls(true); s.setDisplayZoomControls(false);
        s.setAllowFileAccess(false); s.setAllowContentAccess(false); s.setGeolocationEnabled(!desktop);
        CookieManager.getInstance().setAcceptThirdPartyCookies(w, true);
        if (desktop) {   // same as "Desktop site" in Chrome: these stores' mobile search pages come up empty
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("Chrome/[\\d.]+").matcher(s.getUserAgentString());
            s.setUserAgentString("Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) " + (m.find() ? m.group() : "Chrome/120.0.0.0") + " Safari/537.36");
        }
    }
    private final class Client extends WebViewClient {
        @Override public void onPageStarted(WebView v, String url, Bitmap i) { v.evaluateJavascript(Core.early(), null); }
        @Override public void onPageCommitVisible(WebView v, String url) { v.evaluateJavascript(Core.early(), null); }
        @Override public boolean shouldOverrideUrlLoading(WebView v, String url) { return !url.startsWith("https://"); }
        @Override public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
            String p = r.getUrl().getPath();
            return p != null && p.matches("(?i).*\\.(woff2?|ttf|otf|mp4|webm|m3u8|ts|mp3)$") ? new WebResourceResponse("text/plain", "utf-8", new java.io.ByteArrayInputStream(new byte[0])) : null;
        }
        public boolean onRenderProcessGone(WebView v, RenderProcessGoneDetail d) { close(); return true; }
    }
    private void load(final String url) throws Exception {
        onUi(new Callable<Object>() { public Object call() { if (web == null) open(); web.stopLoading(); web.loadUrl(url); return null; } }, 20);
        Thread.sleep(2500);
    }
    private String js(final String code) throws Exception {
        final CountDownLatch done = new CountDownLatch(1); final String[] out = {""};
        ui.post(new Runnable() { public void run() {
            if (web == null) { done.countDown(); return; }
            web.evaluateJavascript(code, new ValueCallback<String>() { public void onReceiveValue(String v) {
                try { Object o = v == null ? "" : new JSONTokener(v).nextValue(); out[0] = o instanceof String ? (String) o : ""; } catch (JSONException e) { }
                done.countDown();
            } });
        } });
        if (done.await(15, TimeUnit.SECONDS)) mute = 0;
        else if (++mute >= 2) {                                // the page has hung, so start over with a fresh one
            mute = 0; onUi(new Callable<Object>() { public Object call() { close(); return null; } }, 10);
            throw new Problem("Page stopped responding");
        }
        return out[0];
    }
    private void onUi(final Callable<Object> job, int seconds) throws Exception {
        final CountDownLatch done = new CountDownLatch(1); final Exception[] bad = {null};
        ui.post(new Runnable() { public void run() { try { job.call(); } catch (Exception e) { bad[0] = e; } done.countDown(); } });
        done.await(seconds, TimeUnit.SECONDS);
        if (bad[0] != null) throw bad[0];
    }
}
