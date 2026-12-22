package in.diecast.watch;
import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.util.Base64;
import java.io.*;
import java.net.*;
import java.security.MessageDigest;
import java.security.Signature;
import java.security.cert.CertificateFactory;
import org.json.*;

/**
 * Updates from the project's GitHub repo. Nothing is used unless update.json is signed with the same
 * key as this app, and every file matches the SHA-256 listed in it.
 */
final class Update {
    static final String BASE = "https://raw.githubusercontent.com/pradzyyy/diecast-watch/main/release/";
    static final int BUNDLED = 12;          // level of the files shipped inside this app
    static final String[] FILES = {"extract.js", "rules.json", "ui.html"};

    static int code(Context c) { try { return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionCode; } catch (Exception e) { return 0; } }
    static String version(Context c) { try { return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName + (level(c) > BUNDLED ? "." + level(c) : ""); } catch (Exception e) { return ""; } }
    static int level(Context c) { int l = Data.prefs(c).getInt("level", 0); return l > BUNDLED && new File(dir(c, l), "ui.html").exists() ? l : BUNDLED; }
    private static File dir(Context c, int l) { return new File(c.getFilesDir(), "live" + l); }
    private static File apk(Context c) { return new File(c.getFilesDir(), "update.apk"); }
    static boolean ready(Context c) { return Data.prefs(c).getInt("apk", 0) > code(c) && apk(c).exists(); }

    static String asset(Context c, String name) {
        int l = level(c);
        if (l > BUNDLED) try { return Data.text(new FileInputStream(new File(dir(c, l), name))); } catch (IOException e) { }
        try { return Data.text(c.getAssets().open(name)); } catch (IOException e) { return ""; }
    }
    static void load(Context c) {
        try { Core.use(new JSONObject(asset(c, "rules.json"))); }
        catch (JSONException bad) {
            Data.prefs(c).edit().remove("level").apply();
            try { Core.use(new JSONObject(asset(c, "rules.json"))); } catch (JSONException e) { throw new IllegalStateException(e); }
        }
    }
    static synchronized String check(Context c, boolean now) {
        SharedPreferences p = Data.prefs(c);
        if (!now && System.currentTimeMillis() - p.getLong("updated", 0) < 50 * 60000L) return "";
        try {
            byte[] list = get(BASE + "update.json", 200000);
            Signature s = Signature.getInstance("SHA256withRSA");
            byte[] cert = c.getPackageManager().getPackageInfo(c.getPackageName(), PackageManager.GET_SIGNATURES).signatures[0].toByteArray();
            s.initVerify(CertificateFactory.getInstance("X.509").generateCertificate(new ByteArrayInputStream(cert)));
            s.update(list);
            if (!s.verify(Base64.decode(get(BASE + "update.json.sig", 5000), 0))) return "That update isn't signed by Garage, so it was ignored";
            JSONObject u = new JSONObject(new String(list, "UTF-8"));
            p.edit().putLong("updated", System.currentTimeMillis()).apply();
            boolean fresh = false;
            int l = u.getInt("level"), old = level(c);
            if (l > old && code(c) >= u.getInt("needs")) {
                File d = dir(c, l); d.mkdirs();
                for (String f : FILES) save(new File(d, f), get(BASE + f, 3000000), u.getJSONObject("files").getString(f));
                p.edit().putInt("level", l).commit(); load(c); fresh = true;
                if (old > BUNDLED) { for (String f : FILES) new File(dir(c, old), f).delete(); dir(c, old).delete(); }
                c.sendBroadcast(new Intent(Data.CHANGED).setPackage(c.getPackageName()).putExtra("screen", true));
            }
            int a = u.getInt("app");
            if (a > code(c) && !ready(c)) {
                save(apk(c), get(BASE + "Garage.apk", 30000000), u.getString("apk"));
                p.edit().putInt("apk", a).commit();
                ((NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE)).notify(98, Data.note(c, "cars").setSmallIcon(R.drawable.st).setAutoCancel(true)
                    .setContentTitle("Update ready").setContentText("Tap to install. Your logins and settings stay.")
                    .setContentIntent(PendingIntent.getActivity(c, 98, new Intent(c, MainActivity.class).setAction("install"), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE)).build());
                return "Update ready to install";
            }
            return ready(c) ? "Update ready to install" : fresh ? "Updated just now" : "You're up to date";
        } catch (Exception e) { android.util.Log.w("diecast", "update", e); return "Couldn't check for updates"; }
    }
    static void install(Context c) {
        if (!ready(c)) return;
        try {
            PackageInstaller in = c.getPackageManager().getPackageInstaller();
            int id = in.createSession(new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL));
            PackageInstaller.Session s = in.openSession(id);
            OutputStream o = s.openWrite("app", 0, apk(c).length());
            Data.copy(new FileInputStream(apk(c)), o); s.fsync(o); o.close();
            s.commit(PendingIntent.getBroadcast(c, id, new Intent(c, Installed.class), PendingIntent.FLAG_UPDATE_CURRENT).getIntentSender());
            s.close();
        } catch (Exception e) { android.util.Log.e("diecast", "install", e); }
    }
    private static byte[] get(String url, int max) throws IOException {
        HttpURLConnection h = (HttpURLConnection) new URL(url + "?t=" + System.currentTimeMillis() / 60000).openConnection();
        h.setConnectTimeout(15000); h.setReadTimeout(30000);
        try {
            if (h.getResponseCode() != 200) throw new IOException("HTTP " + h.getResponseCode());
            InputStream in = h.getInputStream(); ByteArrayOutputStream b = new ByteArrayOutputStream(); byte[] buf = new byte[16384]; int n;
            while ((n = in.read(buf)) > 0) { b.write(buf, 0, n); if (b.size() > max) throw new IOException("too big"); }
            return b.toByteArray();
        } finally { h.disconnect(); }
    }
    private static void save(File f, byte[] data, String sha) throws Exception {
        StringBuilder h = new StringBuilder();
        for (byte x : MessageDigest.getInstance("SHA-256").digest(data)) h.append(String.format("%02x", x));
        if (!h.toString().equals(sha)) throw new IOException("wrong file: " + f.getName());
        FileOutputStream o = new FileOutputStream(f); try { o.write(data); } finally { o.close(); }
    }
}
