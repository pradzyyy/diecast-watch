package in.diecast.watch;
import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.*;
import android.view.*;
import android.webkit.*;
import android.widget.*;

/** The store's own website, so the person can set their area and log in there. */
public class StoreActivity extends Activity {
    private WebView web; private boolean desktop; private String home;
    private GeolocationPermissions.Callback geo; private String origin;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        final int s = getIntent().getIntExtra("store", 0);
        home = Core.home(s);
        LinearLayout all = new LinearLayout(this); all.setOrientation(LinearLayout.VERTICAL);
        LinearLayout bar = new LinearLayout(this); bar.setGravity(Gravity.CENTER_VERTICAL); bar.setBackgroundColor(MainActivity.BLUE);
        int p = MainActivity.dp(this, 16); bar.setPadding(p, p / 2, p / 2, p / 2);
        TextView t = new TextView(this); t.setTextColor(-1); t.setTextSize(15);
        t.setText(s == 2 ? "Set your delivery area and log in, then tap Done" : "Set your delivery area, then tap Done");
        bar.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        final Button view = new Button(this, null, android.R.attr.borderlessButtonStyle); view.setTextColor(-1); view.setAllCaps(false); view.setText("Desktop"); bar.addView(view);
        Button done = new Button(this, null, android.R.attr.borderlessButtonStyle); done.setTextColor(-1); done.setAllCaps(false); done.setText("Done"); bar.addView(done);
        all.addView(bar);
        final FrameLayout box = new FrameLayout(this); all.addView(box, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(all); all.setFitsSystemWindows(true); all.setBackgroundColor(MainActivity.BLUE);
        make(box);
        view.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { desktop = !desktop; view.setText(desktop ? "Mobile" : "Desktop"); box.removeAllViews(); web.destroy(); make(box); } });
        done.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
            CookieManager.getInstance().flush();
            Data.startWatch(StoreActivity.this, "store", s); finish();
        } });
    }
    private void make(FrameLayout box) {
        web = new WebView(this);
        WatchService.browser(web, desktop); web.getSettings().setGeolocationEnabled(true);
        web.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView v, String url) { return !url.startsWith("https://"); }
            public boolean onRenderProcessGone(WebView v, RenderProcessGoneDetail d) { finish(); return true; }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override public void onGeolocationPermissionsShowPrompt(String o, GeolocationPermissions.Callback c) {
                if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) c.invoke(o, true, false);
                else { geo = c; origin = o; requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION}, 1); }
            }
        });
        box.addView(web, -1, -1);
        web.loadUrl(home);
    }
    @Override public void onRequestPermissionsResult(int c, String[] p, int[] r) {
        if (geo != null) { boolean ok = false; for (int x : r) ok |= x == PackageManager.PERMISSION_GRANTED; geo.invoke(origin, ok, false); geo = null; }
    }
    @Override public void onBackPressed() { if (web.canGoBack()) web.goBack(); else super.onBackPressed(); }
    @Override protected void onPause() { CookieManager.getInstance().flush(); super.onPause(); }
    @Override protected void onDestroy() { web.destroy(); super.onDestroy(); }
}
