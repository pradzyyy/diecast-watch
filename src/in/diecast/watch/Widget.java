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
        if ("check".equals(i.getAction())) { if (!Data.startWatch(c, "once")) android.widget.Toast.makeText(c, "Android blocked the check. Open Garage and tap Check now.", 1).show(); return; }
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
    static synchronized void draw(Context c) {
        try {
            AppWidgetManager m = AppWidgetManager.getInstance(c);
            int[] ids = m.getAppWidgetIds(new ComponentName(c, Widget.class));
            if (ids == null || ids.length == 0) return;
            List<JSONObject> cars = cars(c); int n = cars.size();
            for (int id : ids) m.updateAppWidget(id, view(c, n, id, m.getAppWidgetOptions(id)));
            m.notifyAppWidgetViewDataChanged(ids, R.id.grid);
        } catch (Exception e) { android.util.Log.e("diecast", "widget", e); }
    }
    /** Downloads any missing photos, so they're ready before the person scrolls. */
    static void photos(Context c) throws JSONException {
        AppWidgetManager m = AppWidgetManager.getInstance(c); int[] ids = m.getAppWidgetIds(new ComponentName(c, Widget.class));
        if (ids == null || ids.length == 0) return;
        for (JSONObject it : cars(c)) Data.photo(c, Core.str(it, "img"));
        m.notifyAppWidgetViewDataChanged(ids, R.id.grid);
    }
    /** Only the line under the title, so a tap on refresh shows straight away. */
    static synchronized void note(Context c) {
        try {
            AppWidgetManager m = AppWidgetManager.getInstance(c); int[] ids = m.getAppWidgetIds(new ComponentName(c, Widget.class));
            if (ids == null || ids.length == 0) return;
            RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget); int n = cars(c).size(); String sub = sub(c);
            v.setImageViewBitmap(R.id.title, Ink.head(c, n, sub, Ink.ice(c))); v.setContentDescription(R.id.title, n + " cars in stock. " + sub);
            m.partiallyUpdateAppWidget(ids, v);
        } catch (Exception e) { android.util.Log.w("diecast", "widget note", e); }
    }
    private static String sub(Context c) {
        SharedPreferences p = Data.prefs(c); long last = p.getLong("last", 0), ended = p.getLong("ended", 0);
        if (WatchService.busy()) return WatchService.doing.isEmpty() ? "Checking now" : WatchService.doing;
        if (!Data.on(c)) return "Paused";
        java.text.DateFormat f = android.text.format.DateFormat.getTimeFormat(c);
        return ended > last ? "Couldn't check at " + f.format(new Date(ended)) : last == 0 ? "No checks yet" : "Checked " + f.format(new Date(last));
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
    private static void chip(Context c, RemoteViews v, int id, String t, boolean on) {
        v.setImageViewBitmap(id, Ink.label(c, t, true, 13, on ? Ink.DARK : Ink.PAPER)); v.setContentDescription(id, t);
        v.setInt(id, "setBackgroundResource", on ? R.drawable.w_chip_on : Ink.ice(c) ? R.drawable.w_chip_f : R.drawable.w_chip);
    }
    /** The three buttons, and the choices under whichever one is open. */
    private static void filters(Context c, RemoteViews v, boolean show) {
        SharedPreferences p = Data.prefs(c); int brand = at(p, "w_brand", -1, Core.BRANDS.length), store = at(p, "w_store", -1, Core.KEYS.length), sort = at(p, "w_sort", 0, Core.SORTS.length), open = show ? p.getInt("w_open", 0) : 0;
        v.setViewVisibility(R.id.bar, show ? View.VISIBLE : View.GONE);
        chip(c, v, R.id.f_brand, brand < 0 ? "Brand" : Core.BRANDS[brand], brand >= 0);
        chip(c, v, R.id.f_store, store < 0 ? "Store" : Core.NAMES[store].replace(" Minutes", ""), store >= 0);
        chip(c, v, R.id.f_sort, new String[]{"Sort", "Cheapest", "Priciest", "Name"}[sort], sort > 0);
        boolean good = p.getBoolean("w_good", false);
        v.setInt(R.id.f_good, "setBackgroundResource", good ? R.drawable.w_chip_on : Ink.ice(c) ? R.drawable.w_chip_f : R.drawable.w_chip); v.setImageViewResource(R.id.f_good, good ? R.drawable.w_star_on : R.drawable.w_star);
        v.setOnClickPendingIntent(R.id.f_brand, tap(c, "open", 1)); v.setOnClickPendingIntent(R.id.f_store, tap(c, "open", 2)); v.setOnClickPendingIntent(R.id.f_sort, tap(c, "open", 3)); v.setOnClickPendingIntent(R.id.f_good, tap(c, "good", 0));
        v.removeAllViews(R.id.menu); v.setViewVisibility(R.id.menu, open > 0 ? View.VISIBLE : View.GONE);
        if (open < 1 || open > 3) return;
        String k = new String[]{"brand", "store", "sort"}[open - 1]; String[] names = open == 1 ? Core.BRANDS : open == 2 ? Core.NAMES : Core.SORTS;
        int first = open == 3 ? 0 : -1, now = open == 1 ? brand : open == 2 ? store : sort; RemoteViews line = null;
        for (int i = first, n = 0; i < names.length; i++, n++) {
            if (n % 2 == 0) { if (line != null) v.addView(R.id.menu, line); line = new RemoteViews(c.getPackageName(), R.layout.widget_menu); }
            RemoteViews o = new RemoteViews(c.getPackageName(), R.layout.widget_chip);
            chip(c, o, R.id.chip, i < 0 ? (open == 1 ? "All brands" : "All stores") : names[i], i == now); o.setOnClickPendingIntent(R.id.chip, tap(c, k, i)); line.addView(R.id.line, o);
        }
        if (line != null) v.addView(R.id.menu, line);
    }
    private static RemoteViews view(Context c, int count, int id, Bundle o) {
        int h = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0); boolean small = h > 0 && h < 130;
        long last = Data.prefs(c).getLong("last", 0);
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget);
        String sub = sub(c);
        v.setContentDescription(R.id.title, count + " cars in stock. " + sub);
        String none = last == 0 ? "Cars in stock show up here" : "No cars match these filters";
        v.setImageViewBitmap(R.id.none, Ink.label(c, none, false, 14, Ink.MUTE)); v.setContentDescription(R.id.none, none);
        v.setOnClickPendingIntent(R.id.head, PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE));
        v.setOnClickPendingIntent(R.id.check, PendingIntent.getBroadcast(c, 0, new Intent(c, Widget.class).setAction("check"), PendingIntent.FLAG_IMMUTABLE));
        boolean ice = Ink.ice(c); Bitmap pane = ice ? Ink.pane(c, Math.max(120, o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 344)), h > 0 ? h : 400) : null;
        ice = pane != null;
        v.setViewVisibility(R.id.frost, ice ? View.VISIBLE : View.GONE); if (ice) v.setImageViewBitmap(R.id.frost, pane);
        v.setInt(R.id.body, "setBackgroundResource", ice ? 0 : R.drawable.w_bg);
        v.setImageViewBitmap(R.id.title, Ink.head(c, count, sub, ice));
        filters(c, v, h == 0 || h >= 230);
        v.setRemoteAdapter(R.id.grid, new Intent(c, WidgetCars.class).putExtra("id", id).setData(android.net.Uri.parse("garage://widget/" + id)));
        v.setViewVisibility(R.id.grid, small || count == 0 ? View.GONE : View.VISIBLE);
        v.setViewVisibility(R.id.none, !small && count == 0 ? View.VISIBLE : View.GONE);
        // each car fills in its own store and link, so this one has to stay changeable
        v.setPendingIntentTemplate(R.id.grid, PendingIntent.getActivity(c, 1, new Intent(c, OpenActivity.class), PendingIntent.FLAG_UPDATE_CURRENT));
        return v;
    }
    static RemoteViews car(Context c, JSONObject it, float width) {
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_car);
        String name = it.optString("brand") + " " + Core.tidy(it.optString("brand"), it.optString("name")); int s = it.optInt("s");
        v.setImageViewBitmap(R.id.car, Ink.card(c, it, width, Ink.ice(c)));
        v.setContentDescription(R.id.car, name + ", " + (it.isNull("price") ? "" : it.optInt("price") + " rupees, ") + it.optString("where"));
        v.setOnClickFillInIntent(R.id.car, new Intent().putExtra("store", s).putExtra("url", Core.link(s, it)).putExtra("name", name));
        return v;
    }
    static boolean pin(Context c) {
        try {
            AppWidgetManager m = AppWidgetManager.getInstance(c); Class<?> k = AppWidgetManager.class;
            if (!(Boolean) k.getMethod("isRequestPinAppWidgetSupported").invoke(m)) return false;
            return (Boolean) k.getMethod("requestPinAppWidget", ComponentName.class, Bundle.class, PendingIntent.class).invoke(m, new ComponentName(c, Widget.class), null, null);
        } catch (Exception e) { return false; }
    }
}
