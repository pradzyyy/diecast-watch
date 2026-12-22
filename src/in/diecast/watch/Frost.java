package in.diecast.watch;
import java.util.Random;

/** Turns a piece of wallpaper into frosted glass. Plain Java so it can be tested off the phone. */
final class Frost {
    /** Three box blurs, which together look like the soft spread of real frosted glass. */
    static void blur(int[] p, int w, int h, int r) {
        int[] q = new int[p.length];
        for (int n = 0; n < 3; n++) { pass(p, q, w, h, r); pass(q, p, h, w, r); }
    }
    private static void pass(int[] in, int[] out, int w, int h, int r) {     // blurs rows and turns the picture on its side
        int size = 2 * r + 1;
        for (int y = 0; y < h; y++) {
            int a = 0, g = 0, b = 0, row = y * w;
            for (int i = -r; i <= r; i++) { int c = in[row + Math.min(w - 1, Math.max(0, i))]; a += c >> 16 & 255; g += c >> 8 & 255; b += c & 255; }
            for (int x = 0; x < w; x++) {
                out[x * h + y] = 0xFF000000 | a / size << 16 | g / size << 8 | b / size;
                int o = in[row + Math.max(0, x - r)], c = in[row + Math.min(w - 1, x + r + 1)];
                a += (c >> 16 & 255) - (o >> 16 & 255); g += (c >> 8 & 255) - (o >> 8 & 255); b += (c & 255) - (o & 255);
            }
        }
    }
    /** Keeps the wallpaper's colour, calms it enough for white text, then adds the milky haze, icy edge and grain. */
    static void finish(int[] p, int w, int h) {
        double sum = 0;
        for (int c : p) sum += light(c);
        double avg = sum / p.length, dim = avg > 64 ? 64 / avg : 1;
        Random dice = new Random(7); double rim = Math.min(w, h) * .09;
        for (int i = 0; i < p.length; i++) {
            int x = i % w, y = i / w; double l = light(p[i]), d = Math.min(Math.min(x, w - 1 - x), Math.min(y, h - 1 - y)), e = d < rim ? 1 - d / rim : 0;
            double add = 20 + 13 * e * e + dice.nextGaussian() * 3.2; int out = 0xFF000000;
            for (int s = 16; s >= 0; s -= 8) {
                double v = (l + ((p[i] >> s & 255) - l) * 1.35) * dim;
                v = Math.min(v, 128 + (v - 128) * .25) * .92 + add;          // no bright patch may wash out the text
                out |= (int) Math.max(0, Math.min(255, v)) << s;
            }
            p[i] = out;
        }
    }
    private static double light(int c) { return .3 * (c >> 16 & 255) + .59 * (c >> 8 & 255) + .11 * (c & 255); }
}
