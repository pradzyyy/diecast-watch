package in.diecast.watch;
import java.util.*;
import org.json.*;

/** Stock comparison. Plain Java so it can be tested off the phone. */
final class Core {
    static final int MISSES = 3;
    static final String[] KEYS = {"blinkit", "zepto", "instamart", "bigbasket", "flipkart"};
    static final String[] NAMES = {"Blinkit", "Zepto", "Instamart", "BigBasket", "Flipkart Minutes"};
    static final String[] BRANDS = {"Hot Wheels", "Majorette", "Matchbox"};
    static volatile JSONObject rules = new JSONObject();
    private static Set<String> noise = new HashSet<String>();
    private static java.util.regex.Pattern real, set, login, noArea;
    static synchronized void use(JSONObject r) throws JSONException {
        java.util.regex.Pattern a = java.util.regex.Pattern.compile(r.getString("real"), 2), b = java.util.regex.Pattern.compile(r.getString("set"), 2),
            c = java.util.regex.Pattern.compile(r.getString("login"), 2), d = java.util.regex.Pattern.compile(r.getString("noarea"), 2);
        if (r.getJSONArray("home").length() < KEYS.length || r.getJSONArray("search").length() < KEYS.length || r.getJSONArray("queries").length() < BRANDS.length) throw new JSONException("short");
        noise = new HashSet<String>(Arrays.asList(r.getString("noise").split(" "))); real = a; set = b; login = c; noArea = d; rules = r;
    }
    static String home(int s) { return rules.optJSONArray("home").optString(s); }
    static String search(int s, int b) {
        String q = rules.optJSONArray("queries").optString(Math.max(0, b));
        return rules.optJSONArray("search").optString(s).replace("{q20}", q.replace("+", "%20")).replace("{q}", q);
    }
    static boolean asksLogin(String page) { return login.matcher(page).find(); }
    /** With no address words saved, a page counts as set up once it stops asking for a location. */
    static boolean areaSet(String page, String words) { return words.trim().isEmpty() ? page.trim().length() > 20 && !noArea.matcher(page).find() : inArea(page, words); }
    static JSONObject child(JSONObject o, String k) throws JSONException {
        JSONObject c = o.optJSONObject(k);
        if (c == null) { c = new JSONObject(); o.put(k, c); }
        return c;
    }
    static String str(JSONObject o, String k) { return o.isNull(k) ? "" : o.optString(k, ""); }

    /** Merges one reading into the store. Returns items worth an alert, each with "kind". */
    static List<JSONObject> update(JSONObject store, JSONArray read, Set<String> brands, long now) throws JSONException {
        JSONObject items = child(store, "items"), ready = child(store, "ready");
        List<JSONObject> alerts = new ArrayList<JSONObject>();
        Map<String, JSONObject> seen = new HashMap<String, JSONObject>();
        for (int i = 0; i < read.length(); i++) {
            JSONObject it = read.getJSONObject(i);
            if (brands.contains(it.getString("brand"))) seen.put(it.getString("id"), it);
        }
        for (JSONObject it : seen.values()) {
            String id = it.getString("id");
            JSONObject old = items.optJSONObject(id);
            boolean in = it.optBoolean("inStock");
            boolean was = old != null && old.optBoolean("inStock"), ever = old != null && old.optBoolean("ever");
            if (!in && old != null) continue;
            JSONObject n = new JSONObject(it.toString());
            if (str(n, "img").isEmpty() && old != null) n.put("img", str(old, "img"));
            n.put("ever", in || ever).put("misses", 0).put("since", was ? old.optLong("since") : now)
                .put("alerted", was ? old.optBoolean("alerted") : in && ready.optBoolean(it.getString("brand")));
            items.put(id, n);
            if (in && !was && ready.optBoolean(it.getString("brand")))
                alerts.add(new JSONObject(n.toString()).put("kind", ever ? "Back in stock" : "New"));
        }
        for (Iterator<String> k = items.keys(); k.hasNext(); ) {
            String id = k.next();
            JSONObject it = items.getJSONObject(id), s = seen.get(id);
            if (!it.optBoolean("inStock") || !brands.contains(it.optString("brand")) || (s != null && s.optBoolean("inStock"))) continue;
            int m = it.optInt("misses") + 1;
            it.put("misses", m);
            if (m >= MISSES) it.put("inStock", false);
        }
        for (String b : brands) ready.put(b, true);
        return alerts;
    }
    /** Same car at different stores gives the same key, though each store words the name its own way. */
    static String key(String brand, String name) {
        String n = name.toLowerCase(Locale.ROOT).replaceAll("['\u2019`]", "").replaceAll("\\b(jj|hk|ht|hx|hy)[a-z]\\w{2}\\b", " ");
        TreeSet<String> words = new TreeSet<String>();
        for (String w : n.split("[^a-z0-9]+")) if (!w.isEmpty() && !noise.contains(w)) words.add(w);
        return brand + "|" + (words.isEmpty() ? n : words.toString());
    }
    /** Real licensed models, premium lines, every Majorette, and anything matching the person's own words. */
    static boolean good(String brand, String name, String favourites) {
        if (!favourites.trim().isEmpty() && inArea(name, favourites)) return true;
        if (set.matcher(name).find()) return false;
        return "Majorette".equals(brand) || real.matcher(name).find();
    }
    static String join(Collection<String> names) {
        List<String> l = new ArrayList<String>(names); StringBuilder b = new StringBuilder();
        for (int i = 0; i < l.size(); i++) b.append(i == 0 ? "" : i == l.size() - 1 ? " and " : ", ").append(l.get(i));
        return b.toString();
    }
    static boolean inArea(String text, String words) {
        text = text.toLowerCase(Locale.ROOT);
        for (String w : words.toLowerCase(Locale.ROOT).split(",")) if (!w.trim().isEmpty() && text.contains(w.trim())) return true;
        return false;
    }
}
