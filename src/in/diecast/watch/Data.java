package in.diecast.watch;
import android.app.*;
import android.content.*;
import android.graphics.*;
import java.io.*;
import java.net.*;
import org.json.*;

final class Data {
    static final String CHANGED = "in.diecast.watch.CHANGED";
    static SharedPreferences prefs(Context c) { return c.getSharedPreferences("settings", 0); }
    static boolean on(Context c) { return prefs(c).getBoolean("on", true); }
    static int minutes(Context c) { return prefs(c).getInt("minutes", 15); }
    static String fav(Context c) { return prefs(c).getString("fav", ""); }
    static String area(Context c) { return prefs(c).getString("area", ""); }

    static synchronized JSONObject state(Context c) {
        try { return new JSONObject(text(new FileInputStream(new File(c.getFilesDir(), "state.json")))); }
        catch (Exception e) { return new JSONObject(); }
    }
    static synchronized void save(Context c, JSONObject s) {
        try {
            File t = new File(c.getFilesDir(), "state.tmp");
            FileOutputStream o = new FileOutputStream(t);
            o.write(s.toString().getBytes("UTF-8")); o.close();
            t.renameTo(new File(c.getFilesDir(), "state.json"));
        } catch (IOException e) { android.util.Log.e("diecast", "save", e); }
        c.sendBroadcast(new Intent(CHANGED).setPackage(c.getPackageName()));
    }
    /** The last few things the watcher did, shown in Settings. */
    static synchronized void log(Context c, String t) {
        String all = new java.text.SimpleDateFormat("d MMM, HH:mm", java.util.Locale.ENGLISH).format(new java.util.Date()) + "  " + t + "\n" + prefs(c).getString("log", "");
        String[] l = all.split("\n"); StringBuilder b = new StringBuilder(); for (int i = 0; i < Math.min(60, l.length); i++) b.append(l[i]).append("\n");
        prefs(c).edit().putString("log", b.toString()).apply();
    }
    static String text(InputStream in) throws IOException {
        ByteArrayOutputStream b = new ByteArrayOutputStream(); copy(in, b); return b.toString("UTF-8");
    }
    static void copy(InputStream in, OutputStream out) throws IOException {
        try { byte[] buf = new byte[16384]; int n; while ((n = in.read(buf)) > 0) out.write(buf, 0, n); } finally { in.close(); }
    }
    /** Product photo, kept on the phone after the first download. */
    static Bitmap photo(Context c, String url) {
        if (url == null || !url.startsWith("https://")) return null;
        File f = new File(c.getCacheDir(), "p" + Integer.toHexString(url.hashCode()) + url.length());
        try {
            if (!f.exists()) {
                HttpURLConnection h = (HttpURLConnection) new URL(url).openConnection();
                h.setConnectTimeout(15000); h.setReadTimeout(15000);
                File t = File.createTempFile("photo", null, c.getCacheDir());
                FileOutputStream o = new FileOutputStream(t);
                try { copy(h.getInputStream(), o); } finally { o.close(); h.disconnect(); }
                t.renameTo(f);
            }
            BitmapFactory.Options p = new BitmapFactory.Options();
            p.inJustDecodeBounds = true; BitmapFactory.decodeFile(f.getPath(), p);
            p.inSampleSize = 1;
            while (Math.max(p.outWidth, p.outHeight) / p.inSampleSize > 700) p.inSampleSize *= 2;
            p.inJustDecodeBounds = false;
            Bitmap b = BitmapFactory.decodeFile(f.getPath(), p);
            if (b == null) { android.util.Log.w("diecast", "not a picture: " + url); f.delete(); }
            return b;
        } catch (Exception e) { android.util.Log.w("diecast", "photo", e); return null; }
    }
    // Android 8+ calls that are newer than the SDK this is compiled with.
    static void channels(Context c) {
        try {
            Class<?> k = Class.forName("android.app.NotificationChannel");
            java.lang.reflect.Constructor<?> make = k.getConstructor(String.class, CharSequence.class, int.class);
            NotificationManager m = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
            java.lang.reflect.Method add = NotificationManager.class.getMethod("createNotificationChannel", k);
            add.invoke(m, make.newInstance("cars", "New cars", 4));
            add.invoke(m, make.newInstance("watch", "Watching status", 2));
        } catch (Exception e) { android.util.Log.e("diecast", "channels", e); }
    }
    static Notification.Builder note(Context c, String channel) {
        try { return Notification.Builder.class.getConstructor(Context.class, String.class).newInstance(c, channel); }
        catch (Exception e) { return new Notification.Builder(c); }
    }
    /** Second safety net: Android itself wakes this every 15 minutes, also after a restart. */
    static void safetyNet(Context c) {
        android.app.job.JobScheduler j = (android.app.job.JobScheduler) c.getSystemService(Context.JOB_SCHEDULER_SERVICE);
        if (!on(c)) { j.cancel(7); return; }                 // only checks when asked, so nothing may wake the phone
        j.schedule(new android.app.job.JobInfo.Builder(7, new ComponentName(c, Revive.class)).setPeriodic(15 * 60000L).setPersisted(true).build());
    }
    static boolean startWatch(Context c, String action) { return startWatch(c, action, -1); }
    static boolean startWatch(Context c, String action, int store) {
        Intent i = new Intent(c, WatchService.class).setAction(action).putExtra("store", store);
        try { Context.class.getMethod("startForegroundService", Intent.class).invoke(c, i); return true; }
        catch (Exception e) { android.util.Log.e("diecast", "start", e); log(c, "Android didn't let a check start"); return false; }
    }
}
