package in.diecast.watch;
import android.app.*;
import android.appwidget.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.*;

/** Lets the person show Garage their wallpaper, and where the widget sits on it, so the frost lines up. */
public class FrostActivity extends Activity {
    private Spot spot; private TextView say; private Button save; private float w, h;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        float d = getResources().getDisplayMetrics().density; Point s = Ink.screen(this);
        AppWidgetManager m = AppWidgetManager.getInstance(this); int[] ids = m.getAppWidgetIds(new ComponentName(this, Widget.class));
        Bundle o = ids != null && ids.length > 0 ? m.getAppWidgetOptions(ids[0]) : new Bundle();
        w = Math.min(s.x, Math.max(120, o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 344)) * d); h = Math.min(s.y, Math.max(60, o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 400)) * d);
        LinearLayout all = new LinearLayout(this); all.setOrientation(LinearLayout.VERTICAL); all.setBackgroundColor(Ink.DARK); all.setFitsSystemWindows(true);
        int p = Math.round(20 * d);
        ImageView title = new ImageView(this); title.setImageBitmap(Ink.label(this, "Frost", true, 30, Ink.PAPER)); title.setScaleType(ImageView.ScaleType.FIT_START); title.setPadding(p, p, p, 0); title.setContentDescription("Frost"); all.addView(title, -1, Math.round(66 * d));
        say = new TextView(this); say.setTextColor(0xFFC9CBCE); say.setTextSize(16); say.setPadding(p, p / 4, p, p / 2); all.addView(say);
        say.setText("1. Go to an empty home screen page and take a screenshot.\n2. Come back and choose it here.\n\nGarage blurs it into the glass. The picture stays on your phone.");
        spot = new Spot(this); all.addView(spot, new LinearLayout.LayoutParams(-1, 0, 1));
        LinearLayout row = new LinearLayout(this); row.setPadding(p, p / 2, p, p);
        Button pick = button("Choose screenshot", false); row.addView(pick, new LinearLayout.LayoutParams(0, Math.round(52 * d), 1));
        save = button("Save", true); save.setVisibility(View.GONE); LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Math.round(52 * d), 1); lp.leftMargin = Math.round(10 * d); row.addView(save, lp);
        all.addView(row); setContentView(all);
        pick.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
            try { startActivityForResult(Intent.createChooser(new Intent(Intent.ACTION_GET_CONTENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE), "Choose your screenshot"), 1); } catch (ActivityNotFoundException e) { tell("No photo picker found on this phone"); }
        } });
        save.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { keep(); } });
    }
    private Button button(String t, boolean main) {
        Button b = new Button(this); b.setText(t); b.setAllCaps(false); b.setTextSize(16); b.setStateListAnimator(null); b.setTextColor(main ? Ink.DARK : Ink.PAPER);
        GradientDrawable g = new GradientDrawable(); g.setColor(main ? Ink.PAPER : 0xFF26282B); g.setCornerRadius(100); b.setBackground(g); return b;
    }
    private void tell(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }

    @Override protected void onActivityResult(int code, int result, Intent i) {
        if (result != RESULT_OK || i == null || i.getData() == null) return;
        try {
            BitmapFactory.Options o = new BitmapFactory.Options(); o.inJustDecodeBounds = true;
            InputStream in = getContentResolver().openInputStream(i.getData()); BitmapFactory.decodeStream(in, null, o); in.close();
            o.inSampleSize = 1; while (o.outWidth / (o.inSampleSize * 2) >= 700) o.inSampleSize *= 2; o.inJustDecodeBounds = false;
            in = getContentResolver().openInputStream(i.getData()); Bitmap shot = BitmapFactory.decodeStream(in, null, o); in.close();
            if (shot == null) { tell("That file isn't a picture"); return; }
            if (shot.getWidth() >= shot.getHeight()) { tell("Choose an upright screenshot of your home screen"); return; }
            spot.show(shot); save.setVisibility(View.VISIBLE);
            say.setText("Drag the glass to where your widget sits.");
        } catch (Exception e) { android.util.Log.w("diecast", "screenshot", e); tell("Couldn't open that picture"); }
    }
    private void keep() {
        try {
            FileOutputStream o = new FileOutputStream(Ink.wall(this)); spot.wall.compress(Bitmap.CompressFormat.PNG, 100, o); o.close();
            Data.prefs(this).edit().putFloat("frost_x", spot.x).putFloat("frost_y", spot.y).putBoolean("w_frost", true).commit();
            final Context c = getApplicationContext(); new Thread(new Runnable() { public void run() { Widget.draw(c); } }).start();
            tell("Frost is on"); finish();
        } catch (IOException e) { tell("Couldn't save it. Your phone may be out of space."); }
    }

    /** The screenshot with a live pane of frost that can be dragged. Positions are in real screen pixels. */
    private final class Spot extends View {
        Bitmap shot, wall, pane; float x, y, z, left, gx, gy;
        Spot(Context c) { super(c); }
        void show(Bitmap b) {
            shot = b; wall = Ink.blurred(getContext(), b); SharedPreferences p = Data.prefs(getContext()); Point s = Ink.screen(getContext());
            x = p.getFloat("frost_x", (s.x - w) / 2); y = p.getFloat("frost_y", s.y * .07f); place(x, y);
        }
        void place(float nx, float ny) {
            Point s = Ink.screen(getContext());
            x = Math.max(0, Math.min(s.x - w, nx)); y = Math.max(0, Math.min(s.y - h, ny));
            pane = Ink.pane(getContext(), wall, x, y, w, h, .25f); invalidate();
        }
        @Override protected void onDraw(Canvas k) {
            if (shot == null) return;
            Point s = Ink.screen(getContext()); float tall = shot.getHeight() * s.x / (float) shot.getWidth();
            z = Math.min(getWidth() / (float) s.x, getHeight() / tall); left = (getWidth() - s.x * z) / 2; Paint p = new Paint(Paint.FILTER_BITMAP_FLAG);
            k.drawBitmap(shot, null, new RectF(left, 0, left + s.x * z, tall * z), p);
            k.drawBitmap(pane, null, new RectF(left + x * z, y * z, left + (x + w) * z, (y + h) * z), p);
        }
        @Override public boolean onTouchEvent(MotionEvent e) {
            if (shot == null || z == 0) return false;
            float px = (e.getX() - left) / z, py = e.getY() / z;
            if (e.getAction() == MotionEvent.ACTION_DOWN) { gx = px - x; gy = py - y; if (gx < 0 || gy < 0 || gx > w || gy > h) { gx = w / 2; gy = h / 2; } }
            place(px - gx, py - gy);
            return true;
        }
    }
}
