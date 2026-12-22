package in.diecast.watch;
import android.app.PendingIntent;
import android.appwidget.*;
import android.content.*;
import android.graphics.*;
import android.os.Bundle;
import android.view.View;
import android.widget.RemoteViews;
import java.util.*;
import org.json.*;

/** Home screen widget: every car in stock in a scrolling grid, newest first. */
public class Widget extends AppWidgetProvider {
    @Override public void onReceive(final Context c, Intent i) {
        if ("check".equals(i.getAction())) { Data.startWatch(c, "once"); return; }
        if ("pick".equals(i.getAction())) {
            String k = i.getStringExtra("k"); int v = i.getIntExtra("v", -1); SharedPreferences.Editor e = Data.prefs(c).edit();
            if ("open".equals(k)) e.putInt("w_open", Data.prefs(c).getInt("w_open", 0) == v ? 0 : v);
            else if ("good".equals(k)) e.putBoolean("w_good", !Data.prefs(c).getBoolean("w_good", false)).putInt("w_open", 0);
            else if ("brand".equals(k) || "store".equals(k) || "sort".equals(k)) e.putInt("w_" + k, v).putInt("w_open", 0);
            e.commit(); later(c); return;
        }
        super.onReceive(c, i);
    }
    @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) { later(c); }
    @Override public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, Bundle o) { later(c); }
    private void later(final Context c) {
        final PendingResult r = goAsync();
        new Thread(new Runnable() { public void run() { try { draw(c); } finally { r.finish(); } } }).start();
    }
    /** Redraws every copy. Call off the main thread, since photos may need downloading. */
    static void draw(Context c) { draw(c, false); }
    static synchronized void draw(Context c, boolean fetch) {
        try {
            AppWidgetManager m = AppWidgetManager.getInstance(c);
            int[] ids = m.getAppWidgetIds(new ComponentName(c, Widget.class));
            if (ids == null || ids.length == 0) return;
            List<JSONObject> cars = cars(c); int n = cars.size();
            for (int id : ids) m.updateAppWidget(id, view(c, n, id, m.getAppWidgetOptions(id)));
            if (fetch) for (JSONObject it : cars) Data.photo(c, Core.str(it, "img"));   // ready before the person scrolls
            m.notifyAppWidgetViewDataChanged(ids, R.id.grid);
        } catch (Exception e) { android.util.Log.e("diecast", "widget", e); }
    }
    static List<JSONObject> cars(Context c) throws JSONException {
        Update.load(c);
        SharedPreferences p = Data.prefs(c); boolean[] use = new boolean[Core.KEYS.length];
        for (int s = 0; s < use.length; s++) use[s] = p.getBoolean("use_" + Core.KEYS[s], true);
        return Core.pick(Core.latest(Data.state(c), use, p.getBoolean("w_good", false), Data.fav(c)), at(p, "w_brand", -1, Core.BRANDS.length), at(p, "w_store", -1, Core.KEYS.length), at(p, "w_sort", 0, Core.SORTS.length));
    }
    private static int at(SharedPreferences p, String k, int none, int size) { int v = p.getInt(k, none); return v < none || v >= size ? none : v; }
    private static PendingIntent tap(Context c, String k, int v) {
        return PendingIntent.getBroadcast(c, 0, new Intent(c, Widget.class).setAction("pick").setData(android.net.Uri.parse("garage://pick/" + k + "/" + v)).putExtra("k", k).putExtra("v", v), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
    private static void chip(RemoteViews v, int id, String t, boolean on) {
        v.setTextViewText(id, t); v.setInt(id, "setBackgroundResource", on ? R.drawable.w_chip_on : R.drawable.w_chip); v.setTextColor(id, on ? 0xFF17181A : -1);
    }
    /** The three buttons, and the choices under whichever one is open. */
    private static void filters(Context c, RemoteViews v, boolean show) {
        SharedPreferences p = Data.prefs(c); int brand = at(p, "w_brand", -1, Core.BRANDS.length), store = at(p, "w_store", -1, Core.KEYS.length), sort = at(p, "w_sort", 0, Core.SORTS.length), open = show ? p.getInt("w_open", 0) : 0;
        v.setViewVisibility(R.id.bar, show ? View.VISIBLE : View.GONE);
        chip(v, R.id.f_brand, brand < 0 ? "Brand" : Core.BRANDS[brand], brand >= 0);
        chip(v, R.id.f_store, store < 0 ? "Store" : Core.NAMES[store], store >= 0);
        chip(v, R.id.f_sort, sort == 0 ? "Sort" : Core.SORTS[sort], sort > 0);
        boolean good = p.getBoolean("w_good", false);
        v.setInt(R.id.f_good, "setBackgroundResource", good ? R.drawable.w_chip_on : R.drawable.w_chip); v.setImageViewResource(R.id.f_good, good ? R.drawable.w_star_on : R.drawable.w_star);
        v.setOnClickPendingIntent(R.id.f_brand, tap(c, "open", 1)); v.setOnClickPendingIntent(R.id.f_store, tap(c, "open", 2)); v.setOnClickPendingIntent(R.id.f_sort, tap(c, "open", 3)); v.setOnClickPendingIntent(R.id.f_good, tap(c, "good", 0));
        v.removeAllViews(R.id.menu); v.setViewVisibility(R.id.menu, open > 0 ? View.VISIBLE : View.GONE);
        if (open < 1 || open > 3) return;
        String k = new String[]{"brand", "store", "sort"}[open - 1]; String[] names = open == 1 ? Core.BRANDS : open == 2 ? Core.NAMES : Core.SORTS;
        int first = open == 3 ? 0 : -1, now = open == 1 ? brand : open == 2 ? store : sort; RemoteViews line = null;
        for (int i = first, n = 0; i < names.length; i++, n++) {
            if (n % 2 == 0) { if (line != null) v.addView(R.id.menu, line); line = new RemoteViews(c.getPackageName(), R.layout.widget_menu); }
            RemoteViews o = new RemoteViews(c.getPackageName(), R.layout.widget_chip);
            chip(o, R.id.chip, i < 0 ? (open == 1 ? "All brands" : "All stores") : names[i], i == now); o.setOnClickPendingIntent(R.id.chip, tap(c, k, i)); line.addView(R.id.line, o);
        }
        if (line != null) v.addView(R.id.menu, line);
    }
    private static RemoteViews view(Context c, int count, int id, Bundle o) {
        int h = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0); boolean small = h > 0 && h < 130;
        long last = Data.prefs(c).getLong("last", 0);
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget);
        v.setTextViewText(R.id.title, count + " in stock");
        v.setTextViewText(R.id.none, last == 0 ? "Cars in stock show up here" : "Nothing matches. Try another filter.");
        v.setTextViewText(R.id.sub, !Data.on(c) ? "Paused" : last == 0 ? "No checks yet" : "Checked " + android.text.format.DateFormat.getTimeFormat(c).format(new Date(last)));
        v.setOnClickPendingIntent(R.id.head, PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE));
        v.setOnClickPendingIntent(R.id.check, PendingIntent.getBroadcast(c, 0, new Intent(c, Widget.class).setAction("check"), PendingIntent.FLAG_IMMUTABLE));
        filters(c, v, h == 0 || h >= 230);
        v.setRemoteAdapter(R.id.grid, new Intent(c, WidgetCars.class).setData(android.net.Uri.parse("garage://widget/" + id)));
        v.setViewVisibility(R.id.grid, small || count == 0 ? View.GONE : View.VISIBLE);
        v.setViewVisibility(R.id.none, !small && count == 0 ? View.VISIBLE : View.GONE);
        // each car fills in its own store and link, so this one has to stay changeable
        v.setPendingIntentTemplate(R.id.grid, PendingIntent.getActivity(c, 1, new Intent(c, OpenActivity.class), PendingIntent.FLAG_UPDATE_CURRENT));
        return v;
    }
    static RemoteViews car(Context c, JSONObject it) {
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_car);
        String name = Core.tidy(it.optString("brand"), it.optString("name")); int s = it.optInt("s");
        Bitmap b = photo(c, Core.str(it, "img"));
        if (b != null) v.setImageViewBitmap(R.id.pic, b);
        v.setTextViewText(R.id.name, name);
        v.setTextViewText(R.id.price, it.isNull("price") ? "" : "\u20b9" + Math.round(it.optDouble("price")));
        v.setViewVisibility(R.id.fresh, it.optBoolean("alerted") && System.currentTimeMillis() - it.optLong("since") < 86400000L ? View.VISIBLE : View.GONE);
        v.setTextViewText(R.id.where, it.optString("where", Core.NAMES[s]));
        v.setContentDescription(R.id.car, it.optString("brand") + " " + name + ", " + Core.NAMES[s]);
        v.setOnClickFillInIntent(R.id.car, new Intent().putExtra("store", s).putExtra("url", Core.link(s, it)).putExtra("name", it.optString("brand") + " " + name));
        return v;
    }
    /** Small copy of the photo, tinted so its white background melts into the tile. */
    private static Bitmap photo(Context c, String url) {
        Bitmap b = Data.photo(c, url);
        if (b == null) return null;
        float f = Math.min(1, 260f / Math.max(b.getWidth(), b.getHeight()));
        int w = Math.max(1, Math.round(b.getWidth() * f)), h = Math.max(1, Math.round(b.getHeight() * f)), well = c.getResources().getColor(R.color.g_tile);
        Bitmap out = Bitmap.createBitmap(w, h, Bitmap.Config.RGB_565); Canvas k = new Canvas(out);
        k.drawColor(-1); k.drawBitmap(b, null, new Rect(0, 0, w, h), new Paint(Paint.FILTER_BITMAP_FLAG));
        k.drawColor(well, PorterDuff.Mode.MULTIPLY);
        return out;
    }
    static boolean pin(Context c) {
        try {
            AppWidgetManager m = AppWidgetManager.getInstance(c); Class<?> k = AppWidgetManager.class;
            if (!(Boolean) k.getMethod("isRequestPinAppWidgetSupported").invoke(m)) return false;
            return (Boolean) k.getMethod("requestPinAppWidget", ComponentName.class, Bundle.class, PendingIntent.class).invoke(m, new ComponentName(c, Widget.class), null, null);
        } catch (Exception e) { return false; }
    }
}
