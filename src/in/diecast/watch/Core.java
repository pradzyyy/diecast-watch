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
    /** Runs before a store page starts, so a page nobody is looking at still loads its whole list. */
    static String early() { return rules.optString("early", "1"); }
    /** Goes up when the reader starts seeing more of a store, so cars that were always there aren't announced as new. */
    static int reader() { return rules.optInt("reader", 1); }
    static JSONObject fresh(JSONObject st) throws JSONException { if (st.optInt("reader", 1) != reader()) st.put("ready", new JSONObject()).put("reader", reader()); return st; }
    static String home(int s) { return rules.optJSONArray("home").optString(s); }
    static String search(int s, int b) {
        String q = rules.optJSONArray("queries").optString(Math.max(0, b));
        return rules.optJSONArray("search").optString(s).replace("{q20}", q.replace("+", "%20")).replace("{q}", q);
    }
    private static String fill(String t, String name) {
        try { String q = java.net.URLEncoder.encode(name, "UTF-8"); return t.replace("{q20}", q.replace("+", "%20")).replace("{q}", q); } catch (java.io.UnsupportedEncodingException e) { return t; }
    }
    /** The store's search page for one car. */
    static String find(int s, String name) { return fill(rules.optJSONArray("search").optString(s), name); }
    /** The car's own page where the store has one, otherwise a search for it. */
    static String link(int s, JSONObject it) {
        String u = str(it, "url"), name = it.optString("name"), t = rules.optJSONArray("product") == null ? "" : rules.optJSONArray("product").optString(s);
        if (u.startsWith("https://")) return u;
        if (!t.isEmpty()) return t.replace("{id}", it.optString("id")).replace("{slug}", name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("^-|-$", ""));
        return find(s, it.optString("brand") + " " + tidy(it.optString("brand"), name));
    }
    /** Cars in stock, newest first, one entry per car. Each keeps the cheapest store that has it, as "s". */
    static List<JSONObject> latest(JSONObject state, boolean[] use, boolean goodOnly, String favourites) throws JSONException {
        Map<String, JSONObject> m = new HashMap<String, JSONObject>();
        for (int s = 0; s < KEYS.length; s++) {
            JSONObject items = !use[s] || state.optJSONObject(KEYS[s]) == null ? null : state.getJSONObject(KEYS[s]).optJSONObject("items");
            if (items != null) for (Iterator<String> k = items.keys(); k.hasNext(); ) {
                JSONObject it = items.getJSONObject(k.next()); String b = it.optString("brand"), n = it.optString("name");
                if (!here(it) || (goodOnly && !good(b, n, favourites))) continue;
                JSONObject had = m.get(key(b, n)), offer = new JSONObject().put("s", s).put("id", it.optString("id")).put("name", n).put("url", str(it, "url")).put("price", it.isNull("price") ? JSONObject.NULL : it.opt("price"));
                if (had == null) m.put(key(b, n), had = new JSONObject(it.toString()).put("offers", new JSONArray()));
                else had.put("since", Math.max(had.optLong("since"), it.optLong("since"))).put("alerted", had.optBoolean("alerted") || it.optBoolean("alerted")).put("img", str(had, "img").isEmpty() ? str(it, "img") : str(had, "img"));
                had.getJSONArray("offers").put(offer);
            }
        }
        for (JSONObject c : m.values()) take(c, -1);
        List<JSONObject> l = new ArrayList<JSONObject>(m.values());
        Collections.sort(l, new Comparator<JSONObject>() { public int compare(JSONObject a, JSONObject b) {
            int x = Long.compare(b.optLong("since"), a.optLong("since")); return x != 0 ? x : a.optString("name").compareTo(b.optString("name")); } });
        return l;
    }
    /** Uses the cheapest offer, or the one from a chosen store. False when that store doesn't have it. */
    private static boolean take(JSONObject c, int store) throws JSONException {
        JSONArray o = c.getJSONArray("offers"); JSONObject best = null; Set<Integer> at = new HashSet<Integer>();
        for (int i = 0; i < o.length(); i++) {
            JSONObject x = o.getJSONObject(i); at.add(x.optInt("s"));
            if ((store < 0 || x.optInt("s") == store) && (best == null || x.optDouble("price", 1e9) < best.optDouble("price", 1e9))) best = x;
        }
        if (best == null) return false;
        for (String k : new String[]{"s", "id", "name", "url", "price"}) c.put(k, best.get(k));
        c.put("where", NAMES[best.optInt("s")] + (at.size() > 1 ? " +" + (at.size() - 1) : ""));
        return true;
    }
    static final String[] SORTS = {"Newest", "Lowest price", "Highest price", "Name"};
    /** Filters and sorts what latest() returned. -1 means any brand or any store. */
    static List<JSONObject> pick(List<JSONObject> cars, int brand, int store, final int sort) throws JSONException {
        List<JSONObject> l = new ArrayList<JSONObject>();
        for (JSONObject c : cars) if ((brand < 0 || BRANDS[brand].equals(c.optString("brand"))) && take(c, store)) l.add(c);
        if (sort > 0) Collections.sort(l, new Comparator<JSONObject>() { public int compare(JSONObject a, JSONObject b) {
            if (sort == 3) return tidy(a.optString("brand"), a.optString("name")).compareToIgnoreCase(tidy(b.optString("brand"), b.optString("name")));
            boolean x = a.isNull("price"), y = b.isNull("price");
            if (x || y) return x == y ? 0 : x ? 1 : -1;       // unknown prices last
            return sort == 1 ? Double.compare(a.optDouble("price"), b.optDouble("price")) : Double.compare(b.optDouble("price"), a.optDouble("price")); } });
        return l;
    }
    static List<String> apps(int s) {
        List<String> l = new ArrayList<String>(); JSONArray a = rules.optJSONArray("apps") == null ? null : rules.optJSONArray("apps").optJSONArray(s);
        for (int i = 0; a != null && i < a.length(); i++) l.add(a.optString(i));
        return l;
    }
    /** "Hot Wheels Worldwide Basic Car | HW Click Shift | Toy Car for Kids" becomes "Click Shift". */
    static String tidy(String brand, String name) {
        String n = name.replaceFirst("(?i)^" + brand.replace(" ", " ?"), " ");
        JSONArray a = rules.optJSONArray("tidy");
        for (int i = 0; a != null && i < a.length(); i++) n = n.replaceAll("(?i)" + a.optString(i), " ");
        n = n.replaceAll("\\s*[|]\\s*", ", ").replaceAll("\\s+-\\s+", ", ").replaceAll("\\s+", " ").replaceAll("(\\s*,\\s*)+", ", ").replaceAll("^[ ,&-]+|[ ,&-]+$", "");
        if (n.length() < 3) return name;
        {
            boolean loud = n.equals(n.toUpperCase(Locale.ROOT)) || n.contains(" CAR ");
            StringBuilder b = new StringBuilder();
            for (String w : n.split(" ")) b.append(b.length() == 0 ? "" : " ").append((w.length() > 3 || (loud && w.equals("CAR"))) && w.matches("[A-Z]+") ? w.charAt(0) + w.substring(1).toLowerCase(Locale.ROOT) : w);
            n = b.toString();
        }
        return n;
    }
    static boolean asksLogin(String page) { return login.matcher(page).find(); }
    /** With no address words saved, a page counts as set up once it stops asking for a location. */
    static boolean areaSet(String page, String words) { return words.trim().isEmpty() ? page.trim().length() > 20 && !noArea.matcher(page).find() : inArea(page, words); }
    /** Can be bought right now: hidden as soon as one check doesn't find it, though it takes a few to count as gone (and so as back again). */
    static boolean here(JSONObject it) { return it.optBoolean("inStock") && it.optInt("misses") == 0; }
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
            if (!in && old != null) { old.put("inStock", false).put("misses", MISSES); continue; }   // the store says it's sold out
            JSONObject n = new JSONObject(it.toString());
            if (str(n, "img").isEmpty() && old != null) n.put("img", str(old, "img"));
            n.put("ever", in || ever).put("misses", 0).put("since", was ? old.optLong("since") : now)
                .put("alerted", was ? old.optBoolean("alerted") : in && ready.optBoolean(it.getString("brand")));
            items.put(id, n);
            if (in && !was && ready.optBoolean(it.getString("brand")))
                alerts.add(new JSONObject(n.toString()).put("kind", ever ? "Back in stock" : "New"));
        }
        // Far fewer cars than last time usually means the page only half loaded. It's believed the second time.
        Set<String> thin = new HashSet<String>(); JSONObject low = child(store, "low");
        for (String b : brands) {
            int had = 0, now2 = 0;
            for (Iterator<String> k = items.keys(); k.hasNext(); ) { JSONObject it = items.getJSONObject(k.next()); if (it.optBoolean("inStock") && b.equals(it.optString("brand"))) { had++; if (seen.containsKey(it.optString("id"))) now2++; } }
            if (had >= 8 && now2 * 2 < had && !low.optBoolean(b)) { thin.add(b); low.put(b, true); } else low.put(b, false);
        }
        for (Iterator<String> k = items.keys(); k.hasNext(); ) {
            String id = k.next();
            JSONObject it = items.getJSONObject(id), s = seen.get(id);
            if (thin.contains(it.optString("brand")) || !it.optBoolean("inStock") || !brands.contains(it.optString("brand")) || (s != null && s.optBoolean("inStock"))) continue;
            int m = it.optInt("misses") + 1;
            it.put("misses", m);
            if (m >= MISSES) it.put("inStock", false);
        }
        for (String b : brands) ready.put(b, true);
        return alerts;
    }
    /** Same car at different stores gives the same key, though each store words the name its own way. */
    static String key(String brand, String name) {
        String n = tidy(brand, name).toLowerCase(Locale.ROOT).replaceAll("['\u2019`]", "").replaceAll("\\b(jj|hk|ht|hx|hy)[a-z]\\w{2}\\b", " ")
            .replaceAll("\\b(19|20)(\\d\\d)\\b", "$2").replaceAll("\\btoond\\b", "tooned");   // what reads the same on screen counts as the same car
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
