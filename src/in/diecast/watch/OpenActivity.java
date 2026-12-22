package in.diecast.watch;
import android.app.Activity;
import android.content.*;
import android.net.Uri;
import android.os.Bundle;
import android.widget.Toast;

/** Opens a car in the store's own app. The website is used only when that app isn't on the phone. */
public class OpenActivity extends Activity {
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Update.load(this);
        int s = getIntent().getIntExtra("store", 0); String url = getIntent().getStringExtra("url"), name = getIntent().getStringExtra("name");
        if (url != null && url.startsWith("https://") && !inApp(s, url, name)) go(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        finish();
    }
    private boolean inApp(int s, String url, String name) {
        for (String app : Core.apps(s)) {
            Intent home = getPackageManager().getLaunchIntentForPackage(app);
            if (home == null) continue;
            if (go(new Intent(Intent.ACTION_VIEW, Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE).setPackage(app))) return true;
            if (go(new Intent(Intent.ACTION_VIEW, Uri.parse(Core.find(s, name))).addCategory(Intent.CATEGORY_BROWSABLE).setPackage(app))) return true;
            ((ClipboardManager) getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("car", name));
            if (go(home)) { Toast.makeText(getApplicationContext(), "Car name copied. Paste it in the search box.", Toast.LENGTH_LONG).show(); return true; }
        }
        return false;
    }
    private boolean go(Intent i) { try { startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return true; } catch (RuntimeException e) { return false; } }
}
