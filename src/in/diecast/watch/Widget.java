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

/** Home screen widget: the newest cars in stock, as many as fit. */
public class Widget extends AppWidgetProvider {
    @Override public void onReceive(final Context c, Intent i) {
        if ("check".equals(i.getAction())) { Data.startWatch(c, "once"); return; }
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
            Update.load(c);
            SharedPreferences p = Data.prefs(c); boolean[] use = new boolean[Core.KEYS.length];
            for (int s = 0; s < use.length; s++) use[s] = p.getBoolean("use_" + Core.KEYS[s], true);
            List<JSONObject> cars = Core.latest(Data.state(c), use, p.getBoolean("good_alerts", false), Data.fav(c));
            for (int id : ids) m.updateAppWidget(id, view(c, cars, m.getAppWidgetOptions(id)));
        } catch (Exception e) { android.util.Log.e("diecast", "widget", e); }
    }
    private static RemoteViews view(Context c, List<JSONObject> cars, Bundle o) {
        int w = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0), h = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0);
        if (w <= 0) w = 250; if (h <= 0) h = 180;
        int cols = Math.max(1, Math.min(4, (w - 20) / 100)), rows = h < 130 ? 0 : Math.max(1, Math.min(3, (h - 60) / 125));
        long last = Data.prefs(c).getLong("last", 0), now = System.currentTimeMillis();
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget);
        v.setTextViewText(R.id.title, cars.isEmpty() ? "Garage" : cars.size() + " in stock");
        v.setTextViewText(R.id.sub, !Data.on(c) ? "Paused" : last == 0 ? "No checks yet" : "Checked " + android.text.format.DateFormat.getTimeFormat(c).format(new Date(last)));
        v.setOnClickPendingIntent(R.id.head, PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE));
        v.setOnClickPendingIntent(R.id.check, PendingIntent.getBroadcast(c, 0, new Intent(c, Widget.class).setAction("check"), PendingIntent.FLAG_IMMUTABLE));
        v.removeAllViews(R.id.rows);
        v.setViewVisibility(R.id.rows, rows == 0 ? View.GONE : View.VISIBLE);
        for (int r = 0; r < rows && (r == 0 || r * cols < cars.size()); r++) {
            RemoteViews row = new RemoteViews(c.getPackageName(), R.layout.widget_row);
            for (int k = 0; k < cols; k++) {
                int n = r * cols + k;
                row.addView(R.id.row, n < cars.size() ? car(c, cars.get(n), n, now) : new RemoteViews(c.getPackageName(), R.layout.widget_gap));
            }
            v.addView(R.id.rows, row);
        }
        return v;
    }
    private static RemoteViews car(Context c, JSONObject it, int n, long now) {
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_car);
        String name = Core.tidy(it.optString("brand"), it.optString("name")); int s = it.optInt("s");
        Bitmap b = photo(c, Core.str(it, "img"));
        if (b != null) v.setImageViewBitmap(R.id.pic, b);
        v.setTextViewText(R.id.name, name);
        v.setTextViewText(R.id.price, it.isNull("price") ? Core.NAMES[s] : "\u20b9" + Math.round(it.optDouble("price")));
        v.setViewVisibility(R.id.fresh, it.optBoolean("alerted") && now - it.optLong("since") < 86400000L ? View.VISIBLE : View.GONE);
        v.setContentDescription(R.id.car, it.optString("brand") + " " + name + ", " + Core.NAMES[s]);
        v.setOnClickPendingIntent(R.id.car, PendingIntent.getActivity(c, 1000 + n, new Intent(c, OpenActivity.class).putExtra("store", s).putExtra("url", Core.link(s, it))
            .putExtra("name", it.optString("brand") + " " + name), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        return v;
    }
    /** Small copy of the photo, tinted so its white background melts into the tile. */
    private static Bitmap photo(Context c, String url) {
        Bitmap b = Data.photo(c, url);
        if (b == null) return null;
        float f = Math.min(1, 260f / Math.max(b.getWidth(), b.getHeight()));
        int w = Math.max(1, Math.round(b.getWidth() * f)), h = Math.max(1, Math.round(b.getHeight() * f)), well = c.getResources().getColor(R.color.well);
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
