package in.diecast.watch;
import android.content.*;
import android.widget.*;
import java.util.*;
import org.json.*;

/** Feeds the widget's grid one car at a time, so photos load as the person scrolls. */
public class WidgetCars extends RemoteViewsService {
    @Override public RemoteViewsFactory onGetViewFactory(Intent i) { return new Cars(getApplicationContext(), i.getIntExtra("id", 0)); }

    private static final class Cars implements RemoteViewsFactory {
        private final Context c; private volatile List<JSONObject> cars = new ArrayList<JSONObject>();
        private final int id; private volatile float width = 100;
        Cars(Context c, int id) { this.c = c; this.id = id; }
        public void onCreate() { }
        public void onDestroy() { }
        public void onDataSetChanged() { try { width = Ink.cell(android.appwidget.AppWidgetManager.getInstance(c).getAppWidgetOptions(id).getInt(android.appwidget.AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 344)); cars = Widget.cars(c); } catch (JSONException e) { android.util.Log.e("diecast", "widget cars", e); } }
        public int getCount() { return cars.size(); }
        public RemoteViews getViewAt(int n) { List<JSONObject> l = cars; 
            android.os.StrictMode.ThreadPolicy was = android.os.StrictMode.getThreadPolicy();
            android.os.StrictMode.setThreadPolicy(android.os.StrictMode.ThreadPolicy.LAX);   // the launcher's own rules can follow the call here and block downloads
            try { return n < l.size() ? Widget.car(c, l.get(n), width) : getLoadingView(); } finally { android.os.StrictMode.setThreadPolicy(was); }
        }
        public RemoteViews getLoadingView() { RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_car); return v; }
        public int getViewTypeCount() { return 1; }
        public long getItemId(int n) { List<JSONObject> l = cars; return n < l.size() ? Core.key(l.get(n).optString("brand"), l.get(n).optString("name")).hashCode() : n; }
        public boolean hasStableIds() { return true; }
    }
}
