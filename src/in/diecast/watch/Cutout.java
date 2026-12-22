package in.diecast.watch;

/** Lifts a product off its plain white background. Plain Java so it can be tested off the phone. */
final class Cutout {
    /** Clears the white that touches the edges, in place. Returns {left, top, right, bottom} of what's left, or null (nothing changed) if there's no white background. */
    static int[] clear(int[] p, int w, int h) {
        boolean[] gone = new boolean[w * h]; int[] q = new int[w * h]; int head = 0, tail = 0;
        for (int i = 0; i < w * h; i++) {
            int x = i % w, y = i / w;
            if ((x == 0 || y == 0 || x == w - 1 || y == h - 1) && white(p[i], 234)) { gone[i] = true; q[tail++] = i; }
        }
        if (tail < (w + h) * 1.2) return null;       // under 60% of the edge is white: a photo of a scene, not a product on white
        while (head < tail) {
            int i = q[head++], x = i % w;
            for (int k = 0; k < 4; k++) {
                int j = k == 0 ? i - 1 : k == 1 ? i + 1 : k == 2 ? i - w : i + w;
                if (j < 0 || j >= w * h || (k == 0 && x == 0) || (k == 1 && x == w - 1) || gone[j] || !white(p[j], 234)) continue;
                gone[j] = true; q[tail++] = j;
            }
        }
        // loose specks (compression noise in the background) go too
        boolean[] seen = new boolean[w * h];
        for (int s = 0; s < w * h; s++) {
            if (gone[s] || seen[s]) continue;
            head = 0; tail = 0; q[tail++] = s; seen[s] = true;
            while (head < tail) {
                int i = q[head++], x = i % w;
                for (int k = 0; k < 4; k++) {
                    int j = k == 0 ? i - 1 : k == 1 ? i + 1 : k == 2 ? i - w : i + w;
                    if (j < 0 || j >= w * h || (k == 0 && x == 0) || (k == 1 && x == w - 1) || gone[j] || seen[j]) continue;
                    seen[j] = true; q[tail++] = j;
                }
            }
            if (tail < w * h / 250) for (int i = 0; i < tail; i++) gone[q[i]] = true;
        }
        int l = w, t = h, r = -1, b = -1;
        for (int i = 0; i < w * h; i++) {
            int x = i % w, y = i / w;
            if (gone[i] || (p[i] >>> 24) < 8) { p[i] = 0; continue; }
            boolean rim = (x > 0 && gone[i - 1]) || (x < w - 1 && gone[i + 1]) || (y > 0 && gone[i - w]) || (y < h - 1 && gone[i + w]);
            if (rim) {                       // soften the light fringe left by anti-aliasing
                int a = Math.min(255, Math.max(0, (255 - low(p[i])) * 255 / 110));
                p[i] = (Math.min(a, p[i] >>> 24) << 24) | (p[i] & 0xFFFFFF);
                if (a < 60) continue;
            }
            l = Math.min(l, x); t = Math.min(t, y); r = Math.max(r, x); b = Math.max(b, y);
        }
        return r < 0 ? new int[]{0, 0, w, h} : new int[]{l, t, r + 1, b + 1};
    }
    private static int low(int c) { return Math.min((c >> 16) & 255, Math.min((c >> 8) & 255, c & 255)); }
    private static boolean white(int c, int min) { return (c >>> 24) < 8 || low(c) >= min; }
}
