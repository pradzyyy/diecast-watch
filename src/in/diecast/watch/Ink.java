package in.diecast.watch;
import android.content.Context;
import android.graphics.*;
import java.io.*;
import org.json.JSONObject;

/** Draws the widget's text and car tiles, because home screen widgets can't use an app's own fonts. */
final class Ink {
    static final int PAPER = 0xFFF5F3EE, DARK = 0xFF121315, TILE = 0xFF1D1F22, MUTE = 0xFF94979C, HOT = 0xFFFF5A3C;
    static final int CARD = 190, COLUMN = 88, GAP = 10;      // dp
    private static Typeface wide, text;
    private static synchronized Typeface face(Context c, boolean w) {
        if (wide == null) { wide = Typeface.createFromAsset(c.getAssets(), "fonts/wide.ttf"); text = Typeface.createFromAsset(c.getAssets(), "fonts/text.ttf"); }
        return w ? wide : text;
    }
    private static Paint pen(Context c, boolean w, float dp, int color, float spacing) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        p.setTypeface(face(c, w)); p.setTextSize(dp * d(c)); p.setColor(color); p.setLetterSpacing(spacing);
        return p;
    }
    private static float d(Context c) { return c.getResources().getDisplayMetrics().density; }
    private static Bitmap sheet(Context c, float w, float h) {
        Bitmap b = Bitmap.createBitmap(Math.max(1, (int) Math.ceil(w)), Math.max(1, (int) Math.ceil(h)), Bitmap.Config.ARGB_8888);
        b.setDensity(c.getResources().getDisplayMetrics().densityDpi);
        return b;
    }
    static Bitmap label(Context c, String s, boolean w, float dp, int color) {
        Paint p = pen(c, w, dp, color, w ? -.01f : 0); Bitmap b = sheet(c, p.measureText(s) + 2, dp * 1.5f * d(c));
        new Canvas(b).drawText(s, 1, dp * 1.1f * d(c), p);
        return b;
    }
    static Bitmap head(Context c, int count, String sub, boolean ice) {
        float d = d(c); Paint big = pen(c, true, 38, PAPER, -.045f), one = pen(c, true, 13.5f, PAPER, -.01f), two = pen(c, false, 13, ice ? 0xD6FFFFFF : MUTE, 0);
        String n = String.valueOf(count), t = count == 1 ? "car in stock" : "cars in stock"; float x = big.measureText(n) + 10 * d;
        Bitmap b = sheet(c, x + Math.max(one.measureText(t), two.measureText(sub)) + 2, 48 * d); Canvas k = new Canvas(b);
        k.drawText(n, 0, 38 * d, big); k.drawText(t, x, 21 * d, one); k.drawText(sub, x, 38 * d, two);
        return b;
    }
    /** How wide one car is, in dp, for a widget this wide. Matches the grid's own column maths. */
    static float cell(int widget) {
        float in = Math.max(120, widget) - 32; int n = Math.max(1, (int) ((in + GAP) / (COLUMN + GAP)));
        return (in - GAP * (n - 1)) / n;
    }
    static Bitmap card(Context c, JSONObject it, float width, boolean ice) {
        float d = d(c), w = width * d; Bitmap b = sheet(c, w, CARD * d); Canvas k = new Canvas(b);
        Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG); fill.setColor(ice ? 0x1EFFFFFF : TILE);
        k.drawRoundRect(new RectF(0, 0, w, 112 * d), 18 * d, 18 * d, fill);
        photo(c, k, Core.str(it, "img"), w / 2, 56 * d, w - 18 * d, 96 * d);
        if (it.optBoolean("alerted") && System.currentTimeMillis() - it.optLong("since") < 86400000L) {
            Paint p = pen(c, true, 10.5f, DARK, 0); float t = p.measureText("New"); fill.setColor(HOT);
            k.drawRoundRect(new RectF(8 * d, 8 * d, 8 * d + t + 12 * d, 25 * d), 9 * d, 9 * d, fill); k.drawText("New", 14 * d, 20.3f * d, p);
        }
        String name = Core.tidy(it.optString("brand"), it.optString("name")); float room = w - 3 * d, size = 13.5f, y = 130 * d;
        for (String part : name.split(" ")) while (size > 9.5f && pen(c, true, size, PAPER, -.015f).measureText(part) > room) size -= .25f;
        Paint p = pen(c, true, size, PAPER, -.015f); String line = "", rest = name;
        for (int n = 0; n < 2 && !rest.isEmpty(); n++) {
            String[] parts = rest.split(" "); line = parts[0]; int i = 1;
            while (i < parts.length && p.measureText(line + " " + parts[i]) <= room) line += " " + parts[i++];
            rest = rest.length() > line.length() ? rest.substring(line.length()).trim() : "";
            if (n == 1 && !rest.isEmpty()) { while (line.length() > 1 && p.measureText(line + "\u2026") > room) line = line.substring(0, line.length() - 1).trim(); line += "\u2026"; }
            k.drawText(line, d, y, p); y += 16 * d;
        }
        y += 2 * d;
        if (!it.isNull("price")) { k.drawText("\u20b9" + String.format(java.util.Locale.US, "%,d", Math.round(it.optDouble("price"))), d, y, pen(c, true, 13, PAPER, -.01f)); y += 15.5f * d; }
        k.drawText(it.optString("where"), d, y, pen(c, false, 12, ice ? 0xD6FFFFFF : MUTE, 0));
        return b;
    }
    // ---- frost: a blurred copy of the wallpaper, kept at a quarter of the screen's size
    static final int SMALL = 4;
    static File wall(Context c) { return new File(c.getFilesDir(), "wall.png"); }
    static boolean ice(Context c) { return Data.prefs(c).getBoolean("w_frost", false) && wall(c).exists(); }
    static Point screen(Context c) { Point p = new Point(); ((android.view.WindowManager) c.getSystemService(Context.WINDOW_SERVICE)).getDefaultDisplay().getRealSize(p); if (p.x > p.y) p.set(p.y, p.x); return p; }
    /** Blurs a screenshot the way the widget needs it. */
    static Bitmap blurred(Context c, Bitmap shot) {
        int w = screen(c).x / SMALL, h = Math.max(1, Math.round(shot.getHeight() * w / (float) shot.getWidth()));
        Bitmap b = shot;
        while (b.getWidth() > w * 2) b = Bitmap.createScaledBitmap(b, b.getWidth() / 2, Math.max(1, b.getHeight() / 2), true);   // in halves, so no detail flickers through
        b = Bitmap.createScaledBitmap(b, w, h, true).copy(Bitmap.Config.ARGB_8888, true);
        int[] p = new int[w * h]; b.getPixels(p, 0, w, 0, 0, w, h);
        Frost.blur(p, w, h, Math.max(4, Math.round(14 * d(c) / SMALL)));
        b.setPixels(p, 0, w, 0, 0, w, h);
        return b;
    }
    /** The pane itself. x, y, w and h are where the widget sits, in screen pixels; size shrinks the result. */
    static Bitmap pane(Context c, Bitmap wall, float x, float y, float w, float h, float size) {
        int ow = Math.max(8, Math.round(w * size)), oh = Math.max(8, Math.round(h * size));
        float bw = Math.min(wall.getWidth(), w / SMALL), bh = Math.min(wall.getHeight(), h / SMALL), l = Math.max(0, Math.min(wall.getWidth() - bw, x / SMALL)), t = Math.max(0, Math.min(wall.getHeight() - bh, y / SMALL));
        Bitmap b = Bitmap.createBitmap(ow, oh, Bitmap.Config.ARGB_8888); Canvas k = new Canvas(b);
        k.drawBitmap(wall, new Rect(Math.round(l), Math.round(t), Math.round(l + bw), Math.round(t + bh)), new RectF(0, 0, ow, oh), new Paint(Paint.FILTER_BITMAP_FLAG));
        int[] p = new int[ow * oh]; b.getPixels(p, 0, ow, 0, 0, ow, oh); Frost.finish(p, ow, oh); b.setPixels(p, 0, ow, 0, 0, ow, oh);
        Bitmap out = Bitmap.createBitmap(ow, oh, Bitmap.Config.ARGB_8888); k = new Canvas(out);
        float r = 30 * d(c) * size, s = Math.max(1, 1.1f * d(c) * size); Paint q = new Paint(Paint.ANTI_ALIAS_FLAG);
        q.setShader(new BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)); k.drawRoundRect(new RectF(0, 0, ow, oh), r, r, q);
        q.setStyle(Paint.Style.STROKE); q.setStrokeWidth(s); q.setShader(new LinearGradient(0, 0, 0, oh, 0x80FFFFFF, 0x1AFFFFFF, Shader.TileMode.CLAMP));
        k.drawRoundRect(new RectF(s / 2, s / 2, ow - s / 2, oh - s / 2), r, r, q);
        return out;
    }
    static Bitmap pane(Context c, int wdp, int hdp) {
        Bitmap wall = BitmapFactory.decodeFile(wall(c).getPath());
        if (wall == null) return null;
        android.content.SharedPreferences p = Data.prefs(c); float d = d(c);
        return pane(c, wall, p.getFloat("frost_x", 0), p.getFloat("frost_y", 0), wdp * d, hdp * d, .5f);
    }
    private static void photo(Context c, Canvas k, String url, float x, float y, float w, float h) {
        Bitmap b = Data.photo(c, url);
        if (b == null) return;
        float f = Math.min(1, 300f / Math.max(b.getWidth(), b.getHeight()));
        int pw = Math.max(1, Math.round(b.getWidth() * f)), ph = Math.max(1, Math.round(b.getHeight() * f));
        Bitmap s = Bitmap.createBitmap(pw, ph, Bitmap.Config.ARGB_8888); new Canvas(s).drawBitmap(b, null, new Rect(0, 0, pw, ph), new Paint(Paint.FILTER_BITMAP_FLAG));
        int[] px = new int[pw * ph]; s.getPixels(px, 0, pw, 0, 0, pw, ph);
        int[] r = Cutout.clear(px, pw, ph);
        if (r == null) {                                       // a scene fills the whole tile instead
            float d = d(c), tw = w + 18 * d, th = h + 16 * d, z = Math.max(tw / b.getWidth(), th / b.getHeight());
            BitmapShader fill = new BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP); Matrix m = new Matrix(); m.setScale(z, z);
            m.postTranslate(x - b.getWidth() * z / 2, y - b.getHeight() * z / 2); fill.setLocalMatrix(m);
            Paint p = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG); p.setShader(fill);
            k.drawRoundRect(new RectF(x - tw / 2, y - th / 2, x + tw / 2, y + th / 2), 18 * d, 18 * d, p); return;
        }
        s.setPixels(px, 0, pw, 0, 0, pw, ph);
        float z = Math.min(w / (r[2] - r[0]), h / (r[3] - r[1])), zw = (r[2] - r[0]) * z / 2, zh = (r[3] - r[1]) * z / 2;
        k.drawBitmap(s, new Rect(r[0], r[1], r[2], r[3]), new RectF(x - zw, y - zh, x + zw, y + zh), new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG));
    }
}
